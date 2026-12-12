package com.imhamiddev.musicplayer.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.imhamiddev.musicplayer.data.Lyrics
import com.imhamiddev.musicplayer.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Preview of the story card with a few looks to pick from, then save to the gallery or share. */
@Composable
fun CardDialog(song: Song, visible: Boolean = true, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var template by remember(song.id) { mutableStateOf(CardTemplate.Classic) }
    var lyricStart by remember(song.id) { mutableIntStateOf(0) }
    var lyrics by remember(song.id) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(song.id) {
        lyrics = withContext(Dispatchers.IO) {
            Lyrics.load(ctx, song)?.map { it.text }?.filter { it.isNotBlank() }.orEmpty()
        }
    }
    val window = lyrics.drop(lyricStart).take(4)

    val preview by produceState<Bitmap?>(null, song.id, template, lyricStart, lyrics) {
        value = withContext(Dispatchers.Default) {
            val full = renderSongCard(ctx, song, s, template, window)
            val small = Bitmap.createScaledBitmap(full, 405, 720, true)
            if (small !== full) full.recycle()
            small
        }
    }

    fun doSave() {
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                val bmp = renderSongCard(ctx, song, s, template, window)
                val r = saveCardBitmap(ctx, bmp, song.id)
                bmp.recycle()
                r
            }
            Toast.makeText(ctx, if (ok) s.cardSaved else s.cardFailed, Toast.LENGTH_SHORT).show()
            if (ok) onDismiss()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) doSave() else Toast.makeText(ctx, s.cardFailed, Toast.LENGTH_SHORT).show()
    }
    fun startSave() {
        val need = Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (need) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else doSave()
    }
    fun doShare() {
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                val bmp = renderSongCard(ctx, song, s, template, window)
                val r = shareCardBitmap(ctx, bmp, song.title)
                bmp.recycle()
                r
            }
            if (!ok) Toast.makeText(ctx, s.cardFailed, Toast.LENGTH_SHORT).show()
        }
    }

    SoftAlertDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = { Text(s.saveCard, color = Ui.Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.height(330.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(20.dp)).background(Ui.Tile),
                    contentAlignment = Alignment.Center,
                ) {
                    preview?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth()) }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardChip(s.cardClassic, template == CardTemplate.Classic) { template = CardTemplate.Classic }
                    CardChip(s.cardMinimal, template == CardTemplate.Minimal) { template = CardTemplate.Minimal }
                    CardChip(s.cardPoster, template == CardTemplate.Poster) { template = CardTemplate.Poster }
                    CardChip(s.cardLyrics, template == CardTemplate.Lyrics) { template = CardTemplate.Lyrics }
                }
                if (template == CardTemplate.Lyrics) {
                    Spacer(Modifier.height(10.dp))
                    if (lyrics.isEmpty()) {
                        Text(s.cardNeedsLyrics, color = Ui.Muted, fontSize = 12.5.sp)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CardChip(s.cardEarlier, false) { lyricStart = (lyricStart - 4).coerceAtLeast(0) }
                            CardChip(s.cardLater, false) { if (lyricStart + 4 < lyrics.size) lyricStart += 4 }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { startSave() }) { Text(s.cardSave, color = Ui.Ink, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = { doShare() }) { Text(s.share, color = Ui.Muted) } },
    )
}

@Composable
private fun CardChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Ui.GreenA else Ui.Tile, tween(240, easing = Motion.Silk), label = "ccbg")
    val fg by animateColorAsState(if (selected) Ui.OnAccent else Ui.Ink, tween(240, easing = Motion.Silk), label = "ccfg")
    Box(
        Modifier.bouncyClick(0.94f, onClick = onClick).clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1) }
}
