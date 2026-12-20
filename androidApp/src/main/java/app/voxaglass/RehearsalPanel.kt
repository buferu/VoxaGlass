package app.voxaglass

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt

@Composable
fun Studio.SwitchRow(label: String, on: Boolean, change: (Boolean) -> Unit) {
    RowAction(label, if (on) t("On", "Вкл.") else t("Off", "Выкл.")) { change(!on) }
}

@Composable
fun Studio.RehearsalPanel() {
    SwitchRow(t("Ultra-Clarity", "Чёткая речь"), sound.clarity) { applySound(sound.copy(clarity = it)) }
    Txt(t("180 Hz high-pass · presence +4.5 dB · 4:1", "Срез 180 Гц · разборчивость +4,5 дБ · 4:1"), 13, colors.sub)
    SwitchRow(t("Sum to mono", "Свести в моно"), pace.mono) { pacing(pace.copy(mono = it)) }
    Strip {
        listOf(t("Left", "Левый"), t("Both", "Оба"), t("Right", "Правый")).forEachIndexed { i, label ->
            Pill(label, pace.ear == i - 1) { pacing(pace.copy(ear = i - 1)) }
        }
    }
    SwitchRow(t("Shadow reading", "Чтение с повтором"), pace.shadow) { pacing(pace.copy(shadow = it)) }
    if (pace.shadow) {
        SwitchRow(t("Natural clauses", "По знакам препинания"), pace.clauses) { pacing(pace.copy(clauses = it)) }
        if (!pace.clauses) {
            Txt(t("Words per phrase", "Слов во фразе"))
            PrecisionSettingControl(pace.words.toFloat(), { pacing(pace.copy(words = it.roundToInt())) }, valueRange = 4f..12f, default = 8f, whole = true)
        }
        SwitchRow(t("Wait for a click", "Ждать нажатия"), pace.wait) { pacing(pace.copy(wait = it)) }
        if (!pace.wait) {
            Txt(t("Repeat pause · ms", "Пауза для повтора · мс"))
            PrecisionSettingControl(pace.repeatMs.toFloat(), { pacing(pace.copy(repeatMs = it.roundToInt())) }, valueRange = 500f..5000f, default = 1500f, whole = true)
        }
        Txt(t("Clicker Page Up repeats. Page Down plays the next cue.", "На кликере Page Up повторяет фразу, Page Down запускает следующую."), 14, colors.sub)
    }
    if (book != null) {
        Txt(t("Partner remote", "Пульт напарника"), 18, bold = true)
        Txt(
            t(
                "Only on trusted Wi-Fi. Anyone with this link can read and control this notebook. Traffic is unencrypted.",
                "Только для доверенной сети Wi-Fi. По ссылке доступен текст блокнота и управление чтением. Соединение без шифрования.",
            ),
            14,
            colors.sub,
        )
        if (deskUrl.isEmpty()) {
            Action(t("Start remote", "Включить пульт")) { connect() }
        } else {
            SelectionContainer { Txt(deskUrl, 15, colors.accent) }
            RowAction(t("Disconnect", "Отключить пульт"), danger = true) { disconnect() }
        }
    }
}
