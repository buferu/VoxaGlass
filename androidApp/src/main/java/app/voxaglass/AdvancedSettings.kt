package app.voxaglass

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import app.voxaglass.core.*
import kotlin.math.roundToInt

@Composable
fun Studio.AdvancedSettings(query: String) {
    var expanded by rememberSaveable { mutableIntStateOf(-1) }
    val sections = listOf(
        t("Pauses", "Паузы"), t("Numbers", "Числа"), t("Speed and sound", "Скорость и звук"),
        t("Micro-earpiece", "Микронаушник"), t("Liquid glass", "Жидкое стекло"),
        t("Animations", "Анимации"), t("Headphones", "Наушники"), t("Storage", "Хранилище"),
        t("GitHub catalog", "Каталог GitHub"), t("Voice previews", "Примеры голосов"), t("Typography", "Типографика"),
    )
    val pauses = listOf(
        t("Comma", "Запятая"),
        t("Semicolon or colon", "Точка с запятой и двоеточие"),
        t("Period", "Точка"),
        t("Question or exclamation", "Вопрос и восклицание"),
        t("Ellipsis", "Многоточие"),
        t("New paragraph", "Новая строка"),
        t("Before cell", "Перед ячейкой"),
        t("After cell", "После ячейки"),
    )
    val keywords = listOf(
        pauses.joinToString(" ") + " pause scale множитель повтор", "дата процент date percent",
        "pitch gain эквалайзер DSP", "повтор пульт trigger micro earpiece remote", "тема theme", "motion движение", "mono канал",
        "SAF папка folder файлы storage export экспорт", "источники обновления updates", "текст preview", "шрифт font",
    )
    sections.forEachIndexed { index, label ->
        if (!(label + " " + keywords[index]).searches(query)) return@forEachIndexed
        val opened = expanded == index || query.isNotBlank()
        RowAction(label, if (opened) "−" else "+") { expanded = if (opened) -1 else index }
        if (!opened) return@forEachIndexed
        when (index) {
            0 -> {
                pauses.forEachIndexed { i, name ->
                    Txt(name + t(" · ms", " · мс"), 14, colors.sub)
                    PrecisionSettingControl(pace.gaps[i].toFloat(), { n ->
                        pacing(pace.copy(gaps = pace.gaps.toMutableList().apply { set(i, n.roundToInt()) }))
                    }, valueRange = 0f..60000f, whole = true)
                }
                Txt(t("Repeat pause · ms", "Пауза повтора · мс"))
                PrecisionSettingControl(
                    pace.repeatMs.toFloat(),
                    { pacing(pace.copy(repeatMs = it.roundToInt())) },
                    valueRange = 500f..5000f,
                    whole = true,
                    default = 1500f,
                )
                Txt(t("Pause scale", "Множитель пауз"))
                PrecisionSettingControl(pace.scale, { pacing(pace.copy(scale = it)) }, valueRange = 0f..3f, default = 1f)
            }
            1 -> SwitchRow(t("Read numbers as words", "Читать числа словами"), pace.numbers) { pacing(pace.copy(numbers = it)) }
            2 -> {
                PrecisionSettingControl(
                    speed,
                    { changeSpeed(it, false) },
                    valueRange = .1f..5f,
                    default = 1f,
                    onValueChangeFinished = { changeSpeed(speed) },
                )
                RowAction(t("Equalizer and effects", "Эквалайзер и эффекты"), icon = Glyph.Tune) { sheet = Sheet.Sound }
            }
            3 -> RowAction(t("Set up shadow reading", "Настроить чтение с повтором"), icon = Glyph.Wave) { sheet = Sheet.Rehearse }
            4 -> RowAction(t("Theme studio", "Редактор тем"), icon = Glyph.Tune) { sheet = Sheet.Themes }
            5 -> SwitchRow(t("Reduce motion", "Уменьшить движение"), reduced) {
                reduced = it
                persist()
            }
            6 -> {
                SwitchRow(t("Mono", "Моно"), pace.mono) { pacing(pace.copy(mono = it)) }
                ActionGroup {
                    listOf(t("Left", "Левый"), t("Both", "Оба"), t("Right", "Правый")).forEachIndexed { i, name ->
                        Pill(name, pace.ear == i - 1) { pacing(pace.copy(ear = i - 1)) }
                    }
                }
            }
            7 -> FolderPicker()
            8 -> RowAction(t("Sources", "Источники"), icon = Glyph.Catalog) { sheet = Sheet.Source }
            9 -> {
                Txt(
                    t(
                        "Custom text uses installed models. Downloadable voices use recorded demos.",
                        "Свой текст читают установленные голоса. Для остальных доступны записи.",
                    ),
                    14,
                    colors.sub,
                )
                Field(previewText, t("Preview text", "Текст для пробы")) {
                    previewText = it.take(400)
                    persist()
                }
                RowAction(t("Listen", "Послушать"), icon = Glyph.Play) { voicesList.firstOrNull { it.key == voice }?.let(::listen) }
            }
            10 -> Txt(t("Reading size and line spacing", "Размер и интервал чтения"), color = colors.sub)
        }
        RowAction(t("Reset this section", "Сбросить раздел"), icon = Glyph.Reset) {
            confirmation = Confirmation(t("Reset this section?", "Сбросить раздел?"), label, t("Reset", "Сбросить")) {
                resetSection(index)
            }
        }
    }
}
