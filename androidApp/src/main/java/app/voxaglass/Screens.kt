package app.voxaglass

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.*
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import app.voxaglass.core.*
import java.util.Locale
import kotlinx.coroutines.*
import kotlin.math.*

@Composable
fun Studio.EmptyLibrary() {
    Column(Modifier.fillMaxSize().padding(bottom = 102.dp).verticalScroll(rememberScrollState()),
        Arrangement.Center, Alignment.CenterHorizontally) {
        Art(R.drawable.pages, 178)
        Spacer(Modifier.height(12.dp))
        Txt(t("Your first notebook", "Первый блокнот"), 26, bold = true, center = true)
        Txt(t("Write a few lines or try a script from the catalog.", "Напишите несколько строк или выберите готовый текст в каталоге."),
            16, colors.sub, mod = Modifier.widthIn(max = 350.dp).padding(horizontal = 10.dp, vertical = 12.dp), center = true)
        Spacer(Modifier.height(18.dp))
        Action(s(R.string.create), Modifier.widthIn(max = 390.dp), Glyph.Add) { draft = ""; sheet = Sheet.New }
        Txt(s(R.string.catalog), 16, colors.accent, true, Modifier.clickable { tab = 2 }.padding(16.dp))
    }
}

@Composable
fun Studio.Header(title: String, icon: Glyph, desc: String, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, 31, bold = true, mod = Modifier.weight(1f))
        Glass(radius = 30) { Tool(icon, desc, colors.accent, click = action) }
    }
}

