package app.voxaglass

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class SoundTest {
    @Test fun bandFilterCutsEnergyNearCenter() {
        val a = FloatArray(RATE) { sin(2 * PI * it * 1000 / RATE).toFloat() * .2f }
        val b = a.copyOf()
        Sound(List(10) { if (it == 5) -9 else 0 }).apply(b)
        fun energy(samples: FloatArray) = samples.sumOf { (it * it).toDouble() }
        assertTrue(energy(b) / energy(a) in .1..0.2)
        assertTrue(spectrum(a).first().max() > .5f)
        assertEquals(0f, spectrum(FloatArray(256)).first().max())
    }
}
