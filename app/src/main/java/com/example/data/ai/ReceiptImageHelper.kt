package com.example.data.ai

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Helper kompresi gambar struk pembelian menjadi Base64 JPEG ringan
 * sebelum dikirim ke SumoPod /v1/chat/completions (`image_url`).
 */
object ReceiptImageHelper {
    const val MAX_RECEIPT_PAGES = 5
    private const val MAX_NORMAL_DIMENSION_PX = 1280
    private const val MAX_TALL_DIMENSION_PX = 1800
    private const val MAX_TALL_WIDTH_PX = 1080
    private const val TALL_ASPECT_THRESHOLD = 1.8f
    private const val NORMAL_TARGET_MAX_BYTES = 380 * 1024
    private const val TALL_TARGET_MAX_BYTES = 480 * 1024

    fun createTempReceiptFile(context: Context): File {
        val dir = File(context.cacheDir, "receipt_captures").apply {
            if (!exists()) mkdirs()
        }
        return File(dir, "struk_${System.currentTimeMillis()}_${System.nanoTime() % 10_000}.jpg")
    }

    fun createTempCaptureUri(context: Context): Uri {
        val file = createTempReceiptFile(context)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    internal fun computeAdaptiveTargetSize(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return width.coerceAtLeast(1) to height.coerceAtLeast(1)
        val isTall = height > width && (height.toFloat() / width.toFloat()) > TALL_ASPECT_THRESHOLD
        val scale = if (isTall) {
            minOf(
                1f,
                MAX_TALL_DIMENSION_PX.toFloat() / height.toFloat(),
                MAX_TALL_WIDTH_PX.toFloat() / width.toFloat()
            )
        } else {
            val largest = max(width, height)
            if (largest > MAX_NORMAL_DIMENSION_PX) MAX_NORMAL_DIMENSION_PX.toFloat() / largest.toFloat() else 1f
        }
        return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
    }

    internal fun targetMaxBytesFor(width: Int, height: Int): Int {
        val isTall = width > 0 && height > width && (height.toFloat() / width.toFloat()) > TALL_ASPECT_THRESHOLD
        return if (isTall) TALL_TARGET_MAX_BYTES else NORMAL_TARGET_MAX_BYTES
    }

    suspend fun compressUriToBase64Jpeg(
        context: Context,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(context, uri)
            val targetMaxBytes = targetMaxBytesFor(bitmap.width, bitmap.height)
            val bytes = try {
                ByteArrayOutputStream().use { out ->
                    var quality = 82
                    var data: ByteArray
                    do {
                        out.reset()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        data = out.toByteArray()
                        quality -= 10
                    } while (data.size > targetMaxBytes && quality >= 48)
                    data
                }
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }

            if (bytes.isEmpty()) {
                error("Hasil kompresi gambar struk kosong.")
            }
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap {
        val isFileScheme = uri.scheme.equals(ContentResolver.SCHEME_FILE, ignoreCase = true)
        if (isFileScheme) {
            val localPath = uri.path.orEmpty()
            val localFile = if (localPath.isNotBlank()) File(localPath) else null
            if (localFile == null || !localFile.exists() || localFile.length() <= 0L) {
                error("Berkas foto struk tidak ditemukan atau kosong.")
            }
            tryImageDecoderFromFile(localFile)?.let { return scaleDownIfNeeded(it) }
            return decodeViaBitmapFactoryFromFile(localFile)
        }

        // API 28+: ImageDecoder langsung menangani HEIC/PNG/WebP/JPEG & orientasi EXIF dari URI
        tryImageDecoderFromUri(context.contentResolver, uri)?.let { decoded ->
            return scaleDownIfNeeded(decoded)
        }

        // Fallback: salin stream URI (openInputStream / openAssetFileDescriptor) ke berkas cache sementara
        val tempCopy = copyUriToTempFile(context, uri)
        return try {
            tryImageDecoderFromFile(tempCopy)?.let { return scaleDownIfNeeded(it) }
            decodeViaBitmapFactoryFromFile(tempCopy)
        } finally {
            runCatching { tempCopy.delete() }
        }
    }

    private fun tryImageDecoderFromFile(file: File): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            val source = ImageDecoder.createSource(file)
            decodeWithImageDecoder(source)
        }.getOrNull()
    }

    private fun tryImageDecoderFromUri(resolver: ContentResolver, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            val source = ImageDecoder.createSource(resolver, uri)
            decodeWithImageDecoder(source)
        }.getOrNull()
    }

    private fun decodeWithImageDecoder(source: ImageDecoder.Source): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val (targetW, targetH) = computeAdaptiveTargetSize(w, h)
            if (targetW < w || targetH < h) {
                decoder.setTargetSize(targetW, targetH)
            }
        }
        return if (bitmap.width > 0 && bitmap.height > 0) bitmap else null
    }

    private fun copyUriToTempFile(context: Context, uri: Uri): File {
        val resolver = context.contentResolver
        val tempFile = createTempReceiptFile(context)
        val inputStream: InputStream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: runCatching { resolver.openAssetFileDescriptor(uri, "r")?.createInputStream() }.getOrNull()
            ?: error("Gagal membaca berkas gambar struk.")

        inputStream.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        if (!tempFile.exists() || tempFile.length() <= 0L) {
            runCatching { tempFile.delete() }
            error("Berkas gambar struk kosong atau tidak dapat dibaca.")
        }
        return tempFile
    }

    private fun decodeViaBitmapFactoryFromFile(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("Format gambar struk tidak dikenali.")
        }

        val maxDim = if (bounds.outHeight > bounds.outWidth &&
            bounds.outHeight.toFloat() / bounds.outWidth.toFloat() > TALL_ASPECT_THRESHOLD
        ) {
            MAX_TALL_DIMENSION_PX
        } else {
            MAX_NORMAL_DIMENSION_PX
        }
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            ?: error("Gagal mendecode gambar struk.")

        val exifRotation = readExifRotationDegrees(file)
        val rotated = if (exifRotation != 0f) {
            val matrix = Matrix().apply { postRotate(exifRotation) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val scaled = scaleDownIfNeeded(rotated)
        if (scaled != rotated) rotated.recycle()
        return scaled
    }

    private fun readExifRotationDegrees(file: File): Float = runCatching {
        when (
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var halfW = width
        var halfH = height
        while (max(halfW, halfH) > maxDim * 2) {
            inSampleSize *= 2
            halfW /= 2
            halfH /= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val (targetW, targetH) = computeAdaptiveTargetSize(bitmap.width, bitmap.height)
        if (targetW >= bitmap.width && targetH >= bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
