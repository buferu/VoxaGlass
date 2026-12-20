package app.voxaglass

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import app.voxaglass.core.codec
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.net.HttpURLConnection
import java.net.URL

private const val REPO = "https://github.com/buferu/VoxaGlass"
private const val API = "https://api.github.com/repos/buferu/VoxaGlass/releases?per_page=30"

internal data class Version(val major: Int, val minor: Int, val patch: Int, val channel: Int, val build: Int) : Comparable<Version> {
    override fun compareTo(other: Version) = compareValuesBy(
        this,
        other,
        Version::major,
        Version::minor,
        Version::patch,
        Version::channel,
        Version::build,
    )

    companion object {
        private val pattern = Regex("""v?(\d{1,6})\.(\d{1,6})\.(\d{1,6})(?:-(alpha|beta|rc)\.(\d{1,6}))?""")
        fun parse(tag: String): Version? {
            val m = pattern.matchEntire(tag)?.groupValues ?: return null
            return Version(
                m[1].toInt(),
                m[2].toInt(),
                m[3].toInt(),
                listOf("alpha", "beta", "rc", "").indexOf(m[4]),
                m[5].toIntOrNull() ?: 0,
            )
        }
    }
}

data class Update(val tag: String, val title: String, val url: String, val bytes: Long)

internal fun latestUpdate(json: String, current: String, arm64: Boolean): Update? {
    val installed = Version.parse(current) ?: return null
    return codec.parseToJsonElement(json).jsonArray.mapNotNull { item ->
        val r = item.jsonObject
        val tag = r["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val version = Version.parse(tag) ?: return@mapNotNull null
        if (!tag.startsWith("v") ||
            version <= installed ||
            r["draft"]?.jsonPrimitive?.boolean != false ||
            (installed.channel == 3 && (version.channel != 3 || r["prerelease"]?.jsonPrimitive?.boolean == true))
        ) {
            return@mapNotNull null
        }
        val files = r["assets"]?.jsonArray.orEmpty().map { it.jsonObject }
        val choices = if (arm64) listOf("arm64-v8a", "universal") else listOf("universal")
        val apk = choices.firstNotNullOfOrNull { abi ->
            val file = "VoxaGlass-$tag-$abi.apk"
            files.firstOrNull {
                it["name"]?.jsonPrimitive?.content == file &&
                    it["browser_download_url"]?.jsonPrimitive?.content == "$REPO/releases/download/$tag/$file" &&
                    it["state"]?.jsonPrimitive?.content == "uploaded"
            }
        } ?: return@mapNotNull null
        version to Update(
            tag,
            r["name"]?.jsonPrimitive?.contentOrNull.orEmpty().take(120),
            apk.getValue("browser_download_url").jsonPrimitive.content,
            apk.getValue("size").jsonPrimitive.long,
        )
    }.maxByOrNull { it.first }?.second
}

class ReleaseCheck(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("updates", Context.MODE_PRIVATE)
    var update by mutableStateOf<Update?>(null)
    var checking by mutableStateOf(false)
    var status by mutableStateOf(0)
    var enabled by mutableStateOf(prefs.getBoolean("enabled", true))
        private set
    private var running: Job? = null

    fun configure(value: Boolean) {
        enabled = value
        prefs.edit().putBoolean("enabled", value).apply()
        if (!value) {
            running?.cancel()
            update = null
        }
    }

    fun reset() {
        running?.cancel()
        prefs.edit().clear().apply()
        enabled = true
        status = 0
        update = null
    }

    fun dismiss() {
        prefs.edit().putString("dismissed", update?.tag).apply()
        update = null
    }

    fun check(scope: CoroutineScope, manual: Boolean = false) {
        if (checking ||
            (
                !manual &&
                    (
                        !enabled ||
                            BuildConfig.DEBUG ||
                            System.currentTimeMillis() - prefs.getLong("last", 0) in 0L..21_600_000L
                        )
                )
        ) {
            return
        }
        checking = true
        running = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val request = URL(API).openConnection() as HttpURLConnection
                    request.connectTimeout = 7000
                    request.readTimeout = 12000
                    request.setRequestProperty("User-Agent", "VoxaGlass/" + BuildConfig.VERSION_NAME)
                    try {
                        kotlin.check(request.responseCode == 200)
                        latestUpdate(
                            request.inputStream.use { it.limited(2_000_000).decodeToString() },
                            BuildConfig.VERSION_NAME,
                            "arm64-v8a" in Build.SUPPORTED_ABIS,
                        )
                    } finally {
                        request.disconnect()
                    }
                }
                prefs.edit().putLong("last", System.currentTimeMillis()).apply()
                status = if (result == null) 1 else 2
                if (manual || result?.tag != prefs.getString("dismissed", null)) update = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                android.util.Log.w("VoxaGlass", e.javaClass.simpleName)
                status = -1
            } finally {
                checking = false
            }
        }
    }
}

@Composable
fun Studio.UpdateSettings() {
    RowAction(
        t("Automatic updates check", "Проверять обновления"),
        if (releases.enabled) t("On", "Вкл.") else t("Off", "Выкл."),
    ) {
        releases.configure(!releases.enabled)
        if (releases.enabled) checkUpdates()
    }
    RowAction(
        t("Check GitHub", "Проверить GitHub"),
        if (releases.checking) {
            "…"
        } else {
            when (releases.status) {
                1 -> t("Up to date", "Актуальная версия")
                2 -> t("Available", "Есть обновление")
                -1 -> t("Retry", "Повторить")
                else -> BuildConfig.VERSION_NAME
            }
        },
    ) { checkUpdates(true) }
}

@Composable
fun Studio.UpdateNotice() {
    val item = releases.update ?: return
    val context = LocalContext.current
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onSuccess { releases.dismiss() }
            .onFailure { message = t("No browser found", "Браузер недоступен") }
    }
    AlertDialog(
        onDismissRequest = releases::dismiss,
        containerColor = colors.bg,
        title = { Txt(t("New version ", "Новая версия ") + item.tag, 21, bold = true) },
        text = {
            androidx.compose.foundation.layout.Column {
                Txt(item.title + "\nAPK · " + (item.bytes / 1048576) + t(" MB", " МБ"))
                RowAction(t("Release notes", "Что нового"), icon = Glyph.Next) { open("$REPO/releases/tag/" + item.tag) }
            }
        },
        dismissButton = { Pill(t("Later", "Позже")) { releases.update = null } },
        confirmButton = { Pill(t("Download", "Скачать"), true) { open(item.url) } },
    )
}
