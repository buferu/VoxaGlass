package app.voxaglass

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.voxaglass.core.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class Label(val name: String, val hue: Int = 0, val icon: Int = 0, val id: String = newId())

@Serializable
data class Organization(
    val bindings: Map<String, String> = emptyMap(),
    val folders: List<CastFolder> = emptyList(),
    val characters: Map<String, CharacterCard> = emptyMap(),
    val globalSymbols: SymbolProfile = SymbolProfile(),
    val labels: List<Label> = emptyList(),
    val links: Map<String, Set<String>> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val order: List<String> = emptyList(),
    val played: Map<String, Long> = emptyMap(),
    val progress: Map<String, Float> = emptyMap(),
    val uses: Map<String, Int> = emptyMap(),
    val benchmarks: Map<String, Double> = emptyMap(),
)

data class Tags(val chosen: Set<String> = emptySet(), val all: Boolean = false) {
    fun matches(ids: Set<String>) = chosen.isEmpty() || if (all) ids.containsAll(chosen) else chosen.any { it in ids }
}

fun Set<String>.flip(id: String) = if (id in this) this - id else this + id

class Organizer(context: Context) {
    private val prefs = context.getSharedPreferences("organizer", Context.MODE_PRIVATE)
    var data by mutableStateOf(codec.decodeFromString<Organization>(prefs.getString("library", "{}")!!))
        private set
    var filters by mutableStateOf<Map<String, Tags>>(emptyMap())
    var subject by mutableStateOf("")
    var bookOrder by mutableIntStateOf(prefs.getInt("order", 0))
    var reverse by mutableStateOf(prefs.getBoolean("reverse", false))
    fun save(next: Organization = data) {
        data = next
        prefs.edit().putString("library", codec.encodeToString(next)).putInt("order", bookOrder)
            .putBoolean("reverse", reverse).apply()
    }

    fun matches(key: String) = filters[key.substringBefore(':')]?.matches(data.links[key].orEmpty()) != false
    fun sorted(books: List<Book>): List<Book> {
        val result = when (bookOrder) {
            1 -> books.sortedByDescending { data.played[it.id] ?: 0L }
            2 -> books.sortedByDescending { it.created.takeIf { date -> date > 0 } ?: it.modified }
            3 -> books.sortedBy { it.title.lowercase() }
            4 -> books.sortedBy { it.duration }
            5 -> books.sortedBy { tokenize(it.text).size }
            6 -> books.sortedBy { it.cells.size }
            7 -> books.sortedBy { data.progress[it.id] ?: 0f }
            8 -> books.sortedBy { data.order.indexOf(it.id).takeIf { id -> id >= 0 } ?: Int.MAX_VALUE }
            else -> books.sortedByDescending { it.modified }
        }
        return (if (reverse) result.reversed() else result).sortedByDescending { it.pinned }
    }
}

private val symbols = listOf("●", "◆", "★", "▲", "♫", "✦")
private val hues = listOf(202f, 160f, 317f, 27f, 264f, 2f)

@Composable
fun Studio.TagButton(key: String) {
    val marked = organizer.data.links[key].orEmpty()
    val first = organizer.data.labels.firstOrNull { it.id in marked }
    Tool(Glyph.Tag, t("Tags", "Метки"), first?.let { Color.hsv(hues[it.hue], .62f, if (colors.light) .55f else 1f) } ?: colors.sub) {
        organizer.subject = key
    }
}

