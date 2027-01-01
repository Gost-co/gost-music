package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.GostDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.MultiSourceClient
import com.example.data.repository.MusicRepository

class AppContainer(application: Application) {
    val database: GostDatabase by lazy { GostDatabase.getInstance(application) }
    val preferences: PreferencesRepository by lazy { PreferencesRepository(application) }
    val multiSourceClient: MultiSourceClient by lazy { MultiSourceClient(application.cacheDir) }
    val musicRepository: MusicRepository by lazy {
        MusicRepository(
            context = application,
            dao = database.gostDao(),
            prefs = preferences,
            client = multiSourceClient,
        )
    }
}

class GostMusicApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    // Tuned Coil ImageLoader for silky 120fps artwork scrolling & offline album art caching.
    // ARGB_8888 + allowHardware enables GPU hardware bitmaps (Coil disables hardware
    // bitmaps for RGB_565), avoiding per-frame bitmap uploads while scrolling artwork.
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_album_art"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .allowRgb565(false)
            .bitmapConfig(android.graphics.Bitmap.Config.ARGB_8888)
            .crossfade(0)
            .respectCacheHeaders(false)
            .build()
    }
}
