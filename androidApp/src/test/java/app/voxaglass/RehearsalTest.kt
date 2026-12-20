package app.voxaglass

import app.voxaglass.core.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.*

class RehearsalTest {
    @Test fun pacedWordBoundariesAndManualTrigger() {
        val b = Book("Take", listOf(Cell("One two three four, five six seven eight nine.")))
        val p = Pacing(shadow = true, words = 4, clauses = false, repeatMs = 850)
        val a = b.segments(pace = p)
        assertEquals(listOf(0, 4, 8), a.map { it.from })
        assertEquals(listOf(850, 850, 1200), a.map { it.post })
        assertEquals(0, b.segments(pace = p.copy(wait = true)).first().post)
        assertEquals(2, b.segments(pace = p.copy(clauses = true)).size)
        assertEquals(0, b.segments(pace = Pacing(scale = 0f)).last().post)
        assertEquals(6, tokenize("50 000  50 000 ₽  1 250 000  20.12.2026  3,14  15%").size)
    }

    @Test fun presenceAndPeakLimit() {
        fun rms(hz: Int): Double {
            val a = FloatArray(RATE) { (.01 * sin(2 * PI * it * hz / RATE)).toFloat() }
            ultraClarity(a)
            return sqrt(a.drop(RATE / 4).map { (it * it).toDouble() }.average())
        }
        assertTrue(rms(3000) > rms(700) * 1.15)
        assertTrue(rms(60) < rms(700) * .2)
        val peaks = FloatArray(RATE) { if (it % 9 == 0) 10f else -2f }
        ultraClarity(peaks)
        assertTrue(peaks.all { abs(it) <= .944f })
    }

    @Test fun archiveSettingsAndLabels() {
        val book = rehearsalBook()
        val out = ByteArrayOutputStream()
        ProjectArchive.write(book, out)
        assertEquals(book, ProjectArchive.read(out.toByteArray().inputStream()))
        val tags = Tags(setOf("a", "b"))
        assertTrue(tags.matches(setOf("a")))
        assertFalse(tags.copy(all = true).matches(setOf("a")))
    }

    private fun rehearsalBook(): Book {
        val settings = NotebookSettings(
            Sound(List(10) { it - 5 }, clarity = true),
            Pacing(shadow = true, gaps = List(8) { it * 140 }), "ru_RU-dmitri", false, true, 2, 21.5f,
            1.55f, 4, mapOf("DSP" to "ди эс пи"), 1.37f, Optics(132f), Publication("Studio", language = "ru"),
        )
        return Book(
            "Репетиция",
            listOf(Cell("Свет. Камера.", pause = 425, gain = 2.5f, pan = .4f)),
            rules = settings.dictionary,
            speed = settings.speed,
            snapshot = codec.encodeToString(settings),
        )
    }
}
