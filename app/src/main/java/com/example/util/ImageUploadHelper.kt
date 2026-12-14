package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.example.model.ContentSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class ImagePreset(
    val maxWidth: Int,
    val maxHeight: Int,
    val maxRawBytes: Int
) {
    POSTER(maxWidth = 360, maxHeight = 540, maxRawBytes = 36 * 1024),
    BANNER(maxWidth = 800, maxHeight = 450, maxRawBytes = 58 * 1024),
    THUMBNAIL(maxWidth = 480, maxHeight = 270, maxRawBytes = 32 * 1024)
}

object ImageUploadHelper {

    fun toCoilModelData(source: String): Any {
        val clean = source.trim()
        if (!ContentSanitizer.isDataImageUri(clean)) return clean
        return decodeDataUriBytes(clean) ?: clean
    }

    fun decodeDataUriBytes(source: String): ByteArray? {
        val clean = source.trim()
        if (!ContentSanitizer.isDataImageUri(clean)) return null
        val commaIdx = clean.indexOf(',')
        if (commaIdx < 0 || commaIdx >= clean.lastIndex) return null
        val payload = clean.substring(commaIdx + 1).trim()
        if (payload.isEmpty()) return null
        return runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull()
    }

    fun estimateDataUriKb(dataUri: String): Int {
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx < 0 || commaIdx >= dataUri.lastIndex) return 0
        val payloadLen = dataUri.length - commaIdx - 1
        val approxBytes = (payloadLen * 3L) / 4L
        return (approxBytes / 1024L).toInt().coerceAtLeast(1)
    }

    suspend fun processImageUriToDataUri(
        context: Context,
        uri: Uri,
        preset: ImagePreset
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver

            val exifOrientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: throw IllegalStateException("Unable to open image")

            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) {
                throw IllegalStateException("Unsupported image dimensions")
            }

            val sampleSize = computeInSampleSize(srcW, srcH, preset.maxWidth, preset.maxHeight)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("Failed to decode selected image")

            val oriented = applyExifOrientation(decoded, exifOrientation)
            if (oriented !== decoded) {
                decoded.recycle()
            }

            var current = scaleDownToFit(oriented, preset.maxWidth, preset.maxHeight)
            if (current !== oriented) {
                oriented.recycle()
            }

            try {
                val encodedBytes = compressBitmapAdaptive(current, preset.maxRawBytes)
                val b64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
                "data:image/webp;base64,$b64"
            } finally {
                if (!current.isRecycled) {
                    current.recycle()
                }
            }
        }
    }

    fun compressBitmapAdaptive(bitmap: Bitmap, maxRawBytes: Int): ByteArray {
        val webpFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }

        val stream = ByteArrayOutputStream()
        var working = bitmap
        var ownsWorking = false
        val qualities = intArrayOf(84, 72, 60, 48, 36)

        try {
            for (q in qualities) {
                stream.reset()
                working.compress(webpFormat, q, stream)
                if (stream.size() <= maxRawBytes) {
                    return stream.toByteArray()
                }
            }

            for (attempt in 0 until 2) {
                val nextW = (working.width * 0.78f).roundToInt().coerceAtLeast(120)
                val nextH = (working.height * 0.78f).roundToInt().coerceAtLeast(120)
                val resized = Bitmap.createScaledBitmap(working, nextW, nextH, true)
                if (ownsWorking && !working.isRecycled) {
                    working.recycle()
                }
                working = resized
                ownsWorking = resized !== bitmap
                for (q in intArrayOf(58, 42, 30)) {
                    stream.reset()
                    working.compress(webpFormat, q, stream)
                    if (stream.size() <= maxRawBytes) {
                        return stream.toByteArray()
                    }
                }
            }
            return stream.toByteArray()
        } finally {
            if (ownsWorking && !working.isRecycled) {
                working.recycle()
            }
        }
    }

    internal fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    internal fun scaleDownToFit(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxWidth && h <= maxHeight) return bitmap
        val ratio = max(w.toFloat() / maxWidth.toFloat(), h.toFloat() / maxHeight.toFloat())
        val targetW = (w / ratio).roundToInt().coerceAtLeast(1)
        val targetH = (h / ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
