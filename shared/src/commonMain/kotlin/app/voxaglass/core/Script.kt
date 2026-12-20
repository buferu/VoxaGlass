package app.voxaglass.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import kotlin.random.Random

val codec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
fun newId(): String = Random.nextLong().toULong().toString(16) + Random.nextLong().toULong().toString(16)

@Serializable
data class Cell(
    val text: String,
    val id: String = newId(),
    val note: String = "",
    val voice: String = "",
    val speed: Float = 1f,
    val pause: Int = 350,
    val before: Int = 0,
    val muted: Boolean = false,
    val collapsed: Boolean = false,
    val gain: Float = 0f,
    val pitch: Float = 0f,
    val heading: String = "",
    val pan: Float = 0f,
    val section: String = "",
    val chips: List<String> = emptyList(),
) {
    val words get() = tokenize(text)
    fun estimate(speedFactor: Float) = if (muted) {
        0
    } else {
        (words.size * 410 / (speed * speedFactor)).roundToInt() + pause + before
    }
}

@Serializable
data class Book(
    val title: String,
    val cells: List<Cell>,
    val id: String = newId(),
    val folder: String = "",
    val tags: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val deleted: Long = 0,
    val rules: Map<String, String> = emptyMap(),
    val voice: String = "",
    val speed: Float = 1f,
    val continuous: Boolean = false,
    val modified: Long = 0,
    val created: Long = 0,
    val snapshot: String = "",
    val symbols: SymbolProfile? = null,
    val cast: Map<String, Delivery> = emptyMap(),
) {
    val text get() = cells.joinToString("\n\n") { it.text }
    val duration get() = cells.sumOf { it.estimate(speed) }
    fun replace(cell: Cell) = copy(cells = cells.map { if (it.id == cell.id) cell else it })
    fun split(index: Int, at: Int): Book {
        val c = cells[index]
        if (at !in 1 until c.text.length) return this
        val first = c.text.take(at).trimEnd()
        val second = c.text.drop(at).trimStart()
        if (first.isEmpty() || second.isEmpty()) return this
        return copy(
            cells = cells.toMutableList().apply {
                set(index, c.copy(text = first, pause = 0))
                add(index + 1, c.copy(id = newId(), text = second, note = "", heading = "", before = 0))
            },
        )
    }

    fun validate(): Book {
        require(title.isNotBlank() && cells.size in 0..10000)
        require(speed in .1f..5f && cells.distinctBy { it.id }.size == cells.size)
        require(
            cells.all {
                it.pan in -1f..1f &&
                    it.speed in .1f..5f &&
                    it.gain in -24f..12f &&
                    it.pitch in -12f..12f &&
                    it.pause in 0..60000 &&
                    it.before in 0..60000 &&
                    it.text.length <= 200000 &&
                    it.heading.length <= 240
            },
        )
        return this
    }

    fun pace(seconds: Int): Float {
        val spoken = cells.sumOf { it.estimate(1f) }
        val silence = cells.filterNot { it.muted }.sumOf { it.pause + it.before }
        val available = (seconds * 1000L - silence).coerceAtLeast(1)
        return (((spoken - silence) * 100f / available).roundToInt() / 100f).coerceIn(.1f, 5f)
    }
}

data class Token(val start: Int, val end: Int, val value: String)

private val wordPattern = Regex("""\d{1,2}\.\d{1,2}\.\d{4}|\d+(?:[ \u00a0\u202f]\d{3})*(?:[.,]\d+)?(?:[ \u00a0]?[₽%])?|[\p{L}\p{M}\d+]+(?:[’'\-][\p{L}\p{M}\d]+)*""")
fun tokenize(text: String): List<Token> = wordPattern.findAll(text).map { Token(it.range.first, it.range.last + 1, it.value) }.toList()

fun paragraphs(text: String): List<Cell> = text.lineSequence().map { it.trim() }
    .filter { it.isNotEmpty() }.map { Cell(it) }.toList()

fun dialogue(text: String, voices: List<String>): List<Cell> {
    val speakers = mutableMapOf<String, String>()
    return paragraphs(text).map {
        val speaker = it.text.substringBefore(':', "").trim()
        val line = it.text.substringAfter(':').trim()
        if (speaker.length !in 1..36 || line.isBlank() || voices.isEmpty()) {
            it
        } else {
            it.copy(
                note = speaker,
                text = line,
                voice = speakers.getOrPut(speaker) { voices[speakers.size % voices.size] },
            )
        }
    }
}

