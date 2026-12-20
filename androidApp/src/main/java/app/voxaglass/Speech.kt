package app.voxaglass

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.voxaglass.core.*
import com.k2fsa.sherpa.onnx.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.*

class PlaybackService : MediaSessionService() {
    companion object {
        var buttons: ((Int) -> Boolean)? = null
    }
    private lateinit var session: MediaSession

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val attr = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build()
        val player = ExoPlayer.Builder(this).setAudioAttributes(attr, true).setHandleAudioBecomingNoisy(true).build()
        session = MediaSession.Builder(this, player).setCallback(object : MediaSession.Callback {
            override fun onMediaButtonEvent(
                session: MediaSession,
                controllerInfo: MediaSession.ControllerInfo,
                intent: android.content.Intent,
            ): Boolean {
                @Suppress("DEPRECATION")
                val event = intent.getParcelableExtra<android.view.KeyEvent>(android.content.Intent.EXTRA_KEY_EVENT)
                if (event != null && event.action == 0 && event.repeatCount == 0 && buttons?.invoke(event.keyCode) == true) return true
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }
        }).build()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session
    override fun onDestroy() {
        session.player.release()
        session.release()
        super.onDestroy()
    }
}

data class Voice(
    val key: String,
    val en: String,
    val ru: String,
    val art: Int,
    val speaker: Int = 0,
    val model: String = key,
    val pitch: Float = 0f,
    val tempo: Float = 1f,
    val category: String = "studio",
    val sample: String = "",
    val checksum: String = "",
    val pack: VoicePack? = null,
    val langCode: String = key.take(2).lowercase(),
    val avatar: String = "",
    val gender: String = "",
    val hz: Int = 0,
)
val voices = listOf(
    Voice("ru_RU-dmitri", "Dmitri", "Дмитрий", R.drawable.prism),
    Voice("en_US-ljspeech", "Clara", "Клара", R.drawable.pearl),
)
const val RATE = 22050
data class Segment(val cell: Int, val from: Int, val count: Int, val text: String, val pre: Int, val post: Int, val heading: Boolean = false)
data class Clip(val file: File, val cues: List<Cue>, val duration: Int, val segment: Segment, val spectrum: List<List<Float>>)

fun Book.segments(start: Int = 0, word: Int = 0, single: Boolean = false, headings: Boolean = false, pace: Pacing = Pacing()): List<Segment> = buildList {
    for (i in start..if (single) start else cells.lastIndex) {
        val c = cells[i]
        val words = c.words
        if (c.muted) continue
        if (words.isEmpty()) {
            if (c.text.isNotBlank()) add(Segment(i, 0, 0, c.text, pace.scaled(c.before), pace.scaled(c.pause)))
            continue
        }
        var j = if (i == start) word.coerceIn(words.indices) else 0
        val lead = pace.scaled(c.before + pace.gaps[6])
        val intro = headings && j == 0 && tokenize(c.heading).isNotEmpty()
        if (intro) {
            add(Segment(i, 0, tokenize(c.heading).size, c.heading, lead, pace.scaled(180), heading = true))
        }
        while (j < words.size) {
            var end = j + 1
            while (end < words.size && end - j < (if (pace.shadow && !pace.clauses) pace.words else 20)) {
                val gap = c.text.substring(words[end - 1].end, words[end].start)
                val boundary = pace.gap(gap)
                if (boundary >= 0 &&
                    (
                        pace.gaps[boundary] > 0 ||
                            !pace.shadow &&
                            (boundary >= 2 || end - j >= 8) ||
                            pace.shadow &&
                            pace.clauses
                        )
                ) {
                    break
                }
                end++
            }
            val until = words.getOrNull(end)?.start ?: c.text.length
            val text = c.text.substring(if (j == 0) 0 else words[j].start, until).trim()
            val tail = pace.gap(c.text.substring(words[end - 1].end, until))
            val rest = pace.gaps.getOrNull(tail) ?: 0
            val post = pace.scaled(rest + if (end == words.size) c.pause + pace.gaps[7] else 0)
            val repeat = if (pace.shadow && !pace.wait) (pace.repeatMs * speed).roundToInt() else 0
            add(Segment(i, j, end - j, text, if (j == 0 && !intro) lead else 0, post + repeat))
            j = end
        }
    }
}

fun ByteArray.sha256() = MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }

