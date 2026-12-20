package app.voxaglass

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.voxaglass.core.*
import kotlinx.coroutines.*

@Composable
fun Studio.CharacterEditor(v: Voice) {
    val d = organizer.data
    val f = folder()
    val key = v.key
    var local by remember { mutableStateOf(f != null) }
    var draft by remember(local) { mutableStateOf(if (local) card(key) else d.characters[key] ?: CharacterCard()) }
    var chosen by remember { mutableStateOf(d.folders.filter { key in it.members }.map { it.id }.toSet()) }
    var favorite by remember(d.favorites) { mutableStateOf(key in d.favorites) }
    var picture by remember(local) { mutableStateOf<Bitmap?>(null) }
    var zoom by remember(picture) { mutableFloatStateOf(1f) }
    var x by remember(picture) { mutableFloatStateOf(.5f) }
    var y by remember(picture) { mutableFloatStateOf(.5f) }
    var gallery by remember { mutableStateOf(false) }
    var seed by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val delivery = draft.delivery
    val previewId = remember { newId() }
    fun close() {
        if (active?.id == previewId) stop()
        editingVoice = null
    }
    fun work(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = false
        scope.launch {
            try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = true
            } finally {
                busy = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) work { picture = withContext(Dispatchers.IO) { artwork(app, uri) } }
    }
    fun saveCard() {
        work {
            val art = picture?.let { bitmap -> withContext(Dispatchers.IO) { saveArtwork(app, crop(bitmap, x, y, zoom)) } } ?: draft.art
            val edited = draft.copy(art = art)
            val state = organizer.data
            val folders = state.folders.map { row ->
                val next = row.membership(key, row.id in chosen)
                if (local && row.id == f?.id && key in next.members) next.copy(cards = next.cards + (key to edited)) else next
            }
            organizer.save(
                state.copy(
                    folders = folders,
                    characters = if (local) state.characters else state.characters + (key to edited),
                    favorites = if (favorite) state.favorites + key else state.favorites - key,
                ),
            )
            val b = book
            if (b != null && local && f != null && state.bindings[b.id] == f.id && key in b.cast) {
                save(b.copy(cast = if (f.id in chosen) b.cast + (key to edited.delivery) else b.cast - key))
            }
            syncDelivery()
            close()
        }
    }
    StudioDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Txt(t(v.en, v.ru), 21, bold = true) },
        text = {
            LazyColumn(contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (f != null) {
                    item {
                        SwitchRow(t("Only in ", "Только в ") + f.name, local) {
                            if (!busy) {
                                local = it
                                if (it) chosen = chosen + f.id
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val original = picture
                        if (original == null) {
                            Portrait(v, 76, art = draft.art)
                        } else {
                            val bitmap = remember(original) { original.asImageBitmap() }
                            Canvas(Modifier.size(76.dp).clip(CircleShape)) {
                                val side = (minOf(bitmap.width, bitmap.height) / zoom).toInt().coerceAtLeast(1)
                                val left = ((bitmap.width - side) * x).toInt()
                                val top = ((bitmap.height - side) * y).toInt()
                                drawImage(bitmap, IntOffset(left, top), IntSize(side, side), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()))
                            }
                        }
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            RowAction(t("Upload", "Загрузить"), icon = Glyph.Add) { if (!busy) picker.launch("image/*") }
                            RowAction(t("Remix", "Вариация"), icon = Glyph.Wave) {
                                work {
                                    seed++
                                    val candidates = collection.filter { it.category == v.category }.takeIf { it.size >= 3 } ?: collection
                                    picture = withContext(Dispatchers.IO) { remix(app, v, delivery, candidates, seed) }
                                }
                            }
                        }
                    }
                    if (picture != null) {
                        Txt(t("Crop · zoom / X / Y", "Кадр · масштаб / X / Y"), 14, colors.sub)
                        PrecisionSettingControl(zoom, { zoom = it }, valueRange = 1f..5f, default = 1f)
                        PrecisionSettingControl(x, { x = it }, default = .5f)
                        PrecisionSettingControl(y, { y = it }, default = .5f)
                    }
                }
                item {
                    RowAction(t("Portrait gallery", "Галерея портретов"), if (gallery) t("Hide", "Свернуть") else collection.size.toString(), Glyph.Down) { gallery = !gallery }
                    ActionGroup {
                        val art = draft.art.ifBlank { key }
                        val sorted = collection.sortedByDescending { it.key == art }
                        for (option in if (gallery) sorted else sorted.take(4)) {
                            val ring = if (art == option.key && picture == null) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier
                            Portrait(
                                option,
                                52,
                                ring.padding(4.dp).clip(CircleShape).semantics { contentDescription = label(option) }.clickable {
                                    picture = null
                                    draft = draft.copy(art = option.key)
                                },
                                art = option.key,
                            )
                        }
                    }
                }
                item { Field(draft.alias, t("Display name", "Псевдоним")) { draft = draft.copy(alias = it.take(80)) } }
                item { Field(draft.notes, t("Notes & tags", "Заметки и метки"), multi = true) { draft = draft.copy(notes = it) } }
                item {
                    SwitchRow(t("Favorites", "Избранное"), favorite) { favorite = it }
                    RowAction(t("Manage tags", "Управление метками"), icon = Glyph.Tag) { organizer.subject = "voice:$key" }
                }
                items(d.folders, key = { it.id }) { row ->
                    SwitchRow(row.name, row.id in chosen) {
                        chosen = chosen.flip(row.id)
                        if (!it && row.id == f?.id) local = false
                    }
                }
                item {
                    Txt(t("Speed", "Скорость"))
                    PrecisionSettingControl(delivery.speed, { draft = draft.copy(delivery = delivery.copy(speed = it)) }, valueRange = .1f..5f, default = 1f, suffix = "×")
                    Txt(t("Pitch", "Высота тона"))
                    PrecisionSettingControl(delivery.pitch, { draft = draft.copy(delivery = delivery.copy(pitch = it)) }, valueRange = -12f..12f)
                    Txt(t("Expression", "Выразительность"))
                    PrecisionSettingControl(delivery.expression, { draft = draft.copy(delivery = delivery.copy(expression = it)) }, valueRange = 0f..2f, default = 1f)
                    Txt(t("Symbols", "Знаки"))
                    ActionGroup {
                        Pill(t("Global", "Общие"), delivery.symbols == null) { draft = draft.copy(delivery = delivery.copy(symbols = null)) }
                        Preset.entries.forEach { p ->
                            Pill(presetName(p), delivery.symbols?.preset == p) {
                                val profile = if (p == Preset.Custom) (book?.symbols ?: d.globalSymbols).change(emptyList()) { Reading.Tone } else SymbolProfile(p)
                                draft = draft.copy(delivery = delivery.copy(symbols = profile))
                            }
                        }
                    }
                    if (hasVoice(v)) {
                        RowAction(t("Listen", "Слушать"), icon = Glyph.Play) {
                            play(Book(label(v), listOf(Cell(previewText.ifBlank { t("Wait... **really**?", "Постой... **правда**?") }, voice = key)), id = previewId, cast = mapOf(key to delivery)))
                        }
                    }
                }
            }
        },
        dismissButton = { Pill(t("Cancel", "Отмена")) { if (!busy) close() } },
        confirmButton = {
            Pill(
                if (busy) {
                    "…"
                } else if (error) {
                    t("Retry", "Повторить")
                } else {
                    t("Save", "Сохранить")
                },
                true,
            ) { saveCard() }
        },
    )
}
