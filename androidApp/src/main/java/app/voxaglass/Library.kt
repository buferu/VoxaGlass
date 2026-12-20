package app.voxaglass

import android.content.Context
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.voxaglass.core.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class Library(context: Context) : AutoCloseable {
    private val db: SQLiteConnection = BundledSQLiteDriver().open(
        context.getDatabasePath("studio.sqlite").apply { parentFile?.mkdirs() }.absolutePath,
    )

    init {
        db.execSQL("PRAGMA journal_mode=WAL")
        db.execSQL("PRAGMA foreign_keys=ON")
        db.prepare("PRAGMA user_version").use {
            it.step()
            if (it.getLong(0) == 0L) {
                transaction {
                    context.resources.openRawResource(R.raw.schema).bufferedReader().use { reader ->
                        reader.readText().split(';').filter(String::isNotBlank).forEach(db::execSQL)
                    }
                    db.execSQL("PRAGMA user_version=1")
                }
            }
        }
        val cutoff = System.currentTimeMillis() - 30L * 86400000
        transaction {
            db.execSQL("DELETE FROM cells_fts WHERE notebook_id IN (SELECT id FROM notebooks WHERE deleted_at < $cutoff)")
            db.execSQL("DELETE FROM notebooks WHERE deleted_at < $cutoff")
        }
    }

    private fun transaction(block: () -> Unit) {
        db.execSQL("BEGIN IMMEDIATE")
        try {
            block()
            db.execSQL("COMMIT")
        } catch (e: Throwable) {
            db.execSQL("ROLLBACK")
            throw e
        }
    }

    private fun write(sql: String, vararg args: String?) {
        db.prepare(sql).use { stmt ->
            args.forEachIndexed { i, arg ->
                if (arg == null) stmt.bindNull(i + 1) else stmt.bindText(i + 1, arg)
            }
            stmt.step()
        }
    }

    private fun books(sql: String, vararg args: String) = buildList {
        db.prepare(sql).use { stmt ->
            args.forEachIndexed { i, arg -> stmt.bindText(i + 1, arg) }
            while (stmt.step()) add(codec.decodeFromString<Book>(stmt.getText(0)))
        }
    }

    fun all() = books("SELECT payload FROM notebooks ORDER BY is_pinned DESC, updated_at DESC")
    fun history(id: String) = books(
        "SELECT snapshot_json FROM notebook_revisions WHERE notebook_id=? ORDER BY created_at DESC LIMIT 20",
        id,
    )

    fun search(query: String): Set<String> {
        val filter = tokenize(query).joinToString(" AND ") { "\"${it.value}\"*" }
        if (filter.isEmpty()) return emptySet()
        return buildSet {
            db.prepare("SELECT DISTINCT notebook_id FROM cells_fts WHERE cells_fts MATCH ?").use {
                it.bindText(1, filter)
                while (it.step()) add(it.getText(0))
            }
        }
    }

    fun save(b: Book) = transaction { writeBook(b) }

    fun saveTogether(books: List<Book>) = transaction { books.forEach(::writeBook) }

    private fun writeBook(b: Book) {
        b.validate()
        val now = b.modified.toString()
        write(
            "INSERT INTO notebook_revisions(id,notebook_id,snapshot_json,created_at) SELECT ?,id,payload,? FROM notebooks WHERE id=?",
            newId(),
            now,
            b.id,
        )
        write(
            "DELETE FROM notebook_revisions WHERE notebook_id=? AND id NOT IN (SELECT id FROM notebook_revisions WHERE notebook_id=? ORDER BY created_at DESC LIMIT 20)",
            b.id,
            b.id,
        )
        write(
            """INSERT INTO notebooks(id,title,default_voice_id,created_at,updated_at,deleted_at,is_pinned,payload)
               VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET title=excluded.title,
               default_voice_id=excluded.default_voice_id, updated_at=excluded.updated_at,
               deleted_at=excluded.deleted_at,is_pinned=excluded.is_pinned,payload=excluded.payload""",
            b.id, b.title, b.voice, now, now, b.deleted.takeIf { it > 0 }?.toString(),
            if (b.pinned) "1" else "0", codec.encodeToString(b),
        )
        write("DELETE FROM cells_fts WHERE notebook_id=?", b.id)
        write("DELETE FROM cells WHERE notebook_id=?", b.id)
        b.cells.forEachIndexed { i, c ->
            val key = b.id + ":" + c.id
            write(
                "INSERT INTO cells(id,notebook_id,sort_order,raw_text,director_note,updated_at) VALUES (?,?,?,?,?,?)",
                key,
                b.id,
                i.toString(),
                c.text,
                c.note,
                now,
            )
            write("INSERT INTO cells_fts VALUES (?,?,?,?)", key, b.id, c.heading + "\n" + c.text, c.note)
        }
    }

    fun purge(id: String) = transaction {
        write("DELETE FROM cells_fts WHERE notebook_id=?", id)
        write("DELETE FROM notebooks WHERE id=?", id)
    }

    override fun close() = db.close()
}

