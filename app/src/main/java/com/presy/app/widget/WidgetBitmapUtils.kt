package com.presy.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import android.view.WindowManager
import androidx.annotation.DrawableRes
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Computes Android 17+ RemoteViews bitmap memory cap (~6 * width * height bytes)
 * and downsamples widget artwork in two stages using RGB_565.
 */
fun calculateWidgetMemoryCapBytes(context: Context): Long {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = runCatching {
            context.getSystemService(WindowManager::class.java)?.currentWindowMetrics?.bounds
        }.getOrNull()
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            return 6L * bounds.width().toLong() * bounds.height().toLong()
        }
    }
    val dm = context.resources.displayMetrics
    return 6L * dm.widthPixels.toLong() * dm.heightPixels.toLong()
}

private fun computeSampleSize(
    context: Context,
    outWidth: Int,
    outHeight: Int,
    outConfig: Bitmap.Config?,
    distinctImageCount: Int,
    maxWidthDp: Int,
    maxHeightDp: Int,
    requestedConfig: Bitmap.Config
): Int {
    if (outWidth <= 0 || outHeight <= 0) return 1
    val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
    val targetWidthPx = max(1, (maxWidthDp * density).toInt())
    val targetHeightPx = max(1, (maxHeightDp * density).toInt())
    val requestedBytesPerPixel = when (requestedConfig) {
        Bitmap.Config.ALPHA_8 -> 1L
        Bitmap.Config.RGB_565 -> 2L
        else -> 4L
    }
    val bytesPerPixel = if (outConfig != null && outConfig != requestedConfig) 4L else requestedBytesPerPixel
    val perImageCapBytes = max(32_768L, calculateWidgetMemoryCapBytes(context) / max(1, distinctImageCount))

    var sampleSize = 1
    while (
        (outWidth / (sampleSize * 2) >= targetWidthPx &&
            outHeight / (sampleSize * 2) >= targetHeightPx) ||
        (outWidth / sampleSize > targetWidthPx * 2) ||
        (outHeight / sampleSize > targetHeightPx * 2)
    ) {
        sampleSize *= 2
    }
    while ((max(1, outWidth / sampleSize).toLong() * max(1, outHeight / sampleSize).toLong() * bytesPerPixel) > perImageCapBytes) {
        sampleSize *= 2
    }
    return sampleSize
}

fun decodeDownsampledWidgetBitmap(
    context: Context,
    sourceFile: File,
    distinctImageCount: Int = 1,
    maxWidthDp: Int = 96,
    maxHeightDp: Int = 96,
    config: Bitmap.Config = Bitmap.Config.RGB_565
): Bitmap? {
    if (!sourceFile.exists() || !sourceFile.isFile) return null
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inPreferredConfig = config
    }
    BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val sampleSize = computeSampleSize(
        context = context,
        outWidth = bounds.outWidth,
        outHeight = bounds.outHeight,
        outConfig = bounds.outConfig,
        distinctImageCount = distinctImageCount,
        maxWidthDp = maxWidthDp,
        maxHeightDp = maxHeightDp,
        requestedConfig = config
    )
    return BitmapFactory.decodeFile(
        sourceFile.absolutePath,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = config
        }
    )
}

fun decodeDownsampledWidgetBitmapFromBytes(
    context: Context,
    bytes: ByteArray,
    distinctImageCount: Int = 1,
    maxWidthDp: Int = 96,
    maxHeightDp: Int = 96,
    config: Bitmap.Config = Bitmap.Config.RGB_565
): Bitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inPreferredConfig = config
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val sampleSize = computeSampleSize(
        context = context,
        outWidth = bounds.outWidth,
        outHeight = bounds.outHeight,
        outConfig = bounds.outConfig,
        distinctImageCount = distinctImageCount,
        maxWidthDp = maxWidthDp,
        maxHeightDp = maxHeightDp,
        requestedConfig = config
    )
    return BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = config
        }
    )
}

fun decodeDownsampledWidgetBitmapFromUri(
    context: Context,
    uri: Uri,
    distinctImageCount: Int = 1,
    maxWidthDp: Int = 96,
    maxHeightDp: Int = 96,
    config: Bitmap.Config = Bitmap.Config.RGB_565
): Bitmap? {
    if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
        val path = uri.path ?: return null
        return decodeDownsampledWidgetBitmap(
            context = context,
            sourceFile = File(path),
            distinctImageCount = distinctImageCount,
            maxWidthDp = maxWidthDp,
            maxHeightDp = maxHeightDp,
            config = config
        )
    }
    return runCatching {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            inPreferredConfig = config
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sampleSize = computeSampleSize(
            context = context,
            outWidth = bounds.outWidth,
            outHeight = bounds.outHeight,
            outConfig = bounds.outConfig,
            distinctImageCount = distinctImageCount,
            maxWidthDp = maxWidthDp,
            maxHeightDp = maxHeightDp,
            requestedConfig = config
        )
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = config
                }
            )
        }
    }.getOrNull()
}

fun decodeDownsampledWidgetBitmapFromResource(
    context: Context,
    @DrawableRes resId: Int,
    distinctImageCount: Int = 1,
    maxWidthDp: Int = 80,
    maxHeightDp: Int = 80,
    config: Bitmap.Config = Bitmap.Config.RGB_565
): Bitmap? {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inPreferredConfig = config
    }
    BitmapFactory.decodeResource(context.resources, resId, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val sampleSize = computeSampleSize(
        context = context,
        outWidth = bounds.outWidth,
        outHeight = bounds.outHeight,
        outConfig = bounds.outConfig,
        distinctImageCount = distinctImageCount,
        maxWidthDp = maxWidthDp,
        maxHeightDp = maxHeightDp,
        requestedConfig = config
    )
    return BitmapFactory.decodeResource(
        context.resources,
        resId,
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = config
        }
    )
}

