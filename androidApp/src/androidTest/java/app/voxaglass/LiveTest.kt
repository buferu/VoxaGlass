package app.voxaglass

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.voxaglass.core.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.net.Socket
import java.net.URL

class LiveTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun firstWordAndTrigger() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        val text = "One two three four five six seven eight."
        val b = Book("Take", listOf(Cell(text)), voice = "en_US-ljspeech")
        compose.runOnIdle {
            vm.books = listOf(b)
            vm.stage = 4
            vm.lang = "en"
            vm.open(b)
            vm.pacing(Pacing(shadow = true, clauses = false, words = 4, wait = true))
            vm.applySound(Sound(clarity = true))
        }
        val node = compose.onNodeWithText(text)
        val layout = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
        val point = layout.first().getBoundingBox(0).center
        node.performTouchInput { click(point) }
        compose.waitUntil(60000) { vm.word > 0 || vm.waiting }
        compose.waitUntil(30000) { vm.waiting }
        compose.runOnIdle { vm.repeatPhrase() }
        compose.waitUntil(30000) { vm.waiting }
        if (InstrumentationRegistry.getArguments().getString("online") == "true") {
            compose.runOnIdle { vm.connect() }
            compose.waitUntil(12000) { vm.deskUrl.isNotEmpty() }
            val desk = URL(vm.deskUrl)
            Socket(desk.host, desk.port).use { socket ->
                socket.soTimeout = 8000
                val body = """{"op":"toggle"}"""
                val headers = "POST /cue HTTP/1.1\r\nHost: ${desk.authority}\r\nOrigin: http://${desk.authority}\r\n" +
                    "X-Session: ${desk.ref}\r\nContent-Length: ${body.length}\r\n\r\n"
                socket.getOutputStream().write((headers + body).toByteArray())
                assertTrue(socket.getInputStream().bufferedReader().readLine().contains("200"))
            }
            compose.waitUntil(30000) { vm.word >= 4 }
        }
        compose.runOnIdle {
            vm.disconnect()
            vm.stop()
            vm.pacing(Pacing())
            vm.applySound(Sound())
        }
        compose.onNodeWithContentDescription("Play").performClick()
        compose.waitUntil(60000) { vm.time > 600 && vm.word != 0 }
        compose.runOnIdle { vm.stop() }
    }

    @Test fun symbolControlsAndCastStorage() {
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        val b = Book("Markup", listOf(Cell("**Ready**?")), voice = "en_US-ljspeech")
        compose.runOnIdle {
            vm.books = listOf(b)
            vm.stage = 4
            vm.lang = "en"
            vm.open(b)
            vm.globalPanel = false
            vm.symbolsOpen = true
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Speak all").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Speak all").performClick()
        compose.runOnIdle { assertEquals(Reading.Speak, vm.book?.symbols?.mode("?")) }
        compose.onNodeWithText("** · 2").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(Reading.Tone, vm.book?.symbols?.mode("**"))
            assertEquals(Reading.Speak, vm.book?.symbols?.mode("?"))
            assertEquals(Reading.Tone, vm.organizer.data.globalSymbols.mode("?"))
        }
        compose.onNodeWithText("Listen").performClick()
        compose.waitUntil(60000) { vm.time > 0 }
        compose.runOnIdle {
            vm.stop()
            vm.symbolsOpen = false
            val original = vm.organizer.data
            val folder = CastFolder("Cast").membership(b.voice, true)
            try {
                vm.organizer.save(original.copy(folders = original.folders + folder))
                assertEquals(folder, Organizer(vm.app).data.folders.last())
                vm.selectedFolder = folder.id
                assertEquals(b.voice, vm.castVoices(vm.collection).single().key)
            } finally {
                vm.selectedFolder = ""
                vm.organizer.save(original)
            }
        }
    }

    @Test fun languageAndCatalogFixture() {
        val values = listOf("50 000", "50 000 ₽", "1 250 000", "20.12.2026", "3,14", "15%")
        val expectedRu = listOf(
            "пятьдесят тысяч",
            "пятьдесят тысяч рублей",
            "один миллион двести пятьдесят тысяч",
            "двадцатое декабря две тысячи двадцать шестого года",
            "три целых четырнадцать сотых",
            "пятнадцать процентов",
        )
        val expectedEn = listOf(
            "fifty thousand",
            "fifty thousand rubles",
            "one million two hundred fifty thousand",
            "December twentieth two thousand twenty-six",
            "three point one four",
            "fifteen percent",
        )
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = File(context.getExternalFilesDir(null), "qa").apply { mkdirs() }
        val cfg = NotebookSettings(
            Sound(List(10) { it - 5 }, clarity = true),
            Pacing(shadow = true, repeatMs = 1700, gaps = List(8) { it * 85 }), "ru_RU-dmitri", false, true,
            2, 21.5f, 1.55f, 4, mapOf("DSP" to "ди эс пи"), 1.37f, Optics(132f), Publication("Studio", language = "ru"),
        )
        val book = Book(
            "Проверка дикции",
            listOf(
                Cell(
                    "Город просыпается. Слышен звон трамвая.",
                    heading = "Утро",
                    pause = 425,
                    pitch = 1.5f,
                    gain = 2.5f,
                    pan = .4f,
                ),
                Cell("До эфира осталось 15%.", note = "Тише."),
            ),
            rules = cfg.dictionary,
            speed = cfg.speed,
            snapshot = codec.encodeToString(cfg),
        )
        val file = folder.resolve("rehearsal.asuf")
        ProjectArchive.write(book, file.outputStream())
        assertEquals(book, ProjectArchive.read(file.inputStream()))
        assertEquals(expectedRu, values.map { normalize(it, true) })
        assertEquals(expectedEn, values.map { normalize(it, false) })
    }
}
