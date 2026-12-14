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
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester

fun Float.rate() = String.format(Locale.US, "%.2f×", this)

@Composable
fun Studio.Words(c: Cell, i: Int, b: Book? = book, small: Boolean = false) {
    val tokens = remember(c.text) { c.words }
    val hot = if (index == i && active?.id == b?.id) word else -1
    val token = tokens.getOrNull(hot)
    val color = colors
    var layout by remember(c.text) { mutableStateOf<TextLayoutResult?>(null) }
    val measuring = layout
    val box = if (token != null && measuring != null && token.end <= measuring.layoutInput.text.length) {
        val begin = measuring.getBoundingBox(token.start)
        val end = measuring.getBoundingBox(token.end - 1)
        if (begin.top == end.top) Rect(min(begin.left, end.left), begin.top, max(begin.right, end.right), end.bottom)
        else null
    } else null
    val bounds by animateRectAsState(box ?: Rect.Zero, if (box == null) snap() else spring(.90f, 600f), label = "word")
    val sp = if (small) 18 else size
    val text = buildAnnotatedString {
        append(c.text)
        if (token != null) addStyle(SpanStyle(color = color.speaking), token.start, token.end)
    }
    val feedback = LocalHapticFeedback.current
    fun select(at: Offset, long: Boolean) {
        val l = layout ?: return
        val offset = l.getOffsetForPosition(at)
        val n = tokens.indexOfFirst { offset <= it.end }.let { if (it < 0) tokens.lastIndex else it }
        if (n < 0 || c.muted) return
        if (haptic) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (long && stage == 4 && !small) {
            selected = i
            selectedWord = n
            sheet = Sheet.Word
        } else play(b, i, n)
    }
    val follow = remember { BringIntoViewRequester() }
    val reserve = with(LocalDensity.current) { 108.dp.toPx() }
    LaunchedEffect(box?.top) {
        if (box != null && !small && stage == 4) follow.bringIntoView(box.copy(bottom = box.bottom + reserve))
    }
    Text(text, Modifier.fillMaxWidth().bringIntoViewRequester(follow).drawBehind {
        if (box != null && bounds.width > 0) drawRoundRect(color.speaking.copy(.15f),
            Offset(bounds.left - 3.dp.toPx(), bounds.top), Size(bounds.width + 6.dp.toPx(), bounds.height), CornerRadius(10.dp.toPx()))
    }.pointerInput(c, b, i, small) {
        detectTapGestures(onLongPress = { select(it, true) }, onTap = { select(it, false) })
    }.semantics { onClick(t("Play from here", "Читать отсюда")) { play(b, i); true } },
        color = if (c.muted) colors.sub else colors.ink, fontFamily = faces[font],
        fontSize = sp.sp, lineHeight = (sp * line).sp, letterSpacing = (-.012f * sp).sp,
        maxLines = if (c.collapsed) 1 else if (small) 4 else Int.MAX_VALUE,
        style = TextStyle(textDirection = TextDirection.Content),
        overflow = TextOverflow.Ellipsis, onTextLayout = { layout = it })
}

