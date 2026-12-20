package app.voxaglass

import android.graphics.*
import android.media.*
import app.voxaglass.core.*
import kotlinx.coroutines.*
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.*

enum class Format(val mime: String) {
    WAV("audio/wav"),
    MP3("audio/mpeg"),
    M4A("audio/mp4"),
    MP4("video/mp4"),
    SRT("application/x-subrip"),
    VTT("text/vtt"),
    ASUF("application/vnd.voxaglass.asuf"),
    MD("text/markdown"),
}

data class Video(val ratio: String = "9:16", val fps: Int = 60, val chroma: Boolean = false, val base: Int = 540) {
    val width get() = if (ratio == "16:9") base * 8 / 9 * 2 else base
    val height get() = when (ratio) {
        "9:16" -> base * 8 / 9 * 2
        "4:5" -> (base * 5 / 8) * 2
        else -> base
    }
}

suspend fun renderFile(
    dest: File,
    format: Format,
    book: Book,
    speech: Speech,
    voice: String,
    auto: Boolean,
    video: Video,
    progress: (Int) -> Unit,
) = withContext(Dispatchers.IO) {
    when (format) {
        Format.ASUF -> ProjectArchive.write(book, dest.outputStream())
        Format.MD -> dest.writeText(
            "# " + book.title + "\n\n" + book.cells.joinToString("\n\n") {
                (if (it.heading.isBlank()) "" else "## " + it.heading + "\n\n") + it.text
            },
        )
        else -> {
            val parts = book.segments(headings = speech.headings, pace = speech.pace)
            require(parts.isNotEmpty())
            var frames = 0L
            val cues = mutableListOf<Cue>()
            val raw = File.createTempFile("vox", ".pcm", dest.parentFile)
            try {
                raw.outputStream().buffered().use { out ->
                    for ((i, part) in parts.withIndex()) {
                        ensureActive()
                        val clip = speech.render(book, part, voice, auto, book.speed)
                        val shift = (frames * 1000 / RATE).toInt()
                        cues += clip.cues.map { it.copy(ms = it.ms + shift, end = it.end + shift) }
                        frames += clip.copyPcm(out) / 2
                        require(frames <= Int.MAX_VALUE / 2)
                        progress((i + 1) * 65 / parts.size)
                    }
                }
                when (format) {
                    Format.SRT, Format.VTT -> dest.writeText(subtitles(cues, format == Format.VTT))
                    Format.WAV -> dest.outputStream().use { out ->
                        out.write(wavHeader(raw.length().toInt()))
                        raw.inputStream().use { it.copyTo(out) }
                    }
                    Format.MP3 -> raw.inputStream().buffered().use { src ->
                        dest.outputStream().use { encodeMp3(src, it) }
                    }
                    Format.M4A, Format.MP4 -> mux(dest, raw, cues, video.takeIf { format == Format.MP4 }, progress)
                    else -> error("Invalid format")
                }
            } finally {
                raw.delete()
            }
        }
    }
    progress(100)
}

