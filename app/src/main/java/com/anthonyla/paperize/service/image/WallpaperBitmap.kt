package com.anthonyla.paperize.service.image

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.HardwareRenderer
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.net.Uri
import android.util.Log
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.anthonyla.paperize.core.ScalingType
import com.anthonyla.paperize.domain.model.WallpaperEffects
import kotlin.math.hypot

private const val TAG = "WallpaperBitmap"
const val MAX_BLUR_RADIUS = 200.0f

private const val BACKDROP_MAX_SIZE = 32
private const val BACKDROP_BLUR_PERCENT = 100

private const val HIGHLIGHT_DARK_WASH_STRENGTH = 0.75f

private const val VIGNETTE_DIVISOR = 150f
private const val VIGNETTE_MIN_RADIUS = 1f
private const val VIGNETTE_INNER_ALPHA = 0.1f
private const val VIGNETTE_OUTER_ALPHA = 0.8f
private val VIGNETTE_GRADIENT_POSITIONS = floatArrayOf(0f, 0.7f, 1f)

fun retrieveBitmap(
    context: Context,
    wallpaperUri: Uri,
    width: Int,
    height: Int,
    scaling: ScalingType,
    preserveSourceOverflow: Boolean,
    blurFitBackground: Boolean
): Bitmap? {
    val bitmap = decodeBitmap(context.contentResolver, wallpaperUri, width, height, scaling) { decodedWidth, decodedHeight ->
        if (scaling == ScalingType.FILL && !preserveSourceOverflow &&
            (decodedWidth > width || decodedHeight > height)
        ) {
            val cropX = (decodedWidth - width) / 2
            val cropY = (decodedHeight - height) / 2
            crop = Rect(cropX, cropY, cropX + width, cropY + height)
        }
        isMutableRequired = true
    }

    // Exact canvas, or the launcher rescales FIT and NONE
    if (bitmap == null || scaling == ScalingType.FILL || scaling == ScalingType.STRETCH) return bitmap
    return centerOnCanvas(bitmap, width, height, blurredBackdrop = scaling == ScalingType.FIT && blurFitBackground)
}

/** EXIF orientation already applied by ImageDecoder. */
internal fun decodeBitmap(
    contentResolver: ContentResolver,
    uri: Uri,
    targetWidth: Int,
    targetHeight: Int,
    scaling: ScalingType,
    configure: ImageDecoder.(decodedWidth: Int, decodedHeight: Int) -> Unit = { _, _ -> }
): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
        val (width, height) = calculateDecodeSize(info.size.width, info.size.height, targetWidth, targetHeight, scaling)
        decoder.setTargetSize(width, height)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setOnPartialImageListener { true }
        decoder.configure(width, height)
    }
} catch (e: Exception) {
    Log.w(TAG, "Could not decode $uri", e)
    null
} catch (e: OutOfMemoryError) {
    Log.e(TAG, "OOM decoding $uri", e)
    null
}

private fun centerOnCanvas(source: Bitmap, canvasW: Int, canvasH: Int, blurredBackdrop: Boolean): Bitmap {
    if (source.width == canvasW && source.height == canvasH) return source
    fun centered(width: Float, height: Float) =
        RectF((canvasW - width) / 2f, (canvasH - height) / 2f, (canvasW + width) / 2f, (canvasH + height) / 2f)
    val result = createBitmap(canvasW 

