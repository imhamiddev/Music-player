package com.imhamiddev.musicplayer.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.imhamiddev.musicplayer.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The two colours that best describe a cover: a main one and a contrasting accent. */
data class CoverPalette(val primary: Color, val secondary: Color)

private val paletteCache = LruCache<Long, CoverPalette>(64)

/** Picks the most colourful hue of [bmp]; falls back to its average tone for grey covers. */
fun extractPalette(bmp: Bitmap): CoverPalette? {
    val small = Bitmap.createScaledBitmap(bmp, 32, 32, true)
    val buckets = 12
    val weight = FloatArray(buckets)
    val sumR = FloatArray(buckets)
    val sumG = FloatArray(buckets)
    val sumB = FloatArray(buckets)
    var avgR = 0f
    var avgG = 0f
    var avgB = 0f
    val hsv = FloatArray(3)
    val px = IntArray(32 * 32)
    small.getPixels(px, 0, 32, 0, 0, 32, 32)
    for (p in px) {
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        avgR += r; avgG += g; avgB += b
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        val s = hsv[1]
        val v = hsv[2]
        // Dull or near-black/near-white pixels say little about the cover's mood.
        val w = s * s * (0.25f + v) * if (v < 0.12f) 0f else 1f
        if (w <= 0f) continue
        val i = ((hsv[0] / 360f) * buckets).toInt().coerceIn(0, buckets - 1)
        weight[i] += w
        sumR[i] += r * w; sumG[i] += g * w; sumB[i] += b * w
    }
    if (small !== bmp) small.recycle()
    val n = px.size
    val avg = Color(avgR / n / 255f, avgG / n / 255f, avgB / n / 255f)
    val order = (0 until buckets).sortedByDescending { weight[it] }
    val top = order.first()
    if (weight[top] < 0.5f) return CoverPalette(avg, avg)
    fun colorOf(i: Int) = Color(sumR[i] / weight[i] / 255f, sumG[i] / weight[i] / 255f, sumB[i] / weight[i] / 255f)
    val first = colorOf(top)
    // A second hue at least ~60° away from the first, if the cover has one worth using.
    val second = order.drop(1).firstOrNull { i ->
        val d = minOf((i - top + buckets) % buckets, (top - i + buckets) % buckets)
        d >= 2 && weight[i] > weight[top] * 0.18f
    }?.let { colorOf(it) } ?: first
    return CoverPalette(first, second)
}

/** Palette of [song]'s cover, or null while loading / when it has no cover. */
@Composable
fun rememberCoverPalette(song: Song?): CoverPalette? {
    val ctx = LocalContext.current
    val id = song?.id
    // Keeps showing the previous cover's colours until the new ones are ready, so the background never flashes.
    var palette by remember { mutableStateOf(id?.let { paletteCache.get(it) }) }
    LaunchedEffect(id) {
        if (song == null || id == null) {
            palette = null
            return@LaunchedEffect
        }
        val cached = paletteCache.get(id)
        if (cached != null) {
            palette = cached
            return@LaunchedEffect
        }
        val found = withContext(Dispatchers.IO) {
            loadArt(ctx, song, 96)?.asAndroidBitmap()?.let { extractPalette(it) }
        }
        if (found != null) paletteCache.put(id, found)
        palette = found
    }
    return palette
}

/** A cover colour made calm enough to sit behind text: deepened in dark mode, softened in light mode. */
fun Color.forBackground(dark: Boolean, base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[1] = hsv[1].coerceAtMost(0.85f)
    hsv[2] = if (dark) hsv[2].coerceIn(0.35f, 0.7f) else hsv[2].coerceIn(0.7f, 1f)
    val tuned = Color(android.graphics.Color.HSVToColor(hsv))
    return androidx.compose.ui.graphics.lerp(base, tuned, if (dark) 0.55f else 0.38f)
}

@Composable
fun animatedCoverColor(color: Color): Color =
    animateColorAsState(color, tween(700, easing = Motion.Silk), label = "cover-bg").value
