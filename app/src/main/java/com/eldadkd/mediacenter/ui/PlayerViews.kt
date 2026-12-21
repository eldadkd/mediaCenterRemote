package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.eldadkd.mediacenter.data.PlayerState
import com.eldadkd.mediacenter.data.QueueItem
import com.eldadkd.mediacenter.data.ServerStatus
import kotlinx.coroutines.delay

/** Playback position, advanced locally between Kodi polls. */
@Composable
private fun livePositionMs(p: PlayerState): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.playing, p.readAtMs) {
        while (p.playing) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val elapsed = if (p.playing) (now - p.readAtMs).coerceAtLeast(0) else 0
    return (p.timeMs + elapsed).coerceAtMost(if (p.totalMs > 0) p.totalMs else Long.MAX_VALUE)
}

@Composable
private fun Art(url: String?, modifier: Modifier, corner: Int = 6) {
    Box(modifier.clip(RoundedCornerShape(corner.dp)).background(Palette.Surface2), contentAlignment = Alignment.Center) {
        if (url == null) Icon(Icons.Rounded.MusicNote, null, tint = Palette.Muted)
        AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun MiniPlayer(p: PlayerState, onExpand: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit) {
    val pos = livePositionMs(p)
    var drag by remember { mutableFloatStateOf(0f) }
    Column(
        Modifier.fillMaxWidth().background(Palette.Surface)
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -40f) onExpand() }) { _, dy -> drag += dy }
            }
            .clickable(onClick = onExpand),
    ) {
        LinearProgressIndicator(
            progress = { if (p.totalMs > 0) pos.toFloat() / p.totalMs else 0f },
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = Palette.Accent,
            trackColor = Palette.Line,
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).width(32.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.Line))
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Art(p.artUrl, Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(p.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (p.subtitle.isNotBlank()) Text(p.subtitle, fontSize = 12.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onPlayPause) {
                Icon(if (p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (p.playing) "השהה" else "נגן", modifier = Modifier.size(30.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, "הבא", modifier = Modifier.size(28.dp)) }
        }
    }
}

@Composable
fun NowPlayingScreen(vm: AppViewModel, p: PlayerState, deviceName: String, onRemote: () -> Unit) {
    val volume by vm.volume.collectAsStateWithLifecycle()
    val queue by vm.queue.collectAsStateWithLifecycle()
    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()
    var showQueue by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }

    Column(Modifier.fillMaxSize().background(Palette.Player).statusBarsPadding().navigationBarsPadding()) {
        // Header: drag down or tap the arrow to shrink back to the bar.
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp).pointerInput(Unit) {
                detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag > 60f) vm.collapse() }) { _, dy -> drag += dy }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm::collapse) { Icon(Icons.Rounded.KeyboardArrowDown, "הקטן", modifier = Modifier.size(28.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (showQueue) "תור" else "מתנגן ב-", fontSize = 12.sp, color = Palette.Muted)
                Text(if (showQueue) "${queue.size} פריטים" else deviceName, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            IconButton(onClick = { showQueue = !showQueue }) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, if (showQueue) "חזרה לנגן" else "תור", tint = if (showQueue) Palette.Accent else Palette.Text)
            }
        }

        if (showQueue) {
            QueueView(vm, queue, p.position, serverStatus, Modifier.weight(1f))
        } else {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Art(p.artUrl, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).widthIn(max = 340.dp), corner = 12)
            }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(p.title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (p.subtitle.isNotBlank()) Text(p.subtitle, fontSize = 15.sp, color = Palette.Muted, maxLines = 1)
            }
        }

        SeekBar(p, onSeek = vm::seekTo)

        // Transport: media controls keep their left-to-right order in Hebrew too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = vm::toggleShuffle) {
                    Icon(Icons.Rounded.Shuffle, "ערבוב", tint = if (p.shuffled) Palette.Accent else Palette.Muted)
                }
                IconButton(onClick = vm::previous, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipPrevious, "הקודם", modifier = Modifier.size(34.dp)) }
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(Palette.Text).clickable(onClick = vm::playPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (p.playing) "השהה" else "נגן", tint = Palette.Bg, modifier = Modifier.size(38.dp))
                }
                IconButton(onClick = vm::next, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipNext, "הבא", modifier = Modifier.size(34.dp)) }
                IconButton(onClick = vm::cycleRepeat) {
                    Icon(
                        if (p.repeat == "one") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "חזרה",
                        tint = if (p.repeat == "off") Palette.Muted else Palette.Accent,
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(Icons.Rounded.Stop, "עצור", Modifier.weight(1f), onClick = vm::stop)
            PillButton(Icons.Rounded.StopCircle, "עצור אחרי השיר", Modifier.weight(1f), onClick = vm::stopAfterCurrent)
            IconButton(onClick = onRemote, modifier = Modifier.clip(CircleShape).background(Palette.Surface2)) {
                Icon(Icons.Rounded.SettingsRemote, "שלט")
            }
        }

        VolumeRow(volume?.level, volume?.muted == true, onChange = vm::setVolume, onMute = vm::toggleMute)

        if (!showQueue) {
            val upNext = queue.getOrNull(p.position + 1)
            if (upNext != null) {
                Row(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Palette.Surface).clickable { showQueue = true }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Art(upNext.artUrl, Modifier.size(40.dp))
                    Column(Modifier.weight(1f)) {
                        Text("הבא בתור · עוד ${queue.size - p.position - 1}", fontSize = 12.sp, color = Palette.Muted)
                        Text(upNext.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SeekBar(p: PlayerState, onSeek: (Float) -> Unit) {
    val pos = livePositionMs(p)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val fraction = dragging ?: if (p.totalMs > 0) pos.toFloat() / p.totalMs else 0f
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Slider(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let(onSeek); dragging = null },
            enabled = p.totalMs > 0,
            colors = SliderDefaults.colors(thumbColor = Palette.Text, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.Line),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = dragging?.let { (it * p.totalMs).toLong() } ?: pos
            Text(formatDuration(shown / 1000), fontSize = 12.sp, color = Palette.Muted)
            Text(if (p.totalMs > 0) formatDuration(p.totalMs / 1000) else "שידור חי", fontSize = 12.sp, color = Palette.Muted)
        }
    }
}

@Composable
private fun VolumeRow(level: Int?, muted: Boolean, onChange: (Int) -> Unit, onMute: () -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMute) {
            Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, if (muted) "בטל השתקה" else "השתק")
        }
        Slider(
            value = dragging ?: ((level ?: 0) / 100f),
            onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let { onChange((it * 100).toInt()) }; dragging = null },
            enabled = level != null,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Palette.Text, activeTrackColor = Palette.Text, inactiveTrackColor = Palette.Line),
        )
        Text(((dragging?.times(100))?.toInt() ?: level ?: 0).toString(), fontSize = 13.sp, color = Palette.Muted, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
    }
}

