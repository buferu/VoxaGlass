package app.voxaglass

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import app.voxaglass.core.*
import kotlin.math.roundToInt

@Composable
fun Modifier.arrive(distance: Int = 10): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(.94f, 520f)) }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = distance.dp.toPx() * (1f - progress.value)
    }
}

@Composable
fun Studio.VoiceChoice(key: String, change: (String) -> Unit) {
    val keys = listOf("") + voicesList.map { it.key }
    val names = listOf(t("Default", "Основной")) + voicesList.map(::label)
    ChoiceMenu(t("Voice", "Голос"), names, keys.indexOf(key).coerceAtLeast(0)) { change(keys[it]) }
}

@Composable
fun Studio.VoicePicker() {
    var filter by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(loaded) { syncProfiles() }
    val options = filteredVoices(filter, installedOnly = true)
    Field(filter, t("Find a voice", "Найти голос"), search = true) { filter = it }
    RowAction(t("Detect RU / EN", "Язык по фразе"), if (auto) t("On", "Вкл.") else t("Off", "Выкл.")) {
        chooseVoice(if (auto) currentVoice() else null, returnToPlayer)
        dismissPanel()
    }
    VoiceTools(options.size, installedOnly = true)
    if (options.isEmpty()) Txt(t("No matches", "Ничего не найдено"), color = colors.sub)
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(options, key = { it.key }) { v ->
            VoiceRow(v, Modifier.animateItem(), picker = true)
        }
    }
}

@Composable
fun Studio.ReadingControls(b: Book) {
    var position by remember(index) { mutableFloatStateOf(index.toFloat()) }
    if (b.cells.size > 1) {
        Txt(t("Go to cell", "Перейти к ячейке") + "   " + (position.roundToInt() + 1) + " / " + b.cells.size)
        PrecisionSettingControl(
            position,
            { position = it },
            whole = true,
            offset = 1,
            valueRange = 0f..b.cells.lastIndex.toFloat(),
            onValueChangeFinished = {
                play(b, position.roundToInt())
                sheet = Sheet.None
            },
        )
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Txt(t("Text size", "Размер текста") + "   " + size, mod = Modifier.weight(1f))
        var exactSize by remember { mutableStateOf(false) }
        Tool(Glyph.Edit, t("Text size", "Размер текста")) { exactSize = true }
        if (exactSize) {
            NumberEntry(size.toFloat(), 16f..48f, false, { exactSize = false }) {
                size = it
                persist()
            }
        }
        for (delta in listOf(-2, 2)) {
            Pill(if (delta > 0) "A+" else "A−") {
                size = (size + delta).coerceIn(16f, 48f)
                persist()
            }
        }
    }
    RowAction(t("Focus", "Без панелей"), icon = Glyph.Expand) {
        zen = true
        sheet = Sheet.None
    }
}

fun Studio.startSelection(b: Book, at: Int = index) {
    if (b.cells.isEmpty()) return
    stop()
    selection = setOf(b.cells[at.coerceIn(b.cells.indices)].id)
}

@Composable
fun Studio.SelectableCell(c: Cell, i: Int) {
    val checked = c.id in selection
    Glass(Modifier.fillMaxWidth().semantics { selected = checked }, picked = checked, action = {
        selection = if (checked) selection - c.id else selection + c.id
    }) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconArt(if (checked) Glyph.Tick else Glyph.Add, if (checked) colors.accent else colors.sub)
            Column(Modifier.weight(1f)) {
                if (c.heading.isNotBlank()) Txt(c.heading, 14, colors.accent, true)
                Txt(c.text, 18, lines = 3)
                Spacer(Modifier.height(6.dp))
                Txt("#" + (i + 1) + "   ·   " + c.speed.rate() + "   ·   " + c.before + " / " + c.pause + t(" ms", " мс"), 13, colors.sub)
            }
        }
    }
}

@Composable
fun Studio.Milliseconds(label: String, value: Int, onValue: (Int) -> Unit) {
    var raw by rememberSaveable { mutableStateOf(value.toString()) }
    fun set(ms: Int) {
        val safe = ms.coerceIn(0, 60000)
        raw = safe.toString()
        onValue(safe)
    }
    Txt(label + t(" · ms", " · мс"), 15, bold = true)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("−50") { set(value - 50) }
        Field(raw, "0", Modifier.weight(1f), numeric = true) { input ->
            if (input.length <= 5 && input.all { it in '0'..'9' }) {
                val n = input.toIntOrNull() ?: 0
                if (n <= 60000) {
                    raw = input
                    onValue(n)
                }
            }
        }
        Pill("+50") { set(value + 50) }
    }
    // The first half covers short speech pauses, the second reaches one minute.
    PrecisionSettingControl(
        value.toFloat(),
        { set(it.roundToInt()) },
        valueRange = 0f..60000f,
        whole = true,
        default = if (label.endsWith("after", true) || label.endsWith("после", true)) 350f else 0f,
    )
    ActionGroup { for (ms in listOf(0, 250, 500, 1000, 2000, 5000)) Pill(ms.toString(), value == ms, compact = true) { set(ms) } }
}

