package app.voxaglass

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import app.voxaglass.core.Book

@Composable
fun Studio.SpeedPanel(notebook: Book?) {
    var rate by rememberSaveable { mutableFloatStateOf(speed) }
    var target by rememberSaveable { mutableStateOf(false) }
    PrecisionSettingControl(rate, { rate = it }, valueRange = .1f..5f, default = 1f, suffix = "×")
    ActionGroup {
        listOf(.75f, 1f, 1.25f, 1.5f, 2f).forEach { multiplier ->
            Pill(multiplier.rate(), rate == multiplier, compact = true) { rate = multiplier }
        }
    }
    if (notebook != null) {
        val duration = (notebook.copy(speed = rate).duration / 1000f).coerceIn(1f, 86400f)
        RowAction(t("Target duration", "Длительность"), duration.toInt().toString() + t(" s", " с"), Glyph.Edit) {
            target = true
        }
        if (target) {
            NumberEntry(duration.toInt().toFloat(), 1f..86400f, true, { target = false }) {
                rate = notebook.pace(it.toInt())
            }
        }
    }
    Action(t("Apply", "Применить")) {
        changeSpeed(rate)
        dismissPanel()
    }
}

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
