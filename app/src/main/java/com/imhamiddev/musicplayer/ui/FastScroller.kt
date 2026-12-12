package com.imhamiddev.musicplayer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A thin handle on the right edge of a long list. Dragging it scrolls the list and shows a bubble
 * with [label] of the row you are over (a letter, a month …). It fades away when idle.
 */
@Composable
fun BoxScope.FastScroller(state: LazyListState, count: Int, bottomInset: Dp, label: (Int) -> String) {
    if (count < 30) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    var touch by remember { mutableFloatStateOf(0f) }
    var shownIndex by remember { mutableIntStateOf(0) }
    var heightPx by remember { mutableFloatStateOf(1f) }
    var shown by remember { mutableStateOf(false) }
    val scrolling = state.isScrollInProgress
    LaunchedEffect(scrolling, dragging) {
        if (scrolling || dragging) {
            shown = true
        } else {
            delay(1100)
            shown = false
        }
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(240, easing = Motion.Silk), label = "fsAlpha")
    val last = (count - 1).coerceAtLeast(1)
    val progress = if (dragging) touch else (state.firstVisibleItemIndex.toFloat() / last).coerceIn(0f, 1f)
    val thumbH = 52.dp
    val thumbPx = with(density) { thumbH.toPx() }

    fun jump(y: Float) {
        touch = (y / heightPx).coerceIn(0f, 1f)
        val idx = (touch * last).roundToInt().coerceIn(0, count - 1)
        shownIndex = idx
        scope.launch { state.scrollToItem(idx) }
    }

    Box(
        Modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(bottom = bottomInset)
            .width(30.dp)
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(count) {
                detectVerticalDragGestures(
                    onDragStart = { o -> dragging = true; jump(o.y) },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        jump(change.position.y)
                    },
                )
            },
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, (progress * (heightPx - thumbPx)).roundToInt()) }
                .padding(end = 6.dp)
                .graphicsLayer { this.alpha = alpha }
                .size(width = 6.dp, height = thumbH)
                .clip(RoundedCornerShape(50))
                .background(if (dragging) Ui.GreenA else Ui.Ink.copy(alpha = 0.35f)),
        )
    }
    if (dragging) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(-with(density) { 46.dp.roundToPx() }, (touch * (heightPx - thumbPx)).roundToInt()) }
                .clip(RoundedCornerShape(18.dp))
                .background(Ui.GreenBrush)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) { Text(label(shownIndex), color = Ui.OnAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    }
}
