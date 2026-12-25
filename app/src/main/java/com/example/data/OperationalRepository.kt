package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.api.AdminMenuEntry
import com.example.data.api.AdminUserRow
import com.example.data.api.ApiResult
import com.example.data.api.AuditLogRow
import com.example.data.api.BackupFileRow
import com.example.data.api.BarcodePdfItem
import com.example.data.api.BarcodePdfRequest
import com.example.data.api.BranchMutationRequest
import com.example.data.api.BranchMutationRow
import com.example.data.api.BulkItemPricingRequest
import com.example.data.api.BundleComponentRequest
import com.example.data.api.BundleComponentRow
import com.example.data.api.BundleSummary
import com.example.data.api.CashDepositRow
import com.example.data.api.CashShiftRow
import com.example.data.api.CloseShiftRequest
import com.example.data.api.CustomerLoyaltyHistory
import com.example.data.api.EmployeePointAdjustRequest
import com.example.data.api.ExtendExpiredRequest
import com.example.data.api.FlexibleJson
import com.example.data.api.GudangStockRow
import com.example.data.api.HomeDashboardParser
import com.example.data.api.HomeRecentPurchaseItem
import com.example.data.api.HomeRecentSaleItem
import com.example.data.api.HomeReminderItem
import com.example.data.api.InventoryOverviewSummary
import com.example.data.api.ItemAdvancedDetail
import com.example.data.api.ItemPricingRequest
import com.example.data.api.ItemsExportPdfRequest
import com.example.data.api.JsonNode
import com.example.data.api.KartuStokRow
import com.example.data.api.KasirApiClient
import com.example.data.api.LowStockSuggestionRow
import com.example.data.api.LoyaltyHistoryEntry
import com.example.data.api.MasterLookupStore
import com.example.data.api.MemberCardPdfRequest
import com.example.data.api.OpenShiftRequest
import com.example.data.api.PartnersExportPdfRequest
import com.example.data.api.PettyCashRequest
import com.example.data.api.PettyCashRow
import com.example.data.api.PromoCategory
import com.example.data.api.PromoQtyRequest
import com.example.data.api.PromoQtyRow
import com.example.data.api.RbacPermissions
import com.example.data.api.ReferenceEntityType
import com.example.data.api.ReferenceRow
import com.example.data.api.ResetPointsRequest
import com.example.data.api.ScannedProductResult
import com.example.data.api.ServerStoreSettings
import com.example.data.api.SetApiPasswordRequest
import com.example.data.api.SetoranKasirRequest
import com.example.data.api.StockAdjustmentItem
import com.example.data.api.StockAdjustmentRequest
import com.example.data.api.SupplierOpenPayableRow
import com.example.data.api.UnitConversionRequest
import com.example.data.api.UnitConversionRow
import com.example.data.api.UserCreateUpdateRequest
import com.example.data.api.UserMenuPermissionItem
import com.example.data.api.VoucherRequest
import com.example.data.api.VoucherRow
import com.example.data.api.WarehouseMutationRequest
import com.example.data.api.ExcelImportResult
import com.example.data.api.ExcelMetadataResponse
import com.example.data.api.ExcelTransferKind
import com.example.data.api.ExcelTransferRules
import com.example.data.api.safeJsonCall
import com.example.data.api.safePdfCall
import com.example.ui.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class DownloadedExcelPayload(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

data class PagedListResult<T>(
    val rows: List<T>,
    val hasMore: Boolean = false
)

/**
 * Repositori operasional live (Server-Authoritative) untuk seluruh modul BackOffice yang
 * menyelaraskan Android dengan Desktop WinUI 3 (`asifdzaki93/BackOffice`) & Swagger v1.
 */
class OperationalRepository(
    private val apiClient: KasirApiClient
) {
    // ─── RBAC / Menu Permissions ─────────────────────────────────────────────
    suspend fun fetchMyMenuPermissions(userRole: String): ApiResult<RbacPermissions> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getMyMenus() }
        when (res) {
            is ApiResult.Success -> {
                val nodes = FlexibleJson.extractArray(res.data, "menus", "data", "items")
                val allowed = mutableSetOf<String>()
                for (n in nodes) {
                    val id = n.str("ID_MENU", "idMenu", "menuId", "kode", "id").uppercase()
                    if (id.isBlank()) continue
                    val tampil = if (n.hasAny("TAMPIL", "tampil", "enabled", "aktif", "allow")) {
                        n.bool("TAMPIL", "tampil", "enabled", "aktif", "allow", default = true)
                    } else true
                    if (tampil) allowed += id
                }
                val isSuperAdmin = userRole.contains("admin", ignoreCase = true) ||
                    userRole.contains("owner", ignoreCase = true) ||
                    userRole.contains("super", ignoreCase = true)
                ApiResult.Success(
                    RbacPermissions(
                        allowedMenuIds = allowed,
                        isUnrestricted = allowed.isEmpty() || isSuperAdmin
                    )
                )
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    // ─── Home: Reminders & Recent Sales ──────────────────────────────────────
    suspend fun fetchHomeReminders(): ApiResult<List<HomeReminderItem>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getDashboardReminders() }
        when (res) {
            is ApiResult.Success -> {
                val root = FlexibleJson.extractObject(res.data, "data", "result")
                val reminders = mutableListOf<HomeReminderItem>()
                val lowStocks = root?.array("lowStock", "LowStock", "lowStocks", "stokKritis", "stokMenipis").orEmpty()
                lowStocks.forEachIndexed { idx, n ->
                    val code = n.str("KODE_BARANG", "kodeBarang", "kode", "id")
                    val name = n.str("NAMA_BARANG", "namaBarang", "nama", default = code)
                    val stock = n.dbl("STOK_AKHIR", "stok", "stock")
                    val minStock = n.dbl("STOK_MIN", "stokMin", "minStok")
                    val unit = n.str("SATUAN", "satuan", default = "PCS")
                    reminders += HomeReminderItem(
                        id = "low_${code.ifBlank { idx.toString() }}",
                        category = "LOW_STOCK",
                        title = name.ifBlank { "Barang #$idx" },
                        subtitle = "Kode $code • Min ${minStock.toInt()} $unit",
                        badgeText = "Sisa ${stock.toInt()} $unit",
                        targetCode = code
                    )
                }

                val expiringItems = root?.array("expiring", "Expiring", "kadaluarsa", "expiringItems").orEmpty()
                expiringItems.forEachIndexed { idx, n ->
                    val code = n.str("KODE_BARANG", "kodeBarang", "kode", "id")
                    val name = n.str("NAMA_BARANG", "namaBarang", "nama", default = code)
                    val expDate = n.isoDate("EXP", "exp", "tglKadaluarsa", "expired", default = "-")
                    val stock = n.dbl("STOK_AKHIR", "stok", "stock")
                    reminders += HomeReminderItem(
                        id = "exp_${code.ifBlank { idx.toString() }}",
                        category = "EXPIRING",
                        title = name.ifBlank { "Barang #$idx" },
                        subtitle = "Kode $code • Stok ${stock.toInt()}",
                        badgeText = "Exp $expDate",
                        targetCode = code
                    )
                }

                val receivablesDue = root?.array("receivablesDue", "ReceivablesDue", "dueReceivables", "overdueReceivables", "piutangJatuhTempo", "piutang").orEmpty()
                receivablesDue.forEachIndexed { idx, n ->
                    val ref = n.str("NOTRANS", "notrans", "noFaktur", "id")
                    val party = n.str("NAMA_PELANGGAN", "customer", "pelanggan", default = "Pelanggan")
                    val setoranKe = n.int("SETORANKE", "setoranKe", default = 0)
                    val due = n.isoDate("TGLSETOR", "TGL_JATUH_TEMPO", "jatuhTempo", "dueDate", default = "-")
                    val sisa = n.lng("JMLBAYAR", "SISA", "sisaPiutang", "remaining", "nominal", "total")
                    val setoranNote = if (setoranKe > 0) " (Cicilan #$setoranKe)" else ""
                    reminders += HomeReminderItem(
                        id = "ar_${ref.ifBlank { idx.toString() }}_$setoranKe",
                        category = "DUE",
                        title = "$party • $ref",
                        subtitle = "Piutang jatuh tempo $due$setoranNote",
                        badgeText = FormatUtils.formatRupiah(sisa),
                        targetCode = ref,
                        isReceivable = true
                    )
                }

                val payablesDue = root?.array("payablesDue", "PayablesDue", "duePayables", "overduePayables", "hutangJatuhTempo", "hutang").orEmpty()
                payablesDue.forEachIndexed { idx, n ->
                    val ref = n.str("NOTRANS", "notrans", "noFaktur", "id")
                    val party = n.str("NAMA_PEMASOK", "supplier", "pemasok", default = "Pemasok")
                    val setoranKe = n.int("SETORANKE", "setoranKe", default = 0)
                    val due = n.isoDate("TGLSETOR", "TGL_JATUH_TEMPO", "jatuhTempo", "dueDate", default = "-")
                    val sisa = n.lng("JMLBAYAR", "SISA", "sisaHutang", "remaining", "nominal", "total")
                    val setoranNote = if (setoranKe > 0) " (Cicilan #$setoranKe)" else ""
                    reminders += HomeReminderItem(
                        id = "ap_${ref.ifBlank { idx.toString() }}_$setoranKe",
                        category = "DUE",
                        title = "$party • $ref",
                        subtitle = "Hutang jatuh tempo $due$setoranNote",
                        badgeText = FormatUtils.formatRupiah(sisa),
                        targetCode = ref,
                        isReceivable = false
                    )
                }

                val girosDue = root?.array("giroDue", "GiroDue", "dueGiros", "giroJatuhTempo", "giro", "giros").orEmpty()
                girosDue.forEachIndexed { idx, n ->
                    val noBg = n.str("NO_BG", "noBg", "giroNumber", "id")
                    val party = n.str("NAMA_PEMASOK", "KETERANGAN", "NOREF", "supplier", "bank", default = "Bilyet Giro")
                    val due = n.isoDate("JATUH_TEMPO", "jatuhTempo", "dueDate", default = "-")
                    val nominal = n.lng("JML_BG", "jmlBg", "nominal", "amount")
                    reminders += HomeReminderItem(
                        id = "bg_${noBg.ifBlank { idx.toString() }}",
                        category = "DUE",
                        title = "BG $noBg • $party",
                        subtitle = "Giro jatuh tempo $due",
                        badgeText = FormatUtils.formatRupiah(nominal),
                        targetCode = noBg,
                        isGiro = true
                    )
                }

                // Fallback jika endpoint mengembalikan array datar
                if (reminders.isEmpty()) {
                    FlexibleJson.extractArray(res.data, "reminders", "items", "data").forEachIndexed { idx, n ->
                        val type = n.str("type", "jenis", "category").uppercase()
                        val isLow = type.contains("STOK") || type.contains("LOW") || type.contains("STOCK")
                        val isExp = type.contains("EXP") || type.contains("KADALUARSA")
                        reminders += HomeReminderItem(
                            id = "rem_$idx",
                            category = when {
                                isExp -> "EXPIRING"
                                isLow -> "LOW_STOCK"
                                else -> "DUE"
                            },
                            title = n.str("title", "nama", "NAMA_BARANG", "NOTRANS", default = "Pengingat #$idx"),
                            subtitle = n.str("subtitle", "keterangan", "dueDate", default = ""),
                            badgeText = n.str("badge", "value", "status", default = "Perlu Cek"),
                            targetCode = n.str("code", "kodeBarang", "notrans", "id"),
                            isReceivable = type.contains("PIUTANG") || type.contains("RECEIVABLE"),
                            isGiro = type.contains("GIRO")
                        )
                    }
                }
                ApiResult.Success(reminders)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun fetchRecentSales(
        fromIso: String?,
        toIso: String?,
        limit: Int = 5
    ): ApiResult<List<HomeRecentSaleItem>> = withContext(Dispatchers.Default) {
        val fetchLimit = (limit * 2).coerceAtLeast(10)
        val res = safeJsonCall { apiClient.api.getSales(from = fromIso, to = toIso, page = 1, limit = fetchLimit) }
        when (res) {
            is ApiResult.Success -> {
                val rows = parseRecentSalesFromRaw(res.data, limit)
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun fetchRecentPurchases(
        fromIso: String?,
        toIso: String?,
        limit: Int = 5
    ): ApiResult<List<HomeRecentPurchaseItem>> = withContext(Dispatchers.Default) {
        val fetchLimit = (limit * 2).coerceAtLeast(10)
        val res = safeJsonCall {
            apiClient.api.getPurchaseReceipts(
                status = "all",
                from = fromIso,
                to = toIso,
                page = 1,
                limit = fetchLimit
            )
        }
        when (res) {
            is ApiResult.Success -> {
                val rows = parseRecentPurchasesFromRaw(res.data, limit)
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    internal fun parseRecentSalesFromRaw(rawJson: String, limit: Int = 5): List<HomeRecentSaleItem> {
        data class ParsedSale(val item: HomeRecentSaleItem, val sortKey: String)
        val parsed = FlexibleJson.extractArray(rawJson, "sales", "penjualan", "items", "data").mapNotNull { n ->
            val id = n.str("notrans", "noTrans", "noFaktur", "invoice", "id", default = "").trim()
            if (id.isBlank() || com.example.data.api.BundleAndReturnRules.isReturnSalesId(id)) return@mapNotNull null

            val rawDateTime = n.str("tglTrans", "tanggal", "tgl", "date", "createdAt", default = "")
            val sortDate = n.isoDateTime("tglTrans", "tanggal", "tgl", "date", "createdAt", default = "")
                .ifBlank { n.isoDate("tglTrans", "tanggal", "tgl", "date", "createdAt", default = "") }
            val timeLabel = rawDateTime.replace("T", " ").trim().take(16).ifBlank {
                sortDate.replace("T", " ").take(16).ifBlank { "-" }
            }
            val customer = n.str("namaPelanggan", "pelanggan", "customer", "kodePelanggan", default = "Umum")
                .ifBlank { "Umum" }
            val method = n.str("caraBayar", "metodeBayar", "payment", "method", default = "Tunai")
                .ifBlank { "Tunai" }

            val headerTotal = n.lng(
                "totalAkhir", "totalTrans", "grandTotal", "totalNet", "totalJual",
                "total", "netTotal", "totalBayar", "totalHarga", "nilaiNota",
                default = 0L
            ).coerceAtLeast(0L)
            val subtotal = n.lng("subtotal", "subTotal", "totalBruto", default = 0L).coerceAtLeast(0L)
            val discount = n.lng("potongan", "diskon", "totalDiskon", "discount", default = 0L).coerceAtLeast(0L)
            val tax = n.lng("pajak", "ppn", "biayaLain", "tax", default = 0L).coerceAtLeast(0L)
            val lineSum = n.array("items", "details", "detil", "barang").sumOf { line ->
                val lineTotal = line.lng("subtotal", "subTotal", "total", "jumlahHarga", default = 0L)
                if (lineTotal > 0L) {
                    lineTotal
                } else {
                    val qty = line.dbl("qty", "jumlah", "jml", default = 0.0)
                    val price = line.lng("harga", "hargaJual", "price", default = 0L)
                    kotlin.math.round(qty * price).toLong().coerceAtLeast(0L)
                }
            }
            val remaining = n.lng("sisaKredit", "sisa", "sisaPiutang", "remainingBalance", "remaining", default = -1L)
            val rawPaid = n.lng("jmlBayar", "dibayar", "terbayar", "paidAmount", "paid", default = -1L)
            val nonCashPaid = n.lng("nilaiKartu", default = 0L).coerceAtLeast(0L) +
                n.lng("nilaiVoucher", default = 0L).coerceAtLeast(0L) +
                n.lng("nilaiPoin", default = 0L).coerceAtLeast(0L)
            val paidPlusRemaining = (rawPaid.coerceAtLeast(0L) + nonCashPaid + remaining.coerceAtLeast(0L)).coerceAtLeast(0L)

            val total = when {
                headerTotal > 0L -> headerTotal
                subtotal > 0L -> (subtotal - discount + tax).coerceAtLeast(0L)
                lineSum > 0L -> (lineSum - discount + tax).coerceAtLeast(0L)
                paidPlusRemaining > 0L -> paidPlusRemaining
                else -> 0L
            }

            val rawStatus = n.str("statusBayar", "paymentStatus", "status", default = "")
            val statusTerbayar = n.bool("statusTerbayar", default = false)
            val totalKredit = n.lng("totalKredit", default = -1L)
            val isExplicitUnpaid = rawStatus.contains("belum", true) || rawStatus.contains("unpaid", true)
            val isVoid = rawStatus.contains("batal", true) || rawStatus.contains("void", true)
            val status = when {
                isVoid -> "Batal"
                statusTerbayar -> "Lunas"
                remaining == 0L && total > 0L -> "Lunas"
                remaining > 0L -> "Belum Lunas"
                rawPaid >= 0L && total > 0L && (rawPaid + nonCashPaid) >= total -> "Lunas"
                isExplicitUnpaid -> "Belum Lunas"
                totalKredit > 0L && rawPaid in 0L until total -> "Belum Lunas"
                rawStatus.isNotBlank() -> rawStatus
                else -> "Lunas"
            }

            ParsedSale(
                item = HomeRecentSaleItem(
                    id = id,
                    timeLabel = timeLabel,
                    customer = customer,
                    method = method,
                    status = status,
                    total = total
                ),
                sortKey = sortDate
            )
        }
        return parsed
            .sortedWith(
                compareByDescending<ParsedSale> { it.sortKey }
                    .thenByDescending { it.item.id }
            )
            .take(limit)
            .map { it.item }
    }

    internal fun parseRecentPurchasesFromRaw(rawJson: String, limit: Int = 5): List<HomeRecentPurchaseItem> {
        data class ParsedPurchase(val item: HomeRecentPurchaseItem, val sortKey: String)
        val lookups = MasterLookupStore.current
        val parsed = FlexibleJson.extractArray(rawJson, "receipts", "orders", "purchases", "items", "data").mapNotNull { n ->
            val poNo = n.str("notrans", "noTrans", "poNumber", "noFaktur", "id", default = "").trim()
            if (poNo.isBlank() || com.example.data.api.BundleAndReturnRules.isReturnPurchaseId(poNo)) return@mapNotNull null

            val rawDateTime = n.str("tglTrans", "tanggal", "tgl", "date", "createdAt", default = "")
            val sortDate = n.isoDateTime("tglTrans", "tanggal", "tgl", "date", "createdAt", default = "")
                .ifBlank { n.isoDate("tglTrans", "tanggal", "tgl", "date", "createdAt", default = "") }
            val timeLabel = rawDateTime.replace("T", " ").trim().take(16).ifBlank {
                sortDate.replace("T", " ").take(16).ifBlank { "-" }
            }

            val rawSup = n.str("namaPemasok", "pemasok", "supplier", "kodePemasok", default = "")
            val supplier = lookups.resolveSupplierName(rawSup, fallback = "Pemasok").ifBlank { "Pemasok" }

            val headerTotal = n.lng(
                "totalTrans", "totalAkhir", "grandTotal", "totalBeli", "total", "netTotal", "totalBayar", "nilaiNota",
                default = 0L
            ).coerceAtLeast(0L)
            val subtotal = n.lng("subtotal", "subTotal", "totalBruto", default = 0L).coerceAtLeast(0L)
            val discount = n.lng("potongan", "diskon", "totalDiskon", "discount", default = 0L).coerceAtLeast(0L)
            val biayaLain = n.lng("biayaLain", "pajak", "ppn", "tax", default = 0L).coerceAtLeast(0L)
            val lineSum = n.array("items", "details", "detil", "barang").sumOf { line ->
                val lineTotal = line.lng("subtotal", "subTotal", "total", "jumlahHarga", default = 0L)
                if (lineTotal > 0L) {
                    lineTotal
                } else {
                    val qty = line.dbl("qty", "jumlah", "jml", default = 0.0)
                    val cost = line.lng("harga", "hargaBeli", "cost", default = 0L)
                    kotlin.math.round(qty * cost).toLong().coerceAtLeast(0L)
                }
            }
            val remaining = n.lng("sisa", "sisaHutang", "remainingDebt", default = -1L)
            val rawPaid = n.lng("jmlBayar", "dibayar", "terbayar", "paidAmount", default = -1L)
            val total = when {
                headerTotal > 0L -> headerTotal
                subtotal > 0L -> (subtotal - discount + biayaLain).coerceAtLeast(0L)
                lineSum > 0L -> (lineSum - discount + biayaLain).coerceAtLeast(0L)
                rawPaid > 0L && remaining >= 0L -> (rawPaid + remaining).coerceAtLeast(0L)
                rawPaid > 0L -> rawPaid
                else -> 0L
            }

            val rawStatus = n.str("status", "statusPo", "jenis", default = "")
            val hasStatusBeli = n.hasAny("statusBeli")
            val isNullStatusBeli = !hasStatusBeli &&
                (n.raw.has("STATUS_BELI") || n.raw.has("status_beli") || n.raw.has("statusBeli"))
            val isOrderOnly = n.bool("isOrderOnly", "isOrder", default = false) ||
                rawStatus.contains("order", true) || rawStatus.contains("menunggu", true) || rawStatus.contains("pending", true)
            val receiveStatus = when {
                hasStatusBeli -> if (n.int("statusBeli", default = 0) == 1) "Diterima" else "Menunggu"
                isNullStatusBeli -> "Menunggu"
                rawStatus.contains("kirim", true) -> "Dikirim"
                isOrderOnly -> "Menunggu"
                else -> "Diterima"
            }

            val isPaidFlag = n.hasAny("statusTerbayar") && n.int("statusTerbayar", default = 0) == 1
            val paid = when {
                receiveStatus != "Diterima" -> 0L
                remaining >= 0L && total > 0L -> (total - remaining).coerceIn(0L, total)
                rawPaid >= 0L -> rawPaid.coerceIn(0L, total)
                isPaidFlag -> total
                else -> 0L
            }
            val dueDateIso = n.isoDate("tglJatuhTempo", "jatuhTempo", "dueDate", default = "")
            val defaultMethod = when {
                receiveStatus != "Diterima" -> "Belum GRN"
                (total > 0L && paid < total) || dueDateIso.isNotBlank() -> "Tempo"
                else -> "Tunai"
            }
            val method = n.str("caraBayar", "metode", "paymentMethod", default = defaultMethod).ifBlank { defaultMethod }
            val displayStatus = when {
                receiveStatus != "Diterima" -> receiveStatus
                total > 0L && paid >= total -> "Lunas"
                total > 0L && paid > 0L -> "Sebagian"
                PurchaseOrderEntity.isImmediateCashOrNonDebtMethod(method) -> "Lunas"
                else -> "Belum Lunas"
            }

            ParsedPurchase(
                item = HomeRecentPurchaseItem(
                    id = poNo,
                    timeLabel = timeLabel,
                    supplier = supplier,
                    method = method,
                    status = displayStatus,
                    total = total
                ),
                sortKey = sortDate
            )
        }
        return parsed
            .sortedWith(
                compareByDescending<ParsedPurchase> { it.sortKey }
                    .thenByDescending { it.item.id }
            )
            .take(limit)
            .map { it.item }
    }

    // ─── Barcode Scan Lookup (Stock Opname) ──────────────────────────────────
    suspend fun scanItemByCode(code: String): ApiResult<ScannedProductResult> = withContext(Dispatchers.Default) {
        val clean = code.trim()
        if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Kode barcode kosong.")
        val res = safeJsonCall { apiClient.api.scanItemByCode(clean) }
        when (res) {
            is ApiResult.Success -> {
                val node = FlexibleJson.extractObject(res.data, "item", "data", "result")
                    ?: return@withContext ApiResult.HttpError(404, "Barang dengan kode $clean tidak ditemukan.")
                val kode = node.str("KODE_BARANG", "kodeBarang", "kode", "id")
                val nama = node.str("NAMA_BARANG", "namaBarang", "nama")
                if (kode.isBlank() && nama.isBlank()) {
                    ApiResult.HttpError(404, "Barang dengan kode $clean tidak ditemukan.")
                } else {
                    val lookup = MasterLookupStore.current
                    ApiResult.Success(
                        ScannedProductResult(
                            kodeBarang = kode.ifBlank { clean },
                            barcode = node.str("BARCODE", "barcode", "BARCODE1", "barcode1", "KODE_CARI", default = clean),
                            namaBarang = nama.ifBlank { kode },
                            satuan = lookup.resolveUnitName(node.str("SATUAN", "satuan", default = "PCS")),
                            rak = lookup.resolveRackName(node.str("KODE_RAK", "kodeRak", "rak", default = "-")),
                            stokSistem = node.int("STOK", "STOK_AKHIR", "stok", "stock"),
                            hargaJual = node.lng("HRG_JUAL", "hrgJual", "hargaJual", "price"),
                            barcode2 = node.str(
                                "BARCODE2", "barcode2", "barcodePabrik", "BARCODE_PABRIK",
                                "sBarcode", "S_BARCODE", "barcodeSatuan", "BARCODE_SATUAN",
                                "ean", "EAN",
                                default = ""
                            ),
                            alias = node.str("ALIAS", "alias", "namaPendek", default = "")
                        )
                    )
                }
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    // ─── Bulk Exports & Loyalty/Point Actions ────────────────────────────────
    suspend fun downloadItemsExportPdf(context: Context, codes: List<String>, title: String = "Katalog Barang Terpilih"): ApiResult<File> {
        val file = File(context.cacheDir, "katalog_barang_${System.currentTimeMillis()}.pdf")
        return safePdfCall(file) { apiClient.pdfApi.exportItemsPdf(ItemsExportPdfRequest(codes = codes, title = title)) }
    }

    suspend fun downloadBarcodeOrPriceTagPdf(
        context: Context,
        request: BarcodePdfRequest,
        filePrefix: String
    ): ApiResult<File> {
        val file = File(context.cacheDir, "${filePrefix}_${System.currentTimeMillis()}.pdf")
        return safePdfCall(file) { apiClient.pdfApi.exportBarcodePdf(request) }
    }

    suspend fun downloadCustomersExportPdf(context: Context, codes: List<String>, title: String = "Daftar Pelanggan Terpilih"): ApiResult<File> {
        val file = File(context.cacheDir, "pelanggan_${System.currentTimeMillis()}.pdf")
        return safePdfCall(file) { apiClient.pdfApi.exportCustomersPdf(PartnersExportPdfRequest(codes = codes, title = title)) }
    }

    suspend fun downloadMemberCardsPdf(context: Context, codes: List<String>, storeName: String?): ApiResult<File> {
        val file = File(context.cacheDir, "kartu_member_${System.currentTimeMillis()}.pdf")
        return safePdfCall(file) { apiClient.pdfApi.exportMemberCardsPdf(MemberCardPdfRequest(codes = codes, storeName = storeName)) }
    }

    suspend fun downloadSuppliersExportPdf(context: Context, codes: List<String>, title: String = "Daftar Pemasok Terpilih"): ApiResult<File> {
        val file = File(context.cacheDir, "pemasok_${System.currentTimeMillis()}.pdf")
        return safePdfCall(file) { apiClient.pdfApi.exportSuppliersPdf(PartnersExportPdfRequest(codes = codes, title = title)) }
    }

    suspend fun resetCustomerPoints(codes: List<String>, alasan: String): ApiResult<String> =
        safeJsonCall { apiClient.api.resetCustomerPoints(ResetPointsRequest(codes = codes, alasan = alasan)) }

    suspend fun extendCustomerExpired(codes: List<String>, addMonths: Int?, newExpiredDate: String?): ApiResult<String> =
        safeJsonCall {
            apiClient.api.extendCustomerExpired(
                ExtendExpiredRequest(
                    codes = codes,
                    addMonths = addMonths,
                    newExpiredDate = FlexibleJson.toIsoDateTimeOrNull(newExpiredDate)
                )
            )
        }

    suspend fun fetchCustomerLoyaltyHistory(kode: String, fallbackName: String, fallbackPoints: Int, fallbackExp: String): ApiResult<CustomerLoyaltyHistory> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getCustomerLoyaltyHistory(kode) }
        when (res) {
            is ApiResult.Success -> {
                val root = FlexibleJson.extractObject(res.data, "data", "result")
                val entries = (root?.array("history", "entries", "logs", "transactions", "items")
                    ?: FlexibleJson.extractArray(res.data, "history", "entries", "items")).map { n ->
                    LoyaltyHistoryEntry(
                        date = n.isoDate("TGL", "tanggal", "date", "createdAt", default = "-"),
                        refNo = n.str("NOTRANS", "noRef", "ref", default = "-"),
                        description = n.str("KETERANGAN", "alasan", "description", "jenis", default = "Mutasi Poin"),
                        pointsDelta = n.int("POIN", "poinDelta", "delta", "jumlah")
                    )
                }
                ApiResult.Success(
                    CustomerLoyaltyHistory(
                        customerCode = kode,
                        customerName = root?.str("namaPelanggan", "NAMA_PELANGGAN", default = fallbackName) ?: fallbackName,
                        currentPoints = root?.int("poin", "POIN", "currentPoints", default = fallbackPoints) ?: fallbackPoints,
                        expiredDate = root?.isoDate("expired", "EXPIRED", default = fallbackExp) ?: fallbackExp,
                        entries = entries
                    )
                )
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun resetEmployeePoints(codes: List<String>, alasan: String): ApiResult<String> =
        safeJsonCall { apiClient.api.resetEmployeePoints(ResetPointsRequest(codes = codes, alasan = alasan)) }

    suspend fun adjustEmployeePoints(kode: String, delta: Int, alasan: String): ApiResult<String> =
        safeJsonCall {
            apiClient.api.adjustEmployeePoints(
                kode,
                EmployeePointAdjustRequest(
                    jml = delta.toDouble(),
                    uraian = alasan.trim().ifBlank { "Penyesuaian poin karyawan" }
                )
            )
        }

    // ─── Inventory: Gudang Stock, Kartu Stok, Opname, Mutations ──────────────
    suspend fun fetchInventoryOverview(catalogItems: List<MasterItemEntity>): InventoryOverviewSummary = withContext(Dispatchers.Default) {
        val localOut = catalogItems.count { StockPolicy.isOutOfStock(it) }
        val localLow = catalogItems.count { StockPolicy.isLowStock(it) }
        val localReorder = catalogItems.count { StockPolicy.isNeedsReorder(it) }
        val localValue = catalogItems
            .filter { !StockPolicy.isService(it) && it.stock > 0 }
            .sumOf { it.stock.toLong() * it.cost.coerceAtLeast(0L) }

        if (!apiClient.hasToken()) {
            return@withContext InventoryOverviewSummary(
                totalStockValue = localValue,
                outOfStockCount = localOut,
                lowStockCount = localLow,
                needsReorderCount = localReorder,
                fromServer = false
            )
        }

        val (summaryRes, valRes) = coroutineScope {
            val sDef = async { safeJsonCall { apiClient.api.getItemsSummary(includeInactive = false, refresh = false) } }
            val vDef = async { safeJsonCall { apiClient.api.getAnalyticsReport(reportKey = "stock-valuation", limit = 1) } }
            sDef.await() to vDef.await()
        }
        val parsed = HomeDashboardParser.parseStockSummary(
            itemsSummaryJson = (summaryRes as? ApiResult.Success)?.data,
            stockValuationJson = (valRes as? ApiResult.Success)?.data
        )
        InventoryOverviewSummary(
            totalStockValue = parsed?.stockValue ?: localValue,
            outOfStockCount = localOut,
            lowStockCount = parsed?.lowStockCount ?: localLow,
            needsReorderCount = localReorder,
            fromServer = parsed != null
        )
    }

    suspend fun fetchGudangStock(
        gudang: String?,
        query: String?,
        page: Int = 1,
        limit: Int = 50,
        sortBy: String? = null,
        sortDir: String? = null
    ): ApiResult<PagedListResult<GudangStockRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall {
            apiClient.api.getGudangStock(
                gudang = gudang?.takeIf { it.isNotBlank() && it != "Semua" }?.let {
                    MasterLookupStore.current.resolveWarehouseCodeOrFallback(it)
                },
                q = query?.takeIf { it.isNotBlank() },
                page = page,
                limit = limit,
                sortBy = sortBy,
                sortDir = sortDir
            )
        }
        when (res) {
            is ApiResult.Success -> {
                val lookup = MasterLookupStore.current
                val rows = FlexibleJson.extractArray(res.data, "items", "data", "rows").map { n ->
                    val rawGudang = n.str("KODE_GUDANG", "kodeGudang", "gudang", default = "")
                    GudangStockRow(
                        kodeBarang = n.str("KODE_BARANG", "kodeBarang", "kode"),
                        namaBarang = n.str("NAMA_BARANG", "namaBarang", "nama"),
                        kodeGudang = lookup.resolveWarehouseName(rawGudang, fallback = rawGudang),
                        stokAkhir = n.dbl("STOK_AKHIR", "stokAkhir", "stok", "stock"),
                        satuan = lookup.resolveUnitName(n.str("SATUAN", "satuan", default = "PCS"))
                    )
                }
                ApiResult.Success(PagedListResult(rows = rows, hasMore = extractHasMore(res.data, rows.size, limit)))
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun fetchGudangStockMap(
        kodeGudang: String,
        maxPages: Int = 4,
        pageSize: Int = 200
    ): ApiResult<Map<String, Int>> = withContext(Dispatchers.Default) {
        val resolved = MasterLookupStore.current.resolveWarehouseCodeOrFallback(kodeGudang)
            ?: kodeGudang.substringBefore(" - ").trim()
        if (resolved.isBlank()) return@withContext ApiResult.Success(emptyMap())
        val map = LinkedHashMap<String, Int>()
        for (page in 1..maxPages) {
            when (val res = fetchGudangStock(gudang = resolved, query = null, page = page, limit = pageSize)) {
                is ApiResult.Success -> {
                    res.data.rows.forEach { row ->
                        if (row.kodeBarang.isNotBlank()) {
                            map[row.kodeBarang.uppercase()] = row.stokAkhir.toInt()
                        }
                    }
                    if (!res.data.hasMore || res.data.rows.isEmpty()) break
                }
                is ApiResult.Unauthorized -> return@withContext res
                is ApiResult.HttpError -> return@withContext if (map.isNotEmpty()) ApiResult.Success(map) else res
                is ApiResult.NetworkError -> return@withContext if (map.isNotEmpty()) ApiResult.Success(map) else res
            }
        }
        ApiResult.Success(map)
    }

    suspend fun fetchKartuStok(
        kodeBarang: String,
        page: Int = 1,
        limit: Int = 40,
        sortBy: String? = "tgl_trans",
        sortDir: String? = "desc"
    ): ApiResult<PagedListResult<KartuStokRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall {
            apiClient.api.getKartuStok(
                kodeBarang = kodeBarang.trim(),
                page = page,
                limit = limit,
                sortBy = sortBy,
                sortDir = sortDir
            )
        }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "items", "data", "rows").map { n ->
                    val masuk = n.dbl("STOK_MASUK", "masuk", "MASUK")
                    val keluar = n.dbl("STOK_KELUAR", "keluar", "KELUAR")
                    KartuStokRow(
                        tanggal = n.isoDate("TGL_TRANS", "tglTrans", "tanggal", default = "-"),
                        noTrans = n.str("NOTRANS", "NO_TRANS", "noTrans", default = "-"),
                        periodeAtauJenis = n.str("KODE_PERIODE", "JENIS_TRANS", "jenis", "keterangan", default = "-"),
                        masuk = masuk,
                        keluar = keluar,
                        saldoAkhir = n.dbl("STOK_AKHIR", "stokAkhir", "saldo")
                    )
                }
                ApiResult.Success(PagedListResult(rows = rows, hasMore = extractHasMore(res.data, rows.size, limit)))
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun submitStockOpnameBatch(kodeGudang: String, keterangan: String, items: Map<String, Int>): ApiResult<String> {
        val payload = StockAdjustmentRequest(
            kodeGudang = MasterLookupStore.current.resolveWarehouseCodeOrFallback(kodeGudang)
                ?: MasterLookupStore.current.defaultWarehouseCode()
                ?: kodeGudang.substringBefore(" - ").trim(),
            keterangan = keterangan.ifBlank { "Stok Opname Mobile" },
            items = items.map { (code, qty) -> StockAdjustmentItem(kodeBarang = code, stokFisik = qty.toDouble()) }
        )
        return safeJsonCall { apiClient.api.postStockAdjustment(payload) }
    }

    suspend fun submitWarehouseMutation(req: WarehouseMutationRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.postWarehouseMutation(req) }

    suspend fun fetchBranchMutations(): ApiResult<List<BranchMutationRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getBranchMutations() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "items", "data", "rows").map { n ->
                    BranchMutationRow(
                        noTrans = n.str("NOTRANS", "noTrans", "id", default = "-"),
                        tanggal = n.isoDate("TGL_TRANS", "tglTrans", "tanggal", default = "-"),
                        jenis = n.str("JENIS", "jenis", default = "KIRIM"),
                        cabangAsal = n.str("CABANG_ASAL", "cabangAsal", default = "-"),
                        cabangTujuan = n.str("CABANG_TUJUAN", "cabangTujuan", default = "-"),
                        catatan = n.str("CATATAN", "catatan", "keterangan", default = "")
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun submitBranchMutation(req: BranchMutationRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.postBranchMutation(req) }

    // ─── Promo & Voucher (4 Kategori: Qty, Promo, Total, Bonus) ─────────────
    suspend fun fetchPromos(): ApiResult<List<PromoQtyRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getPromos() }
        when (res) {
            is ApiResult.Success -> {
                val root = FlexibleJson.extractObject(res.data, "data", "result")
                val combined = mutableListOf<PromoQtyRow>()

                fun parseRows(arr: List<JsonNode>, cat: PromoCategory) {
                    arr.forEach { n ->
                        val potRp = n.lng("POTONGAN_RP", "potonganRp", "POTONGAN", "DISKON_RP", "NOMINAL")
                        val potPct = n.dbl("POTONGAN_PERSEN", "potonganPersen", "DISKON_PERSEN", "DISKON")
                        val hrgSat = n.lng("HARGA_SATUAN", "hargaSatuan", "HRG_PROMO", "HARGA_PROMO")
                        val bonusKode = n.str("KODE_BONUS", "BARANG_BONUS", "NAMA_BONUS")
                        val bonusQty = n.dbl("JML_BONUS", "QTY_BONUS")
                        val nilaiLabel = when {
                            cat == PromoCategory.BONUS && bonusKode.isNotBlank() ->
                                "Gratis ${if (bonusQty > 0) "${bonusQty.toInt()}x " else ""}$bonusKode"
                            potRp > 0 -> "-${FormatUtils.formatRupiah(potRp)}"
                            potPct > 0 -> "-${potPct.toInt()}%"
                            hrgSat > 0 -> "Harga ${FormatUtils.formatRupiah(hrgSat)}"
                            else -> n.str("JENIS_DISKON", "jenisDiskon", "KETERANGAN", default = cat.label)
                        }
                        val dari = n.isoDate("DARI_TGL", "dariTgl", "TGL_MULAI", "tglMulai")
                        val sampai = n.isoDate("SAMPAI_TGL", "sampaiTgl", "TGL_AKHIR", "tglAkhir")
                        val kode = n.str("KODE_BARANG", "kodeBarang", "KODE_PROMO", "KODE", default = if (cat == PromoCategory.TOTAL) "TOTAL BELANJA" else "-")
                        val minTotal = n.lng("MIN_TOTAL", "MIN_BELANJA", "TOTAL_MIN")
                        val jumlah = when {
                            cat == PromoCategory.TOTAL && minTotal > 0L -> minTotal.toDouble()
                            else -> n.dbl("JUMLAH", "jumlah", "QTY_MIN", "MIN_QTY", default = 1.0)
                        }
                        combined += PromoQtyRow(
                            kodeBarang = kode,
                            namaBarang = n.str("NAMA_BARANG", "namaBarang", "NAMA_PROMO", "KETERANGAN", default = ""),
                            jenisDiskon = n.str("JENIS_DISKON", "jenisDiskon", default = cat.label),
                            operator = n.str("OPERATOR", "operator", default = ">="),
                            jumlah = jumlah,
                            nilaiLabel = nilaiLabel,
                            periodeLabel = if (dari.isNotBlank() && sampai.isNotBlank()) "$dari s/d $sampai" else n.str("JENIS_PERIODE", "jenisPeriode", default = "Berlaku Terus"),
                            isActive = n.bool("STATUS", "status", "AKTIF", default = true),
                            category = cat
                        )
                    }
                }

                parseRows(root?.array("diskonJumlah", "DiskonJumlah", "qtyDiskon").orEmpty(), PromoCategory.QTY)
                parseRows(root?.array("diskonPromo", "DiskonPromo", "promo").orEmpty(), PromoCategory.PROMO)
                parseRows(root?.array("diskonTotal", "DiskonTotal", "total").orEmpty(), PromoCategory.TOTAL)
                parseRows(root?.array("bonus", "Bonus", "barangBonus").orEmpty(), PromoCategory.BONUS)

                if (combined.isEmpty()) {
                    parseRows(FlexibleJson.extractArray(res.data, "diskonJumlah", "promos", "items", "data"), PromoCategory.QTY)
                }
                ApiResult.Success(combined)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun savePromoQty(req: PromoQtyRequest): ApiResult<String> =
        safeJsonCall {
            val normalized = req.copy(
                dariTgl = FlexibleJson.toIsoDateTimeOrNull(req.dariTgl)
                    ?: "${com.example.ui.FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                sampaiTgl = FlexibleJson.toIsoDateTimeOrNull(req.sampaiTgl)
                    ?: "2099-12-31T23:59:59"
            )
            apiClient.api.savePromoQty(normalized)
        }

    suspend fun fetchVouchers(): ApiResult<List<VoucherRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getVouchers() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "vouchers", "items", "data").map { n ->
                    VoucherRow(
                        kodeVoucher = n.str("KODE_VOUCHER", "kodeVoucher", "kode", default = "-"),
                        nilai = n.lng("NILAI", "nilai", "nominal"),
                        kuota = n.int("JML", "jml", "kuota", default = 1),
                        tglMulai = n.isoDate("TGL_MULAI", "tglMulai", default = "-"),
                        tglAkhir = n.isoDate("TGL_AKHIR", "tglAkhir", default = "-"),
                        isActive = n.bool("STATUS", "status", "AKTIF", default = true)
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun saveVoucher(req: VoucherRequest): ApiResult<String> =
        safeJsonCall {
            val normalized = req.copy(
                tglMulai = FlexibleJson.toIsoDateTimeOrNull(req.tglMulai)
                    ?: "${com.example.ui.FilterDateUtils.REFERENCE_TODAY_ISO}T00:00:00",
                tglAkhir = FlexibleJson.toIsoDateTimeOrNull(req.tglAkhir)
                    ?: "2099-12-31T23:59:59"
            )
            apiClient.api.saveVoucher(normalized)
        }

    // ─── Master Reference Entities (8 Entitas di Menu Lainnya) ───────────────
    suspend fun fetchMasterReferences(type: ReferenceEntityType): ApiResult<List<ReferenceRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getMasterReferences(type.endpointKey) }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, type.endpointKey, "items", "data").map { n ->
                    val kode = when (type) {
                        ReferenceEntityType.DIVISIONS -> n.str("KODE_DIVISI", "kodeDivisi", "kode", "id")
                        ReferenceEntityType.GROUPS -> n.str("KODE_KELOMPOK", "kodeKelompok", "kode", "id")
                        ReferenceEntityType.UNITS -> n.str("KODE_SATUAN", "kodeSatuan", "satuan", "kode", "id")
                        ReferenceEntityType.WAREHOUSES -> n.str("KODE_GUDANG", "kodeGudang", "kode", "id")
                        ReferenceEntityType.RACKS -> n.str("KODE_RAK", "kodeRak", "kode", "id")
                        ReferenceEntityType.BANKS -> n.str("KODE_BANK", "kodeBank", "kode", "id")
                        ReferenceEntityType.BRANCHES -> n.str("KODE_CABANG", "kodeCabang", "kode", "id")
                        ReferenceEntityType.SERVICES -> n.str("KODE_SERVICE", "kodeService", "kode", "id")
                    }
                    val nama = when (type) {
                        ReferenceEntityType.DIVISIONS -> n.str("NAMA_DIVISI", "namaDivisi", "nama", "name", default = kode)
                        ReferenceEntityType.GROUPS -> n.str("NAMA_KELOMPOK", "namaKelompok", "nama", "name", default = kode)
                        ReferenceEntityType.UNITS -> n.str("NAMA_SATUAN", "namaSatuan", "nama", "name", default = kode)
                        ReferenceEntityType.WAREHOUSES -> n.str("NAMA_GUDANG", "namaGudang", "nama", "name", default = kode)
                        ReferenceEntityType.RACKS -> n.str("NAMA_RAK", "namaRak", "nama", "name", default = kode)
                        ReferenceEntityType.BANKS -> n.str("NAMA_BANK", "namaBank", "nama", "name", default = kode)
                        ReferenceEntityType.BRANCHES -> n.str("NAMA_CABANG", "namaCabang", "nama", "name", default = kode)
                        ReferenceEntityType.SERVICES -> n.str("NAMA_SERVICE", "namaService", "nama", "name", default = kode)
                    }
                    val fee = if (type.supportsFee) n.lng("BIAYA", "biaya", "harga", "tarif") else 0L
                    val extra = when {
                        type.supportsExtraDivision -> n.str("KODE_DIVISI", "kodeDivisi", "divisi")
                        type.supportsAddress -> n.str("ALAMAT", "alamat", "kota")
                        type.supportsFee -> FormatUtils.formatRupiah(fee)
                        else -> ""
                    }
                    ReferenceRow(kode = kode, nama = nama, extraInfo = extra, fee = fee)
                }.filter { it.kode.isNotBlank() || it.nama.isNotBlank() }
                if (rows.isNotEmpty() && type != ReferenceEntityType.SERVICES) {
                    MasterLookupStore.updateReferenceTable(type, rows.map { it.kode to it.nama })
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun saveMasterReference(
        type: ReferenceEntityType,
        kode: String,
        nama: String,
        extraDivision: String = "",
        address: String = "",
        fee: Long = 0L
    ): ApiResult<String> {
        val c = kode.trim()
        val n = nama.trim()
        val payload = buildMap<String, String> {
            put("kode", c)
            put("nama", n)
            when (type) {
                ReferenceEntityType.DIVISIONS -> {
                    put("kodeDivisi", c)
                    put("namaDivisi", n)
                }
                ReferenceEntityType.GROUPS -> {
                    put("kodeKelompok", c)
                    put("namaKelompok", n)
                    if (extraDivision.isNotBlank()) put("kodeDivisi", extraDivision.trim())
                }
                ReferenceEntityType.UNITS -> {
                    put("kodeSatuan", c)
                    put("namaSatuan", n)
                }
                ReferenceEntityType.WAREHOUSES -> {
                    put("kodeGudang", c)
                    put("namaGudang", n)
                }
                ReferenceEntityType.RACKS -> {
                    put("kodeRak", c)
                    put("namaRak", n)
                }
                ReferenceEntityType.BANKS -> {
                    put("kodeBank", c)
                    put("namaBank", n)
                }
                ReferenceEntityType.BRANCHES -> {
                    put("kodeCabang", c)
                    put("namaCabang", n)
                    if (address.isNotBlank()) put("alamat", address.trim())
                }
                ReferenceEntityType.SERVICES -> {
                    put("kodeService", c)
                    put("namaService", n)
                    put("biaya", fee.toString())
                }
            }
        }
        return safeJsonCall { apiClient.api.upsertMasterReference(type.endpointKey, payload) }
    }

    suspend fun deleteMasterReference(type: ReferenceEntityType, kode: String): ApiResult<String> =
        safeJsonCall { apiClient.api.deleteMasterReference(type.endpointKey, kode.trim()) }

    // ─── Finance / Cash ──────────────────────────────────────────────────────
    suspend fun fetchPettyCash(kelompok: String): ApiResult<List<PettyCashRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getPettyCash(kelompok.trim().ifBlank { "Kantor" }) }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "items", "data", "rows").map { n ->
                    val jenis = n.str("JENIS", "jenis", default = "KELUAR")
                    val masuk = n.lng("kasMasuk", "KAS_MASUK", "masuk")
                    val keluar = n.lng("kasKeluar", "KAS_KELUAR", "keluar")
                    val rawNominal = n.lng("NOMINAL", "nominal")
                    val nominal = when {
                        rawNominal != 0L -> rawNominal
                        masuk > 0L -> masuk
                        else -> keluar
                    }
                    val isIncome = jenis.contains("MASUK", true) || jenis.contains("IN", true) || (masuk > 0L && keluar == 0L)
                    val saldo = n.lng("SALDO", "saldo", "saldoBerjalan", "SALDO_BERJALAN")
                    PettyCashRow(
                        tanggal = n.isoDate("TGL", "tgl", "tanggal", default = "-"),
                        jenis = jenis,
                        keterangan = n.str("KETERANGAN", "keterangan", "catatan", default = "-"),
                        nominal = nominal,
                        saldo = saldo,
                        isIncome = isIncome
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun savePettyCash(req: PettyCashRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.savePettyCash(req) }

    suspend fun transferCash(from: String, to: String, nominal: Double, keterangan: String): ApiResult<String> =
        safeJsonCall { apiClient.api.transferCash(from, to, nominal, keterangan) }

    suspend fun fetchShifts(): ApiResult<List<CashShiftRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getShifts() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "shifts", "items", "data").map { n ->
                    CashShiftRow(
                        tid = n.str("TID", "tid", "id", default = ""),
                        tglBuka = n.isoDate("TGL_BUKA", "tglBuka", "tanggal", default = "-"),
                        usrId = n.str("USR_ID", "usrId", "kasir", default = "-"),
                        saldoAwal = n.lng("SALDO_AWAL", "saldoAwal"),
                        tunaiAktual = n.lng("TUNAI_AKTUAL", "tunaiAktual"),
                        isOpen = n.int("STATUS", "status", default = 1) == 0
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun openShift(saldoAwal: Double, keterangan: String): ApiResult<String> =
        safeJsonCall {
            apiClient.api.openShift(
                OpenShiftRequest(saldoAwal = saldoAwal, keterangan = keterangan.trim().ifBlank { null })
            )
        }

    suspend fun closeShift(tid: String, req: CloseShiftRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.closeShift(tid, req) }

    suspend fun fetchDeposits(): ApiResult<List<CashDepositRow>> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getDeposits() }
        when (res) {
            is ApiResult.Success -> {
                val rows = FlexibleJson.extractArray(res.data, "deposits", "items", "data").map { n ->
                    CashDepositRow(
                        tanggal = n.isoDate("TGL_SETOR", "tglSetor", "tanggal", default = "-"),
                        usrId = n.str("USR_ID", "usrId", "kasir", default = "-"),
                        catatan = n.str("CATATAN", "catatan", "keterangan", default = "-"),
                        jmlSetor = n.lng("JML_SETOR", "jmlSetor", "nominal"),
                        status = n.str("STATUS", "status", default = "Setor")
                    )
                }
                ApiResult.Success(rows)
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun saveDeposit(req: SetoranKasirRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.saveDeposit(req) }

    // ─── Admin: Users, Menu Permissions, Store Settings, Logs, Backups ───────
    suspend fun fetchAdminUsers(): ApiResult<List<AdminUserRow>> = withContext(Dispatchers.Default) {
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

    suspend fun saveAdminUser(req: UserCreateUpdateRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.saveAdminUser(req) }

    suspend fun deactivateAdminUser(usrId: String): ApiResult<String> =
        safeJsonCall { apiClient.api.deactivateAdminUser(usrId) }

    suspend fun fetchAdminUserMenus(usrId: String): ApiResult<List<AdminMenuEntry>> = withContext(Dispatchers.Default) {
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

    suspend fun saveAdminUserMenus(usrId: String, entries: List<AdminMenuEntry>): ApiResult<String> =
        safeJsonCall {
            apiClient.api.saveAdminUserMenus(
                usrId,
                entries.map { UserMenuPermissionItem(idMenu = it.idMenu, tampil = if (it.enabled) 1 else 0) }
            )
        }

    suspend fun fetchStoreSettings(): ApiResult<ServerStoreSettings> = withContext(Dispatchers.Default) {
        val res = safeJsonCall { apiClient.api.getAppSettings() }
        when (res) {
            is ApiResult.Success -> {
                val n = FlexibleJson.extractObject(res.data, "data", "settings", "result")
                ApiResult.Success(
                    ServerStoreSettings(
                        namaPerusahaan = n?.str("NAMA_PERUSAHAAN", "namaPerusahaan", "storeName") ?: "",
                        alamat = n?.str("ALAMAT", "alamat") ?: "",
                        telp = n?.str("TELP", "telp", "phone") ?: "",
                        updateHrgJual = n?.bool("UPDATE_HRG_JUAL", "updateHrgJual", default = false) ?: false
                    )
                )
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun saveStoreSettings(settings: ServerStoreSettings): ApiResult<String> =
        safeJsonCall {
            apiClient.api.updateAdminStoreSettings(
                mapOf(
                    "namaPerusahaan" to settings.namaPerusahaan.trim(),
                    "alamat" to settings.alamat.trim(),
                    "telp" to settings.telp.trim(),
                    "updateHrgJual" to if (settings.updateHrgJual) "1" else "0"
                )
            )
        }

    suspend fun fetchAdminLogs(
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

    suspend fun fetchAdminBackups(): ApiResult<List<BackupFileRow>> = withContext(Dispatchers.Default) {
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

    suspend fun runAdminBackup(): ApiResult<String> = safeJsonCall { apiClient.api.runAdminBackup() }

    suspend fun closeAdminPeriod(kodePeriode: String): ApiResult<String> =
        safeJsonCall { apiClient.api.closeAdminPeriod(kodePeriode.trim()) }

    suspend fun recalcKartuStok(): ApiResult<String> =
        safeJsonCall { apiClient.api.recalcKartuStok() }

    // ─── Admin Excel 8-Sheet Export / Template / Import ──────────────────────
    suspend fun fetchAdminExcelMetadata(): ApiResult<ExcelMetadataResponse> = withContext(Dispatchers.Default) {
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

    suspend fun downloadAdminExcel(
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
                val msg = FlexibleJson.extractErrorMessage(
                    text,
                    "Server mengembalikan respons non-Excel."
                )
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
            tempFile?.let { runCatching { it.delete() } }
            ApiResult.NetworkError("Gagal mengunduh Excel: ${e.localizedMessage ?: "error tidak dikenal"}")
        }
    }

    suspend fun importAdminExcel(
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

    // ─── Auth Password & Server Next-Code / Next-PLU ─────────────────────────
    suspend fun changeMyPassword(newPassword: String): ApiResult<String> =
        safeJsonCall { apiClient.api.changePassword(SetApiPasswordRequest(newPassword = newPassword)) }

    suspend fun fetchNextItemPlu(divisi: String?, kelompok: String?): ApiResult<String> = withContext(Dispatchers.Default) {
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

    suspend fun fetchNextPartnerCode(entity: String): ApiResult<String> = withContext(Dispatchers.Default) {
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

    // ─── Bulk Pricing Server (Preview & Apply) ───────────────────────────────
    suspend fun previewBulkItemPricing(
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

    suspend fun applyBulkItemPricingServer(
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

    // ─── Item Advanced Detail: Level/Tier Pricing, Multi-Unit, Bundle ────────
    suspend fun fetchItemAdvancedDetail(kodeBarang: String): ApiResult<ItemAdvancedDetail> = withContext(Dispatchers.Default) {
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

    suspend fun saveItemPricing(kodeBarang: String, pricing: ItemPricingRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.updateItemPricing(kodeBarang.trim(), pricing) }

    suspend fun upsertItemUnit(kodeBarang: String, req: UnitConversionRequest): ApiResult<String> =
        safeJsonCall { apiClient.api.upsertItemUnit(kodeBarang.trim(), req) }

    suspend fun deleteItemUnit(kodeBarang: String, kodeSatuan: String): ApiResult<String> =
        safeJsonCall { apiClient.api.deleteItemUnit(kodeBarang.trim(), kodeSatuan.trim()) }

    suspend fun saveItemBundle(
        kodeBarang: String,
        components: List<BundleComponentRequest>,
        syncHpp: Boolean = false
    ): ApiResult<String> =
        safeJsonCall { apiClient.api.setItemBundleComponents(kodeBarang.trim(), components, syncHpp = syncHpp) }

    // ─── Entity Multipart Images (items / customers / employees) ─────────────
    suspend fun fetchEntityImageBytes(entity: String, kode: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!apiClient.hasToken() || kode.isBlank()) return@withContext null
        try {
            val resp = apiClient.api.getEntityImage(entity, kode.trim())
            if (resp.isSuccessful) {
                val bytes = resp.body()?.bytes()
                if (bytes != null && bytes.isNotEmpty()) bytes else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uploadEntityImage(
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
            } catch (_: Exception) {
                null
            }
        } ?: return ApiResult.HttpError(400, "Gagal membaca berkas gambar yang dipilih.")

        val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val part = MultipartBody.Part.createFormData("file", "${entity}_${kode.trim()}.jpg", body)
        return safeJsonCall { apiClient.api.uploadEntityImage(entity, kode.trim(), part) }
    }

    suspend fun deleteEntityImage(entity: String, kode: String): ApiResult<String> =
        safeJsonCall { apiClient.api.deleteEntityImage(entity, kode.trim()) }

    // ─── Purchasing: Low Stock Suggestions & Live Supplier Payables ──────────
    suspend fun fetchLowStockSuggestions(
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

    suspend fun fetchPayablesBySupplier(supplierCodeOrName: String): ApiResult<List<SupplierOpenPayableRow>> = withContext(Dispatchers.Default) {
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

    private fun extractHasMore(rawJson: String, fetchedCount: Int, limit: Int): Boolean {
        val root = FlexibleJson.parseRoot(rawJson) as? JSONObject ?: return fetchedCount >= limit
        val node = JsonNode(root)
        val meta = node.obj("meta", "pagination")
        if (meta != null && meta.hasAny("hasMore", "hasNext")) {
            return meta.bool("hasMore", "hasNext", default = false)
        }
        return fetchedCount >= limit
    }
}
