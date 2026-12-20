package app.voxaglass

import android.graphics.Bitmap
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.voxaglass.core.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StudioTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val output = File(context.getExternalFilesDir(null), "qa").apply { mkdirs() }

    @Test fun offlineMedia() = runBlocking {
        val audio = Speech(context)
        val script = Book("Тест", listOf(Cell("Город просыпается.", pause = 120)))
        for (f in listOf(Format.ASUF, Format.WAV, Format.MP3, Format.M4A, Format.MP4, Format.SRT, Format.VTT)) {
            val file = output.resolve("test." + f.name.lowercase())
            renderFile(file, f, script, audio, voices.first().key, true, Video()) {}
            assertTrue(file.length() > 25)
            if (f == Format.ASUF) assertEquals(script, ProjectArchive.read(file.inputStream()))
            if (f == Format.WAV && android.os.Build.VERSION.SDK_INT >= 29) {
                val cache = output.resolve("test.opus")
                kotlinx.coroutines.withTimeout(15000) { encodeOpus(file, cache) }
                assertEquals("OggS", cache.inputStream().use { it.readBytes().take(4).toByteArray().decodeToString() })
            }
        }
        for (v in voices.drop(1)) {
            val b = Book(v.key, listOf(Cell(if (v.key.startsWith("ru")) "Проверка связи." else "This is a sound check.")), voice = v.key)
            val clip = audio.render(b, b.segments().first(), v.key, false)
            assertTrue(clip.duration > 500)
            clip.file.copyTo(output.resolve(v.key + ".wav"), overwrite = true)
        }
    }

    @Test fun libraryAndWordSeek() {
        val b = Book("Two cells", listOf(Cell("One"), Cell("Пусть будет слышно каждое слово.")))
        Library(context).use { db ->
            db.save(b)
            assertTrue(db.search("слыш").contains(b.id))
            db.save(b.copy(title = "Other"))
            assertEquals(b, db.history(b.id).first())
            db.save(b.copy(deleted = 1))
            db.purge(b.id)
            assertFalse(b.id in db.search("слыш"))
            assertTrue(db.history(b.id).isEmpty())
            assertTrue(db.all().none { it.id == b.id })
        }
        assertEquals("слово.", b.segments(1, 4).single().text)
    }

    @Test fun reviewScreens() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var vm: Studio
            scenario.onActivity { vm = ViewModelProvider(it)[Studio::class.java] }
            repeat(60) { if (!vm.loaded) Thread.sleep(250) }
            assertTrue(vm.loaded)
            val args = InstrumentationRegistry.getArguments()
            val matrix = (args.getString("matrix") ?: "ru0,en0,ru1,en1").split(',')
            for (variant in matrix) {
                val language = variant.take(2)
                val style = variant.drop(2).toInt()
                val scripts = templates(language == "ru")
                val sample = scripts[0]
                fun capture(name: String, configure: Studio.() -> Unit) {
                    scenario.onActivity { vm.configure() }
                    instrumentation.waitForIdleSync()
                    // Allow a cold activity to present the first frame before the picker capture.
                    Thread.sleep(
                        when (name) {
                            "language", "player", "catalog" -> 3200L
                            else -> 1500L
                        },
                    )
                    val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                    output.resolve("$variant-$name.png").outputStream().use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                    bitmap.recycle()
                }
                capture("language") {
                    stop()
                    lang = language
                    theme = style
                    stage = 0
                    sheet = Sheet.None
                    tab = 0
                    selection = emptySet()
                    voice = if (ru) voices[0].key else voices[1].key
                    books = scripts
                    currentId = sample.id
                }
                capture("notebooks") { stage = 4 }
                capture("cells") { tab = 1 }
                capture("symbols") {
                    globalPanel = false
                    symbolsOpen = true
                }
                capture("character") {
                    symbolsOpen = false
                    editingVoice = collection.first()
                }
                capture("folders") {
                    editingVoice = null
                    foldersOpen = true
                }
                scenario.onActivity { vm.foldersOpen = false }
                capture("selection") { selection = sample.cells.take(2).map { it.id }.toSet() }
                capture("text") {
                    selection = emptySet()
                    books = listOf(sample.copy(continuous = true))
                }
                capture("player") { sheet = Sheet.Player }
                capture("export") {
                    sheet = Sheet.Export
                    format = Format.MP4
                }
                capture("catalog") {
                    sheet = Sheet.None
                    tab = 2
                }
                capture("settings") { tab = 3 }
                capture("themes") { sheet = Sheet.Themes }
                capture("rehearsal") { sheet = Sheet.Rehearse }
                capture("speed") { sheet = Sheet.Speed }
                capture("sound") { sheet = Sheet.Sound }
                capture("archive") {
                    sheet = Sheet.Export
                    format = Format.ASUF
                }
                capture("search") {
                    sheet = Sheet.None
                    tab = 1
                    finding = true
                }
                capture("edit") {
                    finding = false
                    sheet = Sheet.Edit
                }
                capture("voice") { sheet = Sheet.Voice }
                capture("filters") { filterOpen = true }
                capture("batch") {
                    filterOpen = false
                    selection = sample.cells.map { it.id }.toSet()
                    sheet = Sheet.Batch
                }
            }
        }
    }
}
