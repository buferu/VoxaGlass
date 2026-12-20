package app.voxaglass

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.voxaglass.core.*
import kotlinx.coroutines.*

fun Studio.presetName(p: Preset) = when (p) {
    Preset.Natural -> t("Natural", "Естественно")
    Preset.Technical -> t("Code", "Код")
    Preset.Literal -> t("Spell out", "По символам")
    Preset.Custom -> t("Custom", "Вручную")
}
private fun Studio.modeName(mode: Reading) = when (mode) {
    Reading.Tone -> t("Tone", "Интонация")
    Reading.Ignore -> t("Ignore", "Пропуск")
    Reading.Speak -> t("Speak", "Читать")
}

@Composable
fun Studio.SymbolPanel() {
    val b = book
    val data = organizer.data
    val global = globalPanel || b == null
    val custom = b?.symbols
    var retained by remember(b?.id) { mutableStateOf(custom) }
    val profile = if (global) data.globalSymbols else custom ?: b?.cast?.get(currentVoice()?.key)?.symbols ?: data.characters[currentVoice()?.key]?.delivery?.symbols ?: data.globalSymbols
    var sample by rememberSaveable { mutableStateOf(t("Wait... **really**? (Yes!)", "Постой... **правда**? (Да!)")) }
    val counts by produceState<Map<String, Int>?>(null, b?.cells, if (b == null) sample else "") {
        value = withContext(Dispatchers.Default) { signCounts(b?.cells?.asSequence()?.flatMap { sequenceOf(it.heading, it.text) } ?: sequenceOf(sample)) }
    }
    val used = counts.orEmpty().keys
    val spoken = used.filter { profile.mode(it) == Reading.Speak }
    val tone = used.count { profile.mode(it) == Reading.Tone }
    var selectedSign by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableIntStateOf(-1) }
    var extra by rememberSaveable { mutableStateOf("") }
    val categories = listOf(t("Formatting", "Разметка"), t("Punctuation", "Пунктуация"), t("Brackets & quotes", "Скобки и кавычки"), t("Math & logic", "Математика"), t("Currency & signs", "Валюты и знаки"), t("My symbols", "Свои знаки"))
    val signs = when (group) {
        -1 -> used.toList()
        signGroups.size -> profile.rules.keys.filter { it !in signGroups.flatten() }
        else -> signGroups[group]
    }
    fun set(next: SymbolProfile?) {
        if (global) {
            organizer.save(data.copy(globalSymbols = next ?: SymbolProfile()))
        } else {
            if (next == null) retained = custom
            save(requireNotNull(b).copy(symbols = next))
        }
        syncDelivery()
    }
    val previewId = rememberSaveable { newId() }
    fun close() {
        if (active?.id == previewId) stop()
        symbolsOpen = false
    }
    StudioDialog(
        onDismissRequest = ::close,
        title = { Txt(if (global) t("Global symbols", "Знаки для всех") else t("Notebook symbols", "Знаки блокнота"), 20, bold = true) },
        text = {
            LazyColumn(contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!global) {
                    item {
                        SwitchRow(t("Use defaults", "Использовать общие"), custom == null) { set(if (it) null else retained ?: profile) }
                    }
                }
                item {
                    ChoiceMenu(t("Reading", "Чтение"), Preset.entries.map(::presetName), profile.preset.ordinal) { index ->
                        val p = Preset.entries[index]
                        set(if (p == Preset.Custom) profile.change(emptyList()) { Reading.Tone } else SymbolProfile(p))
                    }
                }
                item {
                    ChoiceMenu(t("Group", "Группа"), listOf(t("Detected", "В тексте")) + categories, group + 1) { group = it - 1 }
                }
                item {
                    val ignored = used.size - tone - spoken.size
                    val summary = t("Detected · ", "Найдено · ") + (counts?.size ?: "…")
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Txt(summary, 17, bold = true)
                        Txt(t("Spoken ${spoken.size}  ·  Tone $tone  ·  Ignored $ignored", "Вслух ${spoken.size}  ·  Интонация $tone  ·  Пропуск $ignored"), 14, colors.sub)
                        if (spoken.isNotEmpty()) Txt(spoken.take(8).joinToString("   "), 15, colors.accent)
                    }
                }
                item {
                    if (signs.isNotEmpty()) {
                        ActionGroup {
                            Pill(t("Speak all", "Читать всё"), compact = true) { set(profile.change(signs) { Reading.Speak }) }
                            Pill(t("Mute all", "Без слов"), compact = true) { set(profile.change(signs) { Reading.Tone }) }
                            Pill(t("Invert", "Инверсия"), compact = true) { set(profile.change(signs) { if (profile.mode(it) == Reading.Speak) Reading.Tone else Reading.Speak }) }
                        }
                    }
                }
                items(signs, key = { it }) { sign ->
                    val mode = profile.mode(sign)
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pill(sign + " · " + (counts?.get(sign) ?: 0), mode == Reading.Speak, mod = Modifier.widthIn(min = 70.dp), compact = true) {
                                set(profile.change(listOf(sign)) { if (mode == Reading.Speak) Reading.Tone else Reading.Speak })
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Txt(signName(sign, ru), 14, bold = true)
                                Txt(modeName(mode), 13, if (mode == Reading.Speak) colors.accent else colors.sub)
                            }
                            Tool(Glyph.Edit, t("Edit ", "Изменить ") + sign) { selectedSign = if (selectedSign == sign) "" else sign }
                        }
                        if (selectedSign == sign) {
                            ActionGroup { Reading.entries.forEach { value -> Pill(modeName(value), mode == value, compact = true) { set(profile.change(listOf(sign)) { value }) } } }
                            if (mode == Reading.Speak) {
                                Field(profile.rules[sign]?.word.orEmpty(), signName(sign, ru)) { word ->
                                    val next = profile.change(listOf(sign)) { Reading.Speak }
                                    set(next.copy(rules = next.rules + (sign to SymbolRule(Reading.Speak, word.take(100)))))
                                }
                            }
                            RowAction(t("Restore", "Сбросить")) {
                                set(profile.copy(rules = profile.rules - sign))
                                selectedSign = ""
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Field(extra, t("Symbol or emoji", "Знак или эмодзи"), Modifier.weight(1f)) { extra = it }
                        Tool(Glyph.Add, t("Add rule", "Добавить правило")) {
                            val sign = extra.trim()
                            if (signCounts(sequenceOf(sign))[sign] == 1) {
                                set(profile.change(listOf(sign)) { Reading.Speak })
                                group = signGroups.indexOfFirst { sign in it }.takeIf { it >= 0 } ?: signGroups.size
                                selectedSign = sign
                                extra = ""
                            } else {
                                message = t("Enter one symbol", "Введите один знак")
                            }
                        }
                    }
                }
                item { Field(sample, t("Test text", "Текст проверки"), multi = true) { sample = it.take(400) } }
            }
        },
        dismissButton = {
            Pill(if (active?.id == previewId && (playing || loading)) t("Stop", "Стоп") else t("Listen", "Слушать")) {
                if (active?.id == previewId && (playing || loading)) {
                    stop()
                } else if (sample.isNotBlank()) {
                    play(Book("♪", listOf(Cell(sample, voice = currentVoice()?.key ?: voice)), id = previewId, symbols = profile, cast = b?.cast.orEmpty()))
                }
            }
        },
        confirmButton = { Pill(t("Done", "Готово"), true) { close() } },
    )
}
