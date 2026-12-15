package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.util.DeviceCapabilityDetector
import com.example.util.SharedHttpClients

class AnimeGalaxyApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader {
        val isLowEnd = DeviceCapabilityDetector.detect(this).isLowEndDevice
        return ImageLoader.Builder(this)
            .okHttpClient(SharedHttpClients.imageClient)
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .bitmapFactoryMaxParallelism(if (isLowEnd) 3 else 5)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(if (isLowEnd) 0.22 else 0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(if (isLowEnd) 100L * 1024 * 1024 else 180L * 1024 * 1024)
                    .build()
            }
            .build()
    }
}
