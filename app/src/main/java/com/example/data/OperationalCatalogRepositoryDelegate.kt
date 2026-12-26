package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.api.ApiResult
import com.example.data.api.BulkItemPricingRequest
import com.example.data.api.BundleComponentRequest
import com.example.data.api.BundleComponentRow
import com.example.data.api.BundleSummary
import com.example.data.api.FlexibleJson
import com.example.data.api.ItemAdvancedDetail
import com.example.data.api.ItemPricingRequest
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.MasterLookupStore
import com.example.data.api.SetApiPasswordRequest
import com.example.data.api.SupplierOpenPayableRow
import com.example.data.api.UnitConversionRequest
import com.example.data.api.UnitConversionRow
import com.example.data.api.safeJsonCall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream

internal suspend fun OperationalRepository.changeMyPasswordImpl(
    newPassword: String
): ApiResult<String> = safeJsonCall {
    apiClient.api.changePassword(SetApiPasswordRequest(newPassword = newPassword))
}

internal suspend fun OperationalRepository.fetchNextItemPluImpl(
    divisi: String?,
    kelompok: String?
): ApiResult<String> = withContext(Dispatchers.Default) {
    val lookup = MasterLookupStore.current
    val divCode = divisi?.takeIf { it.isNotBlank() }?.let { lookup.resolveDivisionCode(it).ifBlank { it } }
    val grpCode = kelompok?.takeIf { it.isNotBlank() }?.let { lookup.resolveGroupCode(it).ifBlank { it } }
    val res = safeJsonCall { apiClient.api.getNextItemPlu(divisi = divCode, kelompok = grpCode) }
    when (res) {
        is ApiResult.Success -> {
            val obj = FlexibleJson.extractObject(res.data, "data", "result")
            val code = obj?.str("nextPlu", "kodeBarang", "kode", "plu", "value").orEmpty()
            if (code.isNotBlank()) ApiResult.Success(code)
            else ApiResult.HttpError(500, "Respons next-plu kosong.")
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.fetchNextPartnerCodeImpl(
    entity: String
): ApiResult<String> = withContext(Dispatchers.Default) {
    val res = safeJsonCall {
        when (entity) {
            "customers" -> apiClient.api.getNextCustomerCode()
            "suppliers" -> apiClient.api.getNextSupplierCode()
            else -> apiClient.api.getNextEmployeeCode()
        }
    }
    when (res) {
        is ApiResult.Success -> {
            val obj = FlexibleJson.extractObject(res.data, "data", "result")
            val code = obj?.str(
                "nextCode", "kode", "kodePelanggan", "kodePemasok", "kodeKaryawan", "value"
            ).orEmpty()
            if (code.isNotBlank()) ApiResult.Success(code)
            else ApiResult.HttpError(500, "Respons next-code kosong.")
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.previewBulkItemPricingImpl(
    codes: List<String>,
    mode: String,
    value: Double,
    roundingStep: Int
): ApiResult<List<BulkPricingPreviewRow>> = withContext(Dispatchers.Default) {
    val res = safeJsonCall {
        apiClient.api.bulkItemPricing(
            BulkItemPricingRequest(
                codes = codes,
                mode = mode,
                value = value,
                roundingStep = roundingStep,
                previewOnly = true
            )
        )
    }
    when (res) {
        is ApiResult.Success -> {
            val root = FlexibleJson.extractObject(res.data, "data", "result")
            val arr = root?.array("preview", "items", "rows", "changes")
                ?.takeIf { it.isNotEmpty() }
                ?: FlexibleJson.extractArray(res.data, "preview", "items", "rows", "data")
            val rows = arr.map { n ->
                val code = n.str("kodeBarang", "KODE_BARANG", "code", "kode")
                BulkPricingPreviewRow(
                    id = code,
                    code = code,
                    name = n.str("namaBarang", "NAMA_BARANG", "name", default = code),
                    cost = n.lng("hrgBeli", "HRG_BELI", "cost"),
                    oldPrice = n.lng("oldPrice", "hargaLama", "HRG_JUAL_LAMA", "hrgJualLama"),
                    newPrice = n.lng("newPrice", "hargaBaru", "HRG_JUAL_BARU", "hrgJualBaru")
                )
            }.filter { it.code.isNotBlank() }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.applyBulkItemPricingServerImpl(
    codes: List<String>,
    mode: String,
    value: Double,
    roundingStep: Int
): ApiResult<String> = safeJsonCall {
    apiClient.api.bulkItemPricing(
        BulkItemPricingRequest(
            codes = codes,
            mode = mode,
            value = value,
            roundingStep = roundingStep,
            previewOnly = false
        )
    )
}

internal suspend fun OperationalRepository.fetchItemAdvancedDetailImpl(
    kodeBarang: String
): ApiResult<ItemAdvancedDetail> = withContext(Dispatchers.Default) {
    val clean = kodeBarang.trim()
    val res = safeJsonCall { apiClient.api.getItemDetail(clean) }
    when (res) {
        is ApiResult.Success -> {
            val root = FlexibleJson.extractObject(res.data, "data", "result")
            val itemNode = root?.obj("item", "barang") ?: root
            val pNode = root?.obj("pricing") ?: itemNode
            val pricing = if (pNode != null) {
                ItemPricingRequest(
                    margin1 = pNode.dbl("MARGIN1", "margin1"),
                    margin2 = pNode.dbl("MARGIN2", "margin2"),
                    margin3 = pNode.dbl("MARGIN3", "margin3"),
                    margin4 = pNode.dbl("MARGIN4", "margin4"),
                    margin5 = pNode.dbl("MARGIN5", "margin5"),
                    levelHrg1 = pNode.dbl("LEVELHRG1", "levelHrg1"),
                    levelHrg2 = pNode.dbl("LEVELHRG2", "levelHrg2"),
                    levelHrg3 = pNode.dbl("LEVELHRG3", "levelHrg3"),
                    levelHrg4 = pNode.dbl("LEVELHRG4", "levelHrg4"),
                    levelHrg5 = pNode.dbl("LEVELHRG5", "levelHrg5"),
                    hrgTingkat1Min = pNode.dbl("HRGTINGKAT1_MIN", "hrgTingkat1Min"),
                    hrgTingkat1Max = pNode.dbl("HRGTINGKAT1_MAX", "hrgTingkat1Max"),
                    hrgTingkat1 = pNode.dbl("HRGTINGKAT1", "hrgTingkat1"),
                    hrgTingkat2Min = pNode.dbl("HRGTINGKAT2_MIN", "hrgTingkat2Min"),
                    hrgTingkat2Max = pNode.dbl("HRGTINGKAT2_MAX", "hrgTingkat2Max"),
                    hrgTingkat2 = pNode.dbl("HRGTINGKAT2", "hrgTingkat2"),
                    hrgTingkat3Min = pNode.dbl("HRGTINGKAT3_MIN", "hrgTingkat3Min"),
                    hrgTingkat3Max = pNode.dbl("HRGTINGKAT3_MAX", "hrgTingkat3Max"),
                    hrgTingkat3 = pNode.dbl("HRGTINGKAT3", "hrgTingkat3"),
                    hrgTingkat4Min = pNode.dbl("HRGTINGKAT4_MIN", "hrgTingkat4Min"),
                    hrgTingkat4Max = pNode.dbl("HRGTINGKAT4_MAX", "hrgTingkat4Max"),
                    hrgTingkat4 = pNode.dbl("HRGTINGKAT4", "hrgTingkat4"),
                    hrgTingkat5Min = pNode.dbl("HRGTINGKAT5_MIN", "hrgTingkat5Min"),
                    hrgTingkat5Max = pNode.dbl("HRGTINGKAT5_MAX", "hrgTingkat5Max"),
                    hrgTingkat5 = pNode.dbl("HRGTINGKAT5", "hrgTingkat5")
                )
            } else ItemPricingRequest()

            val units = root?.array("units", "satuanKonversi", "conversions").orEmpty().map { u ->
                UnitConversionRow(
                    kodeSatuan = u.str("KODE_SATUAN", "kodeSatuan", "SATUAN", "satuan"),
                    jmlKonversi = u.int("JML_KONVERSI", "jmlKonversi", "KONVERSI", default = 1),
                    hrgPersatuan = u.lng("HRG_PERSATUAN", "hrgPersatuan", "HARGA", "harga"),
                    sBarcode = u.str("S_BARCODE", "sBarcode", "BARCODE", "barcode")
                )
            }.filter { it.kodeSatuan.isNotBlank() }

            val bundle = root?.array("bundleComponents", "bundle", "components", "gabungan").orEmpty().map { b ->
                BundleComponentRow(
                    kodeBarang = b.str("KODE_BARANG", "kodeBarang", "KODE_KOMPONEN"),
                    namaBarang = b.str("NAMA_BARANG", "namaBarang", default = ""),
                    jml = b.dbl("JML", "jml", "QTY", "qty", default = 1.0),
                    satuan = b.str("SATUAN", "satuan", default = ""),
                    hrgBeli = b.lng("HRG_BELI", "hrgBeli", "HPP", "hpp", default = 0L),
                    stok = b.dbl("STOK", "stok", "STOK_AKHIR", default = 0.0),
                    subtotalHpp = b.lng("SUBTOTAL_HPP", "subtotalHpp", default = 0L),
                    maxPackages = b.int("MAX_PACKAGES", "maxPackages", default = 0),
                    isStockBottleneck = b.bool("IS_STOCK_BOTTLENECK", "isStockBottleneck", default = false),
                    jenis = b.str("JENIS", "jenis", "ITEM_TYPE", "itemType", default = "")
                )
            }.filter { it.kodeBarang.isNotBlank() }

            val summaryNode = root?.obj("bundleSummary")
            val bundleSummary = summaryNode?.let { s ->
                BundleSummary(
                    componentCount = s.int("componentCount", default = bundle.size),
                    totalEstimatedHpp = s.lng("totalEstimatedHpp", default = 0L),
                    hargaJual = s.lng("hargaJual", default = 0L),
                    estimatedProfit = s.lng("estimatedProfit", default = 0L),
                    estimatedMarginPercent = s.dbl("estimatedMarginPercent", default = 0.0),
                    effectiveBundleStock = s.int("effectiveBundleStock", default = 0),
                    bottleneckKode = s.str("bottleneckKode", default = ""),
                    bottleneckNama = s.str("bottleneckNama", default = "")
                )
            }
            val effStock = when {
                itemNode?.hasAny("effectiveBundleStock") == true -> itemNode.int("effectiveBundleStock", default = 0)
                bundleSummary != null -> bundleSummary.effectiveBundleStock
                else -> null
            }

            ApiResult.Success(
                ItemAdvancedDetail(
                    kodeBarang = clean,
                    pricing = pricing,
                    units = units,
                    bundleComponents = bundle,
                    bundleSummary = bundleSummary,
                    effectiveBundleStock = effStock
                )
            )
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.saveItemPricingImpl(
    kodeBarang: String,
    pricing: ItemPricingRequest
): ApiResult<String> = safeJsonCall { apiClient.api.updateItemPricing(kodeBarang.trim(), pricing) }

internal suspend fun OperationalRepository.upsertItemUnitImpl(
    kodeBarang: String,
    req: UnitConversionRequest
): ApiResult<String> = safeJsonCall { apiClient.api.upsertItemUnit(kodeBarang.trim(), req) }

internal suspend fun OperationalRepository.deleteItemUnitImpl(
    kodeBarang: String,
    kodeSatuan: String
): ApiResult<String> = safeJsonCall { apiClient.api.deleteItemUnit(kodeBarang.trim(), kodeSatuan.trim()) }

internal suspend fun OperationalRepository.saveItemBundleImpl(
    kodeBarang: String,
    components: List<BundleComponentRequest>,
    syncHpp: Boolean = false
): ApiResult<String> =
    safeJsonCall { apiClient.api.setItemBundleComponents(kodeBarang.trim(), components, syncHpp = syncHpp) }

internal suspend fun OperationalRepository.fetchEntityImageBytesImpl(
    entity: String,
    kode: String
): ByteArray? = withContext(Dispatchers.IO) {
    if (!apiClient.hasToken() || kode.isBlank()) return@withContext null
    try {
        val resp = apiClient.api.getEntityImage(entity, kode.trim())
        if (resp.isSuccessful) {
            val bytes = resp.body()?.bytes()
            if (bytes != null && bytes.isNotEmpty()) bytes else null
        } else null
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        null
    }
}

internal suspend fun OperationalRepository.uploadEntityImageImpl(
    context: Context,
    entity: String,
    kode: String,
    uri: Uri
): ApiResult<String> {
    val jpegBytes = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@withContext raw
            val maxSide = 1600
            val scaled = if (bitmap.width > maxSide || bitmap.height > maxSide) {
                val ratio = minOf(maxSide.toFloat() / bitmap.width, maxSide.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            out.toByteArray()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    } ?: return ApiResult.HttpError(400, "Gagal membaca berkas gambar yang dipilih.")

    val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
    val part = MultipartBody.Part.createFormData("file", "${entity}_${kode.trim()}.jpg", body)
    return safeJsonCall { apiClient.api.uploadEntityImage(entity, kode.trim(), part) }
}

internal suspend fun OperationalRepository.deleteEntityImageImpl(
    entity: String,
    kode: String
): ApiResult<String> = safeJsonCall { apiClient.api.deleteEntityImage(entity, kode.trim()) }

internal suspend fun OperationalRepository.fetchLowStockSuggestionsImpl(
    supplierCodeOrName: String? = null,
    divisi: String? = null,
    kelompok: String? = null
): ApiResult<List<LowStockSuggestionRow>> = withContext(Dispatchers.Default) {
    val supParam = supplierCodeOrName?.trim()?.takeIf { it.isNotBlank() && it != "-" }?.let {
        MasterLookupStore.current.resolveSupplierCode(it).ifBlank { it }
    }
    val res = safeJsonCall {
        apiClient.api.getLowStockSuggestions(supplier = supParam, divisi = divisi, kelompok = kelompok)
    }
    when (res) {
        is ApiResult.Success -> {
            val lookup = MasterLookupStore.current
            val rows = FlexibleJson.extractArray(res.data, "items", "suggestions", "data").map { n ->
                val stok = n.int("STOK_AKHIR", "stokAkhir", "stok")
                val min = n.int("STOK_MIN", "stokMin", default = 0).coerceAtLeast(0)
                val max = n.int("STOK_MAKS", "stokMaks", default = 0).coerceAtLeast(0)
                val reorder = n.int("JML_REORDER", "jmlReorder", "suggestedQty", "ORDER_QTY", default = 0)
                val suggested = when {
                    reorder > 0 -> reorder
                    max > min && max > stok -> (max - stok).coerceAtLeast(1)
                    min > 0 -> (maxOf(min * 2, 10) - stok.coerceAtLeast(0)).coerceAtLeast(1)
                    else -> (10 - stok.coerceAtLeast(0)).coerceAtLeast(1)
                }
                LowStockSuggestionRow(
                    kodeBarang = n.str("KODE_BARANG", "kodeBarang", "kode"),
                    namaBarang = n.str("NAMA_BARANG", "namaBarang", "nama"),
                    satuan = lookup.resolveUnitName(n.str("SATUAN", "satuan", default = "PCS")),
                    stokAkhir = stok,
                    stokMin = min,
                    suggestedQty = suggested,
                    hargaBeli = n.lng("HRG_BELI", "hrgBeli", "hargaBeli"),
                    pemasok = lookup.resolveSupplierName(n.str("PEMASOK", "pemasok", default = "-"))
                )
            }.filter { it.kodeBarang.isNotBlank() }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}

internal suspend fun OperationalRepository.fetchPayablesBySupplierImpl(
    supplierCodeOrName: String
): ApiResult<List<SupplierOpenPayableRow>> = withContext(Dispatchers.Default) {
    val supCode = MasterLookupStore.current.resolveSupplierCode(supplierCodeOrName.trim())
        .ifBlank { supplierCodeOrName.trim() }
    val res = safeJsonCall { apiClient.api.getPayablesBySupplier(supCode) }
    when (res) {
        is ApiResult.Success -> {
            val rows = FlexibleJson.extractArray(res.data, "items", "payables", "data").map { n ->
                val jmlBayar = n.lng("JMLBAYAR", "jmlBayar", "total")
                val terbayar = n.lng("JMLTERBAYAR", "jmlTerbayar", "paid")
                val rawSisa = n.lng("SISA", "sisa", "remaining")
                val sisa = if (rawSisa > 0L) rawSisa else (jmlBayar - terbayar).coerceAtLeast(0L)
                SupplierOpenPayableRow(
                    notrans = n.str("NOTRANS", "notrans", "id"),
                    tglTrans = n.isoDate("TGL_TRANS", "tglTrans", default = "-"),
                    setoranKe = n.int("SETORANKE", "setoranKe", default = 1),
                    tglSetor = n.isoDate("TGLSETOR", "tglSetor", default = "-"),
                    jmlBayar = jmlBayar,
                    jmlTerbayar = terbayar,
                    sisa = sisa
                )
            }.filter { it.notrans.isNotBlank() && it.sisa > 0L }
            ApiResult.Success(rows)
        }
        is ApiResult.Unauthorized -> res
        is ApiResult.HttpError -> res
        is ApiResult.NetworkError -> res
    }
}
