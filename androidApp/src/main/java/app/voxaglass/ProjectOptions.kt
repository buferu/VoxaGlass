package app.voxaglass

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

@Composable
fun Studio.ProjectOptions() {
    val context = LocalContext.current
    var catalogMode by remember { mutableStateOf(false) }
    Strip {
        Pill(t("Full notebook", "Весь блокнот"), !catalogMode) { catalogMode = false }
        Pill("GitHub", catalogMode) { catalogMode = true }
    }
    if (catalogMode) {
        Txt(
            t(
                "Add the exported file to texts/<name>/ on the catalog-data branch.",
                "Поместите файл в texts/<имя>/ в ветке catalog-data.",
            ),
            14,
            colors.sub,
        )
        Field(publication.category, t("Category", "Категория")) { publication = publication.copy(category = it.take(100)) }
        Field(publication.tags, t("Tags, comma separated", "Теги через запятую")) { publication = publication.copy(tags = it.take(1024)) }
        Field(publication.description, t("Description", "Описание")) { publication = publication.copy(description = it.take(1000)) }
        Field(publication.author, t("Author", "Автор")) { publication = publication.copy(author = it.take(120)) }
        Strip {
            languages.forEach { (code, name) ->
                Pill(name, code == publication.language) { publication = publication.copy(language = code) }
            }
        }
    }
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        SwitchRow(t("Include rendered Opus audio", "Вложить озвучку Opus"), includeCache) {
            includeCache = it
        }
    }
    shareFile?.let { uri ->
        RowAction(t("Share saved archive", "Поделиться сохранённым архивом"), icon = Glyph.Send) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = Format.ASUF.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, null))
        }
    }
}

@Composable
fun Studio.ProjectImport() {
    val incomingBook = incoming ?: return
    var apply by remember(incomingBook.id) { mutableStateOf(true) }
    fun cancel() {
        incoming = null
        viewModelScope.launch(Dispatchers.IO) { app.filesDir.resolve("projects/${incomingBook.id}").deleteRecursively() }
    }
    AlertDialog(
        onDismissRequest = ::cancel,
        containerColor = colors.bg,
        title = { Txt(incomingBook.title, 20, bold = true) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchRow(t("Apply notebook’s voice and pause settings", "Применить голос и паузы блокнота"), apply) { apply = it }
            }
        },
        confirmButton = { Pill(t("Import", "Импортировать"), true) { acceptProject(incomingBook, apply) } },
        dismissButton = { Pill(t("Cancel", "Отмена")) { cancel() } },
    )
}
