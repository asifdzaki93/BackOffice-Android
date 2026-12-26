package com.example.data

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.api.ExcelSavedFile
import com.example.data.api.ExcelSelectedImportFile
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Helper penyimpanan dokumen Excel yang patuh kebijakan izin modern Android:
 * - Memilih file impor melalui SAF OpenDocument (zero storage permission)
 * - Menyimpan ekspor/template ke Downloads via MediaStore.Downloads (API 29+)
 *   dengan fallback direktori eksternal khusus aplikasi (API 24-28)
 * - Membagikan & membuka file secara aman melalui FileProvider (`reports/`)
 */
object ExcelFileHelper {

    fun reportsCacheDir(context: Context): File =
        File(context.cacheDir, "reports").apply { mkdirs() }

    fun importCacheDir(context: Context): File =
        File(context.cacheDir, "excel_imports").apply { mkdirs() }

    /**
     * Menyimpan file cache sementara ke Downloads (API 29+ via MediaStore.Downloads)
     * dan tetap menjaga salinan di `cacheDir/reports/` untuk tombol Buka / Share.
     */
    suspend fun saveToDownloadsAndBuildMeta(
        context: Context,
        kind: ExcelTransferKind,
        cacheFile: File,
        fileName: String,
        mimeType: String
    ): ExcelSavedFile = withContext(Dispatchers.IO) {
        val safeName = ExcelTransferRules.sanitizeFileName(fileName)
        val sizeBytes = cacheFile.length()
        val timeLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date())

        var downloadsUriString: String? = null
        var locationLabel = "Cache aplikasi (siap dibagikan)"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SIMPOS")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            cacheFile.inputStream().use { input -> input.copyTo(out) }
                        } ?: error("OutputStream Downloads null.")
                        val doneValues = ContentValues().apply {
                            put(MediaStore.Downloads.IS_PENDING, 0)
                        }
                        resolver.update(uri, doneValues, null, null)
                        downloadsUriString = uri.toString()
                        locationLabel = "Downloads/SIMPOS/$safeName"
                    } catch (e: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw e
                    }
                }
            }
        } else {
            runCatching {
                val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                if (extDir != null) {
                    val destDir = File(extDir, "SIMPOS").apply { mkdirs() }
                    val dest = File(destDir, safeName)
                    cacheFile.copyTo(dest, overwrite = true)
                    locationLabel = "Dokumen Aplikasi/$safeName"
                }
            }
        }

        ExcelSavedFile(
            kind = kind,
            fileName = safeName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            savedLocationLabel = locationLabel,
            downloadsUriString = downloadsUriString,
            shareFilePath = cacheFile.absolutePath,
            timestampLabel = timeLabel
        )
    }

    /**
     * Menyalin URI dokumen dari SAF OpenDocument ke cache sementara dengan validasi
     * ekstensi (.xlsx/.xls) serta batas ukuran maksimal 50 MB secara streaming.
     */
    suspend fun copySelectedImportFile(
        context: Context,
        sourceUri: Uri
    ): Result<ExcelSelectedImportFile> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = ""
            var reportedSize = -1L

            resolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx).orEmpty()
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

            if (displayName.isBlank()) {
                val lastSeg = sourceUri.lastPathSegment.orEmpty().substringAfterLast('/')
                displayName = lastSeg.ifBlank { "Import_Master.xlsx" }
            }

            val ext = ExcelTransferRules.fileExtension(displayName)
            if (ext !in ExcelTransferRules.SUPPORTED_EXTENSIONS) {
                return@withContext Result.failure(
                    IllegalArgumentException("Format file tidak didukung. Pilih file Excel ber-ekstensi .xlsx atau .xls.")
                )
            }
            if (reportedSize > ExcelTransferRules.MAX_FILE_SIZE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Ukuran file melebihi batas maksimal 50 MB (${ExcelTransferRules.formatByteSize(reportedSize)})."
                    )
                )
            }

            // Bersihkan file cache impor lama sebelum membuat salinan baru
            clearImportCache(context)
            val safeName = ExcelTransferRules.sanitizeFileName(displayName)
            val destFile = File(importCacheDir(context), "${System.currentTimeMillis()}_$safeName")

            var totalBytes = 0L
            val input = resolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(IllegalArgumentException("File tidak dapat dibaca dari perangkat."))
            input.use { stream ->
                FileOutputStream(destFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > ExcelTransferRules.MAX_FILE_SIZE_BYTES) {
                            runCatching { destFile.delete() }
                            return@withContext Result.failure(
                                IllegalArgumentException("Ukuran file melebihi batas maksimal 50 MB.")
                            )
                        }
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }

            val validationError = ExcelTransferRules.validateImportFile(safeName, totalBytes)
            if (validationError != null) {
                runCatching { destFile.delete() }
                return@withContext Result.failure(IllegalArgumentException(validationError))
            }

            Result.success(
                ExcelSelectedImportFile(
                    sourceUriString = sourceUri.toString(),
                    cacheFilePath = destFile.absolutePath,
                    fileName = safeName,
                    extension = ext,
                    sizeBytes = totalBytes
                )
            )
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(
                IllegalStateException(
                    "Gagal menyiapkan file Excel: ${e.localizedMessage ?: "kesalahan tidak dikenal"}"
                )
            )
        }
    }

    fun clearImportCache(context: Context) {
        runCatching {
            val dir = importCacheDir(context)
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun openSavedExcel(context: Context, saved: ExcelSavedFile): Result<Unit> {
        return runCatching {
            val file = File(saved.shareFilePath)
            val uri = when {
                file.exists() -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                !saved.downloadsUriString.isNullOrBlank() -> Uri.parse(saved.downloadsUriString)
                else -> error("File tidak ditemukan. Silakan unduh ulang.")
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, saved.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.recoverCatching { err ->
            if (err is ActivityNotFoundException) {
                throw IllegalStateException("Belum ada aplikasi pembuka Excel di perangkat. Gunakan tombol Share untuk membuka lewat aplikasi lain.")
            }
            throw err
        }
    }

    fun shareSavedExcel(context: Context, saved: ExcelSavedFile): Result<Unit> {
        return runCatching {
            val file = File(saved.shareFilePath)
            val uri = when {
                file.exists() -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                !saved.downloadsUriString.isNullOrBlank() -> Uri.parse(saved.downloadsUriString)
                else -> error("File tidak ditemukan. Silakan unduh ulang.")
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = saved.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, saved.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "Bagikan ${saved.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
