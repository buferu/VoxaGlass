package app.voxaglass

import kotlinx.serialization.Serializable
import java.io.File
import kotlin.math.*

@Serializable
data class Pacing(
    val shadow: Boolean = false,
    val words: Int = 8,
    val clauses: Boolean = true,
    val wait: Boolean = false,
    val repeatMs: Int = 1500,
    val ear: Int = 0,
    val mono: Boolean = false,
    val gaps: List<Int> = List(8) { 0 },
    val scale: Float = 1f,
    val numbers: Boolean = true,
) {
    init {
        require(words in 4..12 && repeatMs in 500..5000 && ear in -1..1)
        require(gaps.size == 8 && gaps.all { it in 0..60000 } && scale in 0f..3f)
    }

    fun gap(s: String) = when {
        '\n' in s -> 5
        "..." in s || '…' in s -> 4
        s.any { it in "!?؟" } -> 3
        '.' in s || '。' in s -> 2
        ';' in s || ':' in s -> 1
        ',' in s -> 0
        else -> -1
    }

    fun scaled(ms: Int) = (ms * scale).roundToInt()
}

// Direct form II with double precision state at low cutoff frequencies.
private fun FloatArray.filter(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
    var z1 = 0.0
    var z2 = 0.0
    for (i in indices) {
        val x = this[i]
        val y = (b0 * x + z1) / a0
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        this[i] = y.toFloat()
    }
}

fun ultraClarity(samples: FloatArray) {
    val cutoff = 2 * PI * 180 / RATE
    val c = cos(cutoff)
    val d = sin(cutoff) / sqrt(2.0)
    samples.filter((1 + c) / 2, -1 - c, (1 + c) / 2, 1 + d, -2 * c, 1 - d)
    // Paired shelves keep sibilance above the presence band in check.
    for ((hz, db) in listOf(2200 to 4.5, 4000 to -4.5)) {
        val a = 10.0.pow(db / 40)
        val w = 2 * PI * hz / RATE
        val k = 2 * sqrt(a) * sin(w) / sqrt(2.0)
        val p = a + 1
        val m = a - 1
        val x = cos(w)
        samples.filter(
            a * (p + m * x + k),
            -2 * a * (m + p * x),
            a * (p + m * x - k),
            p - m * x + k,
            2 * (m - p * x),
            p - m * x - k,
        )
    }
    var env = 0f
    for (i in samples.indices) {
        val peak = abs(samples[i])
        env += (peak - env) * if (peak > env) .045f else .00065f
        val gain = 2f * (.14f / max(env, .14f)).pow(.75f)
        samples[i] = (samples[i] * gain).coerceIn(-.944f, .944f)
    }
}

// Sherpa emits mono PCM. Route only the player copy, never the device mixer.
fun Clip.forEar(pace: Pacing, pan: Float): Clip {
    val balance = if (pace.ear != 0) {
        pace.ear.toFloat()
    } else if (pace.mono) {
        0f
    } else {
        pan
    }
    if (balance == 0f) return this
    val target = File(file.parentFile, file.nameWithoutExtension + "_$balance.wav")
    if (!target.isFile) {
        val temp = File.createTempFile("ear", ".tmp", file.parentFile)
        try {
            file.inputStream().buffered().use { src ->
                check(src.skip(44) == 44L)
                temp.outputStream().buffered().use { dst ->
                    dst.write(wavHeader((file.length().toInt() - 44) * 2, 2))
                    val left = min(1f, 1f - balance)
                    val right = min(1f, 1f + balance)
                    while (true) {
                        val lo = src.read()
                        if (lo < 0) break
                        val sample = (lo or (src.read() shl 8)).toShort()
                        val l = (sample * left).roundToInt()
                        val r = (sample * right).roundToInt()
                        dst.write(l)
                        dst.write(l shr 8)
                        dst.write(r)
                        dst.write(r shr 8)
                    }
                }
            }
            check(temp.renameTo(target))
        } finally {
            temp.delete()
        }
    }
    return copy(file = target)
}
