package com.eldadkd.mediacenter.data

/** What Kodi is playing right now (null fields when unknown). */
data class PlayerState(
    val playerId: Int,
    val type: String,
    val playing: Boolean,
    val title: String,
    val subtitle: String,
    val artUrl: String?,
    val timeMs: Long,
    val totalMs: Long,
    val position: Int,
    val repeat: String,
    val shuffled: Boolean,
    /** Wall clock when timeMs was read, so the UI can advance the clock between polls. */
    val readAtMs: Long,
)

data class QueueItem(
    val index: Int,
    val title: String,
    val subtitle: String,
    val artUrl: String?,
    val durationSec: Long,
    /** Kodi's file path; with [key] it identifies the entry even when positions shift. */
    val file: String = "",
    /** Stable list key: file plus "#n" for repeats of the same file. */
    val key: String = "",
)

data class Volume(val level: Int, val muted: Boolean)

enum class FavouriteKind { Media, Window, Script, Other }

data class Favourite(
    val title: String,
    val kind: FavouriteKind,
    val path: String?,
    val window: String?,
    val windowParameter: String?,
    val thumbnail: String?,
)

data class DirEntry(
    val label: String,
    val file: String,
    val isDirectory: Boolean,
    val thumbnail: String?,
)

/** A YouTube search result. */
data class YtResult(
    val url: String,
    val title: String,
    val subtitle: String,
    val thumbnail: String?,
    val durationSec: Long,
    val isPlaylist: Boolean,
    val songCount: Long,
)

/** GET /status of the YouTube server. */
data class ServerJob(
    val action: String,
    val mode: String,
    val stage: String,
    val done: Int,
    val total: Int?,
    val currentTitle: String?,
)

data class ServerError(val message: String, val atSec: Double)

data class ServerStatus(val jobs: List<ServerJob>, val lastError: ServerError?) {
    val busy: Boolean get() = jobs.isNotEmpty()
}