class Speech(private val context: Context) {
    @Volatile var globalSymbols = SymbolProfile()

    @Volatile var deliveries: Map<String, Delivery> = emptyMap()

    @Volatile var pace = Pacing()

    @Volatile var headings = false

    @Volatile var sound = Sound()
    private val lock = Mutex()

    @Volatile var profiles: List<Voice> = voices

    @Volatile var renderedVoice = ""
        private set
    private var current = ""
    private var engine: OfflineTts? = null
    private val clips = LinkedHashMap<String, Clip>(32, .75f, true)
    private val cache get() = File(context.cacheDir, "pcm")
    var rtf = 0.0
        private set

    private fun copyVoice(path: String): File {
        val dest = File(context.noBackupFilesDir, "speech-1/$path")
        if (dest.isFile) return dest
        val src = "speech/$path"
        val children = context.assets.list(src).orEmpty()
        if (children.isNotEmpty()) {
            children.forEach { copyVoice("$path/$it") }
        } else {
            dest.parentFile?.mkdirs()
            val tmp = File(dest.parent, dest.name + ".part")
            context.assets.open(src).use { input -> tmp.outputStream().use { input.copyTo(it) } }
            check(tmp.renameTo(dest))
        }
        return dest
    }

    private fun model(key: String): OfflineTts {
        if (key == current) engine?.let { return it }
        engine?.release()
        engine = null
        val root = if (voices.any { it.key == key }) {
            copyVoice(key)
        } else {
            requireNotNull(localModel(context, key)) { "Missing voice: $key" }
        }
        val data = File(context.noBackupFilesDir, "speech-1/espeak-ng-data")
        if (!File(data, ".ready").isFile) {
            copyVoice("espeak-ng-data")
            File(data, ".ready").createNewFile()
        }
        require(root.resolve("model.onnx").isFile && root.resolve("tokens.txt").isFile)
        val vits = OfflineTtsVitsModelConfig(
            model = root.resolve("model.onnx").path,
            tokens = root.resolve("tokens.txt").path,
            dataDir = data.path,
            noiseScale = .5f,
            noiseScaleW = .333f,
        )
        return OfflineTts(config = OfflineTtsConfig(OfflineTtsModelConfig(vits = vits, numThreads = 2))).also {
            engine = it
            current = key
        }
    }

    suspend fun render(book: Book, part: Segment, default: String, auto: Boolean, speed: Float = 1f): Clip = withContext(Dispatchers.IO) {
        lock.withLock {
            val cell = book.cells[part.cell]
            val key = cell.voice.ifEmpty { voiceFor(part.text, book.voice.ifEmpty { default }, auto) }
            val delivery = book.cast[key] ?: deliveries[key] ?: Delivery()
            val rules = book.symbols ?: delivery.symbols ?: globalSymbols
            val direction = direct(part.text, rules, key.startsWith("ru"), pace.numbers, book.rules)
            val line = direction.text
            val dsp = sound
            val profile = profiles.firstOrNull { it.key == key }
            val sig = listOf(key, profile, direction, delivery, part, cell.speed, cell.pitch, cell.gain, speed, dsp).toString().toByteArray().sha256()
            clips[sig]?.takeIf { it.file.isFile }?.let {
                renderedVoice = key
                return@withLock it
            }
            val tts = model(profile?.model ?: key)
            val started = System.nanoTime()
            val factor = (cell.speed * speed * delivery.speed * (profile?.tempo ?: 1f)).coerceIn(.1f, 5f)
            val neural = factor.coerceIn(.65f, 1.65f)
            val sid = profile?.speaker ?: 0
            val result = if (line.any(Char::isLetterOrDigit)) tts.generate(line, sid, neural) else null
            check(result == null || result.samples.isNotEmpty() && result.sampleRate > 0)
            currentCoroutineContext().ensureActive()
            val tuned = cell.copy(pitch = (cell.pitch + delivery.pitch + (profile?.pitch ?: 0f)).coerceIn(-12f, 12f))
            val samples = if (result == null) FloatArray(RATE / 20) else process(result.samples, result.sampleRate, factor / neural, tuned)
            val cues = align(tokenize(part.text), samples, RATE)
            shape(samples, cues, direction.stress, delivery.expression)
            dsp.apply(samples)
            rtf = (System.nanoTime() - started) * RATE / 1e9 / samples.size
            val head = (part.pre * RATE.toLong() / 1000).toInt()
            val total = head + samples.size + (part.post * RATE.toLong() / 1000).toInt()
            val timed = cues.map {
                it.copy(index = it.index + part.from, ms = it.ms + part.pre, end = it.end + part.pre)
            }
            cache.mkdirs()
            val target = cache.resolve("$sig.wav")
            target.outputStream().buffered().use { out ->
                out.write(wavHeader(total * 2))
                out.silence(2 * head)
                for (s in samples) {
                    val value = (s.coerceIn(-1f, 1f) * 32767).roundToInt()
                    out.write(value)
                    out.write(value shr 8)
                }
                out.silence(2 * (total - head - samples.size))
            }
            Clip(target, timed, (total * 1000L / RATE).toInt(), part, spectrum(samples)).also {
                renderedVoice = key
                clips[sig] = it
                if (clips.size > 80) clips.remove(clips.keys.first())
            }
        }
    }

