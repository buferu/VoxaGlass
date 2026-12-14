package app.voxaglass

import android.content.Context
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.voxaglass.core.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

class Library(context: Context) : AutoCloseable {
    private val db: SQLiteConnection = BundledSQLiteDriver().open(
        context.getDatabasePath("studio.sqlite").apply { parentFile?.mkdirs() }.absolutePath,
    )

    init {
        db.execSQL("PRAGMA journal_mode=WAL")
        db.execSQL("PRAGMA foreign_keys=ON")
        db.prepare("PRAGMA user_version").use {
            it.step()
            if (it.getLong(0) == 0L) transaction {
                context.resources.openRawResource(R.raw.schema).bufferedReader().use { reader ->
                    reader.readText().split(';').filter(String::isNotBlank).forEach(db::execSQL)
                }
                db.execSQL("PRAGMA user_version=1")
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
        "SELECT snapshot_json FROM notebook_revisions WHERE notebook_id=? ORDER BY created_at DESC LIMIT 20", id,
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
            newId(), now, b.id,
        )
        write(
            "DELETE FROM notebook_revisions WHERE notebook_id=? AND id NOT IN (SELECT id FROM notebook_revisions WHERE notebook_id=? ORDER BY created_at DESC LIMIT 20)",
            b.id, b.id,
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
                key, b.id, i.toString(), c.text, c.note, now,
            )
            write("INSERT INTO cells_fts VALUES (?,?,?,?)", key, b.id, c.heading + "\n" + c.text, c.note)
        }
    }

    override fun close() = db.close()
}

object ProjectArchive {
    fun write(book: Book, out: OutputStream) {
        val manifest = buildJsonObject {
            put("version", 1)
            put("title", book.title)
            put("encrypted", false)
            put("voice_ids", JsonArray((book.cells.map { it.voice } + book.voice)
                .filter(String::isNotEmpty).distinct().map(::JsonPrimitive)))
        }
        ZipOutputStream(out).use { zip ->
            for ((file, text) in mapOf("manifest.json" to manifest.toString(), "notebook.json" to codec.encodeToString(book))) {
                zip.putNextEntry(ZipEntry(file))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }

    fun read(input: InputStream): Book {
        val files = mutableMapOf<String, String>()
        ZipInputStream(input).use { zip ->
            while (files.size < 2) {
                val entry = requireNotNull(zip.nextEntry)
                require(entry.name in listOf("manifest.json", "notebook.json") && entry.name !in files)
                files[entry.name] = zip.limited(4_000_000).decodeToString()
            }
        }
        val manifest = codec.parseToJsonElement(files.getValue("manifest.json")).jsonObject
        require(manifest["version"]?.jsonPrimitive?.int == 1 && manifest["encrypted"]?.jsonPrimitive?.boolean != true)
        return codec.decodeFromString<Book>(files.getValue("notebook.json")).validate()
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
