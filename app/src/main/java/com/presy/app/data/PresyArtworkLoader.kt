package com.presy.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SongArtKey(
    val contentUri: String,
    val albumArtUri: String
)

class SongArtKeyer : Keyer<SongArtKey> {
    override fun key(data: SongArtKey, options: Options): String {
        return "${data.albumArtUri}|${data.contentUri}"
    }
}

class SongArtFetcher(
    private val context: Context,
    private val data: SongArtKey
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val bitmap = loadBitmap() ?: return@withContext null
        DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun decodeSampledStream(uri: Uri, targetSize: Int = 512): Bitmap? {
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

    private fun decodeSampledBytes(bytes: ByteArray, targetSize: Int = 512): Bitmap? {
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
                decodeSampledStream(Uri.parse(artUri))
            }.getOrNull()
            if (fromArtUri != null) return fromArtUri
        }

        if (data.contentUri.isNotBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fromThumb = runCatching {
                context.contentResolver.loadThumbnail(
                    Uri.parse(data.contentUri),
                    Size(512, 512),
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
                    decodeSampledBytes(bytes)
                }
            }.getOrNull()
            runCatching { retriever.release() }
            if (embedded != null) return embedded
        }

        return null
    }

    class Factory(private val context: Context) : Fetcher.Factory<SongArtKey> {
        override fun create(data: SongArtKey, options: Options, imageLoader: ImageLoader): Fetcher {
            return SongArtFetcher(context, data)
        }
    }
}

object PresyArtworkLoader {
    fun createImageLoader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return ImageLoader.Builder(appContext)
            .components {
                add(SongArtKeyer())
                add(SongArtFetcher.Factory(appContext))
            }
            .crossfade(true)
            .build()
    }
}
