package app.voxaglass

import android.content.Context
import android.net.Uri
import android.text.Html
import app.voxaglass.core.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

const val INDEX_URL = "https://raw.githubusercontent.com/buferu/VoxaGlass/catalog-data/index.json"

data class Remote(
    val source: String,
    val url: String,
    val hash: String,
    val name: String,
    val ru: String,
    val pack: Boolean,
    val profile: Voice? = null,
    val language: String = "",
    val category: String = "",
    val count: Int = 0,
    val duration: Int = 0,
    val modified: Long = 0L,
)

internal fun connection(text: String, github: Boolean = true): HttpURLConnection {
    val url = URL(text)
    require(url.protocol == "https" && url.userInfo == null)
    if (github) require(url.host in setOf("raw.githubusercontent.com", "github.com", "objects.githubusercontent.com"))
    return (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 10000
        readTimeout = 16000
        setRequestProperty("Accept-Encoding", "identity")
    }
}

fun readArticle(url: String): String {
    val http = connection(url, false)
    try {
        val html = http.inputStream.use { it.limited(3_000_000).decodeToString() }
        val body = Regex("(?is)<article[^>]*>(.*?)</article>").find(html)?.groupValues?.get(1) ?: html
        return Html.fromHtml(
            body.replace(Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>"), ""),
            Html.FROM_HTML_MODE_COMPACT,
        ).toString().trim()
    } finally {
        http.disconnect()
    }
}

fun sourceIndex(ctx: Context, url: String, offline: Boolean): List<Remote> {
    val dest = File(ctx.filesDir, url.toByteArray().sha256() + ".json")
    val etag = File(dest.path + ".etag")
    var fresh: String? = null
    var tag = ""
    if (!offline) {
        val http = connection(url)
        try {
            if (etag.exists() && dest.exists()) http.setRequestProperty("If-None-Match", etag.readText())
            if (http.responseCode != 304) {
                fresh = http.inputStream.use { it.limited(1_000_000).decodeToString() }
                tag = http.getHeaderField("ETag").orEmpty()
            }
        } finally {
            http.disconnect()
        }
    }
    val raw = fresh ?: if (dest.isFile) dest.readText() else return emptyList()
    val root = codec.parseToJsonElement(raw).jsonObject
    require(root["schemaVersion"]?.jsonPrimitive?.int == 2)
    val entries = listOf("scripts", "voices").flatMap { kind ->
        root[kind]?.jsonArray.orEmpty().map { entry ->
            val o = entry.jsonObject
            val name = o.getValue(if (kind == "voices") "name" else "title").jsonObject
            val hash = o.getValue("sha256").jsonPrimitive.content
            require(hash.matches(Regex("[0-9a-f]{64}")))
            val link = o.getValue("downloadUrl").jsonPrimitive.content
            val en = name.getValue("en").jsonPrimitive.content
            val ru = name.getValue("ru").jsonPrimitive.content
            val profile = if (kind == "voices") {
                val key = o.getValue("id").jsonPrimitive.content
                require(key.matches(Regex("[a-zA-Z0-9_-]{1,72}")))
                val sample = o.getValue("previewUrl").jsonPrimitive.content
                require(sample.startsWith("https://"))
                Voice(
                    key, en, ru, R.drawable.pearl, category = o.getValue("category").jsonPrimitive.content,
                    sample = sample, checksum = sample.toByteArray().sha256(),
                    pack = VoicePack(0, hash, link), langCode = o.getValue("language").jsonPrimitive.content.take(2).lowercase(),
                )
            } else {
                null
            }
            Remote(
                url, link, hash, en, ru, kind == "voices", profile, o["language"]?.jsonPrimitive?.content.orEmpty(),
                o["category"]?.jsonPrimitive?.content.orEmpty(), o["cellsCount"]?.jsonPrimitive?.int ?: 0,
                o["durationMs"]?.jsonPrimitive?.int ?: 0, o["modified"]?.jsonPrimitive?.long ?: 0L,
            )
        }
    }
    if (fresh != null) {
        dest.writeText(fresh)
        etag.writeText(tag)
    }
    return entries
}

suspend fun fetchVerified(ctx: Context, entry: Remote, report: (Int) -> Unit): File {
    val file = File(ctx.cacheDir, entry.hash + if (entry.pack) ".vpack" else ".asuf")
    val part = File(file.path + ".part")
    val max = 180_000_000L
    repeat(3) { attempt ->
        val http = connection(entry.url)
        try {
            if (part.exists()) http.setRequestProperty("Range", "bytes=" + part.length() + "-")
            val append = http.responseCode == 206
            if (http.responseCode == 416) part.delete()
            val expected = http.contentLengthLong + if (append) part.length() else 0
            require(expected <= max)
            http.inputStream.use { input ->
                FileOutputStream(part, append).use { output ->
                    var last = -1
                    val bytes = ByteArray(65536)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val size = input.read(bytes)
                        if (size == -1) break
                        output.write(bytes, 0, size)
                        val length = output.channel.position()
                        require(length <= max)
                        if (expected > 0) {
                            val value = (length * 100 / expected).toInt().coerceIn(0, 100)
                            if (value != last) {
                                report(value)
                                last = value
                            }
                        }
                    }
                }
            }
            val digest = MessageDigest.getInstance("SHA-256")
            part.inputStream().use { src ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = src.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            if (digest.digest().joinToString("") { "%02x".format(it) } != entry.hash) {
                part.delete()
                error("Checksum mismatch")
            }
            check(part.renameTo(file))
            return file
        } catch (e: IOException) {
            if (attempt == 2) throw e
            delay(600L shl attempt)
        } finally {
            http.disconnect()
        }
    }
    error("Download failed")
}

private fun packInfo(root: File): Voice {
    val meta = codec.parseToJsonElement(root.resolve("voice.json").readText()).jsonObject
    fun key(name: String) = meta.getValue(name).jsonPrimitive.content
    val id = key("id")
    require(id.matches(Regex("[A-Za-z0-9_-]{1,72}")) && voices.none { it.key == id })
    require(key("engine").startsWith("sherpa_vits") && key("license").isNotBlank())
    require(root.resolve("model.onnx").length() > 4096 && root.resolve("tokens.txt").length() > 0)
    return Voice(id, key("name_en"), key("name_ru"), R.drawable.pearl)
}

fun installed(ctx: Context) = File(ctx.filesDir, "packs").listFiles().orEmpty().mapNotNull {
    runCatching { packInfo(it) }.getOrNull()
}

internal fun install(ctx: Context, zip: ZipInputStream, expected: String? = null): Voice {
    val stage = File(ctx.filesDir, "incoming-" + newId())
    check(stage.mkdir())
    try {
        repeat(16) {
            val entry = zip.nextEntry ?: return@repeat
            val name = entry.name
            require(name in setOf("voice.json", "model.onnx", "tokens.txt", "cover.webp", "sample_preview.ogg", "LICENSE"))
            val output = stage.resolve(name)
            require(!output.exists())
            val max = if (name == "model.onnx") 180_000_000 else 1_000_000
            output.outputStream().use { target ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = zip.read(buf)
                    if (n < 0) break
                    target.write(buf, 0, n)
                    require(target.channel.position() <= max)
                }
            }
        }
        val voice = packInfo(stage)
        require(expected == null || voice.key == expected)
        val root = File(ctx.filesDir, "packs").apply { mkdirs() }
        check(stage.renameTo(root.resolve(voice.key)))
        return voice
    } finally {
        stage.listFiles()?.forEach { it.delete() }
        stage.delete()
    }
}

