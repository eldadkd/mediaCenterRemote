package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.eldadkd.mediacenter.data.Favourite
import com.eldadkd.mediacenter.data.FavouriteKind

/** Kodi favourites, pulled down from the top bar. Addon folders open as lists on the phone. */
@Composable
fun FavouritesPanel(vm: AppViewModel, onClose: () -> Unit, onRemote: () -> Unit) {
    val st by vm.favourites.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadFavourites() }
    var drag by remember { mutableFloatStateOf(0f) }

    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(onClick = onClose)) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 720.dp)
                .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(Palette.Surface)
                .clickable(enabled = false) {}
                .statusBarsPadding(),
        ) {
            val level = st.stack.lastOrNull()
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (level != null) {
                    IconButton(onClick = vm::browseBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "חזרה") }
                } else {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Star, null, tint = Palette.Accent) }
                }
                Column(Modifier.weight(1f)) {
                    Text(level?.title ?: "מועדפים", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (level == null) Text("מתוך Kodi", fontSize = 12.sp, color = Palette.Muted)
                }
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowUp, "סגור", modifier = Modifier.size(28.dp)) }
            }

            Box(Modifier.weight(1f, fill = false)) {
                when {
                    level != null -> when {
                        level.error != null -> Note(level.error)
                        level.entries == null -> Loading()
                        level.entries.isEmpty() -> Note("התיקייה ריקה")
                        else -> LazyColumn {
                            items(level.entries) { e ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { vm.openEntry(e) }.padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(Palette.Surface2), contentAlignment = Alignment.Center) {
                                        Icon(if (e.isDirectory) Icons.Rounded.Folder else Icons.Rounded.PlayCircle, null, tint = Palette.Muted)
                                        AsyncImage(e.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    }
                                    Text(e.label, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, style = ByContent, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    st.error != null -> Note(st.error!!)
                    st.items == null -> Loading()
                    st.items!!.isEmpty() -> Note("אין מועדפים ב-Kodi.\nמוסיפים אותם ב-Kodi עצמו: תפריט ההקשר ← הוסף למועדפים.")
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(st.items!!) { f -> FavouriteTile(f) { vm.openFavourite(f) { onRemote() } } }
                    }
                }
            }

            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(Icons.Rounded.SettingsRemote, "שלט", Modifier.weight(1f), onClick = onRemote)
            }
            Box(
                Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -40f) onClose() }) { _, dy -> drag += dy }
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.Line))
            }
        }
    }
}

@Composable
private fun FavouriteTile(f: Favourite, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Palette.Surface2), contentAlignment = Alignment.Center) {
            Icon(
                when (f.kind) {
                    FavouriteKind.Media -> Icons.Rounded.MusicNote
                    FavouriteKind.Window -> Icons.Rounded.Folder
                    else -> Icons.Rounded.Apps
                },
                null,
                tint = Palette.Muted,
                modifier = Modifier.size(40.dp),
            )
            AsyncImage(f.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Text(
                when (f.kind) {
                    FavouriteKind.Media -> "מדיה"
                    FavouriteKind.Window -> if (f.windowParameter?.contains("://") == true) "תיקייה" else "חלון"
                    FavouriteKind.Script -> "סקריפט"
                    FavouriteKind.Other -> "אחר"
                },
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0xA6000000)).padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
        Text(f.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp, style = ByContent, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Loading() = Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(color = Palette.Accent)
}

@Composable
private fun Note(text: String) = Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
    Text(text, color = Palette.Muted, textAlign = TextAlign.Center)
}

/** Kodi labels mix Hebrew and English: lay each one out by its own first strong letter. */
private val ByContent = TextStyle(textDirection = TextDirection.Content)