@kotlinx.serialization.Serializable
data class NotebookSettings(
    val sound: Sound = Sound(),
    val pacing: Pacing = Pacing(),
    val voice: String = "",
    val auto: Boolean = true,
    val headings: Boolean = false,
    val font: Int = 0,
    val size: Float = 24f,
    val line: Float = 1.4f,
    val theme: Int = 0,
    val dictionary: Map<String, String> = emptyMap(),
    val speed: Float = 1f,
    val optics: Optics = Optics(),
    val metadata: Publication = Publication(),
) {
    init {
        require(sound.bands.size == 10 && sound.bands.all { it in -9..9 } && sound.room in 0..40)
        require(font in 0..3 && size in 16f..48f && line in 1.15f..1.9f && theme in 0..11)
        require(speed in .1f..5f && voice.matches(Regex("[a-zA-Z0-9_-]{0,72}")))
    }
}

@kotlinx.serialization.Serializable
data class Publication(
    val category: String = "",
    val tags: String = "",
    val description: String = "",
    val author: String = "",
    val language: String = "en",
) {
    init {
        require(category.length <= 100 && tags.length <= 1024 && description.length <= 1000 && author.length <= 120)
        require(language.matches(Regex("[a-z]{2}")))
    }
}

object ProjectArchive {
    private val allowed = Regex("(media|audio_cache)/[A-Za-z0-9_-]{1,120}[.][a-zA-Z0-9]{1,5}")
    fun write(book: Book, out: OutputStream, assets: List<java.io.File> = emptyList()) {
        book.validate()
        val settings = book.snapshot.ifEmpty { codec.encodeToString(NotebookSettings(dictionary = book.rules, speed = book.speed)) }
        val pub = codec.decodeFromString<NotebookSettings>(settings).metadata
        val manifest = buildJsonObject {
            put("version", 2)
            put("schemaVersion", 2)
            put("title", book.title)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("category", pub.category)
            put("author", pub.author)
            put("description", pub.description)
            put("language", pub.language)
            put("tags", JsonArray(pub.tags.ifBlank { book.tags }.split(',').map(String::trim).filter(String::isNotEmpty).map(::JsonPrimitive)))
            put("encrypted", false)
            put("bound", book.snapshot.isNotEmpty())
            put("durationMs", book.duration)
            put(
                "voice_ids",
                JsonArray(
                    (book.cells.map { it.voice } + book.voice)
                        .filter(String::isNotEmpty).distinct().map(::JsonPrimitive),
                ),
            )
        }
        val notebook = codec.encodeToString(book.copy(snapshot = "")).toByteArray()
        require(notebook.size <= 16_000_000 && settings.toByteArray().size <= 4_000_000)
        require(assets.size <= 1024 && assets.sumOf { it.length() } <= 128_000_000L)
        ZipOutputStream(out).use { zip ->
            for ((file, bytes) in mapOf(
                "manifest.json" to manifest.toString().toByteArray(),
                "notebook.json" to notebook,
                "settings_snapshot.json" to settings.toByteArray(),
            )) {
                zip.putNextEntry(ZipEntry(file))
                zip.write(bytes)
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry("media/"))
            zip.closeEntry()
            for (file in assets) {
                val name = file.parentFile!!.name + "/" + file.name
                require(allowed.matches(name))
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun read(input: InputStream, directory: java.io.File? = null): Book {
        val files = mutableMapOf<String, String>()
        val seen = mutableSetOf<String>()
        var budget = 128_000_000L
        ZipInputStream(input).use { zip ->
            while (true) {
                val name = zip.nextEntry?.name ?: break
                require(seen.size < 1030 && seen.add(name))
                when (name) {
                    "manifest.json", "notebook.json", "settings_snapshot.json" ->
                        files[name] = zip.limited(if (name == "notebook.json") 16_000_000 else 4_000_000).decodeToString(throwOnInvalidSequence = true)
                    "media/", "audio_cache/" -> require(zip.read() == -1)
                    else -> {
                        require(allowed.matches(name))
                        val file = directory?.resolve(name)
                        file?.parentFile?.mkdirs()
                        val buffer = ByteArray(32768)
                        file?.outputStream().use { output ->
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                budget -= n
                                require(budget >= 0)
                                output?.write(buffer, 0, n)
                            }
                        }
                    }
                }
            }
        }
        val manifest = codec.parseToJsonElement(files.getValue("manifest.json")).jsonObject
        val version = manifest.getValue("version").jsonPrimitive.int
        require(version in 1..2 && manifest["encrypted"]?.jsonPrimitive?.boolean != true)
        val b = codec.decodeFromString<Book>(files.getValue("notebook.json")).validate()
        if (version == 1) return b.copy(snapshot = "")
        require(manifest.getValue("schemaVersion").jsonPrimitive.int == 2 && manifest.getValue("title").jsonPrimitive.content == b.title)
        val raw = files.getValue("settings_snapshot.json")
        val settings = codec.decodeFromString<NotebookSettings>(raw)
        require(settings.dictionary == b.rules && settings.speed == b.speed)
        return b.copy(snapshot = if (manifest["bound"]?.jsonPrimitive?.boolean == false) "" else raw)
    }
}

fun InputStream.limited(max: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(16384)
    while (true) {
        val n = read(buffer)
        if (n < 0) return result.toByteArray()
        require(result.size() + n <= max)
        result.write(buffer, 0, n)
    }
}
