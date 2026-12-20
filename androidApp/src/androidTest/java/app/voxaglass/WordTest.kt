package app.voxaglass

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.lifecycle.ViewModelProvider
import app.voxaglass.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WordTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun tapWordFiveInSecondCell() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        val script = Book("Запись", listOf(Cell("Первая."), Cell("Раз два три четыре пять шесть.")))
        compose.runOnIdle {
            vm.books = listOf(script)
            vm.stage = 4
            vm.lang = "ru"
            vm.open(script)
        }
        val cell = script.cells[1]
        val fifth = cell.words[4]
        val node = compose.onNodeWithText(cell.text)
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val point = results.first().getBoundingBox(fifth.start).center
        node.performTouchInput { click(point) }
        compose.runOnIdle {
            assertEquals(script.id, vm.active?.id)
            assertEquals(1, vm.index)
            assertEquals(4, vm.word)
        }
        compose.waitUntil(60000) { vm.time > 0 }
        compose.waitUntil(30000) { vm.time == vm.duration && vm.time > 0 && !vm.playing }
        compose.runOnIdle { vm.stop() }
    }

    @Test fun paragraphDirectionFollowsScriptInArabicUI() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        val sample = "The city wakes up.\nصباح الخير"
        val script = Book("Take", listOf(Cell(sample)))
        compose.runOnIdle {
            vm.books = listOf(script)
            vm.stage = 4
            vm.lang = "ar"
            vm.open(script)
        }
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(sample).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        assertEquals(ResolvedTextDirection.Ltr, results.first().getParagraphDirection(0))
        assertEquals(ResolvedTextDirection.Rtl, results.first().getParagraphDirection(sample.lastIndex))
    }

    @Test fun browseDownloadAndSpeak() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(30000) { vm.loaded }
        compose.runOnIdle {
            vm.stage = 4
            vm.lang = "ru"
            vm.tab = 2
        }
        val model = vm.collection.first { it.key == "ru_RU-april" }
        assertTrue(vm.collection.size >= 46)
        compose.onNodeWithContentDescription("Прослушать Апрель").performClick()
        compose.waitUntil(20000) { vm.audition.key == model.key && !vm.audition.buffering }
        compose.runOnIdle { vm.audition.stop() }
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("online") == "true") {
            val candidate = if (!vm.hasVoice(model)) {
                model
            } else {
                vm.collection.firstOrNull {
                    it.langCode == "ru" && !vm.hasVoice(it)
                } ?: model
            }
            assertTrue(candidate.pack!!.url.startsWith("https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/"))
            if (!vm.hasVoice(candidate)) {
                if (candidate == model) {
                    compose.onNodeWithContentDescription("Скачать Апрель").performClick()
                } else {
                    compose.runOnIdle { vm.installVoice(candidate) }
                }
                compose.waitUntil(180000) { vm.download.isEmpty() }
                assertTrue(vm.message, vm.hasVoice(candidate))
            }
            val b = Book("Новая модель", listOf(Cell("Город просыпается.", voice = candidate.key)))
            compose.runOnIdle {
                vm.books = listOf(b)
                vm.open(b)
                vm.play(b)
            }
            compose.waitUntil(60000) { vm.time > 0 && vm.speech.renderedVoice == candidate.key }
            compose.runOnIdle { vm.stop() }
        }
    }

    @Test fun headingsAndSafeDeletion() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(30000) { vm.loaded }
        val b = Book("Scene", listOf(Cell("Opening", heading = "Night"), Cell("End")))
        compose.runOnIdle {
            vm.books = listOf(b)
            vm.stage = 4
            vm.lang = "en"
            vm.open(b)
            vm.cellQuery = "night"
            vm.finding = true
        }
        compose.waitUntil(20000) { compose.onAllNodesWithText("Night", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Night", substring = true).performClick()
        compose.runOnIdle { vm.startSelection(b, 0) }
        compose.onNodeWithContentDescription("Delete selected").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(2, vm.book!!.cells.size) }
        compose.onNodeWithContentDescription("Delete selected").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle {
            assertEquals("End", vm.book!!.cells.single().text)
            vm.clickToPlay = false
            vm.speakHeadings = true
            vm.persist()
            vm.resetSettings()
            assertTrue(vm.clickToPlay)
            assertFalse(vm.speakHeadings)
            assertEquals("End", vm.book!!.cells.single().text)
        }
    }

    @Test fun blankAndBatch() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        compose.runOnIdle {
            vm.stage = 4
            vm.lang = "en"
            vm.newBlank("New take")
            assertTrue(vm.book!!.cells.isEmpty())
        }
        compose.onNodeWithText("Add cell").assertIsDisplayed()
        compose.runOnIdle { vm.edit(listOf(Cell("One"), Cell("Two", note = "keep"))) }
        compose.onNodeWithContentDescription("Select cells").performClick()
        compose.onNodeWithText("Select all").performClick()
        compose.onNodeWithText("Edit selected · 2").performClick()
        compose.onNodeWithText("Pause after").performClick()
        compose.onNodeWithText("+50").performClick()
        compose.onNodeWithText("Apply · 2").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(vm.selection.isEmpty())
            assertEquals("keep", vm.book!!.cells.last().note)
            assertTrue(vm.book!!.cells.all { it.pause == Cell("Test").pause + 50 })
        }
    }

    @Test fun switchingInPlayerOverridesTheCurrentRole() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        val script = Book("Сцена", listOf(Cell("Welcome to the evening show.", voice = "ru_RU-dmitri")))
        compose.runOnIdle {
            vm.stage = 4
            vm.lang = "ru"
            vm.books = listOf(script)
            vm.open(script)
            vm.play(script)
            vm.openVoices(true)
        }
        compose.onNodeWithText("Клара").performClick()
        compose.waitUntil(60000) { vm.speech.renderedVoice == "en_US-ljspeech" && vm.time > 0 }
        compose.runOnIdle {
            assertEquals(Sheet.Player, vm.sheet)
            assertEquals("en_US-ljspeech", vm.currentVoice()?.key)
            assertEquals("en_US-ljspeech", vm.active?.voice)
            assertEquals("", vm.book!!.cells.single().voice)
            assertFalse(vm.auto)
            vm.stop()
        }
    }
}