fun Int.timer(): String {
    val seconds = coerceAtLeast(0) / 1000
    return (seconds / 60).toString().padStart(2, '0') + ":" + (seconds % 60).toString().padStart(2, '0')
}

fun cellCount(n: Int, ru: Boolean): String {
    val unit = when {
        !ru -> if (n == 1) "cell" else "cells"
        n % 100 in 11..14 -> "ячеек"
        n % 10 == 1 -> "ячейка"
        n % 10 in 2..4 -> "ячейки"
        else -> "ячеек"
    }
    return "$n $unit"
}

fun voiceFor(text: String, selected: String, auto: Boolean): String {
    val ru = text.count { it in 'А'..'я' || it in "ёЁ" }
    val en = text.count { it in 'a'..'z' || it in 'A'..'Z' }
    return when {
        !auto || ru + en == 0 -> selected
        ru > en && selected.startsWith("en_") -> "ru_RU-dmitri"
        en > ru && selected.startsWith("ru_") -> "en_US-ljspeech"
        else -> selected
    }
}

fun spokenText(text: String, rules: Map<String, String>): String {
    val replaced = rules.entries.sortedByDescending { it.key.length }.fold(text) { s, (source, value) ->
        if (source.isBlank()) s else s.replace(source, value, ignoreCase = true)
    }
    return replaced.replace(Regex("""\+([аеёиоуыэюя])""", RegexOption.IGNORE_CASE)) { it.groupValues[1] + "\u0301" }
        .replace(Regex("""(\d)\s*₽""")) {
            val number = replaced.take(it.range.first + 1).takeLastWhile { c -> c.isDigit() }.takeLast(2).toInt()
            val suffix = when {
                number in 11..14 -> "рублей"
                number % 10 == 1 -> "рубль"
                number % 10 in 2..4 -> "рубля"
                else -> "рублей"
            }
            it.groupValues[1] + " " + suffix
        }
}

data class Cue(val index: Int, val ms: Int, val end: Int, val text: String)

// Anchor predicted word boundaries at nearby energy minima without dropping short words.
fun align(words: List<Token>, samples: FloatArray, rate: Int): List<Cue> {
    if (words.isEmpty() || samples.isEmpty()) return emptyList()
    val weights = words.map { 2 + it.value.length.coerceAtMost(14) }
    val total = weights.sum()
    val hop = (rate / 100).coerceAtLeast(1)
    var weighted = 0L
    var prev = 0
    return words.mapIndexed { i, word ->
        weighted += weights[i]
        val target = (samples.size * weighted / total).toInt()
        val radius = minOf(hop * 9, (target - prev).coerceAtLeast(0) / 3)
        var boundary = target
        if (i < words.lastIndex && radius > hop) {
            var minimum = Float.MAX_VALUE
            for (p in target - radius..minOf(target + radius, samples.size - hop) step hop) {
                var energy = 0f
                for (s in p until p + hop) energy += samples[s] * samples[s]
                val error = energy / hop + .001f * kotlin.math.abs(p - target) / radius
                if (error < minimum) {
                    minimum = error
                    boundary = p
                }
            }
        }
        boundary = boundary.coerceIn(prev, samples.size)
        Cue(i, (prev * 1000L / rate).toInt(), (boundary * 1000L / rate).toInt(), word.value)
            .also { prev = boundary }
    }
}

fun subtitles(cues: List<Cue>, vtt: Boolean): String = buildString {
    if (vtt) append("WEBVTT\n\n")
    fun time(ms: Int) = listOf(ms / 3600000, ms / 60000 % 60, ms / 1000 % 60)
        .joinToString(":") { it.toString().padStart(2, '0') } +
        (if (vtt) "." else ",") + (ms % 1000).toString().padStart(3, '0')
    cues.forEachIndexed { index, cue ->
        appendLine(index + 1)
        appendLine(time(cue.ms) + " --> " + time(cue.end))
        appendLine(cue.text)
        appendLine()
    }
}
