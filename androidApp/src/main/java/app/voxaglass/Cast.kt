package app.voxaglass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.voxaglass.core.*
import kotlinx.serialization.Serializable
import kotlin.math.*

@Serializable
data class CharacterCard(val alias: String = "", val notes: String = "", val art: String = "", val delivery: Delivery = Delivery())

@Serializable
data class CastFolder(
    val name: String = "",
    val description: String = "",
    val icon: String = "",
    val color: Int = 0,
    val members: List<String> = emptyList(),
    val cards: Map<String, CharacterCard> = emptyMap(),
    val id: String = newId(),
) {
    fun membership(key: String, add: Boolean) = if (add) copy(members = (members + key).distinct()) else copy(members = members - key, cards = cards - key)
}

fun <T> List<T>.move(from: Int, to: Int): List<T> = if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }
private val inks = listOf(190f, 330f, 40f, 255f, 145f)
private const val STARS = "favorites"
fun Studio.folder() = organizer.data.folders.find { it.id == selectedFolder }
fun Studio.folderCard(key: String) = folder()?.cards?.get(key)
fun Studio.card(key: String) = folderCard(key) ?: organizer.data.characters[key] ?: CharacterCard()
fun Studio.castName(v: Voice) = card(v.key).alias.ifBlank { label(v) }

@Composable
private fun Studio.folderColor(f: CastFolder) = Color.hsv(inks[f.color], .68f, if (colors.light) .52f else .94f)

@Composable
fun Studio.CastStrip() {
    val folders = organizer.data.folders
    val options = listOf(t("All voices", "Все голоса"), t("Favorites", "Избранные")) + folders.map { (it.icon + " " + it.name).trim() }
    val ids = listOf("", STARS) + folders.map { it.id }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceMenu("", options, ids.indexOf(selectedFolder).coerceAtLeast(0), Modifier.weight(1f)) { selectedFolder = ids[it] }
        Glass(radius = 16, picked = selectedFolder == STARS) {
            Tool(Glyph.Star, t("Favorites", "Избранные"), if (selectedFolder == STARS) colors.accent else colors.sub) {
                selectedFolder = if (selectedFolder == STARS) "" else STARS
            }
        }
        Glass(radius = 16) {
            Tool(Glyph.Folder, t("Collections", "Коллекции"), colors.accent) { foldersOpen = true }
        }
    }
}

fun Studio.castVoices(source: List<Voice>): List<Voice> {
    if (selectedFolder == STARS) return source.filter { it.key in organizer.data.favorites }
    val f = folder() ?: return source
    val byKey = source.associateBy { it.key }
    return f.members.mapNotNull(byKey::get)
}

