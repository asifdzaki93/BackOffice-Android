package com.example.data.api

import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExcelTransferKind(val label: String) {
    EXPORT("Ekspor"),
    TEMPLATE("Template")
}

data class ExcelSheetMetadata(
    val name: String,
    val tableName: String,
    val dependencyOrder: Int,
    val columns: List<String>
)

data class ExcelMetadataResponse(
    val supportedFormats: List<String> = listOf("xlsx", "xls"),
    val sheets: List<ExcelSheetMetadata> = emptyList()
)

data class ExcelImportIssue(
    val rowNumber: Int,
    val code: String,
    val severity: String,
    val message: String
) {
    val isError: Boolean
        get() = severity.equals("error", ignoreCase = true) ||
            severity.equals("err", ignoreCase = true) ||
            severity.equals("fatal", ignoreCase = true)
}

data class ExcelImportSheetResult(
    val sheetName: String,
    val totalRows: Int,
    val inserted: Int,
    val updated: Int,
    val skipped: Int,
    val errors: Int,
    val issues: List<ExcelImportIssue>
)

data class ExcelImportResult(
    val dryRun: Boolean,
    val fileName: String,
    val format: String,
    val updateExisting: Boolean,
    val updateStock: Boolean,
    val totalRows: Int,
    val totalInserted: Int,
    val totalUpdated: Int,
    val totalSkipped: Int,
    val totalErrors: Int,
    val sheets: List<ExcelImportSheetResult>
)

data class ExcelSavedFile(
    val kind: ExcelTransferKind,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val savedLocationLabel: String,
    val downloadsUriString: String?,
    val shareFilePath: String,
    val timestampLabel: String
)

data class ExcelSelectedImportFile(
    val sourceUriString: String,
    val cacheFilePath: String,
    val fileName: String,
    val extension: String,
    val sizeBytes: Long
)

object ExcelTransferRules {
    const val MAX_FILE_SIZE_BYTES: Long = 50L * 1024L * 1024L
    const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val XLS_MIME = "application/vnd.ms-excel"
    val SUPPORTED_EXTENSIONS: Set<String> = setOf("xlsx", "xls")

    val DEFAULT_SHEETS: List<ExcelSheetMetadata> = listOf(
        ExcelSheetMetadata("Divisi", "DIVISI", 1, emptyList()),
        ExcelSheetMetadata("Satuan", "SATUAN", 2, emptyList()),
        ExcelSheetMetadata("Kelompok", "KELOMPOK", 3, emptyList()),
        ExcelSheetMetadata("Pemasok", "PEMASOK", 4, emptyList()),
        ExcelSheetMetadata("Karyawan", "KARYAWAN", 5, emptyList()),
        ExcelSheetMetadata("Pelanggan", "PELANGGAN", 6, emptyList()),
        ExcelSheetMetadata("Barang", "BARANG", 7, emptyList()),
        ExcelSheetMetadata("Konversi", "KONVERSI", 8, emptyList())
    )

    fun mimeTypeForFormat(format: String): String =
        if (format.trim().lowercase(Locale.ROOT).removePrefix(".") == "xls") XLS_MIME else XLSX_MIME

    fun normalizeFormat(format: String): String =
        if (format.trim().lowercase(Locale.ROOT).removePrefix(".") == "xls") "xls" else "xlsx"

    fun fileExtension(fileName: String): String {
        val clean = fileName.trim().substringAfterLast('/')
        val dot = clean.lastIndexOf('.')
        return if (dot >= 0 && dot < clean.lastIndex) {
            clean.substring(dot + 1).lowercase(Locale.ROOT)
        } else {
            ""
        }
    }

    /**
     * Memvalidasi ekstensi dan ukuran file impor secara lokal sebelum upload multipart.
     * Mengembalikan pesan error berbahasa Indonesia atau null jika valid.
     */
    fun validateImportFile(fileName: String, sizeBytes: Long): String? {
        val ext = fileExtension(fileName)
        if (ext !in SUPPORTED_EXTENSIONS) {
            return "Format file tidak didukung. Pilih file Excel ber-ekstensi .xlsx atau .xls."
        }
        if (sizeBytes <= 0L) {
            return "File Excel kosong atau tidak dapat dibaca."
        }
        if (sizeBytes > MAX_FILE_SIZE_BYTES) {
            return "Ukuran file melebihi batas maksimal 50 MB (${formatByteSize(sizeBytes)})."
        }
        return null
    }

    /**
     * Aturan blokir ketat: impor permanen (dryRun=false) hanya diizinkan
     * jika pratinjau dry-run tersedia, memiliki baris data, dan seluruh error = 0.
     */
    fun canCommitImport(preview: ExcelImportResult?, isBusy: Boolean): Boolean {
        if (isBusy || preview == null) return false
        return preview.dryRun && preview.totalErrors == 0 && preview.totalRows > 0
    }

