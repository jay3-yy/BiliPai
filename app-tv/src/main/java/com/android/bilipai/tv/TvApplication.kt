package com.android.bilipai.tv

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.request.maxBitmapSize
import coil3.size.Size
import com.android.purebilibili.core.network.CoreNetworkConfig
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.store.TokenManager

class TvApplication : Application(), SingletonImageLoader.Factory {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(TvLocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        NetworkModule.init(this, CoreNetworkConfig(isPrivacyModeEnabled = { TvPreferences(it).privacyMode }))
        TokenManager.init(this)
        WbiKeyManager.restoreFromStorage(this)
    }

    override fun newImageLoader(context: Context): ImageLoader {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val maxMemoryBytes = (activityManager.memoryClass.toLong() * 1024L * 1024L / 10L)
            .coerceIn(16L * 1024L * 1024L, if (activityManager.isLowRamDevice) 24L * 1024L * 1024L else 48L * 1024L * 1024L)
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { NetworkModule.imageOkHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(maxMemoryBytes)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("tv_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .maxBitmapSize(Size(1920, 1920))
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .allowRgb565(false)
            .crossfade(true)
            .build()
    }
}
