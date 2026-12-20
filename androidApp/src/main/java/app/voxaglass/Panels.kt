package app.voxaglass

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import app.voxaglass.core.*
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Locale
import kotlin.math.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Studio.Panel(pip: () -> Unit) {
    val context = LocalContext.current
    val b = book
    val c = cell
    val save = s(R.string.save)
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::import) }
    val output = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (uri != null && b != null) export(uri, b, format)
    }
    fun close() = dismissPanel()
    val title = when (sheet) {
        Sheet.Batch -> t("Edit selected", "Изменить выбранные") + " · " + selection.size
        Sheet.New -> s(R.string.create)
        Sheet.Folder -> t("Add a notebook", "Добавить блокнот")
        Sheet.Details -> t("Notebook", "Блокнот")
        Sheet.Edit -> t("Edit cell", "Изменить ячейку")
        Sheet.Add -> t("New cell", "Новая ячейка")
        Sheet.Tools -> t("Tools", "Инструменты")
        Sheet.Word -> c?.words?.getOrNull(selectedWord)?.value.orEmpty()
        Sheet.Voice -> t("Reading voice", "Голос чтения")
        Sheet.Speed -> t("Reading speed", "Скорость чтения")
        Sheet.Player -> b?.title.orEmpty()
        Sheet.Export -> t("Export studio", "Экспорт")
        Sheet.Language -> s(R.string.language)
        Sheet.Themes -> s(R.string.theme)
        Sheet.History -> t("Version history", "История версий")
        Sheet.Script -> preview?.title.orEmpty()
        Sheet.Source -> t("Catalog sources", "Источники каталога")
        Sheet.Dictionary -> t("Pronunciation", "Произношение")
        Sheet.Find -> t("Find and replace", "Найти и заменить")
        Sheet.ImportUrl -> t("Import article", "Импорт статьи")
        Sheet.Sleep -> t("Sleep timer", "Таймер сна")
        Sheet.Sound -> t("Sound studio", "Обработка звука")
        Sheet.Rehearse -> t("Micro-earpiece", "Микронаушник")
        Sheet.None -> return
    }
    val shade = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(.42f)).clickable(shade, null) { close() }
            .safeDrawingPadding().imePadding(),
        Alignment.BottomCenter,
    ) {
        key(sheet) {
            Glass(
                Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(10.dp).arrive(28)
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {},
                radius = 30,
                z = 3,
            ) {
                CompositionLocalProvider(LocalBackdrop provides null) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp).padding(top = 12.dp, bottom = 20.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Txt(title, 22, bold = true, mod = Modifier.weight(1f), lines = 2)
                            Tool(Glyph.Close, t("Close", "Закрыть")) { close() }
                        }
                        Spacer(Modifier.height(9.dp))
                        if (sheet == Sheet.Language) {
                            LanguageList(Modifier.fillMaxHeight(.77f)) {
                                lang = it
                                persist()
                                close()
                            }
                        } else if (sheet == Sheet.Voice) {
                            VoicePicker()
                        } else {
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                when (sheet) {
                                    Sheet.Folder -> {
                                        RowAction(t("Empty notebook", "Пустой блокнот"), icon = Glyph.Books) { newBlank() }
                                        RowAction(s(R.string.create), icon = Glyph.Add) {
                                            draft = ""
                                            sheet = Sheet.New
                                        }
                                        RowAction(t("Paste from clipboard", "Вставить из буфера"), icon = Glyph.Books) {
                                            val clip = context.getSystemService(android.content.ClipboardManager::class.java).primaryClip
                                            draft = clip?.getItemAt(0)?.text?.toString()?.take(200000).orEmpty()
                                            sheet = Sheet.New
                                        }
                                        RowAction(t("Import a file", "Открыть файл"), icon = Glyph.Folder) { choose.launch(arrayOf("*/*")) }
                                        RowAction(t("Import from a link", "Загрузить по ссылке"), icon = Glyph.Next) { sheet = Sheet.ImportUrl }
                                        RowAction(s(R.string.catalog), icon = Glyph.Catalog) {
                                            tab = 2
                                            close()
                                        }
                                    }
                                    Sheet.New -> {
                                        var name by rememberSaveable { mutableStateOf("") }
                                        var body by rememberSaveable { mutableStateOf(draft) }
                                        var dialogueMode by rememberSaveable { mutableStateOf(false) }
                                        Field(name, t("Title", "Название")) { name = it }
                                        Field(body, t("Each new line starts a cell", "Каждая строка — новая ячейка"), multi = true) { body = it }
                                        if (':' in body) {
                                            Pill(t("Assign voices to speakers", "Назначить голоса по ролям"), dialogueMode) {
                                                dialogueMode = !dialogueMode
                                            }
                                        }
                                        Action(s(R.string.create)) {
                                            if (body.isBlank()) {
                                                newBlank(name)
                                            } else {
                                                val cast = voicesList.filter { it.key.startsWith(if (ru) "ru" else "en") }.map { it.key }
                                                val cells = if (dialogueMode) dialogue(body, cast) else paragraphs(body)
                                                save(Book(name.trim().ifEmpty { cells.first().text.take(48) }, cells), true)
                                                draft = ""
                                                activeFilter = ""
                                                query("")
                                            }
                                        }
                                    }
                                    Sheet.Details -> if (b != null) {
                                        var name by rememberSaveable { mutableStateOf(b.title) }
                                        var folder by rememberSaveable { mutableStateOf(b.folder) }
                                        var tags by rememberSaveable { mutableStateOf(b.tags) }
                                        Field(name, t("Title", "Название")) { name = it }
                                        Field(folder, t("Folder", "Папка")) { folder = it }
                                        Field(tags, t("Tags", "Метки")) { tags = it }
                                        Action(save) {
                                            if (name.isNotBlank()) {
                                                save(b.copy(title = name.trim(), folder = folder.trim(), tags = tags))
                                                close()
                                            }
                                        }
                                        RowAction(if (b.archived) t("Unarchive", "Из архива") else t("Archive", "В архив"), icon = Glyph.Folder) {
                                            save(b.copy(archived = !b.archived))
                                            stop()
                                            tab = 0
                                            close()
                                        }
                                        RowAction(t("Move to trash for 30 days", "В корзину на 30 дней"), icon = Glyph.Trash, danger = true) {
                                            bookSelection = setOf(b.id)
                                            tab = 0
                                            close()
                                            requestTrash()
                                        }
                                    }
                                    Sheet.Batch -> if (b != null) BatchEditor(b)
                                    Sheet.Add, Sheet.Edit -> if (b != null) CellEditor(b, if (sheet == Sheet.Add) null else c)
                                    Sheet.Tools -> if (b != null) {
                                        Txt(cellCount(b.cells.size, ru) + "   ·   " + tokenize(b.text).size + t(" words", " сл.") + "   ·   ≈ " + b.duration.timer(), 14, colors.sub)
                                        RowAction(t("Notebook details", "Свойства блокнота"), icon = Glyph.Books) { sheet = Sheet.Details }
                                        if (b.cells.isNotEmpty()) {
                                            RowAction(t("Select cells", "Выбрать ячейки"), icon = Glyph.Select) {
                                                startSelection(b)
                                                close()
                                            }
                                            RowAction(t("Player", "Плеер"), icon = Glyph.Wave) { sheet = Sheet.Player }
                                            ReadingControls(b)
                                        }
                                        RowAction(t("Micro-earpiece", "Микронаушник"), icon = Glyph.Wave) { sheet = Sheet.Rehearse }
                                        RowAction(t("Smart pacing", "Подобрать темп"), icon = Glyph.Tune) { sheet = Sheet.Speed }
                                        RowAction(t("Mirror", "Зеркальный режим"), if (mirror) "✓" else "", Glyph.Expand) {
                                            mirror = !mirror
                                            close()
                                        }
                                        RowAction(t("Picture in picture", "Картинка в картинке"), icon = Glyph.Expand, click = pip)
                                        RowAction(t("Pronunciation", "Словарь произношения"), icon = Glyph.Edit) { sheet = Sheet.Dictionary }
                                        RowAction(t("Find and replace", "Найти и заменить"), icon = Glyph.Search) { sheet = Sheet.Find }
                                        RowAction(t("Version history", "История версий"), icon = Glyph.Loop) { versions() }
                                        RowAction(s(R.string.settings), icon = Glyph.Tune) {
                                            close()
                                            tab = 3
                                        }
                                    }
                                    Sheet.Word -> if (b != null && c != null) {
                                        val w = c.words[selectedWord]
                                        RowAction(t("Speak just this word", "Прочитать только слово"), icon = Glyph.Play) {
                                            play(b.copy(cells = listOf(c.copy(text = w.value))))
                                            close()
                                        }
                                        RowAction(t("Split here", "Разделить здесь"), icon = Glyph.Edit) { edit(b.split(selected, w.start).cells) }
                                        RowAction(t("Insert a 0.6 s pause", "Вставить паузу 0,6 с")) {
                                            val split = b.split(selected, w.end)
                                            edit(split.replace(split.cells[selected].copy(pause = 600)).cells)
                                        }
                                        RowAction(t("Pronunciation", "Уточнить произношение")) {
                                            draft = w.value
                                            sheet = Sheet.Dictionary
                                        }
                                        RowAction(t("Loop this cell", "Повторять ячейку"), icon = Glyph.Loop) {
                                            loop = true
                                            play(b, selected, single = true)
                                            close()
                                        }
                                    }
                                    Sheet.Themes -> Themes()
                                    Sheet.Speed -> {
                                        var rate by rememberSaveable { mutableStateOf(String.format(Locale.US, "%.2f", speed)) }
                                        var seconds by rememberSaveable { mutableStateOf("") }
                                        PrecisionSettingControl(
                                            rate.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(.1f, 5f) ?: speed,
                                            { rate = String.format(Locale.US, "%.2f", it) },
                                            valueRange = .1f..5f,
                                            default = 1f,
                                        )
                                        Field(rate, "0.10 – 5.00", numeric = true) { rate = it.replace(',', '.') }
                                        Strip {
                                            listOf(.75f, 1f, 1.25f, 1.5f, 2f).forEach {
                                                Pill(it.rate(), rate.toFloatOrNull() == it) { rate = it.toString() }
                                            }
                                        }
                                        if (b != null) {
                                            Txt(t("Target duration in seconds", "Желаемая длительность в секундах"), 14, colors.sub)
                                            Field(seconds, "58", numeric = true) {
                                                seconds = it
                                                it.toIntOrNull()?.takeIf { n -> n > 0 }?.let { n -> rate = b.pace(n).toString() }
                                            }
                                        }
                                        Action(t("Apply", "Применить")) {
                                            val v = rate.toFloatOrNull()
                                            if (v == null || v !in .1f..5f) {
                                                message = "0.10 – 5.00"
                                            } else {
                                                changeSpeed(v)
                                                close()
                                            }
                                        }
                                    }
                                    Sheet.Player -> if (b != null) FullPlayer(b)
                                    Sheet.Sound -> SoundEditor()
                                    Sheet.Rehearse -> RehearsalPanel()
                                    Sheet.Sleep -> Column {
                                        var minutes by rememberSaveable { mutableStateOf(sleep.toString()) }
                                        Txt(t("Minutes", "Минуты"))
                                        PrecisionSettingControl(
                                            minutes.toFloatOrNull() ?: 0f,
                                            { minutes = it.toInt().toString() },
                                            valueRange = 0f..1440f,
                                            whole = true,
                                        )
                                        Action(t("Apply", "Применить")) {
                                            val n = minutes.toIntOrNull()
                                            if (n != null && n >= 0) {
                                                timer(n)
                                                sheet = Sheet.Player
                                            } else {
                                                message = t("Enter whole minutes", "Введите целое число минут")
                                            }
                                        }
                                        Strip {
                                            listOf(0, 5, 15, 30, 60).forEach { min ->
                                                Pill(if (min == 0) t("Off", "Выкл.") else "$min " + t("min", "мин"), min == sleep) {
                                                    timer(min)
                                                    sheet = Sheet.Player
                                                }
                                            }
                                        }
                                    }
                                    Sheet.Export -> if (b != null) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Format.entries.forEach { f -> Pill(f.name, f == format) { format = f } }
                                        }
                                        if (format == Format.ASUF) ProjectOptions()
                                        if (format == Format.MP4) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                                Box(Modifier.width(90.dp).height(150.dp), Alignment.Center) {
                                                    Box(
                                                        Modifier.aspectRatio(video.width.toFloat() / video.height)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(if (video.chroma) Color.Green else Color(0xff0f1d34)),
                                                        Alignment.Center,
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            b.cells.firstOrNull()?.words.orEmpty().take(3).forEachIndexed { i, token ->
                                                                Txt(
                                                                    token.value,
                                                                    if (i == 1) 11 else 8,
                                                                    if (i == 1 && !video.chroma) Color(0xff6bffb8) else Color.White,
                                                                    true,
                                                                    lines = 1,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    listOf("9:16", "16:9", "1:1", "4:5").forEach { ratio ->
                                                        Pill(ratio, video.ratio == ratio) { video = video.copy(ratio = ratio) }
                                                    }
                                                }
                                            }
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Txt(t("Frames per second", "Кадры в секунду"))
                                                PrecisionSettingControl(
                                                    video.fps.toFloat(),
                                                    { video = video.copy(fps = it.toInt()) },
                                                    valueRange = 1f..60f,
                                                    whole = true,
                                                    default = 60f,
                                                )
                                                Txt(t("Short edge · px", "Короткая сторона · пкс"))
                                                PrecisionSettingControl(
                                                    video.base.toFloat(),
                                                    { video = video.copy(base = it.toInt()) },
                                                    valueRange = 144f..1080f,
                                                    whole = true,
                                                    even = true,
                                                    default = 540f,
                                                )
                                                Pill(t("Chroma key", "Хромакей"), video.chroma) { video = video.copy(chroma = !video.chroma) }
                                            }
                                        }
                                        Txt(
                                            if (format == Format.ASUF) {
                                                t(
                                                    "Portable project with all cells, cues and pronunciations.",
                                                    "Переносимый проект с ячейками, заметками и словарём.",
                                                )
                                            } else {
                                                t("Saved on this device.", "Файл сохраняется на устройстве.")
                                            },
                                            14,
                                            colors.sub,
                                        )
                                        if (exporting >= 0) {
                                            Txt("$exporting%", 19, colors.accent)
                                        } else {
                                            Action(
                                                if (format != Format.ASUF) {
                                                    t("Save file", "Сохранить файл")
                                                } else {
                                                    t("Save notebook", "Сохранить блокнот") + " · .asuf"
                                                },
                                                icon = Glyph.Send,
                                            ) {
                                                output.launch(
                                                    Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                                        addCategory(Intent.CATEGORY_OPENABLE)
                                                        type = format.mime
                                                        putExtra(Intent.EXTRA_TITLE, b.title.take(65).replace('/', '-') + "." + format.name.lowercase())
                                                        targetFolder?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(it)) }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    Sheet.History -> {
                                        if (history.isEmpty()) Txt(t("No earlier versions", "Это первая версия"), color = colors.sub)
                                        history.forEach { prior ->
                                            RowAction(
                                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(java.util.Date(prior.modified)) +
                                                    "\n" + prior.text.take(56),
                                                t("Restore", "Вернуть"),
                                            ) {
                                                stop()
                                                save(prior, true)
                                            }
                                        }
                                    }
                                    Sheet.Script -> preview?.let { p ->
                                        p.cells.take(3).forEachIndexed { i, line -> Txt((i + 1).toString() + "   " + line.text, 16) }
                                        Action(t("Add to notebooks", "В блокноты"), icon = Glyph.Add) { save(p.copy(id = newId()), true) }
                                    }
                                    Sheet.Source, Sheet.ImportUrl -> {
                                        val article = sheet == Sheet.ImportUrl
                                        var url by rememberSaveable { mutableStateOf("") }
                                        Field(url, if (article) "https://" else "https://raw.githubusercontent.com/…") { url = it }
                                        Action(if (article) t("Read article", "Загрузить текст") else t("Add index.json", "Подключить index.json")) { source(url.trim(), article) }
                                        if (!article) {
                                            RowAction(t("Import .vpack or .asuf", "Открыть .vpack или .asuf"), icon = Glyph.Folder) { choose.launch(arrayOf("*/*")) }
                                            sources.forEach { src ->
                                                RowAction(src.substringAfter("githubusercontent.com/"), t("Refresh", "Обновить")) { source(src) }
                                                RowAction(t("Remove source", "Удалить источник"), danger = true) {
                                                    removeSource(src)
                                                }
                                            }
                                        }
                                    }
                                    Sheet.Find, Sheet.Dictionary -> if (b != null) {
                                        val dict = sheet == Sheet.Dictionary
                                        var key by rememberSaveable { mutableStateOf(if (dict) draft else "") }
                                        var value by rememberSaveable { mutableStateOf("") }
                                        Field(key, t("Word or phrase", "Слово или фраза")) { key = it }
                                        Field(value, if (dict) t("Pronounce as", "Читать как") else t("Replace with", "Заменить на")) { value = it }
                                        Action(save) {
                                            if (key.isNotBlank()) {
                                                if (dict) {
                                                    save(b.copy(rules = b.rules + (key to value)))
                                                } else {
                                                    edit(b.cells.map { it.copy(text = it.text.replace(key, value)) })
                                                }
                                                draft = ""
                                                close()
                                            }
                                        }
                                        if (dict) {
                                            b.rules.forEach { (k, v) ->
                                                RowAction("$k → $v", icon = Glyph.Trash) { save(b.copy(rules = b.rules - k)) }
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Studio.CellEditor(b: Book, c: Cell?) {
    var text by rememberSaveable { mutableStateOf(c?.text.orEmpty()) }
    var heading by rememberSaveable { mutableStateOf(c?.heading.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(c?.note.orEmpty()) }
    var v by rememberSaveable { mutableStateOf(c?.voice.orEmpty()) }
    var pace by rememberSaveable { mutableFloatStateOf(c?.speed ?: 1f) }
    var pause by rememberSaveable { mutableIntStateOf(c?.pause ?: 350) }
    var before by rememberSaveable { mutableIntStateOf(c?.before ?: 0) }
    var pitch by rememberSaveable { mutableFloatStateOf(c?.pitch ?: 0f) }
    var gain by rememberSaveable { mutableFloatStateOf(c?.gain ?: 0f) }
    var mute by rememberSaveable { mutableStateOf(c?.muted == true) }
    var pan by rememberSaveable { mutableFloatStateOf(c?.pan ?: 0f) }
    var collapsed by rememberSaveable { mutableStateOf(c?.collapsed == true) }
    Field(heading, t("Heading", "Заголовок")) { heading = it.take(240) }
    Field(text, s(R.string.text), multi = true) { text = it }
    Field(note, t("Silent direction", "Заметка для себя")) { note = it }
    Action(s(R.string.save)) {
        if (text.isNotBlank()) {
            val next = (c ?: Cell(text)).copy(
                text = text, heading = heading.trim(), note = note, voice = v, speed = pace, pause = pause,
                before = before, pitch = pitch, pan = pan, gain = gain, muted = mute, collapsed = collapsed,
            )
            edit(b.cells.toMutableList().apply { if (c == null) add(selected, next) else set(selected, next) })
        } else {
            message = t("Add some text", "Введите текст")
        }
    }
    Strip {
        Pill(t("Default", "Основной"), v.isEmpty()) { v = "" }
        voicesList.forEach { item -> Pill(label(item), v == item.key) { v = item.key } }
    }
    Strip {
        Pill(t("Mute", "Без звука"), mute) { mute = !mute }
        Pill(t("Collapse", "Свернуть"), collapsed) { collapsed = !collapsed }
    }
    Txt(t("Speed", "Скорость") + "   " + pace.rate())
    PrecisionSettingControl(pace, { pace = it }, valueRange = .1f..5f, default = 1f)
    Milliseconds(t("Pause before", "Пауза до"), before) { before = it }
    Milliseconds(t("Pause after", "Пауза после"), pause) { pause = it }
    Txt(t("Pitch", "Высота тона") + "   " + pitch)
    PrecisionSettingControl(pitch, { pitch = it }, valueRange = -12f..12f)
    Txt(t("Gain", "Усиление") + "   " + gain + t(" dB", " дБ"))
    PrecisionSettingControl(gain, { gain = it }, valueRange = -24f..12f)
    Txt(t("Stereo balance", "Баланс каналов"))
    PrecisionSettingControl(pan, { pan = it }, valueRange = -1f..1f)
    if (c != null) {
        RowAction(t("Select multiple", "Выбрать несколько"), icon = Glyph.Select) {
            startSelection(b, selected)
            sheet = Sheet.None
        }
        RowAction(t("Duplicate", "Дублировать"), icon = Glyph.Add) {
            edit(b.cells.toMutableList().apply { add(selected + 1, c.copy(id = newId())) })
        }
        if (selected < b.cells.lastIndex) {
            RowAction(t("Merge with next", "Объединить со следующей")) {
                edit(b.cells.toMutableList().apply { set(selected, c.copy(text = c.text + " " + removeAt(selected + 1).text)) })
            }
        }
        RowAction(t("Delete cell", "Удалить ячейку"), icon = Glyph.Trash, danger = true) {
            requestCellDeletion(setOf(c.id))
        }
    }
}

@Composable
fun Studio.FullPlayer(b: Book) {
    val current = b.cells.getOrNull(index) ?: b.cells.firstOrNull() ?: return
    val v = currentVoice(b)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val bands = if (playing) spectrum else emptyList()
        val scale by animateFloatAsState(1f + (bands.maxOrNull() ?: 0f) * .12f, spring(.82f, 340f), label = "beat")
        val tint = colors.accent
        Box(Modifier.fillMaxWidth().height(142.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 0 until 16) {
                    val energy = bands.getOrElse(i) { .04f }
                    val amplitude = 2.dp.toPx() + 42.dp.toPx() * energy
                    for (side in listOf(-1, 1)) {
                        val x = center.x + side * (64.dp.toPx() + (size.width / 2 - 76.dp.toPx()) * i / 16)
                        drawLine(tint.copy(.35f + .6f * energy), Offset(x, center.y - amplitude), Offset(x, center.y + amplitude), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
            key(v?.key) { Portrait(v, 114, Modifier.arrive(8).scale(scale).clickable { openVoices(true) }) }
        }
        Txt(v?.let(::label).orEmpty(), 15, colors.accent, true, Modifier.clickable { openVoices(true) }.padding(horizontal = 16.dp, vertical = 13.dp))
        if (readingHeading) Txt(current.heading, 18, colors.speaking, true) else Words(current, index, b, true)
        val max = duration.takeIf { active?.id == b.id && it > 0 } ?: b.duration
        PrecisionSettingControl(
            time.toFloat().coerceAtMost(max.toFloat()),
            { if (active?.id == b.id) seek(it.toInt()) },
            enabled = active?.id == b.id,
            whole = true,
            valueRange = 0f..max.coerceAtLeast(1).toFloat(),
        )
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Txt(time.timer(), 13, colors.sub)
            Txt(max.timer(), 13, colors.sub)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Tool(Glyph.Loop, t("Repeat", "Повтор"), if (loop) colors.accent else colors.sub) { loop = !loop }
            Tool(Glyph.Prev, t("Back 5 seconds", "Назад на 5 секунд")) { seek(time - 5000) }
            PlayButton(62)
            Tool(Glyph.Skip, t("Forward 5 seconds", "Вперёд на 5 секунд")) { seek(time + 5000) }
            Speed()
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(t("Sound", "Звук"), mod = Modifier.weight(1f)) { sheet = Sheet.Sound }
            Pill(if (sleep > 0) "$sleep " + t("min", "мин") else t("Sleep timer", "Таймер"), mod = Modifier.weight(1f)) { sheet = Sheet.Sleep }
        }
        if (pace.shadow) RowAction(t("Repeat last phrase", "Повторить фразу"), icon = Glyph.Prev) { repeatPhrase() }
        RowAction(t("Micro-earpiece", "Микронаушник"), if (waiting) t("Waiting", "Ожидание") else "", Glyph.Wave) { sheet = Sheet.Rehearse }
        Action(t("Export studio", "Экспорт"), icon = Glyph.Send) { sheet = Sheet.Export }
    }
}

@Composable
private fun Studio.SoundEditor() {
    var config by remember { mutableStateOf(sound) }
    val flat = Sound()
    val speechPreset = Sound(listOf(-6, -4, -2, 0, 0, 2, 3, 2, 0, -1), compress = true, gate = true)
    val radio = Sound(listOf(0, 2, 3, 2, 1, 0, 1, -1, -2, -2), compress = true, room = 6)
    Strip {
        Pill(t("Flat", "Без эффектов"), config == flat) { config = flat }
        Pill(t("Ultra-Clarity", "Микронаушник"), config.clarity) { config = Sound(clarity = true) }
        Pill(t("Podcast", "Подкаст"), config == speechPreset) { config = speechPreset }
        Pill(t("Warm radio", "Тёплый эфир"), config == radio) { config = radio }
    }
    Action(t("Apply to voice", "Применить к голосу")) {
        if (exporting == -1) {
            applySound(config)
            sheet = Sheet.Player
        } else {
            message = t("Wait for export to finish", "Дождитесь окончания экспорта")
        }
    }
    Strip {
        Pill(t("Compressor", "Компрессор"), config.compress) { config = config.copy(compress = !config.compress) }
        Pill(t("Noise gate", "Шумоподавление"), config.gate) { config = config.copy(gate = !config.gate) }
    }
    Txt(t("Room", "Реверберация") + "   " + config.room + "%", 14)
    PrecisionSettingControl(config.room.toFloat(), { config = config.copy(room = it.roundToInt()) }, valueRange = 0f..40f, whole = true)
    Txt(t("Equalizer", "Эквалайзер"), 18, bold = true)
    frequencies.forEachIndexed { i, hz ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Txt(hz.toString() + t(" Hz", " Гц"), 13, colors.sub, mod = Modifier.width(72.dp))
            PrecisionSettingControl(config.bands[i].toFloat(), { value ->
                config = config.copy(bands = config.bands.toMutableList().apply { set(i, value.roundToInt()) })
            }, Modifier.weight(1f), valueRange = -9f..9f, whole = true)
        }
    }
}
