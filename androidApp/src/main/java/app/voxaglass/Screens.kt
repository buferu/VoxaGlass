package app.voxaglass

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
import java.util.Locale
import kotlin.math.*

@Composable
fun Studio.EmptyLibrary() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Art(R.drawable.pages, 178)
        Spacer(Modifier.height(12.dp))
        Txt(t("Your first notebook", "Первый блокнот"), 26, bold = true, center = true)
        Txt(
            t("Write a few lines or try a script from the catalog.", "Напишите несколько строк или выберите готовый текст в каталоге."),
            16,
            colors.sub,
            mod = Modifier.widthIn(max = 350.dp).padding(horizontal = 10.dp, vertical = 12.dp),
            center = true,
        )
        Spacer(Modifier.height(18.dp))
        Action(s(R.string.create), Modifier.widthIn(max = 390.dp), Glyph.Add) {
            draft = ""
            sheet = Sheet.New
        }
        Txt(s(R.string.catalog), 16, colors.accent, true, Modifier.clickable { tab = 2 }.padding(16.dp))
    }
}

@Composable
fun Studio.Header(title: String, icon: Glyph, desc: String, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, 31, bold = true, mod = Modifier.weight(1f))
        Glass(radius = 30) { Tool(icon, desc, colors.accent, click = action) }
    }
}

