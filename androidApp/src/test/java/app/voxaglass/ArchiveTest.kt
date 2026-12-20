package app.voxaglass

import app.voxaglass.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ArchiveTest {
    @Test fun archiveRoundTrip() {
        val script = Book(
            "Разговор",
            listOf(
                Cell("Доброе утро", heading = "Сцена 1", note = "Тише", pause = 550, speed = 1.43f),
                Cell("Good morning", voice = "en_US-ljspeech"),
            ),
            rules = mapOf("TTS" to "речь"),
        )
        val buffer = ByteArrayOutputStream()
        ProjectArchive.write(script, buffer)
        assertEquals(script, ProjectArchive.read(buffer.toByteArray().inputStream()))
    }

    @Test fun rejectsUnexpectedEntries() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use {
            it.putNextEntry(ZipEntry("../notebook.json"))
            it.write(1)
        }
        assertThrows(IllegalArgumentException::class.java) { ProjectArchive.read(bytes.toByteArray().inputStream()) }
    }

    @Test fun seekDoesNotReadPreviousWordsOrDirection() {
        val book = Book("Cue", listOf(Cell("First."), Cell("One two three four five six.", note = "Silent cue")))
        assertEquals("five six.", book.segments(1, 4).single().text)
        assertEquals(4, book.segments(1, 4).single().from)
    }
}
