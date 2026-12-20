package app.voxaglass

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun Studio.SwitchRow(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
            .toggleable(on, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Txt(label, 16, mod = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.accent,
                checkedThumbColor = colors.onAccent,
                uncheckedTrackColor = colors.ink.copy(.08f),
                uncheckedBorderColor = colors.sub.copy(.65f),
                uncheckedThumbColor = colors.sub,
            ),
        )
    }
}

@Composable
fun StudioDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
) {
    Dialog(onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 516.dp).fillMaxWidth().padding(12.dp),
            color = colors.bg,
            shape = RoundedCornerShape(26.dp),
        ) {
            Column {
                Box(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) { title() }
                HorizontalDivider(color = colors.sub.copy(.16f))
                Box(Modifier.weight(1f, fill = false).padding(horizontal = 18.dp)) { text() }
                HorizontalDivider(color = colors.sub.copy(.16f))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    dismissButton()
                    confirmButton()
                }
            }
        }
    }
}

@Composable
fun ChoiceMenu(label: String, choices: List<String>, index: Int, mod: Modifier = Modifier, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(mod) {
        Glass(Modifier.fillMaxWidth(), radius = 16, action = { open = true }) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (label.isNotBlank()) Txt(label, 14, colors.sub, mod = Modifier.weight(1f))
                Box(Modifier.weight(1.65f), contentAlignment = if (label.isBlank()) Alignment.CenterStart else Alignment.CenterEnd) {
                    Txt(choices[index], 15, colors.ink, true, lines = 2)
                }
                IconArt(Glyph.Down, colors.accent, 18)
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.widthIn(min = 218.dp, max = 310.dp).heightIn(max = 354.dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = colors.bg,
        ) {
            choices.forEachIndexed { i, name ->
                DropdownMenuItem(
                    text = { Txt(name, 15, if (i == index) colors.accent else colors.ink, i == index) },
                    trailingIcon = { if (i == index) IconArt(Glyph.Tick, colors.accent, 18) },
                    modifier = Modifier.semantics { selected = i == index },
                    onClick = {
                        open = false
                        select(i)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionGroup(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}
