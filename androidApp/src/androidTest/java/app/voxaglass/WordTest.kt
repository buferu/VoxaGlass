package app.voxaglass

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.ViewModelProvider
import app.voxaglass.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WordTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun tapWordFiveInSecondCell() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(20000) { vm.loaded }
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
        compose.runOnIdle { vm.stop() }
    }

    @Test fun closingRailKeepsReaderUsable() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(20000) { vm.loaded }
        val script = Book("Take", listOf(Cell("Read this again.")))
        compose.runOnIdle {
            vm.books = listOf(script)
            vm.stage = 4
            vm.lang = "en"
            vm.open(script)
        }
        repeat(2) { side ->
            compose.runOnIdle { vm.left = side == 1; vm.rail = true }
            compose.onNodeWithContentDescription("Close").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Read this again.").assertIsDisplayed()
            compose.runOnIdle { assertFalse(vm.rail) }
        }
    }
}
