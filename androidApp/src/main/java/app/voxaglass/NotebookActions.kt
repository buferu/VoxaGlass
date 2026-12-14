package app.voxaglass

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voxaglass.core.*
import kotlinx.coroutines.*

data class Confirmation(val title: String, val body: String, val verb: String, val accept: () -> Unit)

@Composable
fun Studio.ConfirmDialog() {
    val request = confirmation ?: return
    AlertDialog(
        containerColor = colors.bg, onDismissRequest = { confirmation = null },
        title = { Txt(request.title, 21, bold = true) },
        text = { Txt(request.body, 16, colors.sub) },
        dismissButton = { Pill(t("Cancel", "Отмена")) { confirmation = null } },
        confirmButton = { Pill(request.verb, picked = true) { confirmation = null; request.accept() } }
    )
}

fun Studio.requestCellDeletion(ids: Set<String>) {
    val source = book ?: return
    confirmation = Confirmation(t("Delete cells?", "Удалить ячейки?"),
        t("Selected", "Выбрано") + " · " + ids.size + ". " +
            t("The previous version stays in history.", "Предыдущая версия останется в истории."),
        t("Delete", "Удалить")) {
        book?.takeIf { it.id == source.id }?.let { edit(it.cells.filterNot { c -> c.id in ids }) }
    }
}

fun Studio.requestTrash() {
    confirmation = Confirmation(t("Move to trash?", "Переместить в корзину?"),
        t("Notebooks", "Блокнотов") + " · " + bookSelection.size + ". " +
            t("You have 30 days to restore them.", "Восстановить можно в течение 30 дней."),
        t("Move", "Переместить"), ::trashSelected)
}

@Composable
fun Studio.MarkedLine(value: String, heading: Boolean = false) {
    val needle = cellQuery.trim()
    val accent = colors.accent
    val highlighted = remember(value, needle, accent) {
        buildAnnotatedString {
            append(value)
            if (needle.isNotEmpty()) {
                var i = value.indexOf(needle, ignoreCase = true)
                while (i >= 0) {
                    addStyle(SpanStyle(background = accent.copy(.28f), fontWeight = FontWeight.Bold), i, i + needle.length)
                    i = value.indexOf(needle, i + needle.length, ignoreCase = true)
                }
            }
        }
    }
    Text(highlighted, fontFamily = manrope, color = if (heading) colors.accent else colors.ink,
        fontWeight = if (heading) FontWeight.Bold else FontWeight.Normal,
        fontSize = if (heading) 15.sp else 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Studio.CellSearch(b: Book) {
    val needle = cellQuery.trim()
    val hits by produceState<List<Int>?>(null, b.cells, needle) {
        value = null
        value = withContext(Dispatchers.Default) {
            b.cells.indices.filter { i ->
                if (i % 64 == 0) ensureActive()
                val c = b.cells[i]
                needle.isEmpty() || c.heading.contains(needle, true) || c.text.contains(needle, true)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Field(cellQuery, t("Heading or text", "Заголовок или текст"), Modifier.weight(1f), search = true) {
            cellQuery = it.take(240)
        }
        Tool(Glyph.Close, t("Exit search", "Закрыть поиск")) { finding = false; cellQuery = "" }
    }
    val results = hits ?: return
    Txt(if (results.isEmpty()) t("No matches", "Ничего не найдено") else cellCount(results.size, ru),
        14, colors.sub, mod = Modifier.padding(vertical = 10.dp))
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp),
        contentPadding = PaddingValues(bottom = 140.dp)) {
        items(results, key = { b.cells[it].id }) { i ->
            val c = b.cells[i]
            Glass(Modifier.fillMaxWidth().animateItem(), action = {
                jumpTo = i
                finding = false
            }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MarkedLine("#" + (i + 1) + "  " + c.heading, true)
                    val at = c.text.indexOf(needle, ignoreCase = true)
                    val start = (at - 28).coerceAtLeast(0)
                    MarkedLine((if (start > 0) "…" else "") + c.text.substring(start, minOf(c.text.length, start + 310)))
                }
            }
        }
    }
}
