package com.draftforge.mlcounter

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.draftforge.mlcounter.data.repository.MlbbRepository
import com.draftforge.mlcounter.data.repository.UserPreferencesRepository
import com.draftforge.mlcounter.data.sync.CloudSyncManager

class AppContainer(context: Context) {
    val mlbbRepository = MlbbRepository(context.applicationContext)
    val preferencesRepository = UserPreferencesRepository(context.applicationContext)
    val cloudSyncManager = CloudSyncManager(context.applicationContext)
}

class DraftForgeApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }
}
