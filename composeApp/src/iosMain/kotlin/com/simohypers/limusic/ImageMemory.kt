package com.simohypers.limusic

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import com.simohypers.limusic.logger.Logger
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationDidReceiveMemoryWarningNotification

/** About 225 row covers (192 × 192 × 4 bytes at 3×), several screens of scroll-back (10.2b4; 64 MB in 10.2b1). */
private const val IMAGE_MEMORY_CACHE_BYTES = 32L * 1024 * 1024

// Kept so the observers live as long as the app.
private var imageMemoryObservers: List<Any> = emptyList()

/**
 * Coil's singleton with a fixed memory cache. Coil's own default on iOS is a share of the phone's
 * physical memory, with no memory-warning hook, so decoded covers piled up to ~100 MB and never
 * came back (10.2a). Everything else stays Coil's default: the disk cache (`tmp/coil3_disk_cache`,
 * which downloads put covers in) and the Ktor fetcher, found by Coil's service loader.
 *
 * Covers on screen hold their own image, so emptying the cache only drops what isn't drawn: on a
 * memory warning, and on entering the background, where nothing is drawn until the app comes back.
 * Call before anything asks for the singleton.
 */
fun installImageLoader() {
    SingletonImageLoader.setSafe { context: PlatformContext ->
        ImageLoader
            .Builder(context)
            .memoryCache { MemoryCache.Builder().maxSizeBytes(IMAGE_MEMORY_CACHE_BYTES).build() }
            .build()
    }
    if (imageMemoryObservers.isNotEmpty()) return
    val center = NSNotificationCenter.defaultCenter
    val queue = NSOperationQueue.mainQueue
    imageMemoryObservers =
        listOf(
            center.addObserverForName(UIApplicationDidReceiveMemoryWarningNotification, null, queue) { _ ->
                clearImageMemory("memory warning")
            },
            center.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, queue) { _ ->
                clearImageMemory("background")
            },
        )
}

private fun clearImageMemory(reason: String) {
    val cache = SingletonImageLoader.get(PlatformContext.INSTANCE).memoryCache ?: return
    val before = cache.size
    cache.clear()
    Logger.i("ImageMemory", "$reason: cleared ${before / 1024} KiB of decoded covers")
}
