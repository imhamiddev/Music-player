package com.imhamiddev.musicplayer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imhamiddev.musicplayer.data.LyricLine
import kotlinx.coroutines.flow.StateFlow

/** Lyrics laid over the cover: the current line is highlighted and follows the music; tap a line to jump to it. */
@Composable
fun LyricsView(
    lines: List<LyricLine>?,
    positionFlow: StateFlow<Long>,
    onSeekMs: (Long) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    Box(modifier.clip(RoundedCornerShape(40.dp)).background(Color(0xE60E0E10))) {
        if (lines == null) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(s.lyricsEmptyTitle, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(s.lyricsEmptyBody, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center)
                Box(
                    Modifier.padding(top = 8.dp).bouncyClick(0.95f, onClick = onPick).clip(RoundedCornerShape(50)).background(Ui.GreenBrush)
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                ) { Text(s.lyricsPick, color = Ui.OnAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
            return@Box
        }
        val pos by positionFlow.collectAsState()
        val synced = lines.firstOrNull()?.timeMs?.let { it >= 0L } == true
        val active = if (synced) lines.indexOfLast { it.timeMs <= pos } else -1
        val listState = rememberLazyListState()
        LaunchedEffect(active) {
            if (active >= 0) listState.animateScrollToItem((active - 2).coerceAtLeast(0))
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(lines) { i, line ->
                val on = !synced || i == active
                val color by animateColorAsState(
                    if (on) Color.White else Color.White.copy(alpha = 0.38f),
                    tween(300, easing = Motion.Silk),
                    label = "lyric",
                )
                Text(
                    line.text,
                    color = color,
                    fontSize = if (synced && i == active) 22.sp else 18.sp,
                    fontWeight = if (synced && i == active) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = 28.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable(enabled = synced) { onSeekMs(line.timeMs) },
                )
            }
        }
    }
}