@Composable
fun Studio.LibraryScreen() {
    val trash = t("Trash", "Корзина")
    val archive = t("Archive", "Архив")
    val pinned = t("Pinned", "Закреплённые")
    val list = books.filter { b ->
        val match = search.isBlank() || listOf(b.title, b.tags, b.folder).any { it.contains(search, true) } || b.id in matches
        match && when (activeFilter) {
            trash -> b.deleted > 0
            archive -> b.archived && b.deleted == 0L
            else -> b.deleted == 0L && !b.archived && when (activeFilter) {
                "" -> true
                pinned -> b.pinned
                else -> b.folder == activeFilter
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Header(s(R.string.notebooks), Glyph.Add, t("Add or import", "Добавить или импортировать")) { sheet = Sheet.Folder }
        if (!loaded) { CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally)); return@Column }
        if (books.isEmpty()) { EmptyLibrary(); return@Column }
        Field(search, t("Search notebooks and text", "Найти блокнот или фразу"), search = true, change = ::query)
        Spacer(Modifier.height(12.dp))
        Strip {
            (listOf("", pinned) + books.map { it.folder }.filter { it.isNotBlank() }.distinct() + archive).forEach { label ->
                Pill(label.ifEmpty { t("All", "Все") }, activeFilter == label, compact = true) { activeFilter = label }
            }
            val inTrash = activeFilter == trash
            Glass(Modifier.size(48.dp).semantics { contentDescription = trash; selected = inTrash },
                radius = 24, picked = inTrash, action = { activeFilter = trash }) {
                Box(Modifier.align(Alignment.Center)) { IconArt(Glyph.Trash, if (inTrash) colors.accent else colors.ink) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 238.dp)) {
                if (list.isEmpty()) item {
                    Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) {
                        Txt(if (search.isNotBlank()) t("No matches", "Ничего не найдено") else t("Nothing here yet", "Здесь пока пусто"), color = colors.sub)
                    }
                }
                items(list, key = { it.id }) { b ->
                    Glass(Modifier.fillMaxWidth().animateItem(), action = {
                        if (b.deleted > 0) save(b.copy(deleted = 0L)) else open(b)
                    }) {
                        Column(Modifier.padding(start = 18.dp, end = 12.dp, top = 7.dp, bottom = 18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(9.dp).background(if (b.pinned) colors.speaking else colors.accent, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Txt(b.title, 20, bold = true, mod = Modifier.weight(1f), lines = 2)
                                if (b.deleted > 0) Txt(t("Restore", "Вернуть"), 14, colors.accent, true)
                                else Tool(Glyph.Pin, pinned, if (b.pinned) colors.accent else colors.sub) { save(b.copy(pinned = !b.pinned)) }
                            }
                            val excerpt = b.cells.firstOrNull { it.text.contains(search, true) } ?: b.cells.firstOrNull()
                            Txt(excerpt?.text ?: t("Empty notebook", "Пустой блокнот"), 15, colors.sub, mod = Modifier.padding(end = 10.dp), lines = 2)
                            Spacer(Modifier.height(16.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                IconArt(Glyph.Wave, colors.accent, 16)
                                Spacer(Modifier.width(7.dp))
                                val v = voicesList.find { it.key == b.voice.ifEmpty { voice } }
                                Txt(v?.let(::label).orEmpty(), 13, colors.accent, true, Modifier.weight(1f), lines = 1)
                                Txt(cellCount(b.cells.size, ru) + "   ·   " + b.duration.timer(), 13, colors.sub, true)
                            }
                            if (b.id == active?.id && duration > 0) {
                                Spacer(Modifier.height(12.dp))
                                Box(Modifier.fillMaxWidth(time.toFloat().div(duration).coerceIn(0f, 1f)).height(3.dp).background(colors.speaking))
                            }
                        }
                    }
                }
            }
        }
    }
}

fun templates(ru: Boolean): List<Book> {
    val lines = if (ru) listOf(
        "Вечерний эфир|За окном уже зажглись фонари. Вы слушаете «Город в деталях».|Сегодня мы пойдём по следам реки, которой больше нет на карте.|Начнём у старой водонапорной башни.",
        "Разминка для дикции|На дворе трава, на траве дрова.|Три корабля лавировали, лавировали, да не вылавировали.|От топота копыт пыль по полю летит.",
        "Тихая минута|Устройтесь поудобнее. Почувствуйте опору под ногами.|Прислушайтесь к самому далёкому звуку.|А теперь к самому близкому. Сделайте спокойный выдох.",
        "Проба микрофона|Раз, два, три. Проверяем, как звучит голос.|Сейчас я говорю совсем тихо.|А теперь возвращаюсь к обычной громкости.",
        "Короткий рассказ|Каждый день в семь утра он открывал окно и ставил на подоконник две чашки.|В одной был кофе. В другой — вода.|Первым всегда прилетал рыжий воробей.",
    ) else listOf(
        "After sunset|The streetlights just came on. This is City in Detail.|Tonight we follow a river that no longer appears on the map.|Our walk begins at the old water tower.",
        "Diction warm-up|Red leather, yellow leather.|She sells seashells by the seashore.|A proper copper coffee pot.",
        "A quiet minute|Settle into your seat. Feel the ground beneath your feet.|Listen for the most distant sound you can hear.|Now find the closest one. Breathe out slowly.",
        "Microphone check|One, two, three. Listen for the edges of each word.|Now I am speaking very softly.|And now I am back at my usual volume.",
        "A short story|At seven every morning he put two cups on the windowsill.|One held coffee. The other held water.|The little brown sparrow always arrived first.",
    )
    return lines.mapIndexed { i, str ->
        val parts = str.split('|')
        Book(parts.first(), parts.drop(1).map { Cell(it, pause = if (i == 2) 1800 else 450) })
    }
}

@Composable
fun Studio.CatalogScreen() {
    LaunchedEffect(loaded) { syncProfiles() }
    var scripts by rememberSaveable { mutableStateOf(false) }
    var q by rememberSaveable { mutableStateOf("") }
    val books = remember(ru) { templates(ru) }
    Column {
        Header(s(R.string.catalog), Glyph.Add, t("Sources", "Источники")) { sheet = Sheet.Source }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(s(R.string.voices), !scripts, Modifier.weight(1f)) { scripts = false }
            Pill(s(R.string.scripts), scripts, Modifier.weight(1f)) { scripts = true }
        }
        Spacer(Modifier.height(12.dp))
        Field(q, s(R.string.search), search = true) { q = it }
        LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = 194.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (q.isEmpty()) item {
                Row(Modifier.fillMaxWidth().heightIn(min = 112.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(if (scripts) t("Rehearsal room", "Репетиция") else t("Studio voices", "Голоса студии"), 23, bold = true)
                        if (scripts) Txt(t("Ready to read", "Готовые тексты"), 14, colors.sub)
                        else Txt(if (refreshRunning) t("Updating…", "Обновление…") else
                            voicesList.size.toString() + t(" voices", " голосов") + " · " + catalogStatus.ifEmpty { t("Offline", "Локально") },
                            14, colors.sub, mod = Modifier.clickable { syncProfiles(true) }.padding(vertical = 8.dp))
                    }
                    Art(if (scripts) R.drawable.pages else R.drawable.cinema, 116)
                }
            }
            if (!scripts) items(voicesList.filter { (label(it) + it.key).contains(q, true) }, key = { it.key }) { v ->
                val title = label(v)
                val demo = remember(v) { Book(title, listOf(Cell(if (v.key.startsWith("ru")) "Вы слушаете мой голос. Начнём запись?" else "This is my voice. Shall we begin recording?", voice = v.key))) }
                Glass(Modifier.fillMaxWidth().animateItem(), picked = voice == v.key, action = {
                    chooseVoice(v)
                }) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Portrait(v, 60)
                        Column(Modifier.weight(1f)) {
                            Txt(title, 18, bold = true)
                            Txt(v.key.take(2).uppercase() + if (v in voices) "   ·   22.05 kHz" else "   ·   VITS", 13, colors.sub)
                        }
                        if (voice == v.key) IconArt(Glyph.Tick, colors.accent, 18)
                        val live = active?.id == demo.id && (playing || loading)
                        Tool(if (live) Glyph.Pause else Glyph.Play, t("Preview", "Прослушать"), colors.accent) {
                            if (live) stop() else play(demo)
                        }
                    }
                }
            } else items(books.filter { it.title.contains(q, true) }) { b ->
                Glass(Modifier.fillMaxWidth(), action = { preview = b; sheet = Sheet.Script }) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt(b.title, 19, bold = true)
                        Txt(b.cells.firstOrNull()?.text ?: t("Empty notebook", "Пустой блокнот"), 15, colors.sub, lines = 2)
                        Txt(cellCount(b.cells.size, ru) + "   ·   " + b.duration.timer(), 13, colors.accent, true)
                    }
                }
            }
            items(catalog.filter { it.pack != scripts && t(it.name, it.ru).contains(q, true) }) { remote ->
                RowAction(t(remote.name, remote.ru), if (download == remote.url) "$percent%  ·  " + t("Pause", "Пауза") else t("Get", "Скачать")) {
                    fetch(remote)
                }
            }
            if (q.isNotBlank() && (if (scripts) books.none { it.title.contains(q, true) } else voicesList.none { (label(it) + it.key).contains(q, true) })
                && catalog.none { it.pack != scripts && t(it.name, it.ru).contains(q, true) }) item { Txt(t("No matches", "Ничего не найдено"), color = colors.sub) }
        }
    }
}