@Composable
private fun Studio.Grip(move: (Int) -> Unit) {
    val latest by rememberUpdatedState(move)
    Box(
        Modifier.size(46.dp).pointerInput(Unit) {
            var distance = 0f
            detectDragGestures(onDragStart = { distance = 0f }) { change, drag ->
                change.consume()
                distance += drag.y
                if (abs(distance) >= 46.dp.toPx()) {
                    latest(distance.sign.toInt())
                    distance = 0f
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) { IconArt(Glyph.Grip, colors.sub, 20) }
}

@Composable
fun Studio.Folders() {
    val d = organizer.data
    var draft by remember { mutableStateOf<CastFolder?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val f = draft
    fun close() {
        if (f == null) {
            foldersOpen = false
        } else {
            draft = null
            query = ""
            deleting = false
        }
    }
    fun commit(list: List<CastFolder>) {
        organizer.save(d.copy(folders = list))
        close()
    }
    StudioDialog(
        onDismissRequest = ::close,
        title = { Txt(t("Collections", "Коллекции"), 21, bold = true) },
        text = {
            LazyColumn(contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (f == null) {
                    item { Action(t("New collection", "Новая коллекция"), icon = Glyph.Add) { draft = CastFolder() } }
                    items(d.folders, key = { it.id }) { row ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Grip { offset ->
                                val index = d.folders.indexOf(row)
                                organizer.save(d.copy(folders = d.folders.move(index, index + offset)))
                            }
                            Column(
                                Modifier.weight(1f).clickable {
                                    selectedFolder = row.id
                                    foldersOpen = false
                                },
                            ) {
                                Txt((row.icon + " " + row.name).trim(), 16, folderColor(row), true)
                                if (row.description.isNotBlank()) Txt(row.description, 13, colors.sub, lines = 2)
                            }
                            Txt(row.members.size.toString(), 13, colors.sub)
                            Tool(Glyph.Edit, t("Edit", "Изменить")) { draft = row }
                        }
                    }
                } else if (deleting) {
                    item { Txt(t("Delete “${f.name}”? The voices stay in your library.", "Удалить «${f.name}»? Голоса останутся в библиотеке.")) }
                } else {
                    item { Field(f.name, t("Name", "Название")) { draft = f.copy(name = it) } }
                    item { Field(f.description, t("Description", "Описание")) { draft = f.copy(description = it) } }
                    item {
                        Field(f.icon, t("Icon or emoji", "Значок или эмодзи")) { draft = f.copy(icon = it.take(16)) }
                        Row {
                            inks.indices.forEach { n ->
                                Tool(if (n == f.color) Glyph.Tick else Glyph.Tag, t("Color ", "Цвет ") + (n + 1), folderColor(f.copy(color = n))) { draft = f.copy(color = n) }
                            }
                        }
                        if (f in d.folders || d.folders.any { it.id == f.id }) {
                            Strip {
                                Pill(t("Duplicate", "Копия"), compact = true) { draft = f.copy(id = newId(), name = f.name + " · 2") }
                                Pill(t("Delete", "Удалить"), compact = true) { deleting = true }
                            }
                        }
                    }
                    item { Field(query, t("Add or find voice", "Добавить или найти"), search = true) { query = it } }
                    val voicesByKey = collection.associateBy { it.key }
                    val list = f.members.mapNotNull(voicesByKey::get) + collection.filterNot { it.key in f.members }
                    items(list.filter { (label(it) + " " + it.en + " " + it.ru + " " + f.cards[it.key]?.alias.orEmpty()).searches(query) }, key = { it.key }) { v ->
                        val index = f.members.indexOf(v.key)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (index >= 0) Grip { offset -> draft = f.copy(members = f.members.move(index, index + offset)) }
                            Portrait(v, 32, art = f.cards[v.key]?.art ?: organizer.data.characters[v.key]?.art.orEmpty())
                            Txt(f.cards[v.key]?.alias.orEmpty().ifBlank { label(v) }, 15, mod = Modifier.weight(1f).padding(start = 6.dp), lines = 1)
                            Tool(if (index < 0) Glyph.Add else Glyph.Close, t("Membership ", "Участие ") + label(v)) { draft = f.membership(v.key, index < 0) }
                        }
                    }
                }
            }
        },
        dismissButton = { if (f != null) Pill(t("Cancel", "Отмена")) { if (deleting) deleting = false else close() } },
        confirmButton = {
            Pill(
                if (f == null) {
                    t("Done", "Готово")
                } else if (deleting) {
                    t("Delete", "Удалить")
                } else {
                    t("Save", "Сохранить")
                },
                true,
            ) {
                when {
                    f == null -> close()
                    deleting -> {
                        if (selectedFolder == f.id) selectedFolder = ""
                        commit(d.folders.filterNot { it.id == f.id })
                    }
                    f.name.isBlank() -> message = t("Enter a name", "Введите название")
                    else -> {
                        selectedFolder = f.id
                        commit(if (d.folders.any { it.id == f.id }) d.folders.map { if (it.id == f.id) f else it } else d.folders + f)
                    }
                }
            }
        },
    )
}
