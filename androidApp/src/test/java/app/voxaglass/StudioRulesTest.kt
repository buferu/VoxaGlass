package app.voxaglass

import app.voxaglass.core.*
import org.junit.Assert.*
import org.junit.Test

class StudioRulesTest {
    @Test fun headingsAreOptInAndDoNotDuplicatePauses() {
        val b = Book("Take", listOf(Cell("First line", heading = "Introduction", before = 440, pause = 285)))
        assertEquals("First line", b.segments().single().text)
        val audio = b.segments(headings = true)
        assertTrue(audio.first().heading)
        assertEquals(440, audio.first().pre)
        assertEquals(0, audio.last().pre)
        assertEquals(285, audio.last().post)
        assertEquals("line", b.segments(word = 1, headings = true).single().text)
        assertTrue(b.split(0, 5).cells.last().heading.isEmpty())
    }

    @Test fun filtersRespectLanguageAndCategoryExclusions() {
        val ru = voices.first()
        val en = voices.last()
        val f = VoiceFilters().cycle("ru").cycle("en").cycle("en")
        assertTrue(f.accepts(ru, false, "Дмит"))
        assertFalse(f.accepts(en, true, ""))
        assertFalse(f.copy(local = true).accepts(ru, false, ""))
        assertFalse(f.cycle("studio").cycle("studio").accepts(ru, true, ""))
        assertTrue(f.cycle("anime").accepts(ru.copy(category = "anime"), true, ""))
    }

    @Test fun stableChecksPreferArmAndRequirePublishedApks() {
        val file = "VoxaGlass-v0.3.1-arm64-v8a.apk"
        val json = """[{"tag_name":"v0.3.1","draft":false,"prerelease":false,
            "assets":[{"state":"uploaded","size":1000,"name":"$file",
            "browser_download_url":"https://github.com/buferu/VoxaGlass/releases/download/v0.3.1/$file"}]}]"""
        assertEquals("v0.3.1", latestUpdate(json, "0.3.0", true)?.tag)
        assertNull(latestUpdate(json, "0.3.1", true))
        assertNull(latestUpdate(json, "0.3.0", false))
    }

    @Test fun updateCheckIgnoresDraftsBanksDowngradesAndForeignLinks() {
        val file = "VoxaGlass-v0.3.0-beta.2-universal.apk"
        val json = """[{"tag_name":"bank-2"},{"tag_name":"v0.3.0-beta.2","draft":false,"prerelease":true,
            "assets":[{"state":"uploaded","size":1000,"name":"$file",
            "browser_download_url":"https://github.com/buferu/VoxaGlass/releases/download/v0.3.0-beta.2/$file"}]}]"""
        assertEquals("v0.3.0-beta.2", latestUpdate(json, "0.3.0-beta.1", true)?.tag)
        assertNull(latestUpdate(json, "0.2.0", true))
        assertNull(latestUpdate(json, "0.3.0-beta.10", false))
        assertNull(latestUpdate(json.replace("github.com", "example.org"), "0.3.0-beta.1", true))
        assertNull(latestUpdate(json.replace("false", "true"), "0.3.0-beta.1", true))
    }
}
