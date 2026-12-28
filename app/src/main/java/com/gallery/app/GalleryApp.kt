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
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.gallery.app.data.db.GalleryDatabase
import com.gallery.app.data.mediastore.MediaStoreDataSource
import com.gallery.app.data.repository.CollectionRepository
import com.gallery.app.data.repository.MediaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
        // Automatically purge expired 30-day API-29 local trash entries on startup
        appScope.launch {
            collectionRepository.purgeExpiredTrashEntries()
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, percent = 0.28)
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