    fun buildSheetsQueryParam(selectedSheets: Set<String>, allSheetNames: List<String>): String {
        if (selectedSheets.isEmpty()) return ""
        val valid = allSheetNames.filter { it in selectedSheets }
        return if (valid.isEmpty() || valid.size == allSheetNames.size) {
            "all"
        } else {
            valid.joinToString(",")
        }
    }

    /**
     * Mengekstrak nama file dari header HTTP Content-Disposition (mendukung RFC 5987 filename*).
     */
    fun parseContentDispositionFileName(header: String?, fallbackName: String): String {
        if (header.isNullOrBlank()) return sanitizeFileName(fallbackName)

        // Prioritaskan filename*=UTF-8''...
        val rfc5987 = Regex("""filename\*\s*=\s*(?:[A-Za-z0-9_-]+''|)([^;]+)""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.getOrNull(1)?.trim()?.trim('"')
        if (!rfc5987.isNullOrBlank()) {
            val decoded = runCatching { URLDecoder.decode(rfc5987, "UTF-8") }.getOrDefault(rfc5987)
            val safe = sanitizeFileName(decoded)
            if (safe.isNotBlank()) return safe
        }

        val standard = Regex("""filename\s*=\s*"([^"]+)"|filename\s*=\s*([^;]+)""", RegexOption.IGNORE_CASE)
            .find(header)
        val rawName = standard?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: standard?.groupValues?.getOrNull(2)?.trim()?.trim('"')
        return if (!rawName.isNullOrBlank()) {
            sanitizeFileName(rawName).ifBlank { sanitizeFileName(fallbackName) }
        } else {
            sanitizeFileName(fallbackName)
        }
    }

    fun sanitizeFileName(raw: String): String {
        val base = raw.replace('\\', '/').substringAfterLast('/').trim()
        val cleaned = base.replace(Regex("""[<>:"/\\|?*\u0000-\u001F]"""), "_")
        return cleaned.trim('.').ifBlank { "SIMPOS_Master.xlsx" }
    }

    fun defaultExportFileName(kind: ExcelTransferKind, format: String, now: Date = Date()): String {
        val ext = normalizeFormat(format)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        return when (kind) {
            ExcelTransferKind.EXPORT -> "Export_Master_SIMPOS_${stamp}.$ext"
            ExcelTransferKind.TEMPLATE -> "Template_Master_SIMPOS_${stamp}.$ext"
        }
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun parseMetadata(rawJson: String): ExcelMetadataResponse {
        val node = FlexibleJson.extractObject(rawJson, "data", "result")
            ?: return ExcelMetadataResponse(sheets = DEFAULT_SHEETS)
        val formats = node.stringList("supportedFormats")
            .map { normalizeFormat(it) }
            .distinct()
            .ifEmpty { listOf("xlsx", "xls") }
        val sheets = node.array("sheets")
            .mapNotNull { s ->
                val name = s.str("name", "sheetName")
                if (name.isBlank()) return@mapNotNull null
                ExcelSheetMetadata(
                    name = name,
                    tableName = s.str("tableName", default = name.uppercase(Locale.ROOT)),
                    dependencyOrder = s.int("dependencyOrder", default = 99),
                    columns = s.stringList("columns")
                )
            }
            .sortedBy { it.dependencyOrder }
            .ifEmpty { DEFAULT_SHEETS }
        return ExcelMetadataResponse(supportedFormats = formats, sheets = sheets)
    }

    fun parseImportResult(rawJson: String): ExcelImportResult {
        val node = FlexibleJson.extractObject(rawJson, "data", "result")
            ?: throw IllegalArgumentException("Respons impor Excel tidak valid.")
        val sheetResults = node.array("sheets").map { s ->
            val issues = s.array("issues").map { i ->
                ExcelImportIssue(
                    rowNumber = i.int("rowNumber", "row", default = 0),
                    code = i.str("code", default = "-"),
                    severity = i.str("severity", "level", default = "error"),
                    message = i.str("message", "error", default = "-")
                )
            }
            ExcelImportSheetResult(
                sheetName = s.str("sheetName", "name", default = "-"),
                totalRows = s.int("totalRows", default = 0),
                inserted = s.int("inserted", default = 0),
                updated = s.int("updated", default = 0),
                skipped = s.int("skipped", default = 0),
                errors = s.int("errors", default = 0),
                issues = issues
            )
        }
        return ExcelImportResult(
            dryRun = node.bool("dryRun", default = true),
            fileName = node.str("fileName", default = "-"),
            format = normalizeFormat(node.str("format", default = "xlsx")),
            updateExisting = node.bool("updateExisting", default = true),
            updateStock = node.bool("updateStock", default = false),
            totalRows = node.int("totalRows", default = sheetResults.sumOf { it.totalRows }),
            totalInserted = node.int("totalInserted", default = sheetResults.sumOf { it.inserted }),
            totalUpdated = node.int("totalUpdated", default = sheetResults.sumOf { it.updated }),
            totalSkipped = node.int("totalSkipped", default = sheetResults.sumOf { it.skipped }),
            totalErrors = node.int("totalErrors", default = sheetResults.sumOf { it.errors }),
            sheets = sheetResults
        )
    }
}
