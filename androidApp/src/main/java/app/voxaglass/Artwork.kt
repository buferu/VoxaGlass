package app.voxaglass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

fun portraitOptions(size: Int) = BitmapFactory.Options().apply {
    inSampleSize = if (size <= 56) 4 else 2
}

@Volatile private var illustrationFiles: List<String>? = null

private fun sourcePortrait(ctx: Context, key: String): String {
    val names = illustrationFiles ?: ctx.assets.list("portraits").orEmpty().toList().also { illustrationFiles = it }
    val file = "$key.png"
    return if (file in names) file else names[key.hashCode().mod(names.size)]
}

fun loadPortrait(ctx: Context, key: String, size: Int) = runCatching {
    val options = portraitOptions(size)
    if (key.matches(Regex("[a-f0-9]{64}"))) {
        BitmapFactory.decodeFile(ctx.filesDir.resolve("characters/$key.png").path, options)
    } else {
        ctx.assets.open("portraits/" + sourcePortrait(ctx, key)).use { BitmapFactory.decodeStream(it, null, options) }
    }?.asImageBitmap()
}.getOrNull()

fun artwork(ctx: Context, uri: Uri): Bitmap {
    val resolver = ctx.contentResolver
    fun stream() = requireNotNull(resolver.openInputStream(uri))
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    stream().use { BitmapFactory.decodeStream(it, null, options) }
    require(options.outWidth > 0 && options.outHeight > 0)
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 2048) options.inSampleSize *= 2
    options.inJustDecodeBounds = false
    val input = stream().use { requireNotNull(BitmapFactory.decodeStream(it, null, options)) }
    val rotation = runCatching {
        stream().use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                6 -> 90
                3 -> 180
                8 -> 270
                else -> 0
            }
        }
    }.getOrDefault(0)
    if (rotation == 0) return input
    return Bitmap.createBitmap(input, 0, 0, input.width, input.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
}

fun crop(input: Bitmap, x: Float, y: Float, zoom: Float): Bitmap {
    val side = (minOf(input.width, input.height) / zoom).toInt().coerceAtLeast(1)
    val left = ((input.width - side) * x).toInt()
    val top = ((input.height - side) * y).toInt()
    return Bitmap.createBitmap(input, left, top, side, side)
}

fun remix(ctx: Context, v: Voice, delivery: app.voxaglass.core.Delivery, choices: List<Voice>, seed: Int): Bitmap {
    val index = (v.key + v.category + v.gender + delivery + seed).hashCode().mod(choices.size)
    val key = choices[index].key
    val model = ctx.assets.open("portraits/" + sourcePortrait(ctx, key)).use { BitmapFactory.decodeStream(it) }
    val matrix = ColorMatrix().apply {
        setSaturation(.62f + .17f * delivery.expression)
        postConcat(
            ColorMatrix().apply {
                setScale(1f + delivery.pitch / 100f, .94f + .04f * delivery.speed, .89f + .045f * (seed % 5), 1f)
            },
        )
    }
    return Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888).also {
        val canvas = Canvas(it)
        if (seed % 2 == 1) canvas.scale(-1f, 1f, 320f, 320f)
        canvas.drawBitmap(model, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) })
    }
}

fun saveArtwork(ctx: Context, input: Bitmap): String {
    val result = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
    Canvas(result).drawBitmap(input, null, Rect(0, 0, 640, 640), Paint(Paint.FILTER_BITMAP_FLAG))
    val dir = ctx.filesDir.resolve("characters").apply { mkdirs() }
    val temp = File.createTempFile("portrait", ".tmp", dir)
    try {
        temp.outputStream().use { check(result.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        val digest = temp.readBytes().sha256()
        val file = dir.resolve("$digest.png")
        check(file.exists() || temp.renameTo(file))
        return digest
    } finally {
        temp.delete()
    }
}
