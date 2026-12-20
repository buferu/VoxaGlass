package app.voxaglass

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class Audition(private val ctx: Context) {
    var key by mutableStateOf("")
        private set
    var buffering by mutableStateOf(false)
        private set
    private var job: Job? = null
    private var player: MediaPlayer? = null

    fun stop() {
        job?.cancel()
        player?.release()
        player = null
        key = ""
        buffering = false
    }

    private fun sample(v: Voice): java.io.File {
        val file = ctx.cacheDir.resolve(v.checksum + ".ogg")
        val external = v.sample.startsWith("https://")
        if (file.isFile && (external || file.readBytes().sha256() == v.checksum)) return file
        val local = runCatching { ctx.assets.open(v.sample.substringAfterLast('/')).use { it.limited(2_000_000) } }.getOrNull()
        val data = local?.takeIf { it.sha256() == v.checksum } ?: run {
            val conn = connection(if (external) v.sample else "https://raw.githubusercontent.com/buferu/VoxaGlass/main/" + v.sample)
            conn.connectTimeout = 7000
            conn.readTimeout = 12000
            try {
                conn.inputStream.use { it.limited(2_000_000) }
            } finally {
                conn.disconnect()
            }
        }
        check(external || data.sha256() == v.checksum)
        val tmp = java.io.File.createTempFile("audition", ".ogg", ctx.cacheDir)
        try {
            tmp.writeBytes(data)
            check(tmp.renameTo(file))
        } finally {
            tmp.delete()
        }
        return file
    }

    fun toggle(v: Voice, scope: CoroutineScope, failed: () -> Unit) {
        val same = key == v.key
        stop()
        if (same) return
        key = v.key
        buffering = true
        job = scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { sample(v) }
                val next = MediaPlayer()
                player = next
                next.setDataSource(file.path)
                next.setOnPreparedListener {
                    if (player === it) {
                        buffering = false
                        it.start()
                    }
                }
                next.setOnCompletionListener { if (player === it) stop() }
                next.setOnErrorListener { p, _, _ ->
                    if (player === p) {
                        stop()
                        failed()
                    }
                    true
                }
                next.prepareAsync()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                android.util.Log.w("VoxaGlass", e.javaClass.simpleName)
                stop()
                failed()
            }
        }
    }
}

data class VoiceFilters(
    val rules: Map<String, Int> = emptyMap(),
    val order: Int = 0,
    val local: Boolean = false,
    val reverse: Boolean = false,
) {
    fun cycle(key: String): VoiceFilters = copy(
        rules = when (rules[key]) {
            1 -> rules + (key to -1)
            -1 -> rules - key
            else -> rules + (key to 1)
        },
    )

    fun accepts(v: Voice, ready: Boolean, query: String): Boolean {
        if (local && !ready) return false
        val lang = v.langCode
        fun passes(value: String, languages: Boolean) = rules[value] != -1 &&
            (rules[value] == 1 || rules.none { (k, rule) -> rule == 1 && (k.length == 2) == languages })
        return passes(lang, true) &&
            passes(v.category, false) &&
            (v.en + " " + v.ru + " " + v.key + " " + v.category).searches(query)
    }
}

fun Studio.filteredVoices(query: String, installedOnly: Boolean): List<Voice> {
    val rows = castVoices(if (installedOnly) voicesList else collection).filter {
        val info = card(it.key)
        filters.accepts(it, hasVoice(it), "") &&
            organizer.matches("voice:${it.key}") &&
            "${it.en} ${it.ru} ${it.key} ${it.category} ${info.alias} ${info.notes}".searches(query)
    }
    return when (filters.order) {
        1 -> rows.sortedBy { label(it).lowercase() }
        2 -> rows.sortedByDescending { label(it).lowercase() }
        3 -> rows.sortedBy { it.pack?.size ?: 0L }
        4 -> rows.sortedByDescending { hasVoice(it) }
        5 -> rows.sortedBy { it.langCode }
        6 -> rows.sortedBy { it.category }
        7 -> rows.sortedByDescending { it.key in organizer.data.favorites }
        8 -> rows.sortedBy { organizer.data.benchmarks[it.key] ?: Double.MAX_VALUE }
        9 -> rows.sortedByDescending { organizer.data.uses[it.key] ?: 0 }
        10 -> rows.sortedBy { it.gender }
        11 -> rows.sortedByDescending { it.hz }
        else -> rows
    }.let { if (filters.reverse) it.reversed() else it }
}

@Composable
fun Studio.VoiceTools(count: Int, installedOnly: Boolean = false) {
    if (installedOnly) VoiceFilterDialog(count)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CastStrip()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!installedOnly) {
                Pill(t("On device", "На устройстве"), filters.local, compact = true) {
                    filters = filters.copy(local = !filters.local)
                }
            }
            TagButton("voice")
            Spacer(Modifier.weight(1f))
            Txt(count.toString() + " / " + (if (installedOnly) voicesList.size else collection.size), 14, colors.sub)
            Tool(
                Glyph.Tune,
                t("Filter and sort", "Фильтры и сортировка"),
                if (filters == VoiceFilters()) colors.ink else colors.accent,
            ) { filterOpen = true }
        }
    }
}

