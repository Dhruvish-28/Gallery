package com.gallery.app

import android.app.Application
import android.os.Build
import android.os.StrictMode
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.gallery.app.core.designsystem.RustGlassSettings
import com.gallery.app.core.designsystem.RustGlassSettingsStore
import com.gallery.app.core.update.UpdateNotifier
import com.gallery.app.data.db.GalleryDatabase
import com.gallery.app.data.mediastore.MediaStoreDataSource
import com.gallery.app.data.repository.CollectionRepository
import com.gallery.app.data.repository.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GalleryApp : Application(), SingletonImageLoader.Factory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: GalleryDatabase
        private set

    lateinit var mediaStoreDataSource: MediaStoreDataSource
        private set

    lateinit var mediaRepository: MediaRepository
        private set

    lateinit var collectionRepository: CollectionRepository
        private set

    @Volatile
    var cachedSettings: RustGlassSettings = RustGlassSettings()
        private set

    fun updateCachedSettings(updated: RustGlassSettings) {
        cachedSettings = updated
        RustGlassSettingsStore.save(this, updated)
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build(),
            )
        }
        cachedSettings = RustGlassSettingsStore.load(this)
        database = GalleryDatabase.getInstance(this)
        mediaStoreDataSource = MediaStoreDataSource(this)
        mediaRepository = MediaRepository(
            mediaStoreDataSource = mediaStoreDataSource,
            metaDao = database.metaDao(),
        )
        collectionRepository = CollectionRepository(
            context = this,
            mediaStoreDataSource = mediaStoreDataSource,
            metaDao = database.metaDao(),
        )
        // Pre-warm MediaStore scan & purge expired 30-day local trash in parallel on IO
        appScope.launch {
            mediaRepository.prewarmIfPermitted(this@GalleryApp)
        }
        appScope.launch {
            collectionRepository.purgeExpiredTrashEntries()
        }
        // Schedule daily background GitHub Releases check (no-op until UPDATE_REPO is set)
        UpdateNotifier.scheduleDailyBackgroundCheck(this)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        // Video frame extraction is skipped during fast flings, so 6 threads fill photo grids rapidly
        val decoderDispatcher = Dispatchers.IO.limitedParallelism(6)
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .decoderCoroutineContext(decoderDispatcher)
            .allowHardware(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, percent = 0.30)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_thumbs"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
