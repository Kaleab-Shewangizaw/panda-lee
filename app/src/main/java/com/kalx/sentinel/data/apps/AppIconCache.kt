package com.kalx.sentinel.data.apps

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.kalx.sentinel.domain.model.AppEntry
import com.kalx.sentinel.domain.model.AppKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Memory-bounded icon cache.
 *
 * Icons are rasterised once, at the exact size we draw them (no oversized
 * bitmaps), on a small dedicated IO pool so scrolling a long list never blocks
 * the main thread. The LRU is capped in bytes (min of 1/8 heap and 32 MB). A 52dp
 * icon on a ~3x Samsung screen is ≈156 px² ≈ 95 KB, so ~300 icons stay resident;
 * beyond that the least recently seen are evicted and reloaded on demand.
 *
 * The key includes the package's icon version, so an updated app gets a fresh
 * icon while the stale one simply ages out of the LRU.
 */
class AppIconCache(context: Context, private val repository: AppRepository) {

    private data class IconKey(val app: AppKey, val version: Int)

    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val iconSizePx = (ICON_SIZE_DP * context.resources.displayMetrics.density).roundToInt()

    private val cache = object : LruCache<IconKey, ImageBitmap>(
        minOf(Runtime.getRuntime().maxMemory() / 8, 32L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: IconKey, value: ImageBitmap): Int = value.width * value.height * 4
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loader = Dispatchers.IO.limitedParallelism(4)

    fun peek(entry: AppEntry): ImageBitmap? = cache.get(IconKey(entry.key, entry.iconVersion))

    suspend fun load(entry: AppEntry): ImageBitmap? {
        val key = IconKey(entry.key, entry.iconVersion)
        cache.get(key)?.let { return it }
        return withContext(loader) {
            cache.get(key) ?: runCatching {
                val info = repository.activityInfo(entry.key) ?: return@runCatching null
                // Badged: work-profile apps get the system briefcase badge.
                val drawable = info.getBadgedIcon(densityDpi)
                drawable.toBitmap(iconSizePx, iconSizePx).asImageBitmap().also { cache.put(key, it) }
            }.getOrNull()
        }
    }

    companion object {
        const val ICON_SIZE_DP = 52
    }
}
