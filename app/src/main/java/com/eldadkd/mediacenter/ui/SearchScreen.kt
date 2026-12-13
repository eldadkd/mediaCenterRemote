package com.eldadkd.mediacenter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.eldadkd.mediacenter.data.SearchFilter
import com.eldadkd.mediacenter.data.YtResult

@Composable
fun SearchScreen(vm: AppViewModel, onLogin: () -> Unit, modifier: Modifier = Modifier) {
    val s by vm.search.collectAsStateWithLifecycle()
    val acc by vm.accountState.collectAsStateWithLifecycle()
    LaunchedEffect(acc.loggedIn) { if (acc.loggedIn && acc.home.isEmpty() && acc.playlists.isEmpty()) vm.loadAccount() }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()

    val nearEnd by remember {
        derivedStateOf {
            val last = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= list.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, s.results.size) { if (nearEnd && s.results.isNotEmpty()) vm.loadMore() }

    Column(modifier.fillMaxWidth()) {
        // Search field
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().height(44.dp)
                .clip(RoundedCornerShape(22.dp)).background(Palette.Field).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Search, null, tint = Palette.Muted, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f)) {
                if (s.query.isEmpty()) Text("חיפוש ביוטיוב", color = Palette.Muted, fontSize = 16.sp)
                BasicTextField(
                    value = s.query,
                    onValueChange = vm::setQuery,
                    singleLine = true,
                    textStyle = TextStyle(color = Palette.Text, fontSize = 16.sp),
                    cursorBrush = SolidColor(Palette.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); vm.runSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (s.query.isNotEmpty()) {
                IconButton(onClick = { vm.setQuery("") }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "נקה", tint = Palette.Muted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Filter chips
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchFilter.entries.forEach { f ->
                val on = f == s.filter
                Text(
                    f.label,
                    fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    color = if (on) Palette.Bg else Palette.Text,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) Palette.Text else Palette.Surface2)
                        .clickable { vm.setFilter(f) }.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        when {
            s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Palette.Accent)
            }
            s.error != null -> Message(s.error!!)
            !s.searched && acc.loggedIn -> AccountHome(acc, onRetry = vm::loadAccount, onPick = vm::choose)
            !s.searched -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Message("חפשו שיר, אמן או פלייליסט.\nשיר: בוחרים לנגן אותו לבד או להתחיל מסיבה.\nפלייליסט: רואים את השירים ומנגנים ב-Kodi.", Modifier)
                Text(
                    "התחברות ל-YouTube לפלייליסטים שלך",
                    color = Palette.Accent,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLogin).padding(12.dp),
                )
            }
            s.results.isEmpty() -> Message("לא נמצאו תוצאות")
            else -> LazyColumn(state = list, contentPadding = PaddingValues(bottom = 8.dp)) {
                s.suggestion?.let { sug ->
                    item {
                        Text(
                            "האם התכוונת ל: $sug",
                            color = Palette.Accent,
                            modifier = Modifier.fillMaxWidth().clickable { vm.runSearch(sug) }.padding(16.dp, 6.dp),
                        )
                    }
                }
                items(s.results, key = { it.url }) { r -> ResultRow(r) { vm.choose(r) } }
                if (s.loadingMore) item {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Palette.Accent, strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun Message(text: String, modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier.padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Palette.Muted, textAlign = TextAlign.Center, lineHeight = 22.sp)
    }
}

/** Signed in, before searching: the account's playlists (a row) and YouTube Music suggestions (a list). */
@Composable
private fun AccountHome(acc: AccountState, onRetry: () -> Unit, onPick: (YtResult) -> Unit) {
    when {
        acc.loading && acc.home.isEmpty() && acc.playlists.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Palette.Accent)
        }
        acc.error != null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Message(acc.error, Modifier)
            Text("נסה שוב", color = Palette.Accent, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRetry).padding(12.dp))
        }
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            if (acc.playlists.isNotEmpty()) {
                item { SectionTitle("הפלייליסטים שלי") }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(acc.playlists, key = { it.url }) { p -> PlaylistCard(p) { onPick(p) } }
                    }
                }
            }
            if (acc.home.isNotEmpty()) {
                item { SectionTitle("מומלצים עבורך") }
                items(acc.home, key = { it.url }) { r -> ResultRow(r) { onPick(r) } }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp))

@Composable
private fun PlaylistCard(p: YtResult, onClick: () -> Unit) {
    Column(Modifier.width(150.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(8.dp)).background(Palette.Surface2)) {
            Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Palette.Muted, modifier = Modifier.align(Alignment.Center))
            AsyncImage(p.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (p.songCount > 0) {
                Text(
                    "${p.songCount}",
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC000000)).padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        Text(p.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
    }
}

@Composable
internal fun ResultRow(r: YtResult, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(136.dp).height(76.dp).clip(RoundedCornerShape(8.dp)).background(Palette.Surface2)) {
            AsyncImage(r.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (r.thumbnail == null) {
                Icon(Icons.Rounded.MusicNote, null, tint = Palette.Muted, modifier = Modifier.align(Alignment.Center))
            }
            val badge = when {
                r.isPlaylist -> if (r.songCount > 0) "${r.songCount} שירים" else "פלייליסט"
                r.durationSec > 0 -> formatDuration(r.durationSec)
                else -> null
            }
            badge?.let {
                Row(
                    Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC000000)).padding(horizontal = 5.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (r.isPlaylist) Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, modifier = Modifier.size(14.dp))
                    Text(it, fontSize = 11.sp)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(r.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
            Text(
                if (r.isPlaylist) "פלייליסט · ${r.subtitle}".trimEnd(' ', '·') else r.subtitle,
                fontSize = 12.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun formatDuration(sec: Long): String {
    if (sec <= 0) return "0:00"
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
