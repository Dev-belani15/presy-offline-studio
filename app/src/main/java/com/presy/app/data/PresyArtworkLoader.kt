package com.presy.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SongArtKey(
    val contentUri: String,
    val albumArtUri: String
)

class SongArtKeyer : Keyer<SongArtKey> {
    override fun key(data: SongArtKey, options: Options): String {
        val maxDim = maxOf(
            options.size.width.pxOrElse { 512 },
            options.size.height.pxOrElse { 512 }
        )
        val bucket = if (maxDim <= 220) "sm" else "lg"
        return "${data.albumArtUri}|${data.contentUri}|$bucket"
    }
}

class SongArtFetcher(
    private val context: Context,
    private val data: SongArtKey,
    private val targetSize: Int
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val negKey = "${data.contentUri}|${data.albumArtUri}"
        if (synchronized(missingArtCache) { missingArtCache.get(negKey) } == true) {
            return null
        }
        return withContext(Dispatchers.IO) {
            val bitmap = loadBitmap()
            if (bitmap == null) {
                synchronized(missingArtCache) { missingArtCache.put(negKey, true) }
                return@withContext null
            }
            DrawableResult(
                drawable = bitmap.toDrawable(context.resources),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }
    }

    private fun decodeSampledStream(uri: Uri, targetSize: Int): Bitmap? {
        if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
            val path = uri.path ?: return null
            val file = File(path)
            if (!file.exists() || !file.isFile) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetSize, targetSize)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            return BitmapFactory.decodeFile(path, opts)
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetSize, targetSize)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }

    private fun decodeSampledBytes(bytes: ByteArray, targetSize: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetSize, targetSize)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun loadBitmap(): Bitmap? {
        val artUri = data.albumArtUri
        val isLegacyMediaStoreArt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            artUri.startsWith("content://media/external/audio/albumart")
        if (artUri.isNotBlank() && !isLegacyMediaStoreArt) {
            val fromArtUri = runCatching {
                decodeSampledStream(Uri.parse(artUri), targetSize)
            }.getOrNull()
            if (fromArtUri != null) return fromArtUri
        }

        if (data.contentUri.isNotBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fromThumb = runCatching {
                context.contentResolver.loadThumbnail(
                    Uri.parse(data.contentUri),
                    Size(targetSize, targetSize),
                    null
                )
            }.getOrNull()
            if (fromThumb != null) return fromThumb
        }

        if (data.contentUri.isNotBlank()) {
            val retriever = MediaMetadataRetriever()
            val embedded = runCatching {
                retriever.setDataSource(context, Uri.parse(data.contentUri))
                retriever.embeddedPicture?.let { bytes ->
                    decodeSampledBytes(bytes, targetSize)
                }
            }.getOrNull()
            runCatching { retriever.release() }
            if (embedded != null) return embedded
        }

        return null
    }

    companion object {
        private val missingArtCache = LruCache<String, Boolean>(2048)

        fun isKnownMissing(contentUri: String, albumArtUri: String): Boolean {
            val negKey = "$contentUri|$albumArtUri"
            return synchronized(missingArtCache) { missingArtCache.get(negKey) == true }
        }

        fun clearNegativeCache() {
            synchronized(missingArtCache) {
                missingArtCache.evictAll()
            }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<SongArtKey> {
        override fun create(data: SongArtKey, options: Options, imageLoader: ImageLoader): Fetcher {
            val maxDim = maxOf(
                options.size.width.pxOrElse { 512 },
                options.size.height.pxOrElse { 512 }
            )
            val targetSize = if (maxDim <= 220) 200 else 512
            return SongArtFetcher(context, data, targetSize)
        }
    }
}

object PresyArtworkLoader {
    fun createImageLoader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "presy_art_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .components {
                add(SongArtKeyer())
                add(SongArtFetcher.Factory(appContext))
            }
            .crossfade(true)
            .build()
    }
}
