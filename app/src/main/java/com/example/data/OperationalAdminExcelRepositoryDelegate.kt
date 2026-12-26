package com.example.data

import com.example.data.api.AdminMenuEntry
import com.example.data.api.AdminUserRow
import com.example.data.api.ApiResult
import com.example.data.api.AuditLogRow
import com.example.data.api.BackupFileRow
import com.example.data.api.ExcelImportResult
import com.example.data.api.ExcelMetadataResponse
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import com.example.data.api.FlexibleJson
import com.example.data.api.ServerStoreSettings
import com.example.data.api.UserCreateUpdateRequest
import com.example.data.api.UserMenuPermissionItem
import com.example.data.api.safeJsonCall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal suspend fun OperationalRepository.fetchAdminUsersImpl(): ApiResult<List<AdminUserRow>> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getAdminUsers() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "users", "items", "data").map { n ->
                    AdminUserRow(
                        usrId = n.str("USR_ID", "usrId", "id"),
                        kodeKaryawan = n.str("KODE_KARYAWAN", "kodeKaryawan", default = ""),
                        namaKaryawan = n.str("NAMA_KARYAWAN", "namaKaryawan", "nama", default = "-"),
                        usrLevel = n.str("USR_LEVEL", "usrLevel", "level", default = "Kasir"),
                        isActive = n.bool("AKTIF", "aktif", default = true)
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

internal suspend fun OperationalRepository.saveAdminUserImpl(
    req: UserCreateUpdateRequest
): ApiResult<String> = safeJsonCall { apiClient.api.saveAdminUser(req) }

internal suspend fun OperationalRepository.deactivateAdminUserImpl(
    usrId: String
): ApiResult<String> = safeJsonCall { apiClient.api.deactivateAdminUser(usrId) }

internal suspend fun OperationalRepository.fetchAdminUserMenusImpl(
    usrId: String
): ApiResult<List<AdminMenuEntry>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall { apiClient.api.getAdminUserMenus(usrId) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "menus", "items", "data").map { n ->
                val id = n.str("ID_MENU", "idMenu", "kode", "id")
                AdminMenuEntry(
                    idMenu = id,
                    label = n.str("NAMA_MENU", "namaMenu", "caption", "label", default = id),
                    group = n.str("GRUP", "grup", "kategori", "parent", default = "Modul"),
                    enabled = n.bool("TAMPIL", "tampil", "aktif", default = false)
                )
            }.filter { it.idMenu.isNotBlank() }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.saveAdminUserMenusImpl(
    usrId: String,
    entries: List<AdminMenuEntry>
): ApiResult<String> = safeJsonCall {
    apiClient.api.saveAdminUserMenus(
        usrId,
        entries.map { UserMenuPermissionItem(idMenu = it.idMenu, tampil = if (it.enabled) 1 else 0) }
    )
}

internal suspend fun OperationalRepository.fetchStoreSettingsImpl(): ApiResult<ServerStoreSettings> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getAppSettings() }
        when (res) {
            is ApiResult.Success -> {
                val n = FlexibleJson.extractObject(res.data, "data", "settings", "result")
                val rawMap = buildMap<String, String> {
                    n?.raw?.let { obj ->
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            if (!obj.isNull(k)) {
                                put(k, obj.opt(k)?.toString()?.trim().orEmpty())
                            }
                        }
                    }
                }
                ApiResult.Success(
                    ServerStoreSettings(
                        namaPerusahaan = n?.str("NAMA_PERUSAHAAN", "namaPerusahaan", "storeName") ?: "",
                        alamat = n?.str("ALAMAT", "alamat") ?: "",
                        kota = n?.str("KOTA", "kota") ?: "",
                        telp = n?.str("TELP", "telp", "phone") ?: "",
                        fax = n?.str("FAX", "fax") ?: "",
                        email = n?.str("EMAIL", "email") ?: "",
                        website = n?.str("WEBSITE", "website", "web") ?: "",
                        npwp = n?.str("NPWP", "npwp") ?: "",
                        pemilik = n?.str("PEMILIK", "pemilik", "owner") ?: "",
                        headerStruk1 = n?.str("HEADER_STRUK1", "headerStruk1", "HEADER1", "header1") ?: "",
                        headerStruk2 = n?.str("HEADER_STRUK2", "headerStruk2", "HEADER2", "header2") ?: "",
                        headerStruk3 = n?.str("HEADER_STRUK3", "headerStruk3", "HEADER3", "header3") ?: "",
                        footerStruk1 = n?.str("FOOTER_STRUK1", "footerStruk1", "FOOTER1", "footer1") ?: "",
                        footerStruk2 = n?.str("FOOTER_STRUK2", "footerStruk2", "FOOTER2", "footer2") ?: "",
                        footerStruk3 = n?.str("FOOTER_STRUK3", "footerStruk3", "FOOTER3", "footer3") ?: "",
                        fieldNamaStruk = n?.str("FIELDNAMASTRUK", "fieldNamaStruk", "field_nama_struk", default = "NAMA_BARANG") ?: "NAMA_BARANG",
                        ukuranKertasStruk = n?.str("UKURAN_KERTAS", "ukuranKertasStruk", "paperWidth", default = "58") ?: "58",
                        cetakLogoStruk = n?.bool("CETAK_LOGO", "cetakLogoStruk", default = false) ?: false,
                        autoCetakStruk = n?.bool("AUTO_CETAK", "autoCetakStruk", default = false) ?: false,
                        gudangDefault = n?.str("GUDANG_DEFAULT", "gudangDefault", "KODE_GUDANG", default = "GD01") ?: "GD01",
                        pelangganDefault = n?.str("PELANGGAN_DEFAULT", "pelangganDefault", "KODE_PELANGGAN", default = "Tunai") ?: "Tunai",
                        pemasokDefault = n?.str("PEMASOK_DEFAULT", "pemasokDefault", "KODE_PEMASOK") ?: "",
                        cabangDefault = n?.str("CABANG_DEFAULT", "cabangDefault", "KODE_CABANG") ?: "",
                        printerDefault = n?.str("PRINTER_DEFAULT", "printerDefault") ?: "",
                        satuanDefault = n?.str("SATUAN_DEFAULT", "satuanDefault", default = "PCS") ?: "PCS",
                        updateHrgJual = n?.bool("UPDATE_HRGJUAL", "UPDATE_HRG_JUAL", "updateHrgJual", default = false) ?: false,
                        aktifPromo = n?.bool("AKTIF_PROMO", "aktifPromo", default = true) ?: true,
                        aktifLevel = n?.bool("AKTIF_LEVEL", "aktifLevel", default = true) ?: true,
                        hrgLevelDgnPersen = n?.bool("HRGLEVELDGNPERSEN", "hrgLevelDgnPersen", default = false) ?: false,
                        ijinStokMin = n?.bool("IJIN_STOKMIN", "ijinStokMin", default = false) ?: false,
                        blockBelowCost = n?.bool("BLOCK_BELOW_COST", "blockBelowCost", default = false) ?: false,
                        aktifMultiSatuan = n?.bool("AKTIF_MULTISATUAN", "aktifMultiSatuan", default = true) ?: true,
                        tampilHrgGrosir = n?.bool("TAMPIL_HRG_GROSIR", "tampilHrgGrosir", default = false) ?: false,
                        ppnPersen = n?.str("PPN_PERSEN", "ppnPersen", "PPN", default = "0") ?: "0",
                        pembulatan = n?.str("PEMBULATAN", "pembulatan", default = "0") ?: "0",
                        modePembulatan = n?.str("MODE_PEMBULATAN", "modePembulatan", default = "KEATAS") ?: "KEATAS",
                        poinDariTotalJual = n?.str("POIN_DARI_TOTALJUAL", "poinDariTotalJual", default = "0") ?: "0",
                        nilaiSatuPoin = n?.str("NILAI_SATU_POIN", "nilaiSatuPoin", default = "0") ?: "0",
                        minBeliVoucher = n?.str("MIN_BELI_VOUCHER", "minBeliVoucher", default = "0") ?: "0",
                        masaAktifMemberBulan = n?.str("MASA_AKTIF_MEMBER", "masaAktifMemberBulan", default = "12") ?: "12",
                        rawFields = rawMap
                    )
                )
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

internal suspend fun OperationalRepository.saveStoreSettingsImpl(
    settings: ServerStoreSettings
): ApiResult<String> = safeJsonCall {
    apiClient.api.updateAdminStoreSettings(settings.toAtomicPayload())
}

internal suspend fun OperationalRepository.fetchAdminLogsImpl(
    query: String? = null,
    page: Int = 1,
    limit: Int = 50,
    sortDesc: Boolean = true
): ApiResult<PagedListResult<AuditLogRow>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall {
        apiClient.api.getAdminLogs(
            q = query?.trim()?.takeIf { it.isNotBlank() },
            page = page,
            limit = limit,
            sortBy = "col1",
            sortDir = if (sortDesc) "desc" else "asc"
        )
    }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "logs", "items", "data").map { n ->
                AuditLogRow(
                    tanggal = n.isoDate("DATELOG", "TGL", "WAKTU", "date", default = "-"),
                    usrId = n.str("IDUSER", "USR_ID", "usrId", "user", default = "-"),
                    noRef = n.str("NOREF", "MODUL", "noRef", default = "-"),
                    activity = n.str("ACTIVITY", "KETERANGAN", "activity", default = "-")
                )
            }
            ApiResult.Success(PagedListResult(rows = rows, hasMore = extractHasMore(res.data, rows.size, limit)))
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.fetchAdminBackupsImpl(): ApiResult<List<BackupFileRow>> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getAdminBackups() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "backups", "items", "data").map { n ->
                    BackupFileRow(
                        fileName = n.str("fileName", "NAME", "name", default = "-"),
                        sizeLabel = n.str("sizeFormatted", "SIZE", "LENGTH", "size", default = "-"),
                        createdAt = n.str("createdAt", "CREATIONTIME", "date", default = "-")
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

internal suspend fun OperationalRepository.runAdminBackupImpl(): ApiResult<String> =
    safeJsonCall { apiClient.api.runAdminBackup() }

internal suspend fun OperationalRepository.closeAdminPeriodImpl(
    kodePeriode: String
): ApiResult<String> = safeJsonCall { apiClient.api.closeAdminPeriod(kodePeriode.trim()) }

internal suspend fun OperationalRepository.recalcKartuStokImpl(): ApiResult<String> =
    safeJsonCall { apiClient.api.recalcKartuStok() }

internal suspend fun OperationalRepository.fetchAdminExcelMetadataImpl(): ApiResult<ExcelMetadataResponse> =
    withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getAdminExcelMetadata() }
        when (res) {
            is ApiResult.Success -> {
                val parsed = runCatching { ExcelTransferRules.parseMetadata(res.data) }
                    .getOrElse { ExcelMetadataResponse(sheets = ExcelTransferRules.DEFAULT_SHEETS) }
                ApiResult.Success(parsed)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

internal suspend fun OperationalRepository.downloadAdminExcelImpl(
    kind: ExcelTransferKind,
    sheets: String,
    format: String,
    includeInactive: Boolean,
    targetDir: File
): ApiResult<DownloadedExcelPayload> = withContext(Dispatchers.IO) {
    val normFormat = ExcelTransferRules.normalizeFormat(format)
    val fallbackName = ExcelTransferRules.defaultExportFileName(kind, normFormat)
    var tempFile: File? = null
    try {
        val response = when (kind) {
            ExcelTransferKind.EXPORT -> apiClient.excelApi.exportAdminExcel(
                sheets = sheets.ifBlank { "all" },
                format = normFormat,
                includeInactive = includeInactive
            )
            ExcelTransferKind.TEMPLATE -> apiClient.excelApi.downloadAdminExcelTemplate(
                sheets = sheets.ifBlank { "all" },
                format = normFormat
            )
        }

        if (!response.isSuccessful) {
            val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
            val msg = FlexibleJson.extractErrorMessage(
                errBody,
                "Gagal mengunduh file ${kind.label} Excel (HTTP ${response.code()})."
            )
            return@withContext if (response.code() == 401) {
                ApiResult.Unauthorized(msg.ifBlank { "Sesi habis, silakan masuk kembali." })
            } else {
                ApiResult.HttpError(response.code(), msg)
            }
        }

        val body = response.body()
            ?: return@withContext ApiResult.NetworkError("Berkas Excel kosong dari server.")

        val contentType = response.headers()["Content-Type"].orEmpty()
        if (contentType.contains("application/json", ignoreCase = true) ||
            contentType.contains("text/html", ignoreCase = true)
        ) {
            val text = runCatching { body.string() }.getOrNull()
            val msg = FlexibleJson.extractErrorMessage(text, "Server mengembalikan respons non-Excel.")
            return@withContext ApiResult.HttpError(response.code(), msg)
        }

        val fileName = ExcelTransferRules.parseContentDispositionFileName(
            header = response.headers()["Content-Disposition"],
            fallbackName = fallbackName
        )
        val finalExt = ExcelTransferRules.fileExtension(fileName)
        val mimeType = ExcelTransferRules.mimeTypeForFormat(
            if (finalExt in ExcelTransferRules.SUPPORTED_EXTENSIONS) finalExt else normFormat
        )

        targetDir.mkdirs()
        val outFile = File(targetDir, fileName)
        tempFile = outFile
        body.byteStream().use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
                output.flush()
            }
        }

        val sizeBytes = outFile.length()
        if (sizeBytes <= 0L) {
            runCatching { outFile.delete() }
            return@withContext ApiResult.NetworkError("File Excel hasil unduhan kosong.")
        }

        ApiResult.Success(
            DownloadedExcelPayload(
                file = outFile,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = sizeBytes
            )
        )
    } catch (_: UnknownHostException) {
        tempFile?.let { runCatching { it.delete() } }
        ApiResult.NetworkError("Server tidak dapat dijangkau. Periksa koneksi internet atau alamat server.")
    } catch (_: SocketTimeoutException) {
        tempFile?.let { runCatching { it.delete() } }
        ApiResult.NetworkError("Waktu unduh Excel habis (timeout). Coba pilih subset sheet.")
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        tempFile?.let { runCatching { it.delete() } }
        ApiResult.NetworkError("Gagal mengunduh Excel: ${e.localizedMessage ?: "error tidak dikenal"}")
    }
}

internal suspend fun OperationalRepository.importAdminExcelImpl(
    file: File,
    fileName: String,
    format: String,
    dryRun: Boolean,
    sheets: String,
    updateExisting: Boolean,
    updateStock: Boolean
): ApiResult<ExcelImportResult> = withContext(Dispatchers.IO) {
    val localError = ExcelTransferRules.validateImportFile(fileName, file.length())
    if (localError != null) {
        return@withContext ApiResult.HttpError(400, localError)
    }
    val mime = ExcelTransferRules.mimeTypeForFormat(format)
    val requestBody = file.asRequestBody(mime.toMediaType())
    val part = MultipartBody.Part.createFormData("file", fileName, requestBody)
    val res = safeJsonCall {
        apiClient.excelApi.importAdminExcel(
            dryRun = dryRun,
            sheets = sheets.ifBlank { "all" },
            updateExisting = updateExisting,
            updateStock = updateStock,
            file = part
        )
    }
    when (res) {
        is ApiResult.Success -> {
            runCatching { ExcelTransferRules.parseImportResult(res.data) }
                .fold(
                    onSuccess = { ApiResult.Success(it) },
                    onFailure = {
                        ApiResult.HttpError(
                            500,
                            "Format respons impor server tidak dapat dibaca: ${it.localizedMessage ?: "error"}"
                        )
                    }
                )
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}
