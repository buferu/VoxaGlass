package app.voxaglass

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.voxaglass.core.codec
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class RoundTripTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun downloadAndRestoreCatalogProject() {
        val expected = requireNotNull(InstrumentationRegistry.getArguments().getString("roundTrip"))
        val vm = ViewModelProvider(compose.activity)[Studio::class.java]
        compose.waitUntil(45000) { vm.loaded }
        compose.runOnIdle {
            vm.stage = 4
            vm.tab = 2
            vm.syncProfiles(true)
        }
        compose.waitUntil(60000) { !vm.refreshRunning }
        val script = vm.catalog.single { it.hash == expected }
        val v = vm.collection.first()
        assertTrue(v.avatar.isNotBlank())
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val portrait = File(context.cacheDir, "${v.avatar}.png")
        compose.waitUntil(45000) { portrait.isFile && portrait.length() > 0 }
        assertEquals(v.avatar, portrait.readBytes().sha256())
        compose.runOnIdle { vm.fetch(script) }
        compose.waitUntil(45000) { vm.incoming != null }
        val restored = requireNotNull(vm.incoming)
        val original = File(context.getExternalFilesDir(null), "qa/rehearsal.asuf")
        val source = ProjectArchive.read(original.inputStream())
        assertEquals(source.copy(id = restored.id), restored)
        val configuration = codec.decodeFromString<NotebookSettings>(source.snapshot)
        compose.runOnIdle {
            vm.acceptProject(restored, true)
            assertEquals(configuration, vm.settings(vm.book!!))
        }
    }
}
