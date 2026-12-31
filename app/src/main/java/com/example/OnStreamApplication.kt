package com.example

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.util.DeviceProfile
import com.yourpackage.core.preferences.UserPreferences
import com.yourpackage.network.NetworkClient

class OnStreamApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        UserPreferences.init(this)
        NetworkClient.init(this)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                NetworkClient.updateForegroundActivity(activity)
            }

            override fun onActivityStarted(activity: Activity) {
                NetworkClient.updateForegroundActivity(activity)
            }

            override fun onActivityResumed(activity: Activity) {
                NetworkClient.updateForegroundActivity(activity)
            }

            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) {
                NetworkClient.clearForegroundActivityIfMatches(activity)
            }
        })
    }

    override fun newImageLoader(): ImageLoader {
        val lowSpec = DeviceProfile.isLowSpecModeEnabled(this)
        val useHardwareBitmaps = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

        return ImageLoader.Builder(this)
            .okHttpClient { NetworkClient.imageOkHttpClient }
            .allowHardware(useHardwareBitmaps)
            .allowRgb565(!useHardwareBitmaps && lowSpec)
            .crossfade(!lowSpec)
            .respectCacheHeaders(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(if (lowSpec) 0.20 else 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(if (lowSpec) 64L * 1024L * 1024L else 128L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
