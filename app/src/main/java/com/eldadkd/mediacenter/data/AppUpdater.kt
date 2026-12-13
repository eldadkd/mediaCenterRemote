package com.eldadkd.mediacenter.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/** A published GitHub release that has an APK attached. */
data class AppRelease(val versionName: String, val versionCode: Long, val apkUrl: String, val notes: String)

/** Checks GitHub releases (see .github/workflows/release.yml) and installs a newer APK. */
class AppUpdater(private val context: Context, private val http: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    private val installedCode: Long =
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))

    /** Debug builds are signed with another key, so a release APK can't replace them. */
    private val isDebugBuild = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** The latest release if it is newer than this app, else null. */
    suspend fun newerRelease(): AppRelease? {
        if (isDebugBuild) return null
        val release = latest() ?: return null
        return release.takeIf { it.versionCode > installedCode }
    }

    private suspend fun latest(): AppRelease? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(LATEST_URL).header("Accept", "application/vnd.github+json").build()
        val body = http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            resp.body.string()
        }
        val root = json.parseToJsonElement(body).jsonObject
        val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@withContext null
        val code = versionCodeFromTag(tag) ?: return@withContext null
        val apk = root["assets"]?.jsonArray.orEmpty()
            .mapNotNull { it.jsonObject["browser_download_url"]?.jsonPrimitive?.contentOrNull }
            .firstOrNull { it.endsWith(".apk") } ?: return@withContext null
        AppRelease(tag.removePrefix("v"), code, apk, root["body"]?.jsonPrimitive?.contentOrNull.orEmpty())
    }

    /** Downloads the APK into the cache, reporting progress 0..1. */
    suspend fun download(release: AppRelease, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "updates/update.apk").apply { parentFile?.mkdirs() }
        http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val total = resp.body.contentLength()
            resp.body.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
        }
        file
    }

    /** Opens Android's installer. The first time, Android asks to allow installs from this app. */
    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    companion object {
        private const val LATEST_URL = "https://api.github.com/repos/eldadkd/mediaCenterRemote/releases/latest"

        /** Same rule as the release workflow: v1.2.3 -> 10203. */
        fun versionCodeFromTag(tag: String): Long? {
            val parts = tag.removePrefix("v").split(".").map { it.toLongOrNull() ?: return null }
            if (parts.size != 3) return null
            return parts[0] * 10000 + parts[1] * 100 + parts[2]
        }
    }
}