@Composable
fun Studio.Prompter() {
    val b = book
    if (b == null) {
        Column {
            Tool(Glyph.Back, s(R.string.notebooks)) { tab = 0 }
            EmptyLibrary()
        }
        return
    }
    val state = rememberLazyListState()
    LaunchedEffect(index, active?.id) {
        if (active?.id == b.id && word >= 0) {
            val item = state.layoutInfo.visibleItemsInfo.find { it.index == index }
            if (item == null || item.offset > state.layoutInfo.viewportEndOffset * .65f || item.offset < -50) {
                state.animateScrollToItem(index)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (!zen && !playing) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                Tool(Glyph.Back, s(R.string.notebooks)) { tab = 0 }
                Txt(b.title, 19, bold = true, mod = Modifier.weight(1f).clickable { sheet = Sheet.Details }, lines = 1)
                Tool(Glyph.Send, t("Export", "Экспорт"), colors.accent) { sheet = Sheet.Export }
                Tool(Glyph.More, t("Tools", "Инструменты")) { sheet = Sheet.Tools }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Pill(s(R.string.text), b.continuous) { save(b.copy(continuous = true)) }
                Pill(s(R.string.cells), !b.continuous) { save(b.copy(continuous = false)) }
                Spacer(Modifier.weight(1f))
                Tool(Glyph.Expand, t("Focus", "Без панелей")) { zen = true }
            }
        }
        val railWidth = 114.dp
        val motion by animateDpAsState(if (rail) railWidth else 0.dp,
            spring(Spring.DampingRatioNoBouncy, 340f), label = "rail")
        // A direction change can carry spring velocity beyond a layout bound.
        val inset = motion.coerceIn(0.dp, railWidth)
        LazyColumn(Modifier.fillMaxSize().padding(start = if (left) inset else 0.dp, end = if (left) 0.dp else inset)
            .graphicsLayer { scaleX = if (mirror) -1f else 1f }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var two = false
                    var zoom = 1f
                    val original = this@Prompter.size
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.count { it.pressed } >= 2) {
                            two = true
                            zoom *= e.calculateZoom()
                            this@Prompter.size = (original * zoom).roundToInt().coerceIn(16, 48)
                            e.changes.forEach { it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                    if (two && abs(zoom - 1f) < .035f) toggle()
                    if (two) persist()
                }
            }, state, contentPadding = PaddingValues(top = 8.dp, bottom = 135.dp),
            verticalArrangement = Arrangement.spacedBy(if (zen || b.continuous) 22.dp else 14.dp)) {
            itemsIndexed(b.cells, key = { _, c -> c.id }) { i, c ->
                if (b.continuous || zen || rail) Words(c, i, b)
                else {
                    val live = active?.id == b.id && index == i && word >= 0
                    var drag by remember { mutableFloatStateOf(0f) }
                    Glass(Modifier.fillMaxWidth().animateItem().graphicsLayer { translationX = drag }
                        .pointerInput(b.id, c.id, i) {
                            detectHorizontalDragGestures(onDragEnd = {
                                if (drag > 65.dp.toPx()) play(book, i, single = true)
                                if (drag < -65.dp.toPx()) { selected = i; sheet = Sheet.Edit }
                                drag = 0f
                            }, onDragCancel = { drag = 0f }) { _, delta -> drag += delta }
                        }, picked = live) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt((i + 1).toString().padStart(2, '0'), 14, colors.accent, true)
                                Tool(Glyph.Play, t("Play cell", "Читать ячейку"), colors.accent) { play(b, i, single = true) }
                                val v = voicesList.find { it.key == c.voice.ifEmpty { b.voice.ifEmpty { voice } } }
                                Txt((v?.let(::label) ?: "") + if (c.speed != 1f) " · " + c.speed.rate() else "",
                                    13, colors.sub, mod = Modifier.weight(1f), lines = 1)
                                if (b.cells.size > 1) {
                                    var dy by remember { mutableFloatStateOf(0f) }
                                    Box(Modifier.size(48.dp).semantics {
                                        contentDescription = t("Move cell", "Переместить ячейку")
                                        customActions = listOfNotNull(
                                            if (i > 0) CustomAccessibilityAction(t("Move up", "Выше")) {
                                                edit(b.cells.toMutableList().apply { add(i - 1, removeAt(i)) }); true
                                            } else null,
                                            if (i < b.cells.lastIndex) CustomAccessibilityAction(t("Move down", "Ниже")) {
                                                edit(b.cells.toMutableList().apply { add(i + 1, removeAt(i)) }); true
                                            } else null,
                                        )
                                    }.pointerInput(b) {
                                        detectVerticalDragGestures(onDragStart = { dy = 0f }, onDragEnd = {
                                            val next = (i + (dy / 110.dp.toPx()).roundToInt()).coerceIn(b.cells.indices)
                                            if (next != i) edit(b.cells.toMutableList().apply { add(next, removeAt(i)) })
                                        }) { change, amount -> change.consume(); dy += amount }
                                    }, Alignment.Center) { IconArt(Glyph.Grip, colors.sub, 18) }
                                }
                                Tool(Glyph.Edit, t("Edit cell", "Изменить ячейку")) { selected = i; sheet = Sheet.Edit }
                            }
                            if (c.note.isNotEmpty()) Text(c.note, color = colors.sub, fontStyle = FontStyle.Italic,
                                style = TextStyle(textDirection = TextDirection.Content),
                                fontFamily = manrope, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                            Words(c, i, b)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Txt(if (c.muted) t("Muted", "Без звука") else t("Pause", "Пауза") + "  " + c.pause + t(" ms", " мс"),
                                    12, colors.sub, mod = Modifier.weight(1f))
                                Tool(Glyph.Add, t("Insert cell", "Вставить ячейку")) { selected = i + 1; draft = ""; sheet = Sheet.Add }
                            }
                        }
                    }
                }
            }
            item { Pill(t("Add cell", "Добавить ячейку"), mod = Modifier.fillMaxWidth()) { selected = b.cells.size; sheet = Sheet.Add } }
        }
    }
}

