package com.imhamiddev.musicplayer.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import com.imhamiddev.musicplayer.data.Song
import java.io.File
import java.io.FileOutputStream

private const val W = 1080
private const val H = 1920

/** Draws a 1080x1920 story card for [song] (cover on a colour wash taken from the cover). */
fun renderSongCard(ctx: Context, song: Song, str: Strings): Bitmap {
    val art = loadArt(ctx, song, 900)?.asAndroidBitmap()
    val palette = art?.let { extractPalette(it) }
    val c1 = (palette?.primary ?: androidx.compose.ui.graphics.Color(0xFF22C55E)).deepen(0.55f)
    val c2 = (palette?.secondary ?: androidx.compose.ui.graphics.Color(0xFFA3E635)).deepen(0.7f)

    val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val cv = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // Background wash
    paint.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), c1.toArgb(), 0xFF0B0B0D.toInt(), Shader.TileMode.CLAMP)
    cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
    paint.shader = RadialGradient(W * 0.9f, H * 0.82f, W * 1.1f, (c2.toArgb() and 0x00FFFFFF) or (0xB0 shl 24), 0x00000000, Shader.TileMode.CLAMP)
    cv.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
    paint.shader = null

    // Cover with a soft shadow
    val side = 840f
    val left = (W - side) / 2f
    val top = 330f
    val rect = RectF(left, top, left + side, top + side)
    val radius = 72f
    paint.color = 0x00000000
    paint.setShadowLayer(70f, 0f, 36f, 0x88000000.toInt())
    paint.color = 0xFF202024.toInt()
    cv.drawRoundRect(rect, radius, radius, paint)
    paint.clearShadowLayer()
    if (art != null) {
        val save = cv.save()
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        cv.clipPath(clip)
        val s = minOf(art.width, art.height)
        val src = android.graphics.Rect((art.width - s) / 2, (art.height - s) / 2, (art.width + s) / 2, (art.height + s) / 2)
        cv.drawBitmap(art, src, rect, paint)
        cv.restoreToCount(save)
    } else {
        paint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, c1.toArgb(), c2.toArgb(), Shader.TileMode.CLAMP)
        cv.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
        // Simple music note on covers that have no art.
        paint.color = 0xE6FFFFFF.toInt()
        val cx = rect.centerX()
        val cy = rect.centerY()
        cv.drawOval(RectF(cx - 150f, cy + 40f, cx - 30f, cy + 130f), paint)
        cv.drawRect(cx - 50f, cy - 190f, cx - 20f, cy + 90f, paint)
        val flag = Path().apply {
            moveTo(cx - 20f, cy - 190f)
            cubicTo(cx + 80f, cy - 170f, cx + 130f, cy - 100f, cx + 110f, cy - 20f)
            cubicTo(cx + 100f, cy - 90f, cx + 60f, cy - 110f, cx - 20f, cy - 100f)
            close()
        }
        cv.drawPath(flag, paint)
    }

    // Text
    val textW = (W - 160)
    val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = 72f; isFakeBoldText = true
    }
    val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFFFFF.toInt(); textSize = 46f
    }
    val titleLayout = layout(song.title, title, textW, 2)
    val artistLayout = layout(str.artist(song.artist), artistPaint, textW, 1)
    var y = top + side + 90f
    cv.save(); cv.translate(80f, y); titleLayout.draw(cv); cv.restore()
    y += titleLayout.height + 18f
    cv.save(); cv.translate(80f, y); artistLayout.draw(cv); cv.restore()

    // Decorative waveform + brand footer
    val rnd = java.util.Random(song.id)
    val barW = 10f
    val gap = 12f
    val n = ((W - 160) / (barW + gap)).toInt()
    val baseY = H - 210f
    paint.color = 0x66FFFFFF
    for (i in 0 until n) {
        val h = 24f + rnd.nextFloat() * 90f
        val x = 80f + i * (barW + gap)
        cv.drawRoundRect(RectF(x, baseY - h / 2, x + barW, baseY + h / 2), 5f, 5f, paint)
    }
    val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt(); textSize = 34f; textAlign = Paint.Align.CENTER; letterSpacing = 0.12f
    }
    cv.drawText(str.cardFooter, W / 2f, H - 90f, brand)
    return bmp
}

private fun androidx.compose.ui.graphics.Color.deepen(amount: Float): androidx.compose.ui.graphics.Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[2] = (hsv[2] * amount).coerceIn(0.18f, 0.6f)
    hsv[1] = hsv[1].coerceAtMost(0.9f)
    return androidx.compose.ui.graphics.Color(android.graphics.Color.HSVToColor(hsv))
}

private fun layout(text: String, paint: TextPaint, width: Int, maxLines: Int): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

/**
 * Saves the card as a PNG in Pictures/Music Player. Returns true on success.
 * Android 10+ needs no permission; older versions write into the public Pictures folder directly.
 */
fun saveSongCard(ctx: Context, song: Song, str: Strings): Boolean = try {
    val bmp = renderSongCard(ctx, song, str)
    val name = "card_${song.id}_${System.currentTimeMillis()}.png"
    val ok = if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Music Player")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) false else {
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
    bmp.recycle()
    ok
} catch (_: Exception) {
    false
}
