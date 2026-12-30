package com.example

import android.app.Application
import com.example.data.BeamRepository
import com.example.data.local.BeamDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.network.GitHubUpdateChecker
import com.example.data.network.IptvHttp
import com.example.data.network.XtreamApi
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.player.StreamPlayerController

class AppContainer(application: Application) {
    val database: BeamDatabase = BeamDatabase.getInstance(application)
    val prefs: UserPreferencesRepository = UserPreferencesRepository(application)
    val iptvHttp: IptvHttp = IptvHttp()
    val xtreamApi: XtreamApi = XtreamApi(iptvHttp)
    val updateChecker: GitHubUpdateChecker = GitHubUpdateChecker(iptvHttp.client)
    val repository: BeamRepository = BeamRepository(
        dao = database.beamDao(),
        prefs = prefs,
        http = iptvHttp,
        api = xtreamApi
    )
    val playerController: StreamPlayerController = StreamPlayerController(
        context = application.applicationContext,
        iptvHttp = iptvHttp
    )
}

class BeamApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    // Batch 3 (#21): one shared Coil ImageLoader for every poster/logo.
    // Bounded memory + disk caches (posters are re-fetched on every sync
    // otherwise), crossfade, and cache headers ignored because many IPTV
    // poster hosts send no-cache. AsyncImage picks this up automatically
    // via Coil's SingletonImageLoader. Poster URLs are deliberately NOT
    // upgraded to HTTPS: provider hosts are usually HTTP-only and forcing
    // TLS would break their posters.
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
}