internal class Encoder(format: MediaFormat) : AutoCloseable {
    val codec: MediaCodec = MediaCodec.createEncoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
    private val info = MediaCodec.BufferInfo()
    var track = -1
    var ended = false
    var eos = false
    init {
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
    }
    fun drain(mux: MediaMuxer, running: Boolean): Boolean {
        if (ended || (!running && track >= 0)) return false
        val id = codec.dequeueOutputBuffer(info, 0)
        if (id == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            track = mux.addTrack(codec.outputFormat)
            return true
        }
        if (id < 0) return false
        if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
            check(running)
            mux.writeSampleData(track, requireNotNull(codec.getOutputBuffer(id)), info)
        }
        ended = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
        codec.releaseOutputBuffer(id, false)
        return true
    }
    fun feed(time: Long, fill: (Int) -> Int): Boolean {
        if (eos) return false
        val id = codec.dequeueInputBuffer(0)
        if (id < 0) return false
        val size = fill(id)
        eos = size <= 0
        codec.queueInputBuffer(id, 0, max(0, size), time, if (eos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
        return true
    }
    override fun close() = codec.release()
}

private suspend fun mux(dest: File, raw: File, cues: List<Cue>, spec: Video?, progress: (Int) -> Unit) {
    val mux = MediaMuxer(dest.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    val audio = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, RATE, 1).apply {
        setInteger(MediaFormat.KEY_BIT_RATE, 96000)
        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
    }
    val video = spec?.let {
        MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, it.width, it.height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, if (it.base >= 720) 6_000_000 else 2_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, it.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
    }
    try {
        Encoder(audio).use { a ->
            video?.let(::Encoder).use { v ->
                raw.inputStream().buffered().use { src ->
                    val duration = raw.length() * 500000L / RATE
                    val buffer = ByteArray(4096)
                    val captions = spec?.let { Captions(it, cues) }
                    var running = false
                    var bytes = 0L
                    var frame = 0L
                    var last = 0
                    var activeAt = System.nanoTime()
                    while (!a.ended || v?.ended == false) {
                        currentCoroutineContext().ensureActive()
                        if (!running && a.track >= 0 && (v == null || v.track >= 0)) {
                            mux.start()
                            running = true
                        }
                        var moved = a.drain(mux, running)
                        if (v != null) moved = v.drain(mux, running) || moved
                        val pts = frame * 1000000 / (spec?.fps ?: 1)
                        if (v == null || v.eos || bytes * 500000 / RATE < pts + 500000) {
                            moved = a.feed(bytes * 500000 / RATE) { id ->
                                val dst = requireNotNull(a.codec.getInputBuffer(id))
                                val n = src.read(buffer, 0, min(buffer.size, dst.capacity()))
                                if (n > 0) {
                                    dst.put(buffer, 0, n)
                                    bytes += n
                                }
                                n
                            } ||
                                moved
                        }
                        if (v != null && captions != null) {
                            moved = v.feed(pts) { id ->
                                if (pts >= duration) {
                                    0
                                } else {
                                    captions.write(requireNotNull(v.codec.getInputImage(id)), (pts / 1000).toInt())
                                    frame++
                                    val pct = (pts * 34 / duration).toInt()
                                    if (last != pct) progress(65 + pct)
                                    last = pct
                                    spec.width * spec.height * 3 / 2
                                }
                            } ||
                                moved
                        }
                        if (moved) {
                            activeAt = System.nanoTime()
                        } else {
                            check(System.nanoTime() - activeAt < 30_000_000_000)
                            delay(2)
                        }
                    }
                    mux.stop()
                }
            }
        }
    } finally {
        mux.release()
    }
}

private class Captions(val spec: Video, val cues: List<Cue>) {
    private val w = spec.width
    private val h = spec.height
    private val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val pixels = IntArray(w * h)
    private val planes = arrayOf(ByteArray(w * h), ByteArray(w * h / 4), ByteArray(w * h / 4))
    private var last = -2
    private var index = -1
    private fun draw(ms: Int) {
        while (index < cues.lastIndex && cues[index + 1].ms <= ms) index++
        val current = if (ms < (cues.getOrNull(index)?.end ?: 0)) index else -1
        if (last == current) return
        last = current
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (spec.chroma) Color.GREEN else 0xff080b12.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val base = min(w, h) * .094f
        if (!spec.chroma) {
            p.shader = RadialGradient(w * .5f, h * .5f, w * .68f, 0xff162b4d.toInt(), 0xff080b12.toInt(), Shader.TileMode.CLAMP)
            canvas.drawPaint(p)
            p.shader = null
        }
        if (current >= 0) {
            for (row in -1..1) {
                val text = cues.getOrNull(current + row)?.text ?: continue
                p.color = if (row == 0) 0xff6bffb8.toInt() else 0xffacbed9.toInt()
                if (spec.chroma) p.color = if (row == 0) Color.WHITE else Color.BLACK
                p.textSize = if (row == 0) base else base * .62f
                p.textSize *= min(1f, w * .88f / p.measureText(text))
                canvas.drawText(text, w * .5f, h * .5f + base * 1.48f * row - (p.ascent() + p.descent()) / 2, p)
            }
        }
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pixel = pixels[y * w + x]
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                planes[0][y * w + x] = (16 + ((66 * r + 129 * g + 25 * b + 128) shr 8)).toByte()
                if (x % 2 + y % 2 == 0) {
                    val i = y / 2 * (w / 2) + x / 2
                    planes[1][i] = (128 + ((-38 * r - 74 * g + 112 * b + 128) shr 8)).toByte()
                    planes[2][i] = (128 + ((112 * r - 94 * g - 18 * b + 128) shr 8)).toByte()
                }
            }
        }
    }

    fun write(image: Image, ms: Int) {
        draw(ms)
        image.planes.forEachIndexed { i, plane ->
            val dst: ByteBuffer = plane.buffer
            val width = if (i == 0) w else w / 2
            val height = if (i == 0) h else h / 2
            val stride = plane.pixelStride
            val row = plane.rowStride
            for (y in 0 until height) {
                if (stride == 1) {
                    dst.position(y * row)
                    dst.put(planes[i], y * width, width)
                } else {
                    for (x in 0 until width) dst.put(y * row + x * stride, planes[i][y * width + x])
                }
            }
        }
    }
}
