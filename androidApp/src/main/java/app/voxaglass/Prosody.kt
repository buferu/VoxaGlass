package app.voxaglass

import app.voxaglass.core.*
import kotlin.math.*

private val groups = listOf(
    "* ** _ ~ # > ` | \\",
    ". , : ; ! ? … ... — – -",
    "( ) [ ] { } « » “ ” \" ' ‘ ’",
    "+ = < / ^ % × ÷ ± ≠ ≤ ≥ √ ∞",
    "@ & $ ₽ € £ ¥ № © ™",
)
val signGroups = groups.map { it.split(" ") }
private val russian = listOf(
    "звёздочка|две звёздочки|подчёркивание|тильда|решётка|больше|обратная кавычка|вертикальная черта|обратная косая черта",
    "точка|запятая|двоеточие|точка с запятой|восклицательный знак|вопросительный знак|многоточие|многоточие|тире|короткое тире|минус",
    "открывающая скобка|закрывающая скобка|левая квадратная скобка|правая квадратная скобка|левая фигурная скобка|правая фигурная скобка|открывающая кавычка|закрывающая кавычка|левая кавычка|правая кавычка|кавычка|апостроф|левая одинарная кавычка|правая одинарная кавычка",
    "плюс|равно|меньше|косая черта|в степени|процент|умножить|разделить|плюс минус|не равно|меньше или равно|больше или равно|корень|бесконечность",
    "собака|амперсанд|доллар|рубль|евро|фунт|иена|номер|авторское право|товарный знак",
)
private val english = listOf(
    "asterisk|double asterisk|underscore|tilde|hash|greater than|backtick|pipe|backslash",
    "period|comma|colon|semicolon|exclamation mark|question mark|ellipsis|ellipsis|dash|en dash|minus",
    "open parenthesis|close parenthesis|open bracket|close bracket|open brace|close brace|opening quote|closing quote|left quote|right quote|quote|apostrophe|left single quote|right single quote",
    "plus|equals|less than|slash|caret|percent|times|divided by|plus or minus|not equal|less than or equal|greater than or equal|square root|infinity",
    "at|ampersand|dollar|ruble|euro|pound|yen|number|copyright|trademark",
)
private val names = listOf(english, russian).map { rows -> signGroups.flatten().zip(rows.flatMap { it.split("|") }).toMap() }
fun signName(sign: String, ru: Boolean) = names[if (ru) 1 else 0][sign] ?: (Character.getName(sign.codePointAt(0))?.lowercase() ?: "U+" + sign.codePointAt(0).toString(16))

// Match compound marks and preserve emoji modifiers, flags and joined characters as a single switch.
private val marks = Regex("""\*\*|\.{3}|[\x{1F1E6}-\x{1F1FF}]{2}|[0-9#*]\uFE0F?\u20E3|[\p{P}\p{S}](?:[\uFE0E\uFE0F\x{1F3FB}-\x{1F3FF}]|\u200D[\p{S}\p{P}])*""")
fun signCounts(lines: Sequence<String>): Map<String, Int> = lines.flatMap { marks.findAll(it) }.groupingBy { it.value }.eachCount()

fun SymbolProfile.mode(sign: String): Reading {
    rules[sign]?.let { return it.mode }
    val chosen = if (preset == Preset.Custom) base else preset
    return when {
        chosen == Preset.Literal -> Reading.Speak
        chosen == Preset.Technical && (sign !in signGroups[1] || sign in listOf("-", ".", ":", ";")) -> Reading.Speak
        else -> Reading.Tone
    }
}
fun SymbolProfile.change(signs: Collection<String>, choose: (String) -> Reading): SymbolProfile {
    val result = rules.toMutableMap()
    signs.forEach { result[it] = SymbolRule(choose(it), rules[it]?.word.orEmpty()) }
    return SymbolProfile(Preset.Custom, result, if (preset == Preset.Custom) base else preset)
}

data class Direction(val text: String, val stress: List<Int>)
fun direct(raw: String, profile: SymbolProfile, ru: Boolean, numbers: Boolean, dictionary: Map<String, String>): Direction {
    var soft = 0
    var emphasis = 0
    val stress = mutableListOf<Int>()
    val words = tokenize(raw)
    var next = 0
    fun mark(before: Int) {
        while (next < words.size && words[next].start < before) {
            stress.add(if (soft > 0) -1 else emphasis)
            next++
        }
    }
    val literal = profile.preset == Preset.Literal || profile.preset == Preset.Custom && profile.base == Preset.Literal
    val source = if (literal) raw.replace(Regex("[\\p{L}\\p{N}]")) { " " + it.value + " " } else raw
    val line = marks.replace(source) { found ->
        val s = found.value
        val i = found.range.first
        mark(i)
        val prev = source.getOrNull(i - 1)
        val after = source.getOrNull(found.range.last + 1)
        val bullet = s in listOf("*", "-", "#", ">") && after?.isWhitespace() == true && (i == 0 || prev == '\n')
        when (profile.mode(s)) {
            Reading.Speak -> " " + (profile.rules[s]?.word?.takeIf { it.isNotBlank() } ?: signName(s, ru)) + " "
            Reading.Ignore -> ""
            Reading.Tone -> when {
                bullet -> ". "
                s == "*" || s == "**" || s == "_" -> {
                    emphasis = if (emphasis > 0) 0 else s.length
                    if (prev?.isLetterOrDigit() == true && after?.isLetterOrDigit() == true) " " else ""
                }
                s in listOf("(", "[", "{") -> {
                    soft++
                    ", "
                }
                s in listOf(")", "]", "}") -> {
                    soft = max(0, soft - 1)
                    ", "
                }
                s in listOf("...", "…", "—", "–") -> "... "
                s in listOf(".", ",", "!", "?", ":", ";") -> s
                s in listOf("%", "₽") && numbers && (prev?.isDigit() == true || prev?.isWhitespace() == true && source.getOrNull(i - 2)?.isDigit() == true) -> s
                s in listOf("'", "’") && prev?.isLetter() == true && after?.isLetter() == true -> "'"
                s in listOf("/", "|", "-", "\\") -> ", "
                else -> " "
            }
        }
    }
    mark(source.length)
    val spoken = spokenText(if (numbers && !literal) normalize(line, ru) else line, dictionary)
    return Direction(spoken.replace(Regex("""[^\p{L}\p{M}\p{N}\s.,!?:;']"""), " ").trim().trimStart('.', ',', ' '), stress)
}

// Shape the already synthesized phrase, avoiding a fresh model invocation for every emphasis.
fun shape(samples: FloatArray, cues: List<Cue>, stress: List<Int>, expression: Float) {
    if (expression == 0f) return
    cues.forEachIndexed { index, cue ->
        val weight = stress.getOrNull(index) ?: 0
        if (weight == 0) return@forEachIndexed
        val start = (cue.ms.toLong() * RATE / 1000).toInt().coerceIn(0, samples.size)
        val end = (cue.end.toLong() * RATE / 1000).toInt().coerceIn(start, samples.size)
        val n = end - start
        if (n < 2) return@forEachIndexed
        val amount = weight * expression
        val input = samples.copyOfRange(start, end)
        for (i in input.indices) {
            val x = i.toDouble() / (n - 1)
            val arc = sin(PI * x)
            val at = (i - amount * n * .009 * arc * arc * sin(2 * PI * x)).coerceIn(0.0, n - 1.0)
            val j = at.toInt()
            val value = input[j] + (input[min(j + 1, n - 1)] - input[j]) * (at - j)
            samples[start + i] = (value * (1 + amount * arc * (if (weight < 0) .24 else .14))).toFloat()
        }
    }
}