@Composable
fun Studio.LibraryScreen() {
    val trash = t("Trash", "Корзина")
    val archive = t("Archive", "Архив")
    val pinned = t("Pinned", "Закреплённые")
    val list = organizer.sorted(
        books.filter { b ->
            val match = search.isBlank() || listOf(b.title, b.tags, b.folder).any { it.searches(search) } || b.id in matches
            match &&
                organizer.matches("book:${b.id}") &&
                when (activeFilter) {
                    trash -> b.deleted > 0
                    archive -> b.archived && b.deleted == 0L
                    else ->
                        b.deleted == 0L &&
                            !b.archived &&
                            when (activeFilter) {
                                "" -> true
                                pinned -> b.pinned
                                else -> b.folder == activeFilter
                            }
                }
        },
    )
    Column(Modifier.fillMaxSize()) {
        if (bookSelection.isEmpty()) {
            Header(s(R.string.notebooks), Glyph.Add, t("Add or import", "Добавить или импортировать")) { sheet = Sheet.Folder }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Tool(Glyph.Close, t("Cancel", "Отмена")) { bookSelection = emptySet() }
                Txt(bookSelection.size.toString(), 18, bold = true, mod = Modifier.weight(1f))
                Pill(t("Select all", "Выбрать все"), compact = true) {
                    bookSelection = list.filter { it.deleted == 0L }.map { it.id }.toSet()
                }
                Tool(Glyph.Trash, t("Delete notebooks", "Удалить блокноты"), colors.danger) { requestTrash() }
            }
        }
        if (!loaded) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            return@Column
        }
        if (books.isEmpty()) {
            EmptyLibrary()
            return@Column
        }
        if (bookSelection.isEmpty()) {
            Field(search, t("Search notebooks and text", "Найти блокнот или фразу"), search = true, change = ::query)
            OrderBar(
                "book",
                listOf(
                    t("Last modified", "Изменены"), t("Last played", "Прослушаны"), t("Created", "Созданы"),
                    t("Title", "Название"), t("Duration", "Длительность"), t("Words", "Слова"), t("Cells", "Ячейки"),
                    t("Progress", "Прогресс"), t("Manual", "Вручную"),
                ),
                organizer.bookOrder,
                organizer.reverse,
            ) { i, reverse ->
                organizer.bookOrder = i
                organizer.reverse = reverse
                organizer.save()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val choices = (listOf("", pinned) + books.map { it.folder }.filter { it.isNotBlank() } + archive).distinct()
                ChoiceMenu("", choices.map { it.ifEmpty { t("All notebooks", "Все блокноты") } }, choices.indexOf(activeFilter).coerceAtLeast(0), Modifier.weight(1f)) {
                    activeFilter = choices[it]
                }
                val inTrash = activeFilter == trash
                Glass(
                    Modifier.size(48.dp).semantics {
                        contentDescription = trash
                        selected = inTrash
                    },
                    radius = 24,
                    picked = inTrash,
                    action = { activeFilter = trash },
                ) {
                    Box(Modifier.align(Alignment.Center)) { IconArt(Glyph.Trash, if (inTrash) colors.accent else colors.ink) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                if (list.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) {
                            Txt(if (search.isNotBlank()) t("No matches", "Ничего не найдено") else t("Nothing here yet", "Здесь пока пусто"), color = colors.sub)
                        }
                    }
                }
                items(list, key = { it.id }) { b ->
                    fun mark() {
                        bookSelection = if (b.id in bookSelection) bookSelection - b.id else bookSelection + b.id
                    }
                    Glass(Modifier.fillMaxWidth().animateItem(), picked = b.id in bookSelection, action = {
                        if (bookSelection.isNotEmpty()) {
                            mark()
                        } else if (b.deleted > 0) {
                            save(b.copy(deleted = 0L))
                        } else {
                            open(b)
                        }
                    }) {
                        Column(Modifier.padding(start = 18.dp, end = 12.dp, top = 7.dp, bottom = 18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(9.dp).background(if (b.pinned) colors.speaking else colors.accent, CircleShape))
                                Spacer(Modifier.width(10.dp))
                                Txt(b.title, 20, bold = true, mod = Modifier.weight(1f), lines = 2)
                                if (b.deleted > 0) {
                                    Tool(Glyph.Trash, t("Delete forever", "Удалить навсегда"), colors.danger) { purge(b) }
                                    Txt(t("Restore", "Вернуть"), 14, colors.accent, true)
                                } else {
                                    if (bookSelection.isEmpty()) TagButton("book:${b.id}")
                                    if (bookSelection.isEmpty()) Tool(Glyph.Pin, pinned, if (b.pinned) colors.accent else colors.sub) { save(b.copy(pinned = !b.pinned)) }
                                    Tool(
                                        if (b.id in bookSelection) Glyph.Tick else Glyph.Select,
                                        t("Select notebook ", "Выбрать блокнот ") + b.title,
                                        colors.accent,
                                    ) { mark() }
                                }
                            }
                            if (organizer.bookOrder == 8) {
                                Strip {
                                    listOf(-1, 1).forEach { step ->
                                        Pill(if (step < 0) "↑" else "↓") {
                                            val order = organizer.sorted(books).map { it.id }.toMutableList()
                                            val position = order.indexOf(b.id)
                                            order.removeAt(position)
                                            order.add((position + if (organizer.reverse) -step else step).coerceIn(0, order.size), b.id)
                                            organizer.save(organizer.data.copy(order = order))
                                        }
                                    }
                                }
                            }
                            val excerpt = b.cells.firstOrNull { it.text.contains(search, true) || it.heading.contains(search, true) } ?: b.cells.firstOrNull()
                            Txt(excerpt?.text ?: t("Empty notebook", "Пустой блокнот"), 15, colors.sub, mod = Modifier.padding(end = 10.dp), lines = 2)
                            Spacer(Modifier.height(16.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                IconArt(Glyph.Wave, colors.accent, 16)
                                Spacer(Modifier.width(7.dp))
                                val v = collection.find { it.key == b.voice.ifEmpty { voice } }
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
    val lines = if (ru) {
        listOf(
            "Вечерний эфир|За окном уже зажглись фонари. Вы слушаете «Город в деталях».|Сегодня мы пойдём по следам реки, которой больше нет на карте.|Начнём у старой водонапорной башни.",
            "Разминка для дикции|На дворе трава, на траве дрова.|Три корабля лавировали, лавировали, да не вылавировали.|От топота копыт пыль по полю летит.",
            "Тихая минута|Устройтесь поудобнее. Почувствуйте опору под ногами.|Прислушайтесь к самому далёкому звуку.|А теперь к самому близкому. Сделайте спокойный выдох.",
            "Проба микрофона|Раз, два, три. Проверяем, как звучит голос.|Сейчас я говорю совсем тихо.|А теперь возвращаюсь к обычной громкости.",
            "Короткий рассказ|Каждый день в семь утра он открывал окно и ставил на подоконник две чашки.|В одной был кофе. В другой — вода.|Первым всегда прилетал рыжий воробей.",
        )
    } else {
        listOf(
            "After sunset|The streetlights just came on. This is City in Detail.|Tonight we follow a river that no longer appears on the map.|Our walk begins at the old water tower.",
            "Diction warm-up|Red leather, yellow leather.|She sells seashells by the seashore.|A proper copper coffee pot.",
            "A quiet minute|Settle into your seat. Feel the ground beneath your feet.|Listen for the most distant sound you can hear.|Now find the closest one. Breathe out slowly.",
            "Microphone check|One, two, three. Listen for the edges of each word.|Now I am speaking very softly.|And now I am back at my usual volume.",
            "A short story|At seven every morning he put two cups on the windowsill.|One held coffee. The other held water.|The little brown sparrow always arrived first.",
        )
    }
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
    val options = filteredVoices(q, installedOnly = false)
    var order by rememberSaveable { mutableIntStateOf(0) }
    var reverse by rememberSaveable { mutableStateOf(false) }
    val local = books.filter { it.title.searches(q) && organizer.matches("script:${it.title}") }
    val templates = when (order) {
        1 -> local.sortedBy { it.title }
        2 -> local.sortedBy { it.duration }
        3 -> local.sortedBy { it.cells.size }
        else -> local
    }.let { if (reverse) it.reversed() else it }
    val found = catalog.filter {
        scripts &&
            !it.pack &&
            (t(it.name, it.ru) + " " + it.category).searches(q) &&
            organizer.matches("script:${it.url}")
    }
    val remoteTexts = when (order) {
        1 -> found.sortedBy { t(it.name, it.ru) }
        2 -> found.sortedBy { it.duration }
        3 -> found.sortedBy { it.count }
        4 -> found.sortedBy { it.category }
        5 -> found.sortedBy { it.language }
        else -> found.sortedByDescending { it.modified }
    }.let { if (reverse) it.reversed() else it }
    Column {
        Header(s(R.string.catalog), Glyph.Add, t("Sources", "Источники")) { sheet = Sheet.Source }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(s(R.string.voices), !scripts, Modifier.weight(1f)) { scripts = false }
            Pill(s(R.string.scripts), scripts, Modifier.weight(1f)) { scripts = true }
        }
        Spacer(Modifier.height(12.dp))
        Field(q, s(R.string.search), search = true) { q = it }
        if (!scripts) VoiceFilterDialog(options.size)
        LazyColumn(contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                if (!scripts) {
                    VoiceTools(options.size)
                } else {
                    OrderBar(
                        "script",
                        listOf(
                            t("Newest", "Новые"),
                            t("Title", "Название"),
                            t("Duration", "Длительность"),
                            t("Cells", "Ячейки"),
                            t("Category", "Категория"),
                            t("Language", "Язык"),
                        ),
                        order,
                        reverse,
                    ) { i, desc ->
                        order = i
                        reverse = desc
                    }
                }
            }
            if (q.isEmpty()) {
                item {
                    if (scripts) {
                        Txt(t("Rehearsal room", "Репетиция"), 22, bold = true)
                    } else {
                        Txt(
                            if (refreshRunning) {
                                t("Updating…", "Обновление…")
                            } else {
                                catalogStatus.ifEmpty { t("Offline", "Локально") } + " · " +
                                    t("Refresh catalog", "Обновить каталог")
                            },
                            14,
                            colors.accent,
                            mod = Modifier.clickable { syncProfiles(true) }.padding(vertical = 5.dp),
                        )
                    }
                }
            }
            if (!scripts) {
                if (options.isEmpty()) item { Txt(t("No matching voices", "Подходящих голосов нет"), 15, colors.sub) }
                items(options, key = { it.key }) { v ->
                    VoiceRow(v, Modifier.animateItem())
                }
            } else {
                items(templates) { b ->
                    Glass(Modifier.fillMaxWidth(), action = {
                        preview = b
                        sheet = Sheet.Script
                    }) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt(b.title, 19, bold = true, mod = Modifier.weight(1f))
                                TagButton("script:${b.title}")
                            }
                            Txt(b.cells.firstOrNull()?.text ?: t("Empty notebook", "Пустой блокнот"), 15, colors.sub, lines = 2)
                            Txt(cellCount(b.cells.size, ru) + "   ·   " + b.duration.timer(), 13, colors.accent, true)
                        }
                    }
                }
            }
            items(remoteTexts) { remote ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        RowAction(t(remote.name, remote.ru), if (download == remote.url) "$percent%  ·  " + t("Pause", "Пауза") else t("Get", "Скачать")) { fetch(remote) }
                    }
                    TagButton("script:${remote.url}")
                }
            }
            if ((if (scripts) templates.isEmpty() else options.isEmpty()) && remoteTexts.isEmpty()) item { Txt(t("No matches", "Ничего не найдено"), color = colors.sub) }
        }
    }
}

