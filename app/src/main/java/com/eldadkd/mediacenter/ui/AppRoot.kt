package com.eldadkd.mediacenter.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class Dialog { None, Status, Log, YouTubeLogin, ConfirmStopDownloads }

@Composable
fun AppRoot(vm: AppViewModel) {
    val conn by vm.connection.collectAsStateWithLifecycle()
    val reach by vm.reachability.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val expanded by vm.expanded.collectAsStateWithLifecycle()
    val choice by vm.choice.collectAsStateWithLifecycle()
    val playlist by vm.playlist.collectAsStateWithLifecycle()
    val serverStatus by vm.serverStatus.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()

    var showConnection by rememberSaveable { mutableStateOf(false) }
    var showFavourites by rememberSaveable { mutableStateOf(false) }
    var showRemote by rememberSaveable { mutableStateOf(false) }
    var showYouTubeLogin by rememberSaveable { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(Dialog.None) }
    val account by vm.accountState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(Unit) {
        vm.showSearch.collect {
            showConnection = false
            showFavourites = false
            showRemote = false
            showYouTubeLogin = false
            dialog = Dialog.None
        }
    }
    LaunchedEffect(reach) { if (reach == Reachability.NotConfigured) showConnection = true }

    BackHandler(showFavourites) { if (!vm.favourites.value.stack.isEmpty()) vm.browseBack() else showFavourites = false }
    BackHandler(playlist != null) { vm.closePlaylist() }
    BackHandler(expanded && player != null && !showFavourites) { vm.collapse() }

    if (showYouTubeLogin) {
        YouTubeLoginScreen(onCookies = { vm.onYouTubeCookies(it); showYouTubeLogin = false }, onClose = { showYouTubeLogin = false })
        return
    }

    if (showConnection) {
        ConnectionScreen(vm, conn, onClose = { showConnection = false })
        return
    }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(
                deviceName = conn.name,
                reach = reach,
                serverBusy = serverStatus?.busy == true,
                ytLoggedIn = account.loggedIn,
                onDevice = { showConnection = true },
                onFavourites = { showFavourites = true },
                onMenu = { action ->
                    when (action) {
                        MenuAction.YouTubeLogin -> if (account.loggedIn) dialog = Dialog.YouTubeLogin else showYouTubeLogin = true
                        MenuAction.Connection -> showConnection = true
                        MenuAction.Remote -> showRemote = true
                        MenuAction.Status -> dialog = Dialog.Status
                        MenuAction.Log -> dialog = Dialog.Log
                        MenuAction.StopDownloads -> dialog = Dialog.ConfirmStopDownloads
                    }
                },
            )
            update?.let { UpdateBanner(it, onUpdate = vm::startUpdate, onDismiss = vm::dismissUpdate) }
            val open = playlist
            if (open != null) PlaylistScreen(vm, open, Modifier.weight(1f))
            else SearchScreen(vm, onLogin = { showYouTubeLogin = true }, modifier = Modifier.weight(1f))
            player?.let { p ->
                MiniPlayer(p, onExpand = vm::expand, onPlayPause = vm::playPause, onNext = vm::next)
            }
            Spacer(Modifier.navigationBarsPadding())
        }

        AnimatedVisibility(
            visible = expanded && player != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            player?.let { NowPlayingScreen(vm, it, deviceName = conn.name, onRemote = { showRemote = true }) }
        }

        AnimatedVisibility(
            visible = showFavourites,
            enter = slideInVertically { -it },
            exit = slideOutVertically { -it },
        ) {
            FavouritesPanel(vm, onClose = { showFavourites = false }, onRemote = { showRemote = true })
        }

        VolumeHud(vm, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp))

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
    }

    if (showRemote) RemoteSheet(vm, onDismiss = { showRemote = false })
    choice?.let { SongActionsSheet(it, onAction = { a -> vm.send(it.url, a) }, onDismiss = vm::dismissChoice) }

    when (dialog) {
        Dialog.Status -> ServerStatusDialog(vm, onDismiss = { dialog = Dialog.None })
        Dialog.Log -> ServerLogDialog(vm, onDismiss = { dialog = Dialog.None })
        Dialog.ConfirmStopDownloads -> AlertDialog(
            onDismissRequest = { dialog = Dialog.None },
            title = { Text("לעצור את כל ההורדות?") },
            text = { Text("השרת יפסיק להכין שירים ומצב מסיבה ייעצר. מה שכבר בתור ימשיך להתנגן.") },
            confirmButton = {
                TextButton(onClick = { vm.stopDownloads(); dialog = Dialog.None }) { Text("עצור", color = Palette.Danger) }
            },
            dismissButton = { TextButton(onClick = { dialog = Dialog.None }) { Text("ביטול") } },
        )
        Dialog.YouTubeLogin -> AlertDialog(
            onDismissRequest = { dialog = Dialog.None },
            title = { Text("חשבון YouTube") },
            text = { Text("מחובר. הפלייליסטים וההמלצות שלך מופיעים במסך הראשי לפני שמחפשים.") },
            confirmButton = { TextButton(onClick = { dialog = Dialog.None }) { Text("סגור") } },
            dismissButton = {
                TextButton(onClick = { vm.logoutYouTube(); dialog = Dialog.None }) { Text("התנתק", color = Palette.Danger) }
            },
        )
        Dialog.None -> Unit
    }

    LastCrashDialog()
}

