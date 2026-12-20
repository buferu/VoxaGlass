package app.voxaglass

import android.media.*
import androidx.annotation.RequiresApi
import kotlinx.coroutines.*
import java.io.File
import java.nio.ByteOrder

@RequiresApi(29)
suspend fun encodeOpus(wav: File, out: File) {
    val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, 48000, 1)
    format.setInteger(MediaFormat.KEY_BIT_RATE, 48000)
    val mux = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
    try {
        Encoder(format).use { encoder ->
            wav.inputStream().buffered().use { src ->
                check(src.skip(44) == 44L)
                fun read(): Int {
                    val lo = src.read()
                    val hi = src.read()
                    return if (hi < 0) 0 else (lo or (hi shl 8)).toShort().toInt()
                }
                var a = read()
                var b = read()
                var phase = 0
                var count = 0L
                val total = (wav.length() - 44L) * 24000L / RATE
                var started = false
                while (!encoder.ended) {
                    currentCoroutineContext().ensureActive()
                    val fed = encoder.feed(count * 1000000 / 48000) { id ->
                        val buffer = requireNotNull(encoder.codec.getInputBuffer(id)).order(ByteOrder.LITTLE_ENDIAN)
                        val length = minOf(total - count, 960L, buffer.remaining() / 2L).toInt()
                        repeat(length) {
                            buffer.putShort((a + (b - a) * phase.toLong() / 48000).toShort())
                            phase += RATE
                            if (phase >= 48000) {
                                phase -= 48000
                                a = b
                                b = read()
                            }
                        }
                        count += length
                        length * 2
                    }
                    val drained = encoder.drain(mux, started)
                    if (!started && encoder.track >= 0) {
                        mux.start()
                        started = true
                    }
                    if (!fed && !drained) delay(2)
                }
                check(started)
                mux.stop()
            }
        }
    } finally {
        mux.release()
    }
}
