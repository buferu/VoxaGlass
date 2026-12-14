package app.voxaglass

import android.content.Context
import android.util.AtomicFile
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.voxaglass.core.codec
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.json.*

private const val BANK = "https://raw.githubusercontent.com/buferu/VoxaGlass/main/catalog/studio/bank.json"

internal fun parseStudio(raw: String): List<Voice> {
    val root = codec.parseToJsonElement(raw).jsonObject
    require(root.getValue("version").jsonPrimitive.int == 1)
    val ids = mutableSetOf<String>()
    val slots = mutableSetOf<Int>()
    val entries = root.getValue("voices").jsonArray.map { element ->
        val item = element.jsonObject
        val id = item.getValue("id").jsonPrimitive.content
        val model = item.getValue("model").jsonPrimitive.content
        val preset = voices.first { it.key == model }
        val slot = item.getValue("portrait").jsonPrimitive.int
        val speaker = item.getValue("speaker").jsonPrimitive.int
        val pitch = item.getValue("pitch").jsonPrimitive.float
        val tempo = item.getValue("tempo").jsonPrimitive.float
        val name = item.getValue("name").jsonObject
        fun label(lang: String) = name.getValue(lang).jsonPrimitive.content.also {
            require(it.isNotBlank() && it.length <= 48 && it.none(Char::isISOControl))
        }
        require(id.matches(Regex("[a-z]{2}_[A-Z]{2}-[a-z0-9_-]+")) && ids.add(id))
        require(id.take(5) == model.take(5) && slot in 0..35 && slots.add(slot))
        require(speaker in 0..(if (model == "en_US-libritts_r") 903 else 0))
        require(pitch in -6f..6f && tempo in .65f..1.5f)
        Voice(id, label("en"), label("ru"), preset.art, speaker, model, slot, pitch, tempo)
    }
    require(voices.all { base -> entries.any { it.key == base.key && it.model == base.key } })
    require(entries.distinctBy { it.model to it.speaker }.size == entries.size)
    return entries
}

private fun cache(ctx: Context) = AtomicFile(ctx.filesDir.resolve("studio-voices.json"))

fun studioProfiles(ctx: Context): List<Voice> =
    runCatching { parseStudio(cache(ctx).readFully().decodeToString()) }.getOrElse {
        parseStudio(ctx.assets.open("bank.json").bufferedReader().use { it.readText() })
    }

fun refreshStudio(ctx: Context): List<Voice> {
    val prefs = ctx.getSharedPreferences("studio", Context.MODE_PRIVATE)
    val http = URL(BANK).openConnection() as HttpURLConnection
    http.connectTimeout = 7000
    http.readTimeout = 10000
    try {
        prefs.getString("bank_etag", null)?.let { http.setRequestProperty("If-None-Match", it) }
        if (http.responseCode == 304) return studioProfiles(ctx)
        check(http.responseCode == 200)
        val data = http.inputStream.use { it.limited(256000) }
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
        prefs.edit().putString("bank_etag", http.getHeaderField("ETag")).apply()
        return parsed
    } finally { http.disconnect() }
}

private var portraitSheet: ImageBitmap? = null

@Composable
fun Portrait(profile: Voice?, size: Int, modifier: Modifier = Modifier) {
    val slot = profile?.portrait ?: -1
    if (slot < 0) {
        Art(profile?.art ?: R.drawable.globe, size, modifier)
        return
    }
    val resources = LocalContext.current.resources
    val atlas = remember(resources) {
        portraitSheet ?: android.graphics.BitmapFactory.decodeResource(resources, R.drawable.portraits)
            .asImageBitmap().also { portraitSheet = it }
    }
    val painter = remember(atlas, slot) {
        val width = atlas.width / 6
        val height = atlas.height / 6
        val pad = width / 28
        BitmapPainter(atlas, IntOffset(slot % 6 * width + pad, slot / 6 * height + pad),
            IntSize(width - pad * 2, height - pad * 2))
    }
    Image(painter, null, modifier.size(size.dp).clip(CircleShape))
}
