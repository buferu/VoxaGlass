package app.voxaglass

import app.voxaglass.core.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class ProsodyTest {
    private val plain = SymbolProfile()

    @Test fun formattingAndSpeech() {
        val raw = "# **Now** (soft) _then_ — *go*?!"
        val b = Book("Test", listOf(Cell(raw)))
        assertEquals(raw, b.segments().single().text)
        val result = direct(raw, plain, false, true, emptyMap())
        assertEquals(listOf(2, -1, 1, 1), result.stress)
        assertTrue(result.text.contains("..."))
        assertTrue(result.text.endsWith("?!"))
        assertFalse(result.text.contains('*'))
        assertTrue(direct("50 000 ₽", plain, true, true, emptyMap()).text.endsWith("рублей"))
    }

    @Test fun emojiAndBulkRules() {
        val counts = signCounts(sequenceOf("**A** 👩🏽‍🚀 + B 👩🏽‍🚀"))
        assertEquals(mapOf("**" to 2, "👩🏽‍🚀" to 2, "+" to 1), counts)
        val rules = plain.change(counts.keys) { Reading.Speak }.change(listOf("+")) { Reading.Ignore }
        val custom = rules.copy(rules = rules.rules + ("👩🏽‍🚀" to SymbolRule(Reading.Speak, "pilot")))
        val result = direct("👩🏽‍🚀 + **hello**", custom, false, true, emptyMap())
        assertTrue(result.text.contains("pilot"))
        assertTrue(result.text.contains("double asterisk"))
        assertFalse(result.text.contains("plus"))
        assertEquals(Reading.Tone, custom.mode("!"))
    }

    @Test fun portableVoiceEdits() {
        val card = CharacterCard("Ann", "Narrator", delivery = Delivery(1.37f, 2f, .8f, SymbolProfile(Preset.Technical)))
        val folder = CastFolder("Voices", members = listOf("a", "b"), cards = mapOf("a" to card))
        assertEquals(listOf("b", "a"), folder.members.move(1, 0))
        assertTrue(folder.membership("a", false).cards.isEmpty())
        val library = Organization(folders = listOf(folder))
        assertEquals(library, codec.decodeFromString<Organization>(codec.encodeToString(library)))
        val b = Book("A", listOf(Cell("**A**")), symbols = plain, cast = mapOf("a" to card.delivery))
        val out = ByteArrayOutputStream()
        ProjectArchive.write(b, out)
        assertEquals(b, ProjectArchive.read(out.toByteArray().inputStream()))
    }
}