@Composable
fun Studio.PlayButton(diameter: Int = 58) {
    val title = if (loading) t("Stop", "Остановить") else if (playing) t("Pause", "Пауза") else t("Play", "Читать")
    Box(Modifier.size(max(48, diameter).dp).clip(CircleShape).background(colors.accent)
        .clickable(role = Role.Button) { toggle() }.semantics { contentDescription = title }, Alignment.Center) {
        if (loading) CircularProgressIndicator(Modifier.size(26.dp), color = colors.onAccent, strokeWidth = 2.dp)
        else IconArt(if (playing && active?.id == book?.id) Glyph.Pause else Glyph.Play, colors.onAccent, diameter / 2)
    }
}

@Composable
fun Studio.Speed() {
    var amount by remember { mutableFloatStateOf(0f) }
    val tick = LocalHapticFeedback.current
    Txt(speed.rate(), 15, colors.accent, true, Modifier.heightIn(min = 48.dp)
        .pointerInput(Unit) {
            detectHorizontalDragGestures(onDragEnd = { changeSpeed(speed) }, onDragStart = { amount = 0f }) { change, x ->
                change.consume()
                amount += x
                if (abs(amount) > 8.dp.toPx()) {
                    changeSpeed((speed * 20).roundToInt() / 20f + .05f * sign(amount), false)
                    if (haptic) tick.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    amount = 0f
                }
            }
        }.clickable { sheet = Sheet.Speed }.padding(horizontal = 6.dp, vertical = 14.dp))
}

@Composable
fun BoxScope.Dock() {
    val vm = LocalStudio.current
    with(vm) {
        val b = book ?: return
        if (!zen) {
            val side = if (left) Alignment.CenterStart else Alignment.CenterEnd
            if (!rail) Box(Modifier.align(side).systemGestureExclusion().size(48.dp, 76.dp)
                .semantics { contentDescription = t("Quick controls", "Быстрые настройки") }
                .clickable { rail = !rail }.pointerInput(Unit) { detectHorizontalDragGestures { _, _ -> rail = true } }, side) {
                Box(Modifier.size(6.dp, 76.dp).background(colors.accent.copy(.62f), CircleShape))
            }
            if (rail) Glass(Modifier.align(side).padding(10.dp).width(114.dp), 32, 3) {
                Column(Modifier.padding(9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Tool(Glyph.Close, t("Close", "Закрыть")) { rail = false }
                    Speed()
                    LiquidSlider(speed, { changeSpeed((it * 20).roundToInt() / 20f, false) }, valueRange = .1f..5f, onValueChangeFinished = { changeSpeed(speed) })
                    if (b.cells.size > 1) {
                        Txt(cellCount(index + 1, ru), 12, colors.sub)
                        LiquidSlider(index.toFloat(), { index = it.roundToInt() }, valueRange = 0f..b.cells.lastIndex.toFloat(),
                            onValueChangeFinished = { play(b, index) })
                    }
                    Row {
                        listOf(-2, 2).forEach { n ->
                            Txt(if (n < 0) "A−" else "A+", 18, bold = true, mod = Modifier.weight(1f)
                                .clickable { size = (size + n).coerceIn(16, 48); persist() }.padding(vertical = 14.dp), center = true)
                        }
                    }
                    Tool(Glyph.Expand, t("Focus", "Без панелей")) { zen = true; rail = false }
                }
            }
        }
        Glass(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).widthIn(max = 510.dp)
            .pointerInput(Unit) { detectVerticalDragGestures { _, y -> if (y < -8f) sheet = Sheet.Player } }, 36, 2) {
            if (zen) Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayButton(48)
                Tool(Glyph.Close, t("Show controls", "Показать панели")) { zen = false }
            } else Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    val art = voicesList.find { it.key == voice }?.art ?: R.drawable.globe
                    Art(art, 48, Modifier.clip(CircleShape).clickable { sheet = Sheet.Voice }.semantics { contentDescription = t("Voice", "Голос") })
                    Tool(Glyph.Prev, t("Previous", "Назад")) { if (index > 0) play(b, index - 1) else seek(0) }
                    PlayButton()
                    Tool(Glyph.Skip, t("Next", "Дальше")) { if (index < b.cells.lastIndex) play(b, index + 1) else seek(time + 5000) }
                    Speed()
                    Tool(Glyph.Wave, t("Player", "Плеер"), colors.accent) { sheet = Sheet.Player }
                }
            }
        }
    }
}
