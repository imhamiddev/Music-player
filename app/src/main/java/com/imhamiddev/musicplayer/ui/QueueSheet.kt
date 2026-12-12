package com.imhamiddev.musicplayer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.imhamiddev.musicplayer.data.Song
import kotlin.math.roundToInt

private val RowHeight = 60.dp
private val RowGap = 4.dp

/**
 * Bottom sheet with the play queue. Rows can be dragged by their handle to reorder, removed with
 * the cross, or tapped to jump to that song.
 */
@Composable
fun QueueSheet(
    visible: Boolean,
    queue: List<Song>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onPlay: (Int) -> Unit,
) {
    val s = LocalStrings.current
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    if (!state.currentState && !state.targetState) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            window?.setWindowAnimations(-1)
        }
        val none = remember { MutableInteractionSource() }
        Box(Modifier.fillMaxSize().clickable(interactionSource = none, indication = null) { onDismiss() }, contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(state, enter = fadeIn(Motion.soft(Motion.Medium)), exit = fadeOut(Motion.soft(Motion.Medium))) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
            }
            AnimatedVisibility(
                visibleState = state,
                enter = slideInVertically(Motion.soft(Motion.Medium)) { it } + fadeIn(Motion.soft(Motion.Medium)),
                exit = slideOutVertically(Motion.soft(Motion.Medium)) { it } + fadeOut(Motion.soft(Motion.Medium)),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.72f)
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .background(Ui.Card)
                        .clickable(interactionSource = none, indication = null) { }
                        .navigationBarsPadding(),
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.queueTitle, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ui.Ink)
                            Text(s.songs(queue.size), fontSize = 13.sp, color = Ui.Muted)
                        }
                        IconCircle(Icons.Rounded.Close, onDismiss, size = 40.dp, iconSize = 20.dp, description = s.close)
                    }
                    QueueList(queue, currentIndex, onMove, onRemove, onPlay)
                }
            }
        }
    }
}

@Composable
private fun QueueList(
    queue: List<Song>,
    currentIndex: Int,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onPlay: (Int) -> Unit,
) {
    val items = remember { mutableStateListOf<Song>() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var startIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(queue) {
        if (draggingId == null) {
            items.clear()
            items.addAll(queue)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { listState.scrollToItem((currentIndex - 1).coerceAtLeast(0)) }
    val rowPx = with(LocalDensity.current) { (RowHeight + RowGap).toPx() }
    val currentId = queue.getOrNull(currentIndex)?.id

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        itemsIndexed(items, key = { _, song -> song.id }) { index, song ->
            val idx by rememberUpdatedState(index)
            val dragging = draggingId == song.id
            val isCurrent = song.id == currentId
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(RowHeight)
                    .graphicsLayer {
                        translationY = if (dragging) dragY else 0f
                        scaleX = if (dragging) 1.03f else 1f
                        scaleY = if (dragging) 1.03f else 1f
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (dragging) Ui.TileDeep else if (isCurrent) Ui.GreenTint else Ui.Tile)
                    .clickable { onPlay(idx) }
                    .padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(song, Modifier.size(44.dp), RoundedCornerShape(12.dp), 128)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ui.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(LocalStrings.current.artist(song.artist), fontSize = 12.5.sp, color = Ui.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(40.dp).clickable { onRemove(idx) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, null, tint = Ui.Muted, modifier = Modifier.size(20.dp))
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .pointerInput(song.id) {
                            detectDragGestures(
                                onDragStart = {
                                    draggingId = song.id
                                    startIndex = idx
                                    dragY = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragY += amount.y
                                    val shift = (dragY / rowPx).roundToInt()
                                    if (shift != 0) {
                                        val from = idx
                                        val to = (from + shift).coerceIn(0, items.lastIndex)
                                        if (to != from) {
                                            items.add(to, items.removeAt(from))
                                            dragY -= (to - from) * rowPx
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val to = idx
                                    val from = startIndex
                                    draggingId = null
                                    dragY = 0f
                                    if (to != from) onMove(from, to)
                                },
                                onDragCancel = {
                                    draggingId = null
                                    dragY = 0f
                                    items.clear()
                                    items.addAll(queue)
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.DragHandle, null, tint = Ui.Muted, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
