package com.imhamiddev.musicplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.imhamiddev.musicplayer.data.Song
import com.imhamiddev.musicplayer.data.searchKey

/** Groups of songs that share a name and (nearly) the same length, so extra copies can be cleaned up. */
fun findDuplicates(songs: List<Song>): List<List<Song>> {
    val byName = songs.groupBy { s -> s.title.searchKey().filter { it.isLetterOrDigit() } }
    val out = ArrayList<List<Song>>()
    for ((key, list) in byName) {
        if (key.isEmpty() || list.size < 2) continue
        val sorted = list.sortedBy { it.durationMs }
        var cluster = mutableListOf(sorted.first())
        for (song in sorted.drop(1)) {
            if (song.durationMs - cluster.last().durationMs <= 3000L) {
                cluster.add(song)
            } else {
                if (cluster.size > 1) out.add(cluster)
                cluster = mutableListOf(song)
            }
        }
        if (cluster.size > 1) out.add(cluster)
    }
    return out.sortedBy { it.first().title.lowercase() }
}

@Composable
fun DuplicatesScreen(songs: List<Song>, actions: SongActions, onClose: () -> Unit) {
    val s = LocalStrings.current
    val groups = remember(songs) { findDuplicates(songs) }
    BackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(Ui.Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.Rounded.ChevronLeft, onClose, modifier = Modifier.mirrorInRtl(), size = 42.dp, description = s.close)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(s.duplicatesTitle, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Ui.Ink, letterSpacing = s.ls((-0.7).sp))
                Text(s.duplicatesHint, fontSize = 12.5.sp, color = Ui.Muted)
            }
        }
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.duplicatesNone, color = Ui.Muted, fontSize = 15.sp)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(groups, key = { g -> g.first().id }) { group ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ui.Card).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        group.forEach { song ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ui.Tile).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AlbumArt(song, Modifier.size(46.dp), RoundedCornerShape(12.dp), 128)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ui.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${s.artist(song.artist)} · ${s.time(song.durationMs)}",
                                        fontSize = 12.5.sp, color = Ui.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(song.folderName, fontSize = 11.5.sp, color = Ui.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconCircle(Icons.Rounded.Delete, { actions.onDelete(song) }, size = 38.dp, iconSize = 19.dp, description = s.delete)
                            }
                        }
                    }
                }
            }
        }
    }
}
