package app.voxaglass

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.geometry.Rect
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
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.*

fun Float.rate() = String.format(Locale.US, "%.2f×", this)

@Composable
fun Studio.Words(c: Cell, i: Int, b: Book? = book, small: Boolean = false) {
    val tokens = remember(c.text) { c.words }
    val hot = if (!readingHeading && index == i && active?.id == b?.id) word else -1
    val token = tokens.getOrNull(hot)
    val color = colors
    var layout by remember(c.text) { mutableStateOf<TextLayoutResult?>(null) }
    val measuring = layout
    val box = if (token != null && measuring != null && token.end <= measuring.layoutInput.text.length) {
        val begin = measuring.getBoundingBox(token.start)
        val end = measuring.getBoundingBox(token.end - 1)
        if (begin.top == end.top) {
            Rect(min(begin.left, end.left), begin.top, max(begin.right, end.right), end.bottom)
        } else {
            null
        }
    } else {
        null
    }
    val bounds by animateRectAsState(box ?: Rect.Zero, if (box == null || reduced) snap() else spring(.90f, 600f), label = "word")
    val sp = if (small) 18f else size
    val text = buildAnnotatedString {
        append(c.text)
        val query = cellQuery.trim()
        if (!small && query.isNotEmpty()) {
            var offset = c.text.indexOf(query, ignoreCase = true)
            while (offset >= 0) {
                addStyle(SpanStyle(background = color.accent.copy(.27f)), offset, offset + query.length)
                offset = c.text.indexOf(query, offset + query.length, true)
            }
        }
        if (token != null) addStyle(SpanStyle(color = color.speaking), token.start, token.end)
    }
    val feedback = LocalHapticFeedback.current
    fun select(at: Offset, long: Boolean) {
        val l = layout ?: return
        val offset = l.getOffsetForPosition(at)
        val n = tokens.indexOfFirst { offset <= it.end }.let { if (it < 0) tokens.lastIndex else it }
        if (n < 0 || c.muted || (!long && !clickToPlay && stage == 4 && !small)) return
        if (haptic) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (long && stage == 4 && !small) {
            selected = i
            selectedWord = n
            sheet = Sheet.Word
        } else {
            play(b, i, n)
        }
    }
    val follow = remember { BringIntoViewRequester() }
    val reserve = with(LocalDensity.current) { 108.dp.toPx() }
    LaunchedEffect(box?.top) {
        if (box != null && !small && stage == 4) follow.bringIntoView(box.copy(bottom = box.bottom + reserve))
    }
    Text(
        text,
        Modifier.fillMaxWidth().bringIntoViewRequester(follow).drawBehind {
            if (box != null && bounds.width > 0) {
                drawRoundRect(
                    color.speaking.copy(.15f),
                    Offset(bounds.left - 3.dp.toPx(), bounds.top),
                    Size(bounds.width + 6.dp.toPx(), bounds.height),
                    CornerRadius(10.dp.toPx()),
                )
            }
        }.pointerInput(c, b, i, small, clickToPlay) {
            detectTapGestures(onLongPress = { select(it, true) }, onTap = { select(it, false) })
        }.semantics {
            if (clickToPlay || small || stage != 4) {
                onClick(t("Play from here", "Читать отсюда")) {
                    play(b, i)
                    true
                }
            }
        },
        color = if (c.muted) colors.sub else colors.ink, fontFamily = faces[font],
        fontSize = sp.sp, lineHeight = (sp * line).sp, letterSpacing = (-.012f * sp).sp,
        maxLines = if (c.collapsed) {
            1
        } else if (small) {
            4
        } else {
            Int.MAX_VALUE
        },
        style = TextStyle(textDirection = TextDirection.Content),
        overflow = TextOverflow.Ellipsis, onTextLayout = { layout = it },
    )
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
    if (finding) {
        Column(Modifier.fillMaxSize()) { CellSearch(b) }
        return
    }
    LaunchedEffect(jumpTo) {
        if (jumpTo in b.cells.indices) {
            state.scrollToItem(jumpTo)
            jumpTo = -1
        }
    }
    LaunchedEffect(index, active?.id) {
        if (active?.id == b.id && word >= 0) {
            val item = state.layoutInfo.visibleItemsInfo.find { it.index == index }
            if (item == null || item.offset > state.layoutInfo.viewportEndOffset * .65f || item.offset < -50) {
                if (reduced) state.scrollToItem(index) else state.animateScrollToItem(index)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (selection.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tool(Glyph.Close, t("Cancel", "Отмена")) { selection = emptySet() }
                Txt("${selection.size} / ${b.cells.size}", 18, bold = true, mod = Modifier.weight(1f))
                Pill(t("Select all", "Выбрать все"), selection.size == b.cells.size) {
                    selection = b.cells.map { it.id }.toSet()
                }
            }
        } else if (!zen && !playing) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                Tool(Glyph.Back, s(R.string.notebooks)) { tab = 0 }
                Portrait(currentVoice(b), 32, Modifier.clip(CircleShape).clickable { openVoices(false) })
                Spacer(Modifier.width(8.dp))
                Txt(b.title, 19, bold = true, mod = Modifier.weight(1f).clickable { sheet = Sheet.Details }, lines = 1)
                Pill("*?", compact = true, mod = Modifier.semantics { contentDescription = t("Symbols", "Знаки") }) {
                    globalPanel = false
                    symbolsOpen = true
                }
                if (b.cells.isNotEmpty()) Tool(Glyph.Send, t("Export", "Экспорт"), colors.accent) { sheet = Sheet.Export }
                Tool(Glyph.More, t("Tools", "Инструменты")) { sheet = Sheet.Tools }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (b.cells.isEmpty()) return@Row
                Pill(s(R.string.text), b.continuous) { save(b.copy(continuous = true)) }
                Pill(s(R.string.cells), !b.continuous) { save(b.copy(continuous = false)) }
                Spacer(Modifier.weight(1f))
                Tool(Glyph.Search, t("Search cells", "Поиск по ячейкам")) { finding = true }
                Tool(Glyph.Select, t("Select cells", "Выбрать ячейки")) { startSelection(b) }
                Tool(Glyph.Expand, t("Focus", "Без панелей")) { zen = true }
            }
        }
        if (cellQuery.isNotBlank() && selection.isEmpty() && !zen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(cellQuery, 14, colors.accent, mod = Modifier.weight(1f).clickable { finding = true }, lines = 1)
                Tool(Glyph.Close, t("Clear match", "Убрать подсветку")) { cellQuery = "" }
            }
        }
        if (b.cells.isEmpty()) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Art(R.drawable.pages, 138)
                Txt(t("Start a new script", "Первая реплика"), 24, bold = true)
                Spacer(Modifier.height(18.dp))
                Action(t("Add cell", "Добавить ячейку"), icon = Glyph.Add) {
                    selected = 0
                    sheet = Sheet.Add
                }
            }
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = if (mirror && selection.isEmpty()) -1f else 1f }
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
                                this@Prompter.size = (original * zoom).coerceIn(16f, 48f)
                                e.changes.forEach { it.consume() }
                            }
                        } while (e.changes.any { it.pressed })
                        if (two && selection.isEmpty() && abs(zoom - 1f) < .035f) toggle()
                        if (two) persist()
                    }
                },
            state,
            contentPadding = PaddingValues(top = 8.dp, bottom = 135.dp),
            verticalArrangement = Arrangement.spacedBy(if (zen || b.continuous) 22.dp else 14.dp),
        ) {
            itemsIndexed(b.cells, key = { _, c -> c.id }) { i, c ->
                if (selection.isNotEmpty()) {
                    SelectableCell(c, i)
                } else if (b.continuous || zen) {
                    Column {
                        if (c.heading.isNotBlank()) MarkedLine(c.heading, true)
                        Words(c, i, b)
                    }
                } else {
                    val live = active?.id == b.id && index == i && word >= 0
                    var drag by remember { mutableFloatStateOf(0f) }
                    Glass(
                        Modifier.fillMaxWidth().animateItem().graphicsLayer { translationX = drag }
                            .pointerInput(b.id, c.id, i) {
                                detectHorizontalDragGestures(onDragEnd = {
                                    if (drag > 65.dp.toPx()) play(book, i, single = true)
                                    if (drag < -65.dp.toPx()) {
                                        selected = i
                                        sheet = Sheet.Edit
                                    }
                                    drag = 0f
                                }, onDragCancel = { drag = 0f }) { _, delta -> drag += delta }
                            }.pointerInput(c, b, i, clickToPlay) {
                                if (clickToPlay && !c.muted) detectTapGestures { play(b, i, single = true) }
                            },
                        picked = live,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt(
                                    (i + 1).toString().padStart(2, '0'),
                                    14,
                                    colors.accent,
                                    true,
                                    Modifier.clickable { startSelection(b, i) }.padding(vertical = 12.dp),
                                )
                                Tool(Glyph.Play, t("Play cell", "Читать ячейку"), colors.accent) { play(b, i, single = true) }
                                val role = c.voice.ifEmpty { voiceFor(c.text, b.voice.ifEmpty { voice }, auto) }
                                val v = collection.find { it.key == role }
                                Txt(
                                    (v?.let(::label) ?: "") + if (c.speed != 1f) " · " + c.speed.rate() else "",
                                    13,
                                    colors.sub,
                                    mod = Modifier.weight(1f),
                                    lines = 1,
                                )
                                if (b.cells.size > 1) {
                                    var dy by remember { mutableFloatStateOf(0f) }
                                    Box(
                                        Modifier.size(48.dp).semantics {
                                            contentDescription = t("Move cell", "Переместить ячейку")
                                            customActions = listOfNotNull(
                                                if (i > 0) {
                                                    CustomAccessibilityAction(t("Move up", "Выше")) {
                                                        edit(b.cells.toMutableList().apply { add(i - 1, removeAt(i)) })
                                                        true
                                                    }
                                                } else {
                                                    null
                                                },
                                                if (i < b.cells.lastIndex) {
                                                    CustomAccessibilityAction(t("Move down", "Ниже")) {
                                                        edit(b.cells.toMutableList().apply { add(i + 1, removeAt(i)) })
                                                        true
                                                    }
                                                } else {
                                                    null
                                                },
                                            )
                                        }.pointerInput(b) {
                                            detectVerticalDragGestures(onDragStart = { dy = 0f }, onDragEnd = {
                                                val next = (i + (dy / 110.dp.toPx()).roundToInt()).coerceIn(b.cells.indices)
                                                if (next != i) edit(b.cells.toMutableList().apply { add(next, removeAt(i)) })
                                            }) { change, amount ->
                                                change.consume()
                                                dy += amount
                                            }
                                        },
                                        Alignment.Center,
                                    ) { IconArt(Glyph.Grip, colors.sub, 18) }
                                }
                                Tool(Glyph.Edit, t("Edit cell", "Изменить ячейку")) {
                                    selected = i
                                    sheet = Sheet.Edit
                                }
                            }
                            if (c.heading.isNotBlank()) MarkedLine(c.heading, true)
                            if (c.note.isNotEmpty()) {
                                Text(
                                    c.note,
                                    color = colors.sub,
                                    fontStyle = FontStyle.Italic,
                                    style = TextStyle(textDirection = TextDirection.Content),
                                    fontFamily = manrope,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                            Words(c, i, b)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Txt(
                                    if (c.muted) t("Muted", "Без звука") else t("Pause", "Пауза") + "  " + c.pause + t(" ms", " мс"),
                                    12,
                                    colors.sub,
                                    mod = Modifier.weight(1f),
                                )
                                Tool(Glyph.Add, t("Insert cell", "Вставить ячейку")) {
                                    selected = i + 1
                                    draft = ""
                                    sheet = Sheet.Add
                                }
                            }
                        }
                    }
                }
            }
            if (selection.isEmpty()) {
                item {
                    Pill(t("Add cell", "Добавить ячейку"), mod = Modifier.fillMaxWidth()) {
                        selected = b.cells.size
                        sheet = Sheet.Add
                    }
                }
            }
        }
    }
}