private fun downscaleBitmapToWidgetBudget(
    context: Context,
    bitmap: Bitmap,
    distinctImageCount: Int,
    maxWidthDp: Int,
    maxHeightDp: Int
): Bitmap {
    val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
    val maxW = max(1, (maxWidthDp * density).toInt())
    val maxH = max(1, (maxHeightDp * density).toInt())
    val ratio = min(maxW.toFloat() / bitmap.width.coerceAtLeast(1), maxH.toFloat() / bitmap.height.coerceAtLeast(1))
    val scaled = if (ratio < 1f) {
        val w = max(1, (bitmap.width * ratio).toInt())
        val h = max(1, (bitmap.height * ratio).toInt())
        Bitmap.createScaledBitmap(bitmap, w, h, true)
    } else {
        bitmap
    }
    val perImageCap = max(32_768L, calculateWidgetMemoryCapBytes(context) / max(1, distinctImageCount))
    val bytes = scaled.allocationByteCount.toLong()
    if (bytes <= perImageCap) return scaled

    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
    return decodeDownsampledWidgetBitmapFromBytes(
        context = context,
        bytes = out.toByteArray(),
        distinctImageCount = distinctImageCount,
        maxWidthDp = maxWidthDp,
        maxHeightDp = maxHeightDp,
        config = Bitmap.Config.RGB_565
    ) ?: scaled
}

object WidgetBitmapCache {
    private val cache = LruCache<String, Bitmap>(10)

    fun get(key: String): Bitmap? = synchronized(cache) {
        val bmp = cache.get(key)
        if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            synchronized(cache) {
                cache.put(key, bitmap)
            }
        }
    }

    fun clear() {
        synchronized(cache) {
            cache.evictAll()
        }
    }
}

fun resolveAudioArtworkBitmap(
    context: Context,
    albumArtUri: String,
    contentUri: String,
    distinctImageCount: Int = 2,
    maxWidthDp: Int = 88,
    maxHeightDp: Int = 88
): Bitmap? {
    if (albumArtUri.isBlank() && contentUri.isBlank()) return null
    val key = "audio|$albumArtUri|$contentUri|${maxWidthDp}x$maxHeightDp"
    WidgetBitmapCache.get(key)?.let { return it }

    val isLegacyMediaStoreArt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        albumArtUri.startsWith("content://media/external/audio/albumart")
    if (albumArtUri.isNotBlank() && !isLegacyMediaStoreArt) {
        val parsed = runCatching { Uri.parse(albumArtUri) }.getOrNull()
        val bmp = if (parsed != null) {
            decodeDownsampledWidgetBitmapFromUri(
                context = context,
                uri = parsed,
                distinctImageCount = distinctImageCount,
                maxWidthDp = maxWidthDp,
                maxHeightDp = maxHeightDp,
                config = Bitmap.Config.RGB_565
            )
        } else null
        if (bmp != null) {
            WidgetBitmapCache.put(key, bmp)
            return bmp
        }
    }

    if (contentUri.isNotBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val px = max(64, (max(maxWidthDp, maxHeightDp) * density).toInt())
        val thumb = runCatching {
            context.contentResolver.loadThumbnail(Uri.parse(contentUri), Size(px, px), null)
        }.getOrNull()
        if (thumb != null) {
            val safe = downscaleBitmapToWidgetBudget(context, thumb, distinctImageCount, maxWidthDp, maxHeightDp)
            WidgetBitmapCache.put(key, safe)
            return safe
        }
    }

    if (contentUri.isNotBlank()) {
        val retriever = MediaMetadataRetriever()
        val embedded = runCatching {
            retriever.setDataSource(context, Uri.parse(contentUri))
            retriever.embeddedPicture?.let { bytes ->
                decodeDownsampledWidgetBitmapFromBytes(
                    context = context,
                    bytes = bytes,
                    distinctImageCount = distinctImageCount,
                    maxWidthDp = maxWidthDp,
                    maxHeightDp = maxHeightDp,
                    config = Bitmap.Config.RGB_565
                )
            }
        }.getOrNull()
        runCatching { retriever.release() }
        if (embedded != null) {
            WidgetBitmapCache.put(key, embedded)
            return embedded
        }
    }

    return null
}

fun resolveBookCoverBitmap(
    context: Context,
    coverModel: String,
    distinctImageCount: Int = 2,
    maxWidthDp: Int = 88,
    maxHeightDp: Int = 112
): Bitmap? {
    if (coverModel.isBlank()) return null
    val key = "book|$coverModel|${maxWidthDp}x$maxHeightDp"
    WidgetBitmapCache.get(key)?.let { return it }

    val bmp = if (coverModel.startsWith("content://") || coverModel.startsWith("file://")) {
        runCatching {
            decodeDownsampledWidgetBitmapFromUri(
                context = context,
                uri = Uri.parse(coverModel),
                distinctImageCount = distinctImageCount,
                maxWidthDp = maxWidthDp,
                maxHeightDp = maxHeightDp,
                config = Bitmap.Config.RGB_565
            )
        }.getOrNull()
    } else {
        decodeDownsampledWidgetBitmap(
            context = context,
            sourceFile = File(coverModel),
            distinctImageCount = distinctImageCount,
            maxWidthDp = maxWidthDp,
            maxHeightDp = maxHeightDp,
            config = Bitmap.Config.RGB_565
        )
    }

    if (bmp != null) {
        WidgetBitmapCache.put(key, bmp)
    }
    return bmp
}
