package app.voxaglass

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp

@Composable
fun Studio.NumberEntry(
    initial: Float,
    range: ClosedFloatingPointRange<Float>,
    whole: Boolean,
    close: () -> Unit,
    even: Boolean = false,
    apply: (Float) -> Unit,
) {
    fun format(value: Float) = if (whole) value.toInt().toString() else value.toString()
    var raw by rememberSaveable { mutableStateOf(format(initial)) }
    val number = raw.trim().replace(',', '.').toFloatOrNull()?.takeIf {
        it.isFinite() && it in range && (!whole || it % 1f == 0f) && (!even || it % 2f == 0f)
    }
    val label = format(range.start) + " – " + format(range.endInclusive) +
        if (even) t(" · even only", " · только чётные") else ""
    AlertDialog(
        onDismissRequest = close,
        containerColor = colors.bg,
        title = { Txt(t("Exact value", "Точное значение"), 20, bold = true) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt(label, color = if (number == null) colors.danger else colors.sub)
                Field(raw, label, numeric = true) { raw = it.take(24) }
                if (range.start < 0f) Pill("±") { raw = if (raw.startsWith('-')) raw.drop(1) else "-" + raw }
            }
        },
        dismissButton = { Pill(t("Cancel", "Отмена")) { close() } },
        confirmButton = {
            Pill(t("Apply", "Применить"), number != null) {
                if (number != null) {
                    apply(number)
                    close()
                }
            }
        },
    )
}