    fun dispose() {
        CoroutineScope(Dispatchers.IO).launch {
            lock.withLock {
                engine?.release()
                engine = null
                clips.clear()
            }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        lock.withLock {
            clips.clear()
            cache.listFiles()?.filter { it.extension in setOf("wav", "tmp") }?.forEach { check(it.delete()) }
            context.cacheDir.listFiles()?.filter {
                it.extension in setOf("ogg", "asuf", "vpack", "part", "png") &&
                    it.name.substringBefore('.').matches(Regex("[0-9a-f]{64}"))
            }?.forEach { check(it.delete()) }
            engine?.release()
            engine = null
        }
    }
}

private fun OutputStream.silence(bytes: Int) {
    if (bytes <= 0) return
    val block = ByteArray(minOf(bytes, 8192))
    var remaining = bytes
    while (remaining > 0) {
        val n = minOf(block.size, remaining)
        write(block, 0, n)
        remaining -= n
    }
}

fun wavHeader(bytes: Int, channels: Int = 1): ByteArray = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
    put("RIFF".toByteArray())
    putInt(36 + bytes)
    put("WAVEfmt ".toByteArray())
    putInt(16)
    putShort(1)
    putShort(channels.toShort())
    putInt(RATE)
    putInt(RATE * 2 * channels)
    putShort((2 * channels).toShort())
    putShort(16)
    put("data".toByteArray())
    putInt(bytes)
}.array()

fun Clip.copyPcm(out: OutputStream) = file.inputStream().use {
    check(it.skip(44) == 44L)
    it.copyTo(out)
}

// Resample for pitch, then overlap speech grains at the requested duration.
fun process(input: FloatArray, rate: Int, stretch: Float, cell: Cell): FloatArray {
    val step = (rate.toDouble() / RATE * 2.0.pow(cell.pitch / 12.0)).toFloat()
    val gain = 10.0.pow(cell.gain / 20.0).toFloat()
    val source = FloatArray((input.size / step).toInt().coerceAtLeast(1)) { i ->
        val p = i * step
        val n = p.toInt().coerceAtMost(input.lastIndex)
        (input[n] + (input[min(n + 1, input.lastIndex)] - input[n]) * (p - n)) * gain
    }
    val length = (input.size.toDouble() * RATE / rate / stretch).toInt().coerceAtLeast(1)
    if (abs(length - source.size) <= 1) return source
    val output = FloatArray(length)
    val hop = RATE / 50
    for (p in output.indices step hop) {
        val target = (p.toLong() * source.size / length).toInt()
        var best = target
        var score = Double.NEGATIVE_INFINITY
        if (p > 0 && p + hop < length) {
            for (offset in max(0, target - 90)..min(source.size - hop, target + 90) step 3) {
                var dot = 0.0
                var norm = 1e-8
                for (j in 0 until hop step 6) {
                    dot += output[p + j] * source[offset + j]
                    norm += source[offset + j] * source[offset + j]
                }
                val similarity = dot / sqrt(norm)
                if (similarity > score) {
                    best = offset
                    score = similarity
                }
            }
        }
        for (j in 0 until minOf(2 * hop, length - p, source.size - best)) {
            val mix = if (p == 0) 1f else min(1f, j.toFloat() / hop)
            output[p + j] = output[p + j] * (1f - mix) + source[best + j] * mix
        }
    }
    return output
}