@Composable
fun Studio.TagsDialog() {
    val org = organizer
    val target = org.subject
    if (target.isBlank()) return
    val d = org.data
    val filtering = ':' !in target
    val filter = org.filters[target] ?: Tags()
    val ids = if (filtering) filter.chosen else d.links[target].orEmpty()
    var edit by remember(target) { mutableStateOf<Label?>(null) }
    val item = edit
    fun close() {
        org.subject = ""
    }
    AlertDialog(
        onDismissRequest = ::close,
        containerColor = colors.bg,
        title = { Txt(t("Tags", "Метки"), 21, bold = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item != null) {
                    Field(item.name, t("Name", "Название")) { edit = item.copy(name = it.take(50)) }
                    Strip { symbols.forEachIndexed { i, icon -> Pill(icon, item.icon == i) { edit = item.copy(icon = i) } } }
                    Strip {
                        hues.forEachIndexed { i, hue ->
                            Tool(
                                if (i == item.hue) Glyph.Tick else Glyph.Tag,
                                t("Color ", "Цвет ") + (i + 1),
                                Color.hsv(hue, .65f, if (colors.light) .55f else 1f),
                            ) { edit = item.copy(hue = i) }
                        }
                    }
                    if (d.labels.any { it.id == item.id }) {
                        RowAction(t("Delete tag", "Удалить метку"), danger = true) {
                            org.save(d.copy(labels = d.labels.filterNot { it.id == item.id }, links = d.links.mapValues { it.value - item.id }))
                            org.filters = org.filters.mapValues { it.value.copy(chosen = it.value.chosen - item.id) }
                            edit = null
                        }
                    }
                } else {
                    if (filtering) {
                        SwitchRow(t("Require all tags", "Все метки сразу"), filter.all) {
                            org.filters = org.filters + (target to filter.copy(all = it))
                        }
                    }
                    if (target.startsWith("voice:")) {
                        val key = target.substringAfter(':')
                        SwitchRow(t("Favorite", "Избранное"), key in d.favorites) { org.save(d.copy(favorites = d.favorites.flip(key))) }
                        collection.find { it.key == key && it.model !in voices.map { base -> base.model } && hasVoice(it) }?.let { v ->
                            RowAction(t("Remove model", "Удалить модель"), danger = true) {
                                close()
                                removeVoice(v)
                            }
                        }
                    }
                    d.labels.forEach { tag ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Txt(symbols[tag.icon], 20, Color.hsv(hues[tag.hue], .6f, if (colors.light) .55f else 1f))
                            Box(Modifier.weight(1f)) {
                                RowAction(tag.name, if (tag.id in ids) "✓" else "") {
                                    val next = ids.flip(tag.id)
                                    if (filtering) {
                                        org.filters = org.filters + (target to filter.copy(chosen = next))
                                    } else {
                                        org.save(d.copy(links = d.links + (target to next)))
                                    }
                                }
                            }
                            Tool(Glyph.Edit, t("Edit", "Изменить")) { edit = tag }
                        }
                    }
                    RowAction(t("New tag", "Новая метка"), icon = Glyph.Add) { edit = Label("") }
                    if (filtering) RowAction(t("Clear filter", "Сбросить фильтр")) { org.filters = org.filters - target }
                }
            }
        },
        confirmButton = {
            Pill(if (item == null) t("Done", "Готово") else s(R.string.save), true) {
                if (item == null) {
                    close()
                } else if (item.name.isNotBlank()) {
                    org.save(d.copy(labels = d.labels.filterNot { it.id == item.id } + item.copy(name = item.name.trim())))
                    edit = null
                }
            }
        },
    )
}

@Composable
fun Studio.OrderBar(target: String, options: List<String>, index: Int, reverse: Boolean, change: (Int, Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Strip {
        TagButton(target)
        Pill(options[index] + if (reverse) " ↓" else " ↑", compact = true) { open = true }
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = colors.bg,
            title = { Txt(t("Sort", "Порядок"), 20, bold = true) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SwitchRow(t("Reverse order", "Обратный порядок"), reverse) { change(index, it) }
                    options.forEachIndexed { i, text ->
                        RowAction(text, if (index == i) "✓" else "") {
                            change(i, reverse)
                            open = false
                        }
                    }
                }
            },
            confirmButton = { Pill(t("Done", "Готово")) { open = false } },
        )
    }
}

fun String.searches(query: String): Boolean {
    if (query.isBlank() || contains(query, true)) return true
    val haystack = lowercase().replace('ё', 'е')
    return query.lowercase().replace('ё', 'е').split(' ').all { needle ->
        if (haystack.contains(needle)) {
            true
        } else if (needle.length !in 4..50) {
            false
        } else {
            haystack.splitToSequence(' ', '\n', '-').any { word ->
                val n = needle.length
                word.length >= n && (0 until n).count { word[it] != needle[it] } <= 1
            }
        }
    }
}