@Composable
fun Studio.BatchEditor(b: Book) {
    val base = b.cells.firstOrNull { it.id in selection } ?: return
    var fields by rememberSaveable { mutableIntStateOf(0) }
    var before by rememberSaveable { mutableIntStateOf(base.before) }
    var after by rememberSaveable { mutableIntStateOf(base.pause) }
    var actor by rememberSaveable { mutableStateOf(base.voice) }
    var rate by rememberSaveable { mutableFloatStateOf(base.speed) }
    var pitch by rememberSaveable { mutableFloatStateOf(base.pitch) }
    var gain by rememberSaveable { mutableFloatStateOf(base.gain) }
    var mute by rememberSaveable { mutableStateOf(base.muted) }
    var collapse by rememberSaveable { mutableStateOf(base.collapsed) }
    var body by rememberSaveable { mutableStateOf("") }
    var searchText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf(base.note) }
    var heading by rememberSaveable { mutableStateOf(base.heading) }

    fun enabled(bit: Int) = (fields and (1 shl bit)) != 0

    @Composable fun Property(bit: Int, title: String, options: @Composable () -> Unit) {
        val on = enabled(bit)
        RowAction(title, if (on) "✓" else "+") { fields = fields xor (1 shl bit) }
        if (on) Column(Modifier.fillMaxWidth().arrive(), verticalArrangement = Arrangement.spacedBy(8.dp)) { options() }
    }
    Txt(t("Only enabled fields will change.", "Изменятся только отмеченные параметры."), 14, colors.sub)
    @Composable fun ApplyChanges() {
        Action(t("Apply", "Применить") + " · " + selection.size) {
            if (fields == 0) {
                message = t("Pick a field", "Выберите параметр")
                return@Action
            }
            val patch = CellChanges(
                heading = heading.takeIf { enabled(10) },
                before = before.takeIf { enabled(0) }, after = after.takeIf { enabled(1) },
                voice = actor.takeIf { enabled(2) }, speed = rate.takeIf { enabled(3) },
                pitch = pitch.takeIf { enabled(4) }, gain = gain.takeIf { enabled(5) },
                muted = mute.takeIf { enabled(6) }, collapsed = collapse.takeIf { enabled(7) },
                note = note.takeIf { enabled(8) }, text = body.takeIf { enabled(9) && searchText.isEmpty() },
                find = if (enabled(9)) searchText else "", replacement = body,
            )
            runCatching { b.updateCells(selection, patch) }
                .onSuccess { edit(it.cells) }
                .onFailure { message = t("Check the text and selected cells.", "Проверьте текст и выбранные ячейки.") }
        }
    }
    Property(0, t("Pause before", "Пауза до")) { Milliseconds(t("Before", "До"), before) { before = it } }
    Property(1, t("Pause after", "Пауза после")) { Milliseconds(t("After", "После"), after) { after = it } }
    Property(2, t("Voice", "Голос")) {
        VoiceChoice(actor) { actor = it }
    }
    Property(3, t("Speed", "Скорость") + "   " + rate.rate()) {
        PrecisionSettingControl(rate, { rate = it }, valueRange = .1f..5f, default = 1f)
    }
    Property(4, t("Pitch", "Высота тона") + "   " + pitch) {
        PrecisionSettingControl(pitch, { pitch = it }, valueRange = -12f..12f)
    }
    Property(5, t("Gain", "Усиление") + "   " + gain) {
        PrecisionSettingControl(gain, { gain = it }, valueRange = -24f..12f)
    }
    Property(6, t("Mute", "Без звука")) { ToggleValue(mute) { mute = it } }
    Property(7, t("Collapse", "Свернуть")) { ToggleValue(collapse) { collapse = it } }
    Property(10, t("Heading", "Заголовок")) {
        Field(heading, t("Heading", "Заголовок")) { heading = it.take(240) }
    }
    Property(8, t("Direction", "Заметка")) { Field(note, t("Silent note", "Заметка для себя")) { note = it } }
    Property(9, t("Text", "Текст")) {
        Field(searchText, t("Find a phrase", "Найти фразу")) { searchText = it }
        if (searchText.isEmpty()) Txt(t("Replace the entire text of every selected cell.", "Весь текст каждой выбранной ячейки будет заменён."), 14, colors.danger)
        Field(body, t("Replace with", "Новый текст"), multi = true) { body = it }
    }
    ApplyChanges()
}

@Composable
private fun Studio.ToggleValue(value: Boolean, change: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Pill(t("Yes", "Да"), value) { change(true) }
        Pill(t("No", "Нет"), !value) { change(false) }
    }
}