fun importFile(ctx: Context, uri: Uri): Any {
    val name = if (uri.scheme == "content") {
        ctx.contentResolver.query(uri, arrayOf("_display_name"), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } else {
        uri.lastPathSegment
    }
    val ext = name.orEmpty().substringAfterLast('.').lowercase()
    return requireNotNull(ctx.contentResolver.openInputStream(uri)).buffered().use { stream ->
        stream.mark(8)
        val first = stream.read()
        val second = stream.read()
        stream.reset()
        when {
            ext == "vpack" -> ZipInputStream(stream).use { install(ctx, it) }
            ext == "docx" || ext == "epub" -> ZipInputStream(stream).use { zip ->
                val contents = StringBuilder()
                var remaining = 8_000_000
                var count = 0
                while (true) {
                    val file = zip.nextEntry ?: break
                    require(++count < 1000)
                    val bytes = zip.limited(remaining)
                    remaining -= bytes.size
                    if (file.name == "word/document.xml" || file.name.endsWith("html")) {
                        val xml = bytes.decodeToString().replace("</w:p>", "<br>")
                        contents.appendLine(Html.fromHtml(xml, Html.FROM_HTML_MODE_LEGACY).toString())
                    }
                }
                contents.toString().also { require(it.isNotBlank()) }
            }
            first == 80 && second == 75 -> {
                val id = newId()
                val dir = ctx.filesDir.resolve("projects/$id")
                try {
                    ProjectArchive.read(stream, dir).copy(id = id, deleted = 0L, archived = false)
                } catch (e: Exception) {
                    dir.deleteRecursively()
                    throw e
                }
            }
            else -> {
                val text = stream.limited(2_000_000).decodeToString(throwOnInvalidSequence = true)
                require('\u0000' !in text)
                when (ext) {
                    "srt", "vtt" -> text.lines().filterNot {
                        it.contains("-->") || it.trim().toIntOrNull() != null || it == "WEBVTT"
                    }.joinToString("\n")
                    "html", "htm", "fb2" -> Html.fromHtml(text, Html.FROM_HTML_MODE_COMPACT).toString()
                    else -> text
                }
            }
        }
    }
}
