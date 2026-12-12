package com.imhamiddev.musicplayer.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.imhamiddev.musicplayer.data.Song
import java.io.File
import java.io.FileOutputStream

private const val W = 1080
private const val H = 1920

/** The looks a story card can have. */
enum class CardTemplate { Classic, Minimal, Poster, Lyrics }

private fun Color.deepen(amount: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[2] = (hsv[2] * amount).coerceIn(0.18f, 0.6f)
    hsv[1] = hsv[1].coerceAtMost(0.9f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun makeLayout(text: String, paint: TextPaint, width: Int, maxLines: Int, align: Layout.Alignment): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

/** Draws [text] with its top-left at ([x], [y]) and returns how tall it turned out. */
private fun Canvas.textBlock(text: String, paint: TextPaint, x: Float, y: Float, width: Int, maxLines: Int, align: Layout.Alignment): Int {
    val l = makeLayout(text, paint, width, maxLines, align)
    save()
    translate(x, y)
    l.draw(this)
    restore()
    return l.height
}

private fun Canvas.wash(paint: Paint, top: Color, glow: Color) {
    paint.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), top.toArgb(), 0xFF0B0B0D.toInt(), Shader.TileMode.CLAMP)
    drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
    paint.shader = RadialGradient(W * 0.9f, H * 0.82f, W * 1.1f, (glow.toArgb() and 0x00FFFFFF) or (0xB0 shl 24), 0x00000000, Shader.TileMode.CLAMP)
    drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
    paint.shader = null
}

/** Copies the middle of [art] into [dst] without stretching it. */
private fun Canvas.cropInto(art: Bitmap, dst: RectF, paint: Paint) {
    val dstAspect = dst.width() / dst.height()
    val srcW: Int
    val srcH: Int
    if (art.width.toFloat() / art.height > dstAspect) {
        srcH = art.height
        srcW = (art.height * dstAspect).toInt()
    } else {
        srcW = art.width
        srcH = (art.width / dstAspect).toInt()
    }
    val l = (art.width - srcW) / 2
    val t = (art.height - srcH) / 2
    drawBitmap(art, Rect(l, t, l + srcW, t + srcH), dst, paint)
}

private fun Canvas.cover(paint: Paint, art: Bitmap?, rect: RectF, radius: Float, c1: Color, c2: Color) {
    paint.color = 0xFF202024.toInt()
    paint.setShadowLayer(70f, 0f, 36f, 0x88000000.toInt())
    drawRoundRect(rect, radius, radius, paint)
    paint.clearShadowLayer()
    if (art != null) {
        val save = save()
        clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
        cropInto(art, rect, paint)
        restoreToCount(save)
    } else {
        paint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, c1.toArgb(), c2.toArgb(), Shader.TileMode.CLAMP)
        drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
        paint.color = 0xE6FFFFFF.toInt()
        val cx = rect.centerX()
        val cy = rect.centerY()
        val k = rect.width() / 840f
        drawOval(RectF(cx - 150f * k, cy + 40f * k, cx - 30f * k, cy + 130f * k), paint)
        drawRect(cx - 50f * k, cy - 190f * k, cx - 20f * k, cy + 90f * k, paint)
        val flag = Path().apply {
            moveTo(cx - 20f * k, cy - 190f * k)
            cubicTo(cx + 80f * k, cy - 170f * k, cx + 130f * k, cy - 100f * k, cx + 110f * k, cy - 20f * k)
            cubicTo(cx + 100f * k, cy - 90f * k, cx + 60f * k, cy - 110f * k, cx - 20f * k, cy - 100f * k)
            close()
        }
        drawPath(flag, paint)
    }
}

private fun Canvas.waveform(paint: Paint, seed: Long, baseY: Float) {
    val rnd = java.util.Random(seed)
    val barW = 10f
    val gap = 12f
    val n = ((W - 160) / (barW + gap)).toInt()
    paint.color = 0x66FFFFFF
    for (i in 0 until n) {
        val h = 24f + rnd.nextFloat() * 90f
        val x = 80f + i * (barW + gap)
        drawRoundRect(RectF(x, baseY - h / 2, x + barW, baseY + h / 2), 5f, 5f, paint)
    }
}

private fun Canvas.footer(str: Strings) {
    val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt(); textSize = 34f; textAlign = Paint.Align.CENTER; letterSpacing = if (str.rtl) 0f else 0.12f
    }
    drawText(str.cardFooter, W / 2f, H - 90f, brand)
}