@Composable
fun Studio.VoiceFilterDialog(count: Int) {
    DisposableEffect(Unit) {
        onDispose {
            audition.stop()
            filterOpen = false
        }
    }
    if (!filterOpen) return
    AlertDialog(
        onDismissRequest = { filterOpen = false },
        containerColor = colors.bg,
        title = { Txt(t("Filter and sort", "Фильтры и сортировка"), 21, bold = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt(
                    t(
                        "Tap once to include, twice to exclude, again to clear.",
                        "Одно нажатие включает, второе исключает, третье снимает фильтр.",
                    ),
                    14,
                    colors.sub,
                )
                val languages = collection.map { it.langCode }.distinct()
                val categories = mapOf(
                    "anime" to t("Anime", "Аниме"),
                    "character" to t("Character", "Персонажи"),
                    "studio" to t("Studio", "Студия"),
                    "retro" to t("Retro", "Ретро"),
                )
                for (id in languages + (categories.keys + collection.map { it.category }).distinct()) {
                    val mark = when (filters.rules[id]) {
                        1 -> "✓"
                        -1 -> "−"
                        else -> "○"
                    }
                    RowAction(
                        categories[id] ?: when (id) {
                            "ru" -> t("Russian", "Русский")
                            "en" -> t("English", "Английский")
                            else -> id.uppercase()
                        },
                        mark,
                        danger = filters.rules[id] == -1,
                    ) { filters = filters.cycle(id) }
                }
                SwitchRow(t("Reverse order", "Обратный порядок"), filters.reverse) { filters = filters.copy(reverse = it) }
                listOf(
                    t("Recommended", "Рекомендуемые"), "А → Я / A → Z", "Я → А / Z → A",
                    t("Download size", "Размер загрузки"), t("Installed first", "Сначала установленные"),
                    t("Language", "Язык"), t("Category", "Категория"), t("Favorites", "Избранные"), t("Synthesis speed", "Скорость синтеза"),
                    t("Most used", "Часто используемые"), t("Gender", "Пол"), t("Sample rate", "Частота записи"),
                )
                    .forEachIndexed { i, label ->
                        RowAction(label, if (filters.order == i) "✓" else "") { filters = filters.copy(order = i) }
                    }
            }
        },
        dismissButton = { Pill(t("Clear", "Сбросить")) { filters = VoiceFilters() } },
        confirmButton = { Pill(t("Show", "Показать") + " · " + count, true) { filterOpen = false } },
    )
}

@Composable
fun Studio.VoiceRow(v: Voice, modifier: Modifier = Modifier, picker: Boolean = false) {
    val selectedVoice = (if (picker) currentVoice()?.key else voice) == v.key
    val ready = hasVoice(v)
    val fetching = download == v.pack?.url
    val listening = audition.key == v.key
    val category = when (v.category) {
        "anime" -> t("Anime", "Аниме")
        "character" -> t("Character", "Персонаж")
        "retro" -> t("Retro", "Ретро")
        else -> t("Studio", "Студия")
    }
    val suffix = if (ready || v.pack?.size == 0L) category else "${((v.pack?.size ?: 0) + 1048575) / 1048576}" + t(" MB", " МБ")
    Glass(
        modifier.fillMaxWidth().semantics { selected = selectedVoice },
        picked = selectedVoice,
        action = {
            if (ready) {
                audition.stop()
                chooseVoice(v, picker && returnToPlayer)
                if (picker) dismissPanel()
            } else {
                listen(v)
            }
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Portrait(v, 46, art = card(v.key).art)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Txt(castName(v), 17, bold = true, lines = 1)
                Txt(
                    v.langCode.uppercase() + " · " + when {
                        listening && audition.buffering -> t("Loading…", "Загрузка…")
                        fetching && percent == 100 -> t("Installing…", "Установка…")
                        fetching -> "$percent%"
                        else -> suffix
                    },
                    13,
                    colors.sub,
                )
            }
            Tool(Glyph.Edit, t("Edit ", "Изменить ") + castName(v)) { editingVoice = v }
            Tool(if (listening) Glyph.Pause else Glyph.Play, t("Preview ", "Прослушать ") + label(v), colors.accent) { listen(v) }
            if (fetching && percent == 100) {
                IconArt(Glyph.Wave, colors.accent, 20)
            } else if (!ready) {
                Tool(
                    if (fetching) Glyph.Close else Glyph.Download,
                    (if (fetching) t("Cancel ", "Отменить ") else t("Download ", "Скачать ")) + label(v),
                ) { installVoice(v) }
            } else if (selectedVoice) {
                IconArt(Glyph.Tick, colors.accent, 20)
            }
        }
    }
}
