package com.eldadkd.mediacenter.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eldadkd.mediacenter.App
import com.eldadkd.mediacenter.data.AppRelease
import com.eldadkd.mediacenter.data.AppUpdater
import com.eldadkd.mediacenter.data.Connection
import com.eldadkd.mediacenter.data.DirEntry
import com.eldadkd.mediacenter.data.Favourite
import com.eldadkd.mediacenter.data.FavouriteKind
import com.eldadkd.mediacenter.data.KodiClient
import com.eldadkd.mediacenter.data.PlayAction
import com.eldadkd.mediacenter.data.PlayerState
import com.eldadkd.mediacenter.data.QueueItem
import com.eldadkd.mediacenter.data.SearchFilter
import com.eldadkd.mediacenter.data.ServerStatus
import com.eldadkd.mediacenter.data.Volume
import com.eldadkd.mediacenter.data.YouTubeAccount
import com.eldadkd.mediacenter.data.YtResult
import com.eldadkd.mediacenter.data.YtServerClient
import com.eldadkd.mediacenter.util.SharedText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

enum class Reachability { Unknown, Connected, Unreachable, NotConfigured }

data class SearchState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.All,
    val results: List<YtResult> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val suggestion: String? = null,
    val next: Page? = null,
    val searched: Boolean = false,
)

/** One level of folder browsing inside the favourites panel. */
data class BrowseLevel(val title: String, val path: String, val entries: List<DirEntry>?, val error: String?)

data class FavouritesState(
    val items: List<Favourite>? = null,
    val error: String? = null,
    val stack: List<BrowseLevel> = emptyList(),
)

/** The signed-in YouTube account's home: its playlists and suggestions. */
data class AccountState(
    val loggedIn: Boolean = false,
    val loading: Boolean = false,
    val playlists: List<YtResult> = emptyList(),
    val home: List<YtResult> = emptyList(),
    val error: String? = null,
)

/** A playlist opened from search or home: its songs, and a button to play it on Kodi. */
data class PlaylistView(
    val playlist: YtResult,
    val items: List<YtResult> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val next: Page? = null,
)

data class UpdateState(val release: AppRelease, val progress: Float? = null)

