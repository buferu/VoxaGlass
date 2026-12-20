package app.voxaglass.core

/** A null property leaves each cell's existing value unchanged. */
data class CellChanges(
    val text: String? = null,
    val heading: String? = null,
    val find: String = "",
    val replacement: String = "",
    val note: String? = null,
    val voice: String? = null,
    val speed: Float? = null,
    val before: Int? = null,
    val after: Int? = null,
    val pitch: Float? = null,
    val gain: Float? = null,
    val muted: Boolean? = null,
    val collapsed: Boolean? = null,
)

fun Book.updateCells(ids: Set<String>, change: CellChanges): Book {
    require(ids.isNotEmpty())
    require(cells.count { it.id in ids } == ids.size)
    return copy(
        cells = cells.map { cell ->
            if (cell.id !in ids) return@map cell
            val body = change.text ?: if (change.find.isEmpty()) {
                cell.text
            } else {
                cell.text.replace(change.find, change.replacement)
            }
            require(body.isNotBlank())
            cell.copy(
                text = body, heading = change.heading ?: cell.heading, note = change.note ?: cell.note, voice = change.voice ?: cell.voice,
                speed = change.speed ?: cell.speed, pause = change.after ?: cell.pause,
                before = change.before ?: cell.before, pitch = change.pitch ?: cell.pitch,
                gain = change.gain ?: cell.gain, muted = change.muted ?: cell.muted,
                collapsed = change.collapsed ?: cell.collapsed,
            )
        },
    ).validate()
}

// A manual player choice replaces the current explicit role only, never the other speakers.
fun Book.withReadingVoice(key: String, current: Int, inPlayer: Boolean): Book {
    val old = cells.getOrNull(current)
    val next = copy(voice = key)
    return if (inPlayer && old != null && old.voice.isNotEmpty()) next.replace(old.copy(voice = "")) else next
}
