package com.example.gympulse.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

object ImageUtils {

    /**
     * Resizes/compresses the selected image URI to ~256x256 max dimension JPEG (target size < 150 KB)
     * and encodes as Base64 string. Executes on Dispatchers.IO.
     */
    suspend fun processAndEncodeImage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val inputStream: InputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null

            // First decode bounds only to calculate scale factor
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeStream(inputStream, null, options)
            inputStream.close()

            val targetSize = 256
            var sampleSize = 1
            var width = options.outWidth
            var height = options.outHeight

            while (width / 2 >= targetSize || height / 2 >= targetSize) {
                width /= 2
                height /= 2
                sampleSize *= 2
            }

            // Now decode full bitmap with calculated sampleSize
            val secondStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            val originalBitmap = BitmapFactory.decodeStream(secondStream, null, decodeOptions)
            secondStream.close()

            if (originalBitmap == null) return@withContext null

            // Precise scaling to ~256x256 square or maintaining aspect ratio within 256x256 box
            val scaledBitmap = if (originalBitmap.width > targetSize || originalBitmap.height > targetSize) {
                val aspectRatio = originalBitmap.width.toFloat() / originalBitmap.height.toFloat()
                val targetW = if (aspectRatio >= 1) targetSize else (targetSize * aspectRatio).toInt().coerceAtLeast(1)
                val targetH = if (aspectRatio <= 1) targetSize else (targetSize / aspectRatio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(originalBitmap, targetW, targetH, true)
            } else {
                originalBitmap
            }

            // Compress to JPEG with quality 80 (under 150 KB)
            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val byteArray = outputStream.toByteArray()

            Base64.encodeToString(byteArray, Base64.NO_WRAP)
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error processing image: ${e.message}", e)
            null
        }
    }

    private val bitmapCache = android.util.LruCache<String, Bitmap>(10)

    /**
     * Decodes a Base64 string to Android Bitmap off the main thread (Dispatchers.IO).
     * Uses memory LRU cache to avoid re-decoding on recomposition or screen revisit.
     */
    suspend fun decodeBase64ToBitmap(base64Str: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (base64Str.isNullOrBlank()) return@withContext null

        val cached = bitmapCache.get(base64Str)
        if (cached != null && !cached.isRecycled) {
            return@withContext cached
        }

        try {
            val decodedBytes = Base64.decode(base64Str, Base64.NO_WRAP)
            val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            if (bitmap != null) {
                bitmapCache.put(base64Str, bitmap)
            }
            bitmap
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error decoding Base64 bitmap: ${e.message}")
            null
        }
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }
}