@Composable
fun PillButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(Palette.Surface2).clickable(onClick = onClick).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun QueueView(vm: AppViewModel, queue: List<QueueItem>, current: Int, status: ServerStatus?, modifier: Modifier) {
    Column(modifier) {
        status?.jobs?.lastOrNull()?.let { job ->
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Palette.Surface).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Palette.Ok))
                Text(describeJob(job), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Drag the handle to reorder. While dragging we show a local copy so polling can't jump the list.
        val rowPx = with(LocalDensity.current) { 64.dp.toPx() }
        var dragFrom by remember { mutableIntStateOf(-1) }
        var dragAt by remember { mutableIntStateOf(-1) }
        var dragOffset by remember { mutableFloatStateOf(0f) }
        var shown by remember { mutableStateOf(queue) }
        LaunchedEffect(queue) { if (dragFrom < 0) shown = queue }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.key }) { item ->
                val playing = item.index == current
                val dragging = dragFrom >= 0 && item.key == shown.getOrNull(dragAt)?.key
                Row(
                    Modifier.then(if (dragging) Modifier else Modifier.animateItem())
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { if (dragging) translationY = dragOffset }
                        .fillMaxWidth().height(64.dp)
                        .background(if (dragging) Palette.Surface else if (playing) Palette.Surface2 else Palette.Player)
                        .clickable { vm.playQueueItem(item.index) }.padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Art(item.artUrl, Modifier.size(48.dp))
                        if (playing) Icon(Icons.Rounded.Equalizer, "מתנגן", tint = Palette.Text)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (playing) Palette.Accent else Palette.Text,
                            fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        val sub = listOf(item.subtitle, if (item.durationSec > 0) formatDuration(item.durationSec) else "").filter { it.isNotBlank() }
                        if (sub.isNotEmpty()) Text(sub.joinToString(" · "), fontSize = 12.sp, color = Palette.Muted, maxLines = 1)
                    }
                    if (!playing) {
                        IconButton(onClick = { vm.removeQueueItem(item.index) }) {
                            Icon(Icons.Rounded.Close, "הסר מהתור", tint = Palette.Muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    Icon(
                        Icons.Rounded.DragHandle, "גרור לשינוי הסדר", tint = Palette.Muted,
                        modifier = Modifier.size(40.dp).padding(8.dp).pointerInput(item.key) {
                            detectDragGestures(
                                onDragStart = {
                                    dragFrom = shown.indexOfFirst { it.key == item.key }
                                    dragAt = dragFrom
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    // Past half a row: move the item one slot and keep it under the finger.
                                    val target = when {
                                        dragOffset > rowPx / 2 && dragAt < shown.lastIndex -> dragAt + 1
                                        dragOffset < -rowPx / 2 && dragAt > 0 -> dragAt - 1
                                        else -> dragAt
                                    }
                                    if (target != dragAt) {
                                        shown = shown.toMutableList().apply { add(target, removeAt(dragAt)) }
                                        dragOffset -= (target - dragAt) * rowPx
                                        dragAt = target
                                    }
                                },
                                onDragEnd = {
                                    val (from, to) = dragFrom to dragAt
                                    dragFrom = -1
                                    dragOffset = 0f
                                    vm.moveQueueItem(item.file, from, to)
                                },
                                onDragCancel = {
                                    dragFrom = -1
                                    dragOffset = 0f
                                    shown = queue
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}
