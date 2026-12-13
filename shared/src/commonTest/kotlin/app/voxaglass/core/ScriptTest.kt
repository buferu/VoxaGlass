package app.voxaglass.core

import kotlin.test.*

class ScriptTest {
    @Test
    fun russianCount() {
        assertEquals(listOf("1 ячейка", "2 ячейки", "5 ячеек", "11 ячеек", "14 ячеек", "21 ячейка"),
            listOf(1, 2, 5, 11, 14, 21).map { cellCount(it, true) })
        assertEquals("1 cell", cellCount(1, false))
    }

    @Test
    fun wordFiveMapsBackToTheOriginalText() {
        val text = "«Поезд» идёт, а за окном — снег."
        val tokens = tokenize(text)
        val fifth = tokens[4]
        assertEquals("окном", text.substring(fifth.start, fifth.end))
        val timed = align(tokens, FloatArray(22050), 22050)
        assertEquals(1000, timed.last().end)
        assertTrue(timed.zipWithNext().all { (a, b) -> a.end <= b.ms })
        assertTrue(subtitles(timed, true).startsWith("WEBVTT"))
        assertTrue(subtitles(timed, false).contains("00:00:01,000"))
    }

    @Test
    fun splitRetainsDirectionAndPauseOnce() {
        val cell = Cell("Первая вторая", note = "Тише", before = 50, pause = 500)
        val book = Book("Текст", listOf(cell)).split(0, 7).validate()
        assertEquals(listOf("Первая", "вторая"), book.cells.map { it.text })
        assertEquals(listOf(0, 500), book.cells.map { it.pause })
        assertEquals(listOf("Тише", ""), book.cells.map { it.note })
        assertEquals(0, book.cells.last().before)
    }

    @Test
    fun repeatedSpeakersKeepTheirVoices() {
        val cells = dialogue("А: Раз\nБ: Два\nА: Три", listOf("denis", "dmitri"))
        assertEquals(listOf("denis", "dmitri", "denis"), cells.map { it.voice })
        assertEquals("Два", cells[1].text)
    }

    @Test
    fun invalidProjectsAreRejected() {
        val c = Cell("слово")
        assertFails { Book("A", listOf(c, c)).validate() }
        assertFails { Book("A", listOf(c.copy(pause = -1))).validate() }
        assertFails { Book("A", listOf(c), speed = Float.NaN).validate() }
    }

    @Test
    fun pacingAccountsForSilentCues() {
        val book = Book("A", listOf(Cell("Read this", pause = 180), Cell("Silent", muted = true)))
        assertEquals(1f, book.pace(1))
        assertEquals(5f, book.pace(0))
    }

    @Test
    fun pronunciationAndRouting() {
        assertEquals("Вокса 12 рублей", spokenText("Voxa 12 ₽", mapOf("Voxa" to "Вокса")))
        assertEquals("ru_RU-dmitri", voiceFor("Лето.", "en_US-ljspeech", true))
        assertEquals("en_US-ljspeech", voiceFor("Лето.", "en_US-ljspeech", false))
    }
}