/** A song or playlist the user tapped and is choosing what to do with. */
data class PendingChoice(val url: String, val title: String, val subtitle: String, val thumbnail: String?, val isPlaylist: Boolean)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val application = app as App
    private val settings = application.settings
    val connection: StateFlow<Connection> = settings.connection

    private fun kodi() = KodiClient(application.http, connection.value)
    private fun server() = YtServerClient(application.http, connection.value)

    private val _reach = MutableStateFlow(
        if (connection.value.isConfigured) Reachability.Unknown else Reachability.NotConfigured,
    )
    val reachability: StateFlow<Reachability> = _reach.asStateFlow()

    private val _player = MutableStateFlow<PlayerState?>(null)
    val player: StateFlow<PlayerState?> = _player.asStateFlow()

    private val _volume = MutableStateFlow<Volume?>(null)
    val volume: StateFlow<Volume?> = _volume.asStateFlow()

    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()

    private val _serverStatus = MutableStateFlow<ServerStatus?>(null)
    val serverStatus: StateFlow<ServerStatus?> = _serverStatus.asStateFlow()

    /** Full-screen "now playing". Opens by itself when the app opens on a playing Kodi. */
    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()
    private var autoExpandPending = true
    private var stoppedAt = 0L

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()
    private var searchJob: Job? = null

    private val _favourites = MutableStateFlow(FavouritesState())
    val favourites: StateFlow<FavouritesState> = _favourites.asStateFlow()

    private val account = application.youTubeAccount
    private val _account = MutableStateFlow(AccountState(loggedIn = account.loggedIn))
    val accountState: StateFlow<AccountState> = _account.asStateFlow()

    private val _playlist = MutableStateFlow<PlaylistView?>(null)
    val playlist: StateFlow<PlaylistView?> = _playlist.asStateFlow()
    private var playlistJob: Job? = null

    private val _choice = MutableStateFlow<PendingChoice?>(null)
    val choice: StateFlow<PendingChoice?> = _choice.asStateFlow()

    /** Last volume change from the phone's buttons, for the on-screen panel. */
    private val _volumeHud = MutableStateFlow<Pair<Int, Long>?>(null)
    val volumeHud: StateFlow<Pair<Int, Long>?> = _volumeHud.asStateFlow()

    /** A newer app version on GitHub; progress is non-null while downloading. */
    private val _update = MutableStateFlow<UpdateState?>(null)
    val update: StateFlow<UpdateState?> = _update.asStateFlow()
    private val updater = AppUpdater(app, application.http)
    private var lastUpdateCheck = 0L

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Shared text is being searched: close whatever covers the search screen. */
    private val _showSearch = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val showSearch: SharedFlow<Unit> = _showSearch.asSharedFlow()

    private var pollJob: Job? = null
    private var lastQueueRefresh = 0L
    private var queueMoving = false // don't show half-swapped queues while a drag is applied
    private var lastStatusRefresh = 0L
    private var lastPosition = Int.MIN_VALUE

    // ---- Lifecycle: poll Kodi only while the app is on screen.

    fun onStart() {
        if (stoppedAt != 0L && SystemClock.elapsedRealtime() - stoppedAt > 5 * 60_000) autoExpandPending = true
        checkForUpdate()
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                poll()
                delay(1000)
            }
        }
    }

    fun onStop() {
        stoppedAt = SystemClock.elapsedRealtime()
        pollJob?.cancel()
    }

    // ---- App update from GitHub releases.

    /** At most every 6 hours; a failed check (offline, rate limit) just stays quiet. */
    private fun checkForUpdate() {
        val now = SystemClock.elapsedRealtime()
        if (lastUpdateCheck != 0L && now - lastUpdateCheck < 6 * 3600_000L) return
        lastUpdateCheck = now
        viewModelScope.launch {
            val release = runCatching { updater.newerRelease() }.getOrNull() ?: return@launch
            if (_update.value == null) _update.value = UpdateState(release)
        }
    }

    fun startUpdate() {
        val state = _update.value ?: return
        if (state.progress != null) return
        _update.value = state.copy(progress = 0f)
        viewModelScope.launch {
            try {
                val apk = updater.download(state.release) { p -> _update.update { it?.copy(progress = p) } }
                _update.value = state
                updater.install(apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _update.value = state
                _messages.tryEmit("ההורדה נכשלה: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun dismissUpdate() {
        if (_update.value?.progress == null) _update.value = null
    }

    private suspend fun poll() {
        val c = connection.value
        if (!c.isConfigured) {
            _reach.value = Reachability.NotConfigured
            return
        }
        try {
            val k = kodi()
            val state = k.playerState()
            _player.value = state
            if (_volumeHud.value == null) _volume.value = k.volume()
            _reach.value = Reachability.Connected
            if (autoExpandPending) {
                autoExpandPending = false
                if (state != null) _expanded.value = true
            }
            if (state == null) {
                _expanded.value = false
                _queue.value = emptyList()
            }
            val now = SystemClock.elapsedRealtime()
            if (state != null && !queueMoving && (state.position != lastPosition || now - lastQueueRefresh > 5000)) {
                lastPosition = state.position
                lastQueueRefresh = now
                _queue.value = k.queue(state.type)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _reach.value = Reachability.Unreachable
            _player.value = null
        }
        val now = SystemClock.elapsedRealtime()
        val fast = _serverStatus.value?.busy == true
        if (now - lastStatusRefresh > if (fast) 2000 else 6000) {
            lastStatusRefresh = now
            _serverStatus.value = runCatching { server().status() }.getOrNull()
        }
    }

    private fun launchKodi(block: suspend KodiClient.() -> Unit) = viewModelScope.launch {
        try {
            kodi().block()
            poll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _messages.tryEmit("Kodi לא הגיב: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    // ---- Player

    fun expand() { _expanded.value = true }
    fun collapse() { _expanded.value = false }

    fun playPause() = player.value?.let { p -> launchKodi { playPause(p.playerId) } }
    fun stop() = player.value?.let { p -> launchKodi { stop(p.playerId) } }
    fun next() = player.value?.let { p -> launchKodi { next(p.playerId) } }
    fun previous() = player.value?.let { p -> launchKodi { previous(p.playerId) } }
    fun cycleRepeat() = player.value?.let { p -> launchKodi { cycleRepeat(p.playerId) } }
    fun toggleShuffle() = player.value?.let { p -> launchKodi { toggleShuffle(p.playerId) } }
    fun seekTo(fraction: Float) = player.value?.let { p ->
        launchKodi { seekPercent(p.playerId, (fraction * 100.0).coerceIn(0.0, 100.0)) }
    }
    fun playQueueItem(index: Int) = player.value?.let { p -> launchKodi { goTo(p.playerId, index) } }
    fun removeQueueItem(index: Int) = player.value?.let { p ->
        _queue.update { q -> q.filterNot { it.index == index } }
        launchKodi {
            removeFromQueue(p.type, index)
            lastQueueRefresh = 0
        }
    }

    /** Drag-reorder: show the new order at once, then apply it on Kodi. */
    fun moveQueueItem(file: String, from: Int, to: Int) {
        val p = player.value ?: return
        if (from == to) return
        _queue.update { q ->
            if (q.getOrNull(from)?.file != file || to !in q.indices) q // changed meanwhile: wait for Kodi
            else q.toMutableList().apply { add(to, removeAt(from)) }.mapIndexed { i, item -> item.copy(index = i) }
        }
        queueMoving = true
        launchKodi {
            try {
                moveInQueue(p.type, file, from, to)
            } finally {
                queueMoving = false
                lastQueueRefresh = 0
            }
        }
    }

    fun setVolume(level: Int) {
        _volume.update { (it ?: com.eldadkd.mediacenter.data.Volume(level, false)).copy(level = level) }
        launchKodi { setVolume(level) }
    }

    fun toggleMute() = launchKodi { toggleMute() }

    /** Phone volume buttons. Returns false when Kodi isn't reachable (let Android handle it). */
    fun volumeStep(up: Boolean): Boolean {
        if (reachability.value != Reachability.Connected) return false
        val current = _volume.value?.level ?: return false
        val target = (current + if (up) 5 else -5).coerceIn(0, 100)
        _volume.value = Volume(target, false)
        _volumeHud.value = target to SystemClock.elapsedRealtime()
        viewModelScope.launch {
            try {
                kodi().setVolume(target)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // next poll shows the real volume
            }
            delay(1500)
            val hud = _volumeHud.value
            if (hud != null && SystemClock.elapsedRealtime() - hud.second >= 1400) _volumeHud.value = null
        }
        return true
    }

    // ---- Server actions

    fun choose(result: YtResult) {
        if (result.isPlaylist) openPlaylist(result)
        else _choice.value = PendingChoice(result.url, result.title, result.subtitle, result.thumbnail, false)
    }

    /** "Play on Kodi" in the playlist view: plays at once when Kodi is idle, else asks now / next / end. */
    fun playPlaylist() {
        val p = _playlist.value?.playlist ?: return
        if (player.value == null) send(p.url, PlayAction.Play)
        else _choice.value = PendingChoice(p.url, p.title, p.subtitle, p.thumbnail, true)
    }

    // ---- Playlist view

    fun openPlaylist(p: YtResult) {
        playlistJob?.cancel()
        _playlist.value = PlaylistView(p)
        playlistJob = viewModelScope.launch {
            try {
                val page = application.youTube.playlist(p.url)
                _playlist.update { it?.copy(loading = false, items = page.items, next = page.next) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Playlist", "load failed", e)
                _playlist.update { it?.copy(loading = false, error = "לא הצלחתי לטעון את השירים (${e.javaClass.simpleName})") }
            }
        }
    }

    fun closePlaylist() {
        playlistJob?.cancel()
        _playlist.value = null
    }

    fun loadMorePlaylist() {
        val v = _playlist.value ?: return
        val next = v.next ?: return
        if (v.loading || v.loadingMore) return
        _playlist.update { it?.copy(loadingMore = true) }
        playlistJob = viewModelScope.launch {
            try {
                val page = application.youTube.morePlaylist(next)
                _playlist.update { it?.copy(loadingMore = false, items = it.items + page.items, next = page.next) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _playlist.update { it?.copy(loadingMore = false, next = null) }
            }
        }
    }

    /** From Android's share menu: a YouTube link plays at once, any other text is searched. */
    fun shared(share: SharedText) {
        _choice.value = null
        when (share) {
            is SharedText.Link -> send(share.url, PlayAction.Play)
            is SharedText.Query -> {
                // now-playing would cover the results (stoppedAt: onStart may run after this)
                autoExpandPending = false
                stoppedAt = 0L
                collapse()
                closePlaylist()
                _showSearch.tryEmit(Unit)
                runSearch(share.text)
            }
        }
    }

    fun dismissChoice() { _choice.value = null }

    fun send(url: String, action: PlayAction) {
        _choice.value = null
        viewModelScope.launch {
            try {
                server().send(url, action)
                _messages.tryEmit(
                    when (action) {
                        PlayAction.Play -> "נשלח ל-Kodi, מתחיל לנגן…"
                        PlayAction.PlayNext -> "יתנגן הבא בתור"
                        PlayAction.Add -> "נוסף לסוף התור"
                        PlayAction.Party -> "מצב מסיבה מתחיל…"
                    },
                )
                lastStatusRefresh = 0
                if (action == PlayAction.Play || action == PlayAction.Party) autoExpandPending = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit("השרת לא הגיב: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun stopAfterCurrent() = serverCall("Kodi ייעצר אחרי השיר הזה") { stopAfterCurrent() }
    fun stopDownloads() = serverCall("ההורדות נעצרו") { stopDownloads() }

    private fun serverCall(done: String, block: suspend YtServerClient.() -> Unit) = viewModelScope.launch {
        try {
            server().block()
            _messages.tryEmit(done)
            lastStatusRefresh = 0
            lastQueueRefresh = 0
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _messages.tryEmit("השרת לא הגיב: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    suspend fun fetchLog(): String = server().log()
    suspend fun fetchStatus(): ServerStatus? = server().status().also { _serverStatus.value = it }

    // ---- Search

    /** An empty search box goes back to the start screen (account home / hint). */
    fun setQuery(q: String) {
        if (q.isEmpty()) {
            searchJob?.cancel()
            _search.update { SearchState(filter = it.filter) }
        } else {
            _search.update { it.copy(query = q) }
        }
    }

    fun setFilter(f: SearchFilter) {
        _search.update { it.copy(filter = f) }
        if (_search.value.searched) runSearch()
    }

    fun runSearch(query: String = _search.value.query) {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        _search.update { it.copy(query = q, loading = true, error = null, results = emptyList(), next = null, searched = true) }
        searchJob = viewModelScope.launch {
            try {
                val page = application.youTube.search(q, _search.value.filter)
                _search.update {
                    // YouTube can list the same video twice; the list needs unique keys.
                    it.copy(loading = false, results = page.items.distinctBy { r -> r.url }, next = page.next, suggestion = page.suggestion)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) { // NewPipe's JavaScript engine can throw Errors too
                android.util.Log.w("Search", "search failed", e)
                _search.update {
                    it.copy(loading = false, error = "החיפוש נכשל. ייתכן ש-YouTube השתנה וצריך לעדכן את האפליקציה.\n(${e.javaClass.simpleName}: ${e.message})")
                }
            }
        }
    }

    fun loadMore() {
        val s = _search.value
        val next = s.next ?: return
        if (s.loadingMore || s.loading) return
        _search.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            try {
                val page = application.youTube.more(next)
                _search.update {
                    // Later pages often repeat videos from earlier ones.
                    it.copy(loadingMore = false, results = (it.results + page.items).distinctBy { r -> r.url }, next = page.next)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                android.util.Log.w("Search", "load more failed", e)
                _search.update { it.copy(loadingMore = false, next = null) }
            }
        }
    }

    // ---- YouTube account

    fun onYouTubeCookies(cookies: String) {
        account.saveCookies(cookies)
        _account.value = AccountState(loggedIn = true)
        loadAccount()
    }

    fun logoutYouTube() {
        account.logout()
        android.webkit.CookieManager.getInstance().removeAllCookies(null)
        _account.value = AccountState()
    }

    fun loadAccount() {
        if (!account.loggedIn || _account.value.loading) return
        _account.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val playlists = runCatching { account.playlists() }
                val home = runCatching { account.home() }
                (playlists.exceptionOrNull() ?: home.exceptionOrNull())?.let { e ->
                    if (e is YouTubeAccount.SignedOutException) {
                        logoutYouTube()
                        _messages.tryEmit("החיבור ל-YouTube פג. צריך להתחבר שוב")
                        return@launch
                    }
                    android.util.Log.w("YouTubeAccount", "load failed", e)
                }
                _account.update {
                    it.copy(
                        loading = false,
                        playlists = playlists.getOrDefault(emptyList()).distinctBy { r -> r.url },
                        home = home.getOrDefault(emptyList()).distinctBy { r -> r.url },
                        error = if (playlists.isFailure && home.isFailure) "לא הצלחתי לטעון את החשבון" else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _account.update { it.copy(loading = false) }
            }
        }
    }

    // ---- Favourites

    fun loadFavourites() = viewModelScope.launch {
        _favourites.update { it.copy(error = null, stack = emptyList()) }
        try {
            val items = kodi().favourites()
            _favourites.update { it.copy(items = items) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _favourites.update { it.copy(error = "לא הצלחתי לקרוא את המועדפים מ-Kodi") }
        }
    }

    /** Returns true when the favourite opened something on the TV that needs the remote. */
    fun openFavourite(f: Favourite, showRemote: () -> Unit) {
        when (f.kind) {
            FavouriteKind.Media -> f.path?.let { path -> launchKodi { openFile(path) } }
            FavouriteKind.Window -> {
                val param = f.windowParameter
                if (param != null && (param.startsWith("plugin://") || param.contains("://"))) {
                    browse(f.title, param)
                } else {
                    launchKodi { activateWindow(f.window ?: "home", param) }
                    showRemote()
                }
            }
            FavouriteKind.Script, FavouriteKind.Other -> {
                val id = f.path?.let { Regex("""Run(?:Script|Addon)\(\s*"?([\w.]+)""").find(it)?.groupValues?.get(1) }
                if (id != null) launchKodi { executeAddon(id) } else _messages.tryEmit("אי אפשר להפעיל את המועדף הזה מהטלפון")
                showRemote()
            }
        }
    }

    fun browse(title: String, path: String) {
        _favourites.update { it.copy(stack = it.stack + BrowseLevel(title, path, null, null)) }
        viewModelScope.launch {
            val result = runCatching { kodi().directory(path) }
            _favourites.update { st ->
                st.copy(
                    stack = st.stack.map { lvl ->
                        if (lvl.path == path && lvl.entries == null) {
                            lvl.copy(entries = result.getOrNull(), error = result.exceptionOrNull()?.let { "התיקייה לא נטענה" })
                        } else {
                            lvl
                        }
                    },
                )
            }
        }
    }

    fun browseBack() = _favourites.update { it.copy(stack = it.stack.dropLast(1)) }

    fun openEntry(e: DirEntry) {
        if (e.isDirectory) browse(e.label, e.file) else launchKodi { openFile(e.file) }
    }

    // ---- Remote

    fun remote(action: String) = launchKodi { input(action) }
    fun sendText(text: String) = launchKodi { sendText(text) }

    // ---- Connection

    fun saveConnection(c: Connection) {
        settings.save(c)
        _reach.value = if (c.isConfigured) Reachability.Unknown else Reachability.NotConfigured
        autoExpandPending = true
        lastStatusRefresh = 0
        _favourites.value = FavouritesState()
    }

    /** Checks Kodi and the server with the given (unsaved) settings. */
    suspend fun test(c: Connection): Pair<String, String> {
        val kodi = runCatching { KodiClient(application.http, c).ping() }
        val server = runCatching { YtServerClient(application.http, c).status() }
        val k = kodi.fold({ if (it) "Kodi: מחובר" else "Kodi: תשובה לא צפויה" }, { "Kodi: ${it.message ?: "לא זמין"}" })
        val s = server.fold(
            { if (it == null) "שרת YouTube: מחובר (גרסה ישנה, בלי סטטוס)" else "שרת YouTube: מחובר" },
            { "שרת YouTube: ${it.message ?: "לא זמין"}" },
        )
        return k to s
    }
}
