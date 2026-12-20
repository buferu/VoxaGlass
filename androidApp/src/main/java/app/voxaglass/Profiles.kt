package app.voxaglass

import android.content.Context
import android.util.AtomicFile
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import app.voxaglass.core.codec
import kotlinx.serialization.json.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val VOICE_ROOT = "https://raw.githubusercontent.com/buferu/VoxaGlass/voice-assets/bank-2"
private const val BANK = INDEX_URL

data class VoicePack(val size: Long, val sha: String, val url: String)

private val voiceId = Regex("[a-z]{2}_[A-Z]{2}-[a-z0-9_-]{1,60}")
private val checksum = Regex("[a-f0-9]{64}")

internal fun parseStudio(raw: String): List<Voice> {
    val root = codec.parseToJsonElement(raw).jsonObject
    require(root.getValue("version").jsonPrimitive.int == 2)
    val packs = root.getValue("packages").jsonObject.mapValues { (id, value) ->
        val pack = value.jsonObject
        val file = pack.getValue("file").jsonPrimitive.content
        val sha = pack.getValue("sha256").jsonPrimitive.content
        val bytes = pack.getValue("bytes").jsonPrimitive.long
        require(voiceId.matches(id) && file == "$id.vpack" && checksum.matches(sha) && bytes in 4096L..180_000_000L)
        VoicePack(bytes, sha, "$VOICE_ROOT/$file")
    }
    val ids = mutableSetOf<String>()
    val entries = root.getValue("voices").jsonArray.map { element ->
        val item = element.jsonObject
        fun field(key: String) = item.getValue(key).jsonPrimitive.content
        val id = field("id")
        val model = field("model")
        val speaker = field("speaker").toInt()
        val pitch = field("pitch").toFloat()
        val tempo = field("tempo").toFloat()
        val names = item.getValue("name").jsonObject
        fun label(lang: String) = names.getValue(lang).jsonPrimitive.content.also {
            require(it.isNotBlank() && it.length <= 48 && it.none(Char::isISOControl))
        }
        require(voiceId.matches(id) && ids.add(id) && id.take(5) == model.take(5))
        require(model in packs || voices.any { it.key == model })
        require(speaker in 0..(if (model == "en_US-libritts_r") 903 else 0))
        require(pitch in -6f..6f && tempo in .65f..1.5f)
        require(field("preview").matches(Regex("catalog/(samples|previews)/[A-Za-z0-9_-]+\\.ogg")))
        require(checksum.matches(field("sha256")) && field("category") in setOf("anime", "studio", "character", "retro"))
        Voice(
            id, label("en"), label("ru"), R.drawable.pearl, speaker, model, pitch, tempo,
            field("category"), field("preview"), field("sha256"), packs[model], avatar = item["avatarSha256"]?.jsonPrimitive?.content.orEmpty(),
            gender = item["gender"]?.jsonPrimitive?.content.orEmpty(), hz = item["hz"]?.jsonPrimitive?.int ?: 0,
        )
    }
    require(voices.all { base -> entries.any { it.key == base.key && it.model == base.key && it.pack == null } })
    require(entries.distinctBy { it.model to it.speaker }.size == entries.size)
    return entries
}

internal fun localModel(ctx: Context, key: String): File? {
    require(key.matches(Regex("[A-Za-z0-9_-]{1,72}")))
    return listOf(ctx.filesDir.resolve("packs/$key"), ctx.noBackupFilesDir.resolve("speech-1/$key"))
        .firstOrNull { it.resolve("model.onnx").length() > 4096 && it.resolve("tokens.txt").length() > 0 }
}

private fun cache(ctx: Context) = AtomicFile(ctx.filesDir.resolve("studio-voices-v2.json"))

fun studioProfiles(ctx: Context): List<Voice> = runCatching { parseStudio(cache(ctx).readFully().decodeToString()) }.getOrElse {
    parseStudio(ctx.assets.open("bank.json").bufferedReader().use { it.readText() })
}

fun refreshStudio(ctx: Context): List<Voice> {
    val prefs = ctx.getSharedPreferences("studio", Context.MODE_PRIVATE)
    val http = URL(BANK).openConnection() as HttpURLConnection
    http.connectTimeout = 7000
    http.readTimeout = 10000
    try {
        prefs.getString("catalog_data_etag", null)?.let { http.setRequestProperty("If-None-Match", it) }
        if (http.responseCode == 304) return studioProfiles(ctx)
        check(http.responseCode == 200)
        val data = codec.parseToJsonElement(http.inputStream.use { it.limited(1000000) }.decodeToString())
            .jsonObject.getValue("bank").toString().toByteArray()
        val parsed = parseStudio(data.decodeToString(throwOnInvalidSequence = true))
        val target = cache(ctx)
        val stream = target.startWrite()
        try {
            stream.write(data)
            target.finishWrite(stream)
        } catch (e: Exception) {
            target.failWrite(stream)
            throw e
        }
        prefs.edit().putString("catalog_data_etag", http.getHeaderField("ETag")).apply()
        return parsed
    } finally {
        http.disconnect()
    }
}

// Monograms stay sharp at every density. The signal around the edge is stable for each speaker.
private val inks = listOf(0xff134471, 0xff863550, 0xff28655e, 0xff623e87, 0xff963c29, 0xff344476, 0xff126482)

@Composable
fun Portrait(profile: Voice?, size: Int, modifier: Modifier = Modifier) {
    val key = profile?.key.orEmpty()
    val ctx = LocalStudio.current.app
    val digest = profile?.avatar.orEmpty()
    val portrait by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, digest) {
        if (checksum.matches(digest)) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val file = ctx.cacheDir.resolve("$digest.png")
                    val bytes = if (file.exists() && file.length() < 256000) {
                        file.readBytes()
                    } else {
                        val http = connection("https://raw.githubusercontent.com/buferu/VoxaGlass/catalog-data/avatars/$key.png")
                        try {
                            http.inputStream.use { it.limited(256000) }
                        } finally {
                            http.disconnect()
                        }
                    }
                    check(bytes.sha256() == digest)
                    if (!file.exists()) file.writeBytes(bytes)
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    portrait?.let {
        androidx.compose.foundation.Image(it, null, modifier.size(size.dp).clip(CircleShape))
        return
    }
    val seed = key.hashCode().ushr(1)
    val tone = Color(inks[(seed xor (seed ushr 11)) % inks.size])
    val name = if (LocalStudio.current.ru) profile?.ru else profile?.en
    val glyph = name.orEmpty().take(2).uppercase().ifEmpty { "♪" }
    Box(
        modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(tone, tone.copy(alpha = .88f)))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension * .44f
            repeat(44) { i ->
                val angle = (i * Math.PI / 22).toFloat()
                val unit = Offset(kotlin.math.cos(angle), kotlin.math.sin(angle))
                val length = if ((seed shr (i % 24)) and 1 == 1) .14f else .05f
                drawLine(
                    Color.White.copy(.65f),
                    center + unit * r,
                    center + unit * r * (1f - length),
                    r * .035f,
                    StrokeCap.Round,
                )
            }
        }
        Txt(glyph, (size * .30f).toInt(), Color.White, true, center = true, lines = 1)
    }
}