/** If the app crashed last time, show what happened so it can be sent on (no adb on family phones). */
@Composable
private fun LastCrashDialog() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var crash by remember { mutableStateOf(com.eldadkd.mediacenter.util.CrashLog.read(context)) }
    val text = crash ?: return
    fun close() {
        com.eldadkd.mediacenter.util.CrashLog.clear(context)
        crash = null
    }
    AlertDialog(
        onDismissRequest = ::close,
        title = { Text("האפליקציה נסגרה בפעם הקודמת") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("אפשר להעתיק את הפרטים ולשלוח אותם כדי לתקן את הבעיה.", fontSize = 14.sp)
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
                ) {
                    Text(
                        text,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = Palette.Muted,
                        modifier = Modifier.padding(top = 8.dp).heightIn(max = 320.dp)
                            .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", text))
                close()
            }) { Text("העתק וסגור") }
        },
        dismissButton = { TextButton(onClick = ::close) { Text("סגור") } },
    )
}

enum class MenuAction { YouTubeLogin, Connection, Remote, Status, Log, StopDownloads }

@Composable
private fun TopBar(
    deviceName: String,
    reach: Reachability,
    serverBusy: Boolean,
    ytLoggedIn: Boolean,
    onDevice: () -> Unit,
    onFavourites: () -> Unit,
    onMenu: (MenuAction) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf(0f) }
    Column(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                // Pull the bar down to open the favourites.
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = { if (drag > 60f) onFavourites() },
                ) { _, dy -> drag += dy }
            }
            .padding(start = 4.dp, end = 4.dp, top = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "תפריט") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.widthIn(min = 260.dp)) {
                    fun pick(a: MenuAction) { menuOpen = false; onMenu(a) }
                    DropdownMenuItem(text = { Text(if (ytLoggedIn) "חשבון YouTube" else "התחברות ל-YouTube") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Login, null) }, onClick = { pick(MenuAction.YouTubeLogin) })
                    DropdownMenuItem(text = { Text("חיבור ל-Kodi") }, leadingIcon = { Icon(Icons.Rounded.Tv, null) }, trailingIcon = { Text(deviceName, color = Palette.Muted, fontSize = 12.sp) }, onClick = { pick(MenuAction.Connection) })
                    DropdownMenuItem(text = { Text("שלט") }, leadingIcon = { Icon(Icons.Rounded.SettingsRemote, null) }, onClick = { pick(MenuAction.Remote) })
                    HorizontalDivider()
                    Text("שרת YouTube", color = Palette.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    DropdownMenuItem(
                        text = { Text("סטטוס") },
                        leadingIcon = { Icon(Icons.Rounded.MonitorHeart, null) },
                        trailingIcon = {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (serverBusy) Palette.Ok else Palette.Line))
                        },
                        onClick = { pick(MenuAction.Status) },
                    )
                    DropdownMenuItem(text = { Text("לוג") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Article, null) }, onClick = { pick(MenuAction.Log) })
                    DropdownMenuItem(
                        text = { Text("עצור את כל ההורדות", color = Palette.Danger) },
                        leadingIcon = { Icon(Icons.Rounded.Cancel, null, tint = Palette.Danger) },
                        onClick = { pick(MenuAction.StopDownloads) },
                    )
                }
            }
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClick = onDevice).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Tv, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                Column {
                    Text(deviceName, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when (reach) {
                            Reachability.Connected -> "Kodi · מחובר"
                            Reachability.Unreachable -> "Kodi · לא זמין"
                            Reachability.NotConfigured -> "לא הוגדר"
                            Reachability.Unknown -> "Kodi · מתחבר…"
                        },
                        fontSize = 12.sp,
                        color = if (reach == Reachability.Unreachable) Palette.Danger else Palette.Muted,
                    )
                }
            }
            IconButton(onClick = onFavourites) { Icon(Icons.Rounded.StarBorder, contentDescription = "מועדפים") }
        }
        Box(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 6.dp)
                .width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF3A3A3A)),
        )
    }
}
