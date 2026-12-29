# MediaCenterRemote: handoff notes for Claude Code

Android app (Kotlin + Jetpack Compose) for Eldad's family: search YouTube (NewPipeExtractor) and play on Kodi
through his server `../osmc-yt-service`, plus a Yatse-style remote (now playing, queue, volume, Kodi favourites).
UI is Hebrew, right to left. Read `README.md` (Hebrew) for features and build steps.

- Design mockup (7 screens): https://claude.ai/artifact/JpscNRJMBVXeok6BSrX3Sz
- Spec and decisions: the claude.ai project "Home Media Center", doc `claude/kodi-app-spec.md`.

## State (12 Dec 2026, version 0.1.0)

- Written in a cloud session and built there with `./gradlew assembleDebug assembleRelease testDebugUnitTest`:
  compiles, unit tests pass, release APK 2.9 MB.
- **Never run on a device, never talked to a real Kodi, YouTube search never tried** (YouTube was blocked there).
  The cloud build swapped JitPack for a locally built NewPipeExtractor v0.27.1; this Mac uses JitPack as written.
- Git: private repo github.com/eldadkd/mediaCenterRemote. Ask Eldad before commits / pushes.

## Your job

1. Build on this Mac. Use Android Studio's JDK if `java` is missing:
   `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.
   SDK is usually `~/Library/Android/sdk` (write `local.properties` with `sdk.dir=…` if Studio hasn't).
   compileSdk is **37.1** (Coil 3.7 / Compose 1.13 need it): `sdkmanager "platforms;android-37.1" "build-tools;37.0.0"`
   or SDK Manager in Studio. Fix whatever the first real JitPack build turns up.
2. Phone: Eldad's Pixel 8. Wireless debugging (`adb pair` / `adb connect`) or USB, then
   `./gradlew installDebug` and `adb logcat` while he tries it.
3. Walk through with him, fix as you go:
   - Connection screen: host = OSMC IP (shortcuts used 10.100.102.103), Kodi 8080 + HTTP user/password, server 5000.
     "בדוק חיבור" must show both green.
   - Search (all / songs / playlists), load more on scroll. If NewPipe throws, try the newest extractor release
     (`newpipeExtractor` in `gradle/libs.versions.toml`).
   - Song → sheet (now / next / end / party) → server `GET /?url=&action=`. Playlist when Kodi idle → plays at once.
   - Mini player shows only while Kodi plays; opens full screen by itself on app start; pull up / down.
   - Full screen: seek, prev/play/next, shuffle, repeat, stop, stop-after-song, volume, queue (tap to jump, X removes, drag the handle to reorder).
   - Phone volume keys change Kodi volume (HUD on the side).
   - Favourites: pull the top bar down or tap the star. Check against his real Kodi favourites
     (media plays, plugin:// folders browse on the phone, windows open on TV + remote sheet).
   - Menu: status / log / stop all downloads (server), remote, connection. YouTube login is a stub.
   - Share a YouTube link → plays at once (`/?action=play`, replaces the queue). Share any other text → searched in the app
     (`util/SharedText.kt`).
4. Known gaps (don't start without asking): QR pairing of family phones, YouTube login,
   Kodi WebSocket notifications (app polls Kodi every 1 s while on screen).

## Server: ../osmc-yt-service (uncommitted changes!)

Added `GET /status` (JSON: running jobs with stage/done/total/current + last error) — new `play_status.py`, hooks in
`yt_party_play.py`, route in `yt-listener.py`, `setup.sh` copies the new file, README section, 5 new tests
(`python3 -m unittest tests.test_yt_service`, 44 pass). Not committed, not deployed: ask Eldad before committing,
and deploy by running `./setup.sh` on the OSMC then `sudo systemctl restart yt-listener`.
Without it the app still works; the status screen says the server needs updating.

Known server bug (not fixed): `KodiJsonRpc.get_active_player_id_for_audio` falls back to the first active player
when no audio player exists, so with video playing, play-next can insert at the wrong spot and `/stop-after`
can remove music-queue items.

## Code map

- `data/KodiClient.kt` Kodi JSON-RPC over HTTP (basic auth). `data/YtServerClient.kt` the server.
  `data/YouTubeSearch.kt` NewPipe + OkHttp downloader. `data/Settings.kt` SharedPreferences.
- `ui/AppViewModel.kt` all state + 1 s polling (started/stopped from `MainActivity.onStart/onStop`).
- `ui/AppRoot.kt` layout, top bar, menu, dialogs. Screens: `SearchScreen`, `SongActionsSheet`, `PlayerViews`
  (mini, full, queue), `FavouritesPanel`, `RemoteSheet`, `ConnectionScreen`, `ServerDialogs`, `VolumeHud`.
- `util/YouTubeIds.kt` video id / title from Kodi playlist entries (`/stream/<id>/<title>`, `ytm-… [<id>].mp3`).
- Colours in `ui/Theme.kt` match the mockup. Media transport rows and the remote d-pad are forced LTR on purpose.

## Releases and in-app update

- Publishing a GitHub release tagged `vX.Y.Z` runs `.github/workflows/release.yml`: signed APK attached to the release,
  versionCode = X*10000 + Y*100 + Z. Key: `~/.android/mediacenter-release.jks` + git-ignored `keystore.properties`,
  and the same as repo secrets. The repo is public so the app can read releases without a token.
- `data/AppUpdater.kt`: on app start (release builds only, max every 6 h) checks `releases/latest`; `UpdateBanner`
  downloads the APK into cache and opens Android's installer (FileProvider `${applicationId}.files`).
