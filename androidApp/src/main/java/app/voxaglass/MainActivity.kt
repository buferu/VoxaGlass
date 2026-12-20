package app.voxaglass

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.core.view.WindowCompat
import app.voxaglass.core.*
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.*

class MainActivity : ComponentActivity() {
    private val vm: Studio by viewModels()
    private var pip by mutableStateOf(false)
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (event.repeatCount == 0 && vm.tab == 1 && vm.sheet == Sheet.None && vm.button(keyCode)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        if (vm.stage == 4) vm.checkUpdates()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            if (intent.action == Intent.ACTION_SEND) {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().take(200000)
                if (vm.stage == 4) {
                    vm.draft = text
                    vm.sheet = Sheet.New
                } else {
                    vm.pending = text
                }
            }
        }
        setContent {
            val palette = vm.optics.tune(palettes[vm.theme])
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                DisposableEffect(vm) {
                    val manager = getSystemService(android.os.PowerManager::class.java)
                    val listener = android.os.PowerManager.OnThermalStatusChangedListener { vm.hot = it >= android.os.PowerManager.THERMAL_STATUS_MODERATE }
                    manager.addThermalStatusListener(listener)
                    onDispose { manager.removeThermalStatusListener(listener) }
                }
            }
            val surface = rememberGraphicsLayer()
            val content = rememberGraphicsLayer()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = palette.light
                    isAppearanceLightNavigationBars = palette.light
                }
            }
            LaunchedEffect(vm.stage, vm.loaded) {
                if (vm.stage == 4 && vm.loaded) vm.checkUpdates()
                if (vm.stage == 4 && vm.loaded && intent.action == Intent.ACTION_VIEW) {
                    intent.data?.takeIf { it.scheme == "content" }?.let(vm::import)
                    intent.action = null
                }
            }
            CompositionLocalProvider(
                LocalStudio provides vm,
                LocalPalette provides palette,
                LocalLayoutDirection provides if (vm.lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(
                    colorScheme = if (palette.light) {
                        lightColorScheme(primary = palette.accent)
                    } else {
                        darkColorScheme(primary = palette.accent)
                    },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        val layered = vm.useBackdrop
                        Box(Modifier.fillMaxSize().then(if (layered) Modifier.capture(content) else Modifier)) {
                            Box(Modifier.fillMaxSize().then(if (layered) Modifier.capture(surface) else Modifier)) { Ambient() }
                            CompositionLocalProvider(LocalBackdrop provides (if (layered) surface else null)) {
                                if (pip) {
                                    val c = vm.book?.cells?.getOrNull(vm.index)
                                    if (c != null) Box(Modifier.padding(8.dp)) { vm.Words(c, vm.index, small = true) }
                                } else if (vm.stage < 4) {
                                    vm.Introduction()
                                } else {
                                    vm.Workspace()
                                }
                            }
                        }
                        if (!pip) {
                            CompositionLocalProvider(LocalBackdrop provides (if (layered) content else null)) {
                                if (vm.sheet != Sheet.None) {
                                    vm.Panel {
                                        if (packageManager.hasSystemFeature("android.software.picture_in_picture")) {
                                            vm.sheet = Sheet.None
                                            enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                                        } else {
                                            vm.message = vm.t("Picture-in-picture unavailable", "Режим «Картинка в картинке» недоступен")
                                        }
                                    }
                                }
                                vm.ConfirmDialog()
                                if (vm.symbolsOpen) vm.SymbolPanel()
                                if (vm.foldersOpen) vm.Folders()
                                vm.editingVoice?.let { vm.CharacterEditor(it) }
                                vm.TagsDialog()
                                if (vm.incoming != null) {
                                    vm.ProjectImport()
                                } else if (vm.stage == 4 && vm.sheet == Sheet.None && vm.confirmation == null) {
                                    vm.UpdateNotice()
                                }
                                if (vm.message.isNotEmpty()) {
                                    LaunchedEffect(vm.message, vm.undo) {
                                        delay(5200)
                                        vm.message = ""
                                        vm.undo = null
                                    }
                                    Glass(
                                        Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(20.dp),
                                        z = 3,
                                        action = { vm.message = "" },
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Txt(vm.message, mod = Modifier.weight(1f, false).padding(16.dp))
                                            if (vm.undo != null) {
                                                Pill(vm.t("Undo", "Отменить"), true) {
                                                    val restore = vm.undo
                                                    vm.undo = null
                                                    vm.message = ""
                                                    restore?.invoke()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            LaunchedEffect(vm.tab) {
                if (vm.tab != 0) vm.bookSelection = emptySet()
            }
            BackHandler(vm.sheet != Sheet.None || vm.finding || vm.bookSelection.isNotEmpty() || vm.selection.isNotEmpty() || vm.zen || vm.tab != 0 || vm.stage in 1..3) {
                when {
                    vm.sheet != Sheet.None -> vm.dismissPanel()
                    vm.finding -> {
                        vm.finding = false
                        vm.cellQuery = ""
                    }
                    vm.bookSelection.isNotEmpty() -> vm.bookSelection = emptySet()
                    vm.selection.isNotEmpty() -> vm.selection = emptySet()
                    vm.zen -> vm.zen = false
                    vm.stage in 1..3 -> vm.stage--
                    else -> vm.tab = 0
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip = isInPictureInPictureMode
    }
}

@Composable
fun Studio.s(key: Int, code: String = lang): String {
    val context = LocalContext.current
    val current = LocalConfiguration.current
    val resources = remember(code, current, context) {
        val config = Configuration(current)
        config.setLocale(Locale.forLanguageTag(code))
        context.createConfigurationContext(config).resources
    }
    return resources.getString(key)
}

@Composable
fun Studio.Introduction() {
    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp().value }
    val compact = height < 600
    val haptics = LocalHapticFeedback.current
    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 510.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = if (compact) 6.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().height(if (compact) 30.dp else 48.dp), verticalAlignment = Alignment.CenterVertically) {
                if (stage == 0) {
                    Spacer(Modifier.weight(1f))
                    IconArt(Glyph.Wave, colors.accent, 22)
                    Spacer(Modifier.width(8.dp))
                    Txt("VoxaGlass", 19, bold = true)
                    Spacer(Modifier.weight(1f))
                } else {
                    Tool(Glyph.Back, t("Back", "Назад")) { stage-- }
                    Spacer(Modifier.weight(1f))
                    repeat(3) { i ->
                        Box(
                            Modifier.padding(3.dp).size(if (stage == i + 1) 23.dp else 7.dp, 7.dp)
                                .clip(CircleShape).background(if (stage == i + 1) colors.accent else colors.sub.copy(.35f)),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Txt(s(R.string.skip), 14, colors.accent, true, Modifier.clickable { finishIntro() }.padding(vertical = 10.dp))
                }
            }
            if (!compact) {
                val tilt by animateFloatAsState(if (stage == 0) 0f else -9f, spring(.82f, 340f), label = "tilt")
                Art(
                    listOf(R.drawable.globe, R.drawable.prism, R.drawable.cinema, R.drawable.pages)[stage],
                    (height * .238f).toInt().coerceIn(120, 236),
                    Modifier.rotate(tilt),
                )
            }
            when (stage) {
                0 -> {
                    Crossfade(lang, animationSpec = tween(180), label = "language") { code ->
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Txt(s(R.string.choose, code), if (compact) 21 else 28, bold = true, center = true)
                            if (!compact) Txt(s(R.string.subtitle, code), 14, colors.sub, mod = Modifier.padding(top = 6.dp), center = true)
                        }
                    }
                    Spacer(Modifier.height(if (compact) 6.dp else 22.dp))
                    LanguageList(Modifier.weight(1f)) {
                        lang = it
                        voice = if (ru) voices[0].key else voices[1].key
                        if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                else -> Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (stage) {
                        1 -> {
                            Txt(t("Start at any word", "Начните с любого слова"), 27, bold = true, center = true)
                            Txt(t("Tap a word to hear the rest of the line.", "Коснитесь слова, чтобы услышать продолжение."), 16, colors.sub, center = true)
                            val demo = remember(lang) { Book("VoxaGlass", listOf(Cell(t("The last train rolls out. The city wakes up.", "Уходит последний поезд. Город просыпается.")))) }
                            Glass(Modifier.fillMaxWidth(), z = 2) {
                                Box(Modifier.padding(20.dp)) { Words(demo.cells.first(), 0, demo) }
                            }
                            if (loading) CircularProgressIndicator(Modifier.size(24.dp), colors.accent)
                            Strip {
                                voicesList.forEach { v ->
                                    Pill(label(v), v.key == voice) {
                                        voice = v.key
                                        auto = false
                                        play(demo)
                                    }
                                }
                            }
                        }
                        2 -> {
                            Txt(t("Choose a theme", "Выберите тему"), 27, bold = true)
                            Themes()
                        }
                        3 -> {
                            Txt(t("Save your takes", "Куда сохранять записи"), 27, bold = true)
                            Txt(t("Choose a folder now or when you export.", "Папку можно выбрать сейчас или при экспорте."), color = colors.sub, center = true)
                            FolderPicker()
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (compact) 6.dp else 14.dp))
            Action(if (stage < 3) s(R.string.onward) else t("Open notebooks", "К блокнотам"), icon = Glyph.Next) {
                if (stage == 3) {
                    finishIntro()
                } else {
                    stop()
                    stage++
                }
            }
        }
    }
}

@Composable
fun Studio.LanguageList(mod: Modifier, choose: (String) -> Unit) {
    val order = remember(system) { listOf(system) + languages.keys.filter { it != system } }
    LazyColumn(
        mod.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        items(order, key = { it }) { code ->
            val selected = code == lang
            Glass(Modifier.fillMaxWidth().semantics { this.selected = selected }, 32, 2, selected, { choose(code) }) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt(languages.getValue(code), 18, if (selected) colors.accent else colors.ink, true, Modifier.weight(1f))
                    if (selected) {
                        IconArt(Glyph.Tick, colors.accent)
                    } else {
                        Txt(
                            when (code) {
                                "pt" -> "BR"
                                "zh" -> "CN"
                                else -> code.uppercase()
                            },
                            12,
                            colors.sub,
                            true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Studio.Themes() {
    if (stage == 4) ThemeStudio()
    val names = listOf(
        t("Obsidian Liquid", "Обсидиан"), t("Crystal Daylight", "Горный хрусталь"),
        t("Deep Aurora", "Северное сияние"), t("OLED Pure", "Чистый чёрный"),
        t("Midnight Emerald", "Ночной изумруд"), t("Smoked Bronze", "Дымчатая бронза"),
        t("Cobalt Slate", "Кобальтовый сланец"), t("Volcanic Velvet", "Вулканический бархат"),
        t("Graphite Studio", "Графит"), t("Warm Alabaster", "Тёплый алебастр"),
        t("Nordic Frost", "Северный иней"), t("Champagne Quartz", "Золотистый кварц"),
    )
    listOf(0, 2, 3, 4, 5, 6, 7, 8, 1, 9, 10, 11).forEach { i ->
        val label = names[i]
        Glass(Modifier.fillMaxWidth(), picked = i == theme, action = {
            theme = i
            optics = Optics()
            persist()
        }) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(28.dp).background(palettes[i].bg, CircleShape)
                        .border(3.dp, palettes[i].accent, CircleShape),
                )
                Txt(label, 16, bold = true, mod = Modifier.weight(1f))
                if (i == theme) IconArt(Glyph.Tick, colors.accent)
            }
        }
    }
}

@Composable
fun Studio.FolderPicker() {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                targetFolder = uri.toString()
                persist()
            }.onFailure(::fail)
        }
    }
    RowAction(
        t("Export folder", "Папка экспорта"),
        targetFolder?.let { Uri.parse(it).lastPathSegment?.substringAfterLast(':') }
            ?: t("Choose", "Выбрать"),
        Glyph.Folder,
    ) { picker.launch(null) }
}

@Composable
fun Studio.Workspace() {
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 760.dp).fillMaxWidth().weight(1f).padding(horizontal = 18.dp)) {
            key(tab) {
                Box(Modifier.fillMaxSize().arrive()) {
                    when (tab) {
                        0 -> LibraryScreen()
                        1 -> Prompter()
                        2 -> CatalogScreen()
                        3 -> Preferences()
                    }
                }
            }
        }
        if (!keyboard && tab != 1 && !zen) Navigation(Modifier)
        if (!keyboard && tab == 1 && book?.cells?.isNotEmpty() == true) {
            Box(Modifier.fillMaxWidth()) { Dock() }
        }
    }
}

@Composable
fun Studio.Navigation(mod: Modifier) {
    val names = listOf(s(R.string.notebooks), s(R.string.prompter), s(R.string.catalog), s(R.string.settings))
    val icons = listOf(Glyph.Books, Glyph.Wave, Glyph.Catalog, Glyph.Tune)
    val tick = LocalHapticFeedback.current
    val rtl = lang == "ar"
    val dp = LocalDensity.current
    val place by animateFloatAsState(tab.toFloat(), spring(.78f, 480f), label = "droplet")
    val mini = active != null && active?.id == book?.id && (playing || loading || word >= 0)
    Column(mod.widthIn(max = 570.dp).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mini) {
            Glass(
                Modifier.fillMaxWidth().pointerInput(Unit) {
                    detectVerticalDragGestures { _, amount -> if (amount < -6) sheet = Sheet.Player }
                },
                28,
                2,
                action = { sheet = Sheet.Player },
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Portrait(currentVoice(), 44)
                    Spacer(Modifier.width(12.dp))
                    Txt(active?.title.orEmpty(), 15, bold = true, mod = Modifier.weight(1f), lines = 1)
                    PlayButton(44)
                }
            }
        }
        Glass(
            Modifier.fillMaxWidth().pointerInput(rtl) {
                detectHorizontalDragGestures { change, _ ->
                    val slot = (change.position.x * 4 / size.width).toInt().coerceIn(0, 3)
                    val page = if (rtl) 3 - slot else slot
                    if (tab != page) {
                        if (haptic) tick.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        tab = page
                    }
                }
            },
            36,
            2,
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(5.dp)) {
                val width = maxWidth / 4
                Box(
                    Modifier.offset { IntOffset((width * place).roundToPx(), 0) }.width(width).height(62.dp).graphicsLayer {
                        val motion = abs(place - tab).coerceIn(0f, 1f)
                        scaleX = 1f + .2f * motion
                        scaleY = 1f - .12f * motion
                    }.clip(CircleShape).background(Brush.verticalGradient(listOf(colors.accent.copy(.27f), colors.accent.copy(.1f))))
                        .border(1.dp, colors.accent.copy(.38f), CircleShape),
                )
                Row(Modifier.fillMaxWidth()) {
                    names.forEachIndexed { i, name ->
                        val color = if (tab == i) colors.accent else colors.sub
                        Column(
                            Modifier.weight(1f).heightIn(min = 62.dp).clip(CircleShape)
                                .semantics { selected = tab == i }.clickable(role = Role.Tab) {
                                    if (haptic) tick.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    tab = i
                                },
                            Arrangement.Center,
                            Alignment.CenterHorizontally,
                        ) {
                            IconArt(icons[i], color)
                            Spacer(Modifier.height(3.dp))
                            val sp = min(12f, (width.value - 6) / (max(5, name.length) * .63f * dp.fontScale))
                            Txt(name, sp.roundToInt().coerceIn(8, 12), color, true, center = true)
                        }
                    }
                }
            }
        }
    }
}
