package app.voxaglass

import kotlin.math.*

val frequencies = listOf(32, 63, 125, 250, 500, 1000, 2000, 4000, 6000, 9000)

@kotlinx.serialization.Serializable
data class Sound(
    val bands: List<Int> = List(10) { 0 },
    val compress: Boolean = false,
    val room: Int = 0,
    val gate: Boolean = false,
    val clarity: Boolean = false,
) {
    // Cascaded, constant-Q peaking filters. Keep the final band below Nyquist at 22.05 kHz.
    fun apply(samples: FloatArray) {
        bands.forEachIndexed { band, db ->
            if (db == 0) return@forEachIndexed
            val a = 10.0.pow(db / 40.0)
            val omega = 2 * PI * frequencies[band] / RATE
            val alpha = sin(omega) / 2.4
            val scale = 1.0 / (1 + alpha / a)
            val b0 = (1 + alpha * a) * scale
            val b1 = -2 * cos(omega) * scale
            val b2 = (1 - alpha * a) * scale
            val a2 = (1 - alpha / a) * scale
            var z1 = 0.0
            var z2 = 0.0
            for (i in samples.indices) {
                val x = samples[i]
                val y = b0 * x + z1
                z1 = b1 * (x - y) + z2
                z2 = b2 * x - a2 * y
                samples[i] = y.toFloat()
            }
        }
        if (clarity) ultraClarity(samples)
        if ((!compress || clarity) && room == 0 && !gate) return
        var envelope = 0f
        for (i in samples.indices) {
            var value = samples[i]
            val peak = abs(value)
            envelope += (peak - envelope) * if (peak > envelope) .06f else .0007f
            if (gate) value *= (envelope / .018f).coerceIn(0f, 1f)
            if (compress && !clarity) value *= if (envelope > .19f) 1.55f * (.19f / envelope).pow(.7f) else 1.55f
            if (room > 0 && i > 1363) value += room * .01f * (samples[i - 911] * .6f + samples[i - 1363] * .4f)
            samples[i] = value.coerceIn(-1f, 1f)
        }
    }
}

// Hann-windowed FFT, one compact spectrum per 50 ms of generated speech.
fun spectrum(samples: FloatArray): List<List<Float>> {
    val n = 256
    val re = FloatArray(n)
    val im = FloatArray(n)
    val cosines = FloatArray(n) { cos(2 * PI * it / n).toFloat() }
    val sines = FloatArray(n) { -sin(2 * PI * it / n).toFloat() }
    val edges = intArrayOf(1, 2, 3, 4, 5, 6, 8, 10, 13, 17, 22, 29, 38, 50, 67, 91, 128)
    return List((samples.size * 20L / RATE).toInt() + 1) { frame ->
        im.fill(0f)
        val offset = frame * RATE / 20
        for (i in 0 until n) {
            val j = Integer.reverse(i) ushr 24
            re[j] = samples.getOrElse(offset + i) { 0f } * (.5f - .5f * cosines[i])
        }
        var span = 2
        while (span <= n) {
            for (k in 0 until n step span) {
                for (j in 0 until span / 2) {
                    val p = k + j
                    val q = p + span / 2
                    val twiddle = j * n / span
                    val r = re[q] * cosines[twiddle] - im[q] * sines[twiddle]
                    val i = re[q] * sines[twiddle] + im[q] * cosines[twiddle]
                    re[q] = re[p] - r
                    im[q] = im[p] - i
                    re[p] += r
                    im[p] += i
                }
            }
            span *= 2
        }
        List(16) { i ->
            var power = 0f
            for (bin in edges[i] until edges[i + 1]) power += re[bin] * re[bin] + im[bin] * im[bin]
            (ln(1f + power) / 5f).coerceIn(0f, 1f)
        }
    }
}
