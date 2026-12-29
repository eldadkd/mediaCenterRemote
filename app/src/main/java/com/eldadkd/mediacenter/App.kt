package com.eldadkd.mediacenter

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.eldadkd.mediacenter.data.SettingsStore
import com.eldadkd.mediacenter.data.YouTubeAccount
import com.eldadkd.mediacenter.data.YouTubeSearch
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class App : Application(), SingletonImageLoader.Factory {

    lateinit var settings: SettingsStore
        private set

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Created on first search: NewPipe init is cheap but needs no work at startup. */
    val youTube: YouTubeSearch by lazy { YouTubeSearch(http) }

    val youTubeAccount: YouTubeAccount by lazy { YouTubeAccount(this, http) }

    override fun onCreate() {
        super.onCreate()
        com.eldadkd.mediacenter.util.CrashLog.install(this)
        settings = SettingsStore(this)
    }

    /** Coil loads Kodi artwork too, which needs Kodi's HTTP login. */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val images = http.newBuilder()
            .addInterceptor { chain ->
                val req = chain.request()
                val c = settings.connection.value
                if (c.isConfigured && req.url.host == c.host && req.url.port == c.kodiPort) {
                    chain.proceed(
                        req.newBuilder().header("Authorization", Credentials.basic(c.user, c.password)).build(),
                    )
                } else {
                    chain.proceed(req)
                }
            }
            .build()
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { images })) }
            .build()
    }
}