@Composable
fun Studio.PlayButton(diameter: Int = 58) {
    val title = if (loading) {
        t("Preparing", "Подготовка")
    } else if (playing) {
        t("Pause", "Пауза")
    } else {
        t("Play", "Читать")
    }
    Box(
        Modifier.size(max(48, diameter).dp).clip(CircleShape).background(colors.accent)
            .clickable(enabled = !loading, role = Role.Button) { toggle() }.semantics { contentDescription = title },
        Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(26.dp), color = colors.onAccent, strokeWidth = 2.dp)
        } else {
            IconArt(if (playing && active?.id == book?.id) Glyph.Pause else Glyph.Play, colors.onAccent, diameter / 2)
        }
    }
}

@Composable
fun Studio.Speed() {
    var amount by remember { mutableFloatStateOf(0f) }
    val tick = LocalHapticFeedback.current
    Txt(
        speed.rate(),
        15,
        colors.accent,
        true,
        Modifier.heightIn(min = 48.dp)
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
            }.clickable { sheet = Sheet.Speed }.padding(horizontal = 6.dp, vertical = 14.dp),
    )
}

@Composable
fun BoxScope.Dock() {
    val vm = LocalStudio.current
    with(vm) {
        val b = book ?: return
        Glass(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).widthIn(max = 510.dp)
                .pointerInput(Unit) { detectVerticalDragGestures { _, y -> if (y < -8f && selection.isEmpty()) sheet = Sheet.Player } },
            36,
            2,
        ) {
            if (selection.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tool(Glyph.Trash, t("Delete selected", "Удалить выбранные"), colors.danger) { requestCellDeletion(selection) }
                    Action(t("Edit selected", "Изменить выбранные") + " · " + selection.size, mod = Modifier.weight(1f)) {
                        sheet = Sheet.Batch
                    }
                }
            } else if (zen) {
                Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayButton(48)
                    Tool(Glyph.Close, t("Show controls", "Показать панели")) { zen = false }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        Portrait(currentVoice(b), 48, Modifier.clip(CircleShape).clickable { openVoices(true) }.semantics { contentDescription = t("Voice", "Голос") })
                        Tool(Glyph.Prev, if (pace.shadow) t("Repeat phrase", "Повторить фразу") else t("Previous", "Назад")) {
                            if (pace.shadow) {
                                repeatPhrase()
                            } else if (index > 0) {
                                play(b, index - 1)
                            } else {
                                seek(0)
                            }
                        }
                        PlayButton()
                        Tool(Glyph.Skip, t("Next", "Дальше")) { if (index < b.cells.lastIndex) play(b, index + 1) else seek(time + 5000) }
                        Speed()
                        Tool(Glyph.Wave, t("Player", "Плеер"), colors.accent) { sheet = Sheet.Player }
                    }
                }
            }
        }
    }
}