@Composable
fun Studio.Preferences() {
    var q by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val on = t("On", "Вкл.")
    val off = t("Off", "Выкл.")
    fun matches(tags: String) = q.trim().split(" ").all { tags.contains(it, true) }
    Column {
        Header(s(R.string.settings), Glyph.Tune, t("Themes", "Темы")) { sheet = Sheet.Themes }
        Field(q, s(R.string.search), search = true) { q = it }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 200.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (matches("performance battery glass blur энергия батарея стекло размытие профиль производительность")) {
                Txt(t("Performance", "Производительность"), 17, bold = true)
                Strip {
                    listOf(t("Beauty", "Красота"), t("Balanced", "Баланс"), t("Battery saver", "Экономия")).forEachIndexed { i, title ->
                        Pill(title, profile == i, compact = true) { profile = i; persist() }
                    }
                }
            }
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                    if (matches("язык language locale")) RowAction(s(R.string.language), languages.getValue(lang)) { sheet = Sheet.Language }
                    if (matches("тема цвет theme color glass стекло")) RowAction(s(R.string.theme), t("Choose", "Выбрать")) { sheet = Sheet.Themes }
                    if (matches("голос речь voice speech")) RowAction(t("Voice", "Голос"), voicesList.find { it.key == voice }?.let(::label).orEmpty()) { openVoices(false) }
                    if (matches("automatic language язык автоматически речь авто")) RowAction(t("Detect RU / EN", "Определять русский и английский"), if (auto) on else off) { auto = !auto; persist() }
                    if (matches("vibration haptic вибрация отклик")) RowAction(t("Haptics", "Виброотклик"), if (haptic) on else off) { haptic = !haptic; persist() }
                    if (matches("contrast контраст прозрачность transparency")) RowAction(t("High contrast", "Высокий контраст"), if (contrast) on else off) { contrast = !contrast; persist() }
                }
            }
            if (matches("шрифт текст размер чтение интервал font text reading size spacing")) {
                Txt(t("Reading", "Чтение"), 18, bold = true, mod = Modifier.padding(top = 10.dp))
                Strip {
                    listOf("Manrope", "Literata", "JetBrains Mono", "Atkinson").forEachIndexed { i, f ->
                        Pill(f, font == i) { font = i; persist() }
                    }
                }
                Text(t("A clear voice.", "Звук голоса."), fontFamily = faces[font], fontSize = size.sp,
                    style = TextStyle(textDirection = TextDirection.Content),
                    color = colors.ink, lineHeight = (size * line).sp)
                Txt(t("Size", "Размер") + "   $size", color = colors.sub)
                LiquidSlider(size.toFloat(), { size = it.roundToInt() }, valueRange = 16f..48f, onValueChangeFinished = ::persist)
                Txt(t("Line spacing", "Межстрочный интервал") + "   " + line.rate(), color = colors.sub)
                LiquidSlider(line, { line = it }, valueRange = 1.15f..1.9f, onValueChangeFinished = ::persist)
            }
            if (matches("папка память файлы folder storage export экспорт")) FolderPicker()
            if (matches("каталог github sources источники catalog")) RowAction(t("GitHub sources", "Источники GitHub"), sources.size.toString()) { sheet = Sheet.Source }
            if (matches("память кэш cache storage")) RowAction(t("Clear audio cache", "Очистить кэш звука"), icon = Glyph.Trash) {
                if (exporting == -1) scope.launch { stop(); speech.clear(); message = t("Cache cleared", "Кэш очищен") }
            }
            if (matches("производительность скорость performance benchmark тест")) {
                RowAction(t("Test synthesis speed", "Проверить синтез"), if (rtf > 0) String.format(Locale.US, "RTF %.2f", rtf) else "", Glyph.Wave) {
                    play(Book("VoxaGlass", listOf(Cell(t("This is an offline synthesis test.", "Проверяем скорость синтеза речи без сети.")))))
                }
            }
        }
    }
}