@Composable
fun Studio.Preferences() {
    var q by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val on = t("On", "Вкл.")
    val off = t("Off", "Выкл.")
    fun matches(tags: String) = tags.searches(q)
    Column {
        Header(s(R.string.settings), Glyph.Tune, t("Themes", "Темы")) { sheet = Sheet.Themes }
        Field(q, s(R.string.search), search = true) { q = it }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (matches("performance battery glass blur энергия батарея стекло размытие профиль производительность")) {
                Txt(t("Performance", "Производительность"), 17, bold = true)
                ActionGroup {
                    listOf(t("Beauty", "Красота"), t("Balanced", "Баланс"), t("Battery saver", "Экономия")).forEachIndexed { i, title ->
                        Pill(title, profile == i, compact = true) {
                            profile = i
                            persist()
                        }
                    }
                }
            }
            Glass(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                    if (matches("язык language locale")) RowAction(s(R.string.language), languages.getValue(lang)) { sheet = Sheet.Language }
                    if (matches("тема цвет theme color glass стекло")) RowAction(s(R.string.theme), t("Choose", "Выбрать")) { sheet = Sheet.Themes }
                    if (matches("знаки символы интонация произношение symbols pronunciation intonation")) {
                        RowAction(t("Symbols & intonation", "Знаки и интонация"), icon = Glyph.Wave) {
                            globalPanel = true
                            symbolsOpen = true
                        }
                    }
                    if (matches("голос речь voice speech")) RowAction(t("Voice", "Голос"), voicesList.find { it.key == voice }?.let(::label).orEmpty()) { openVoices(false) }
                    if (matches("automatic language язык автоматически речь авто")) {
                        RowAction(t("Detect RU / EN", "Определять русский и английский"), if (auto) on else off) {
                            auto = !auto
                            persist()
                            restartIfActive()
                        }
                    }
                    if (matches("заголовки озвучивать оглавления headings read")) {
                        RowAction(
                            t("Read headings", "Озвучивать заголовки"),
                            if (speakHeadings) on else off,
                        ) {
                            speakHeadings = !speakHeadings
                            speech.headings = speakHeadings
                            persist()
                            restartIfActive()
                        }
                    }
                    if (matches("воспроизведение нажатием ячейка tap play cell")) {
                        RowAction(
                            t("Tap to play", "Чтение по нажатию"),
                            if (clickToPlay) on else off,
                        ) {
                            clickToPlay = !clickToPlay
                            persist()
                        }
                    }
                    if (matches("vibration haptic вибрация отклик")) {
                        RowAction(t("Haptics", "Виброотклик"), if (haptic) on else off) {
                            haptic = !haptic
                            persist()
                        }
                    }
                    if (matches("contrast контраст прозрачность transparency")) {
                        RowAction(t("High contrast", "Высокий контраст"), if (contrast) on else off) {
                            contrast = !contrast
                            persist()
                        }
                    }
                }
            }
            if (matches("шрифт текст размер чтение интервал font text reading size spacing")) {
                Txt(t("Reading", "Чтение"), 18, bold = true, mod = Modifier.padding(top = 10.dp))
                ActionGroup {
                    listOf("Manrope", "Literata", "JetBrains Mono", "Atkinson").forEachIndexed { i, f ->
                        Pill(f, font == i) {
                            font = i
                            persist()
                        }
                    }
                }
                Text(
                    t("A clear voice.", "Звук голоса."),
                    fontFamily = faces[font],
                    fontSize = size.sp,
                    style = TextStyle(textDirection = TextDirection.Content),
                    color = colors.ink,
                    lineHeight = (size * line).sp,
                )
                Txt(t("Size", "Размер") + "   $size", color = colors.sub)
                PrecisionSettingControl(size, { size = it }, valueRange = 16f..48f, default = 24f, onValueChangeFinished = ::persist)
                Txt(t("Line spacing", "Межстрочный интервал") + "   " + line.rate(), color = colors.sub)
                PrecisionSettingControl(line, { line = it }, valueRange = 1.15f..1.9f, default = 1.4f, onValueChangeFinished = ::persist)
            }
            AdvancedSettings(q)
            if (matches("память кэш cache storage")) {
                RowAction(t("Clear audio cache", "Очистить кэш звука"), icon = Glyph.Trash) {
                    if (exporting == -1) {
                        scope.launch {
                            stop()
                            speech.clear()
                            message = t("Cache cleared", "Кэш очищен")
                        }
                    }
                }
            }
            if (matches("updates github версия обновления")) UpdateSettings()
            if (matches("сброс настройки defaults reset")) {
                RowAction(t("Reset settings", "Сбросить настройки"), danger = true) {
                    confirmation = Confirmation(
                        t("Restore defaults?", "Сбросить настройки?"),
                        t(
                            "Notebooks and installed voices will stay on this device.",
                            "Блокноты и установленные голоса останутся на устройстве.",
                        ),
                        t("Reset", "Сбросить"),
                        ::resetSettings,
                    )
                }
            }
            if (matches("производительность скорость performance benchmark тест")) {
                RowAction(t("Test synthesis speed", "Проверить синтез"), if (rtf > 0) String.format(Locale.US, "RTF %.2f", rtf) else "", Glyph.Wave) {
                    play(Book("VoxaGlass", listOf(Cell(t("This is an offline synthesis test.", "Проверяем скорость синтеза речи без сети.")))))
                }
            }
        }
    }
}
