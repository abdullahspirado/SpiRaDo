package com.example.ui.theme.hoda

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.annotation.FontRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "HodaSafeResources"

/**
 * Runtime-safe font and drawable helpers that verify resources actually decode before passing
 * them to Jetpack Compose or RemoteViews, falling back gracefully instead of crashing the app.
 */
object HodaSafeResources {
    private val fontValidityCache = ConcurrentHashMap<Int, Boolean>()

    // Shared in-memory cache of downsampled UI bitmaps (~6 MB max) to avoid repeatedly decoding
    // large 1024x1024 PNGs (e.g. goals_3d) on the main thread during startup.
    private val bitmapCache = object : LruCache<String, Bitmap>(6 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Checks whether [resId] exists and can actually be parsed into a valid [android.graphics.Typeface].
     */
    fun isFontLoadable(context: Context, @FontRes resId: Int): Boolean {
        if (resId == 0) return false
        fontValidityCache[resId]?.let { return it }
        val ok = runCatching {
            val typeName = context.resources.getResourceTypeName(resId)
            if (typeName != "font") return@runCatching false
            ResourcesCompat.getFont(context, resId) != null
        }.onFailure { err ->
            Log.w(TAG, "Font resource $resId could not be loaded; using system fallback", err)
        }.getOrDefault(false)
        fontValidityCache[resId] = ok
        return ok
    }

    /**
     * Safely returns a [FontFamily] for [resId] only if the underlying font file exists and decodes,
     * otherwise returns [fallback].
     */
    fun resolveSafeFontFamily(
        context: Context,
        @FontRes resId: Int,
        weights: List<FontWeight>,
        fallback: FontFamily = FontFamily.Default,
    ): FontFamily {
        if (!isFontLoadable(context, resId)) return fallback
        return runCatching {
            FontFamily(weights.map { weight -> Font(resId, weight) })
        }.onFailure { err ->
            Log.w(TAG, "FontFamily creation failed for $resId; using fallback", err)
        }.getOrDefault(fallback)
    }

    /**
     * Verifies whether [resId] resolves to a valid drawable resource ID.
     */
    fun isDrawableAvailable(context: Context, @DrawableRes resId: Int?): Boolean {
        if (resId == null || resId == 0) return false
        return runCatching {
            context.resources.getResourceTypeName(resId) == "drawable" ||
                context.resources.getResourceTypeName(resId) == "mipmap"
        }.getOrDefault(false)
    }

    /**
     * Decodes a drawable resource safely with downsampling so neither UI startup nor notification
     * RemoteViews ever hit OOM or Binder TransactionTooLargeException. Returns null if missing or corrupt.
     */
    fun decodeSafeSampledBitmap(
        context: Context,
        @DrawableRes resId: Int?,
        maxDimensionPx: Int = 512,
    ): Bitmap? {
        if (!isDrawableAvailable(context, resId) || resId == null) return null
        val safeMax = maxDimensionPx.coerceAtLeast(32)
        val cacheKey = "${resId}_$safeMax"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@runCatching null
            }
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > safeMax * 2 ||
                (bounds.outHeight / sampleSize) > safeMax * 2
            ) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, decodeOptions)
                ?: return@runCatching null

            val finalBitmap = if (decoded.width > safeMax || decoded.height > safeMax) {
                val scale = minOf(
                    safeMax.toFloat() / decoded.width.toFloat(),
                    safeMax.toFloat() / decoded.height.toFloat(),
                )
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also { scaled ->
                    if (scaled !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            bitmapCache.put(cacheKey, finalBitmap)
            finalBitmap
        }.onFailure { err ->
            Log.w(TAG, "Drawable $resId failed to decode safely; returning null", err)
        }.getOrNull()
    }
}

/**
 * Returns a [Painter] for [resId] safely:
 * - Returns `null` if [resId] is null, 0, missing, or fails to decode (never crashes).
 * - Downsamples large raster drawables (PNG/JPEG) to [maxDimensionPx] and reuses cached bitmaps.
 * - Falls back to [painterResource] for XML/vector drawables.
 */
@Composable
fun rememberSafePainter(
    @DrawableRes resId: Int?,
    maxDimensionPx: Int = 512,
): Painter? {
    val context = LocalContext.current
    if (resId == null || resId == 0) return null

    val exists = remember(context, resId) {
        HodaSafeResources.isDrawableAvailable(context, resId)
    }
    if (!exists) return null

    val bitmap = remember(context, resId, maxDimensionPx) {
        HodaSafeResources.decodeSafeSampledBitmap(
            context = context,
            resId = resId,
            maxDimensionPx = maxDimensionPx,
        )
    }
    return if (bitmap != null && !bitmap.isRecycled) {
        remember(bitmap) { BitmapPainter(bitmap.asImageBitmap()) }
    } else {
        // Fallback for XML/vector drawables that BitmapFactory cannot decode directly
        val isXmlDrawable = remember(context, resId) {
            runCatching {
                val resName = context.resources.getResourceName(resId)
                resName.isNotBlank() && ResourcesCompat.getDrawable(context.resources, resId, context.theme) != null
            }.getOrDefault(false)
        }
        if (isXmlDrawable) painterResource(id = resId) else null
    }
}

/**
 * Renders a drawable image when it safely resolves; renders nothing (keeping the slot empty)
 * when the asset is missing or unreadable.
 */
@Composable
fun SafeDrawableImage(
    @DrawableRes resId: Int?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    maxDimensionPx: Int = 512,
) {
    val painter = rememberSafePainter(resId = resId, maxDimensionPx = maxDimensionPx) ?: return
    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
    )
}