/** Draws a 1080x1920 story card for [song]. [lyricLines] is only used by the Lyrics look. */
fun renderSongCard(
    ctx: Context,
    song: Song,
    str: Strings,
    template: CardTemplate = CardTemplate.Classic,
    lyricLines: List<String> = emptyList(),
): Bitmap {
    val art = loadArt(ctx, song, 900)?.asAndroidBitmap()
    val palette = art?.let { extractPalette(it) }
    val c1 = (palette?.primary ?: Color(0xFF22C55E)).deepen(0.55f)
    val c2 = (palette?.secondary ?: Color(0xFFA3E635)).deepen(0.7f)

    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val cv = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val white = 0xFFFFFFFF.toInt()
    fun title(size: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = white; textSize = size; isFakeBoldText = true }
    fun sub(size: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = size }
    val artist = str.artist(song.artist)
    val textW = W - 160

    when (template) {
        CardTemplate.Classic -> {
            cv.wash(paint, c1, c2)
            val top = 330f
            cv.cover(paint, art, RectF(120f, top, 960f, top + 840f), 72f, c1, c2)
            var y = top + 840f + 90f
            y += cv.textBlock(song.title, title(72f), 80f, y, textW, 2, Layout.Alignment.ALIGN_NORMAL) + 18f
            cv.textBlock(artist, sub(46f), 80f, y, textW, 1, Layout.Alignment.ALIGN_NORMAL)
            cv.waveform(paint, song.id, H - 210f)
            cv.footer(str)
        }
        CardTemplate.Minimal -> {
            paint.color = c1.toArgb()
            cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
            paint.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), 0x00000000, 0xCC000000.toInt(), Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
            paint.shader = null
            val side = 640f
            val left = (W - side) / 2f
            val top = 520f
            cv.cover(paint, art, RectF(left, top, left + side, top + side), 56f, c1, c2)
            var y = top + side + 100f
            y += cv.textBlock(song.title, title(64f), 80f, y, textW, 2, Layout.Alignment.ALIGN_CENTER) + 16f
            cv.textBlock(artist, sub(42f), 80f, y, textW, 1, Layout.Alignment.ALIGN_CENTER)
            cv.footer(str)
        }
        CardTemplate.Poster -> {
            paint.color = 0xFF0B0B0D.toInt()
            cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
            val photo = RectF(0f, 0f, W.toFloat(), 1320f)
            if (art != null) {
                cv.cropInto(art, photo, paint)
            } else {
                paint.shader = LinearGradient(0f, 0f, W.toFloat(), 1320f, c1.toArgb(), c2.toArgb(), Shader.TileMode.CLAMP)
                cv.drawRect(photo, paint)
                paint.shader = null
            }
            paint.shader = LinearGradient(0f, 760f, 0f, 1400f, 0x00000000, 0xFF0B0B0D.toInt(), Shader.TileMode.CLAMP)
            cv.drawRect(0f, 760f, W.toFloat(), 1400f, paint)
            paint.shader = null
            var y = 1220f
            y += cv.textBlock(song.title, title(88f), 80f, y, textW, 2, Layout.Alignment.ALIGN_NORMAL) + 20f
            cv.textBlock(artist, sub(48f), 80f, y, textW, 1, Layout.Alignment.ALIGN_NORMAL)
            cv.waveform(paint, song.id, H - 210f)
            cv.footer(str)
        }
        CardTemplate.Lyrics -> {
            cv.wash(paint, c1, c2)
            val side = 440f
            val left = (W - side) / 2f
            cv.cover(paint, art, RectF(left, 150f, left + side, 150f + side), 56f, c1, c2)
            var y = 150f + side + 70f
            y += cv.textBlock(song.title, title(54f), 80f, y, textW, 1, Layout.Alignment.ALIGN_CENTER) + 10f
            cv.textBlock(artist, sub(38f), 80f, y, textW, 1, Layout.Alignment.ALIGN_CENTER)
            var ly = 880f
            val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = white; textSize = 64f; isFakeBoldText = true }
            for (line in lyricLines.take(4)) {
                ly += cv.textBlock(line, lp, 90f, ly, W - 180, 2, Layout.Alignment.ALIGN_CENTER) + 44f
            }
            cv.footer(str)
        }
    }
    return bmp
}

/** Saves [bmp] as a PNG in Pictures/Music Player. Android 10+ needs no permission; older versions do. */
fun saveCardBitmap(ctx: Context, bmp: Bitmap, songId: Long): Boolean = try {
    val name = "card_${songId}_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Music Player")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            false
        } else {
            val written = ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            ctx.contentResolver.update(uri, values, null, null)
            written
        }
    } else {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Music Player")
        dir.mkdirs()
        val file = File(dir, name)
        val written = FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (written) android.media.MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf("image/png"), null)
        written
    }
} catch (_: Exception) {
    false
}

/** Opens the system share sheet with [bmp] (so it can go straight to a story). Returns false on failure. */
fun shareCardBitmap(ctx: Context, bmp: Bitmap, title: String): Boolean = try {
    val dir = File(ctx.cacheDir, "cards").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "card.png")
    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, title).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    ctx.startActivity(chooser)
    true
} catch (_: Exception) {
    false
}
