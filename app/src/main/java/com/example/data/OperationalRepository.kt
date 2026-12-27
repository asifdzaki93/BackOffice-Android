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
import com.example.data.api.CartPromoBonusItem
import com.example.data.api.CartPromoResult
import com.example.data.api.CashDepositRow
import com.example.data.api.CashDepositSummary
import com.example.data.api.CashReportDenomLine
import com.example.data.api.CashReportReceiptPayload
import com.example.data.api.CustomerLoyaltyHistory
import com.example.data.api.CustomerMemberStatus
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
import com.example.data.api.OpenDepositRequest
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
import com.example.data.api.SupervisorVerificationResult
import com.example.data.api.SupplierOpenPayableRow
import com.example.data.api.ThermalReceiptLineItem
import com.example.data.api.ThermalReceiptPayload
import com.example.data.api.ThermalReceiptVoucherSlip
import com.example.data.api.UnitConversionRequest
import com.example.data.api.UnitConversionRow
import com.example.data.api.UserCreateUpdateRequest
import com.example.data.api.UserMenuPermissionItem
import com.example.data.api.VerifySupervisorRequest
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
    internal val apiClient: KasirApiClient,
    internal val dao: BackOfficeDao? = null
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
                    val rawBonuses = node.array("bonusItems", "BARANG_BONUS", "barangBonus", "bonus")
                    val bonuses = rawBonuses.mapNotNull { b ->
                        val bKode = b.str("KODE_BARANG", "kodeBarang", "kode", default = "")
                        val bNama = b.str("NAMA_BARANG", "namaBarang", "nama", default = bKode)
                        if (bKode.isBlank() && bNama.isBlank()) null
                        else CartPromoBonusItem(
                            kodeBarang = bKode,
                            namaBarang = bNama,
                            qty = b.dbl("QTY", "qty", "JML", "jml", default = 1.0),
                            satuan = lookup.resolveUnitName(b.str("SATUAN", "satuan", default = "PCS"))
                        )
                    }
                    val satuanJual = lookup.resolveUnitName(node.str("SATUAN", "satuan", default = "PCS"))
                    val satuanDasarRaw = node.str("SATUAN_DASAR", "satuanDasar", "BASE_UNIT", "baseUnit", default = "")
                    val satuanDasar = if (satuanDasarRaw.isNotBlank()) lookup.resolveUnitName(satuanDasarRaw) else satuanJual
                    ApiResult.Success(
                        ScannedProductResult(
                            kodeBarang = kode.ifBlank { clean },
                            barcode = node.str("BARCODE", "barcode", "BARCODE1", "barcode1", "KODE_CARI", default = clean),
                            namaBarang = nama.ifBlank { kode },
                            satuan = satuanJual,
                            rak = lookup.resolveRackName(node.str("KODE_RAK", "kodeRak", "rak", default = "-")),
                            stokSistem = node.int("STOK", "STOK_AKHIR", "stok", "stock"),
                            hargaJual = node.lng("HRG_JUAL", "hrgJual", "hargaJual", "price"),
                            barcode2 = node.str(
                                "BARCODE2", "barcode2", "barcodePabrik", "BARCODE_PABRIK",
                                "sBarcode", "S_BARCODE", "barcodeSatuan", "BARCODE_SATUAN",
                                "ean", "EAN",
                                default = ""
                            ),
                            alias = node.str("ALIAS", "alias", "namaPendek", default = ""),
                            satuanDasar = satuanDasar,
                            jmlKonversi = node.int("JML_KONVERSI", "jmlKonversi", "KONVERSI", "konversi", default = 1).coerceAtLeast(1),
                            sumberHarga = node.str("SUMBER_HARGA", "sumberHarga", "PROMO_LABEL", "promoLabel", "jenisHarga", default = ""),
                            bonusItems = bonuses
                        )
                    )
                }
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun fetchCartPromo(totalBelanja: Long): ApiResult<CartPromoResult> = withContext(Dispatchers.Default) {
        val cleanTotal = totalBelanja.coerceAtLeast(0L)
        val res = safeJsonCall { apiClient.api.getCartPromo(cleanTotal.toDouble()) }
        when (res) {
            is ApiResult.Success -> {
                val root = FlexibleJson.extractObject(res.data, "data", "result", "promo")
                if (root == null) {
                    ApiResult.Success(CartPromoResult(totalBelanja = cleanTotal))
                } else {
                    val lookup = MasterLookupStore.current
                    val rawBonuses = root.array("bonusItems", "BARANG_BONUS", "barangBonus", "bonus", "items")
                    val bonuses = rawBonuses.mapNotNull { b ->
                        val bKode = b.str("KODE_BARANG", "kodeBarang", "kode", default = "")
                        val bNama = b.str("NAMA_BARANG", "namaBarang", "nama", default = bKode)
                        if (bKode.isBlank() && bNama.isBlank()) null
                        else CartPromoBonusItem(
                            kodeBarang = bKode,
                            namaBarang = bNama,
                            qty = b.dbl("QTY", "qty", "JML", "jml", default = 1.0),
                            satuan = lookup.resolveUnitName(b.str("SATUAN", "satuan", default = "PCS"))
                        )
                    }
                    ApiResult.Success(
                        CartPromoResult(
                            totalBelanja = cleanTotal,
                            diskonNominal = root.lng("DISKON_NOMINAL", "diskonNominal", "DISKON", "diskon", "discountAmount", "discount"),
                            diskonPersen = root.dbl("DISKON_PERSEN", "diskonPersen", "PERSEN", "persen", "discountPercent"),
                            keterangan = root.str("KETERANGAN", "keterangan", "NAMA_PROMO", "namaPromo", "label", "message", default = ""),
                            voucherCode = root.str("KODE_VOUCHER", "kodeVoucher", "voucherCode", default = ""),
                            bonusItems = bonuses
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
                val entries = (root?.array("items", "history", "entries", "logs", "transactions")
                    ?: FlexibleJson.extractArray(res.data, "items", "history", "entries")).map { n ->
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

    suspend fun fetchCustomerStatus(kode: String): ApiResult<CustomerMemberStatus> = withContext(Dispatchers.Default) {
        val clean = kode.trim()
        if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Kode pelanggan kosong.")
        val res = safeJsonCall { apiClient.api.getCustomerStatus(clean) }
        when (res) {
            is ApiResult.Success -> {
                val n = FlexibleJson.extractObject(res.data, "data", "status", "customer", "result")
                    ?: return@withContext ApiResult.HttpError(404, "Status member tidak ditemukan.")
                val batas = n.lng("BATAS_KREDIT", "batasKredit", "limitKredit")
                val piutang = n.lng("PIUTANG_BERJALAN", "piutangBerjalan", "totalPiutang", "saldoPiutang")
                val sisa = if (n.hasAny("SISA_BATAS_KREDIT", "sisaBatasKredit")) {
                    n.lng("SISA_BATAS_KREDIT", "sisaBatasKredit")
                } else {
                    (batas - piutang).coerceAtLeast(0L)
                }
                val ageVal = if (n.hasAny("AGE", "age", "umur", "UMUR")) n.int("AGE", "age", "umur", "UMUR") else null
                ApiResult.Success(
                    CustomerMemberStatus(
                        kodePelanggan = n.str("KODE_PELANGGAN", "kodePelanggan", "kode", default = clean),
                        namaPelanggan = n.str("NAMA_PELANGGAN", "namaPelanggan", "nama"),
                        level = n.str("LEVEL", "level", "PLEVEL", "pLevel", "plevel", default = "Reguler"),
                        poin = n.int("POIN", "poin", "totalPoin"),
                        expiredDate = n.isoDate("EXPIRED", "expired", "expiredDate", default = ""),
                        isExpired = n.bool("IS_EXPIRED", "isExpired", "expiredFlag", default = false),
                        isBirthdayToday = n.bool("IS_BIRTHDAY_TODAY", "isBirthdayToday", "ulangTahunHariIni", default = false),
                        age = ageVal?.takeIf { it > 0 },
                        batasKredit = batas,
                        piutangBerjalan = piutang,
                        sisaBatasKredit = sisa
                    )
                )
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun renewCustomerMember(kode: String, months: Int = 12): ApiResult<String> = withContext(Dispatchers.Default) {
        val clean = kode.trim()
        if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Kode pelanggan kosong.")
        val safeMonths = months.coerceIn(1, 60)
        safeJsonCall { apiClient.api.renewCustomerMember(clean, safeMonths) }
    }

    suspend fun verifySupervisor(
        usrId: String,
        password: String,
        action: String
    ): ApiResult<SupervisorVerificationResult> = withContext(Dispatchers.Default) {
        val cleanId = usrId.trim()
        if (cleanId.isEmpty() || password.isEmpty()) {
            return@withContext ApiResult.HttpError(400, "Username atasan dan kata sandi wajib diisi.")
        }
        val res = safeJsonCall {
            apiClient.api.verifySupervisor(VerifySupervisorRequest(usrId = cleanId, password = password, action = action))
        }
        when (res) {
            is ApiResult.Success -> {
                val n = FlexibleJson.extractObject(res.data, "data", "supervisor", "user", "result")
                val verified = n?.bool("VERIFIED", "verified", "authorized", "success", default = true) ?: true
                val level = n?.str("USR_LEVEL", "usrLevel", "level", default = "Supervisor") ?: "Supervisor"
                val id = n?.str("USR_ID", "usrId", "id", default = cleanId) ?: cleanId
                val nama = n?.str("NAMA_KARYAWAN", "namaKaryawan", "displayName", "nama", default = id) ?: id
                val msg = n?.str("MESSAGE", "message", default = "") ?: ""
                if (verified) {
                    ApiResult.Success(
                        SupervisorVerificationResult(
                            verified = true,
                            usrId = id,
                            nama = nama,
                            usrLevel = level,
                            message = msg.ifBlank { "Disetujui oleh $nama ($level)." }
                        )
                    )
                } else {
                    ApiResult.HttpError(403, msg.ifBlank { "Akun ini tidak memiliki izin atasan atau admin." })
                }
            }
            is ApiResult.Unauthorized -> res
            is ApiResult.HttpError -> res
            is ApiResult.NetworkError -> res
        }
    }

    suspend fun fetchSaleReceiptPayload(noTrans: String): ApiResult<ThermalReceiptPayload> = withContext(Dispatchers.Default) {
        val clean = noTrans.trim()
        if (clean.isEmpty()) return@withContext ApiResult.HttpError(400, "Nomor transaksi kosong.")
        val res = safeJsonCall { apiClient.api.getSaleReceiptPayload(clean) }
        when (res) {
            is ApiResult.Success -> {
                val root = FlexibleJson.extractObject(res.data, "data", "receipt", "payload", "result")
                    ?: return@withContext ApiResult.HttpError(404, "Payload struk tidak tersedia.")
                val storeNode = root.obj("store", "toko", "settings", "perusahaan")
                val headerNode = root.obj("header", "sale", "transaksi") ?: root
                val summaryNode = root.obj("summary", "totals", "ringkasan") ?: headerNode
                val items = root.array("items", "details", "lines", "detil").map { itNode ->
                    val qty = itNode.dbl("QTY", "qty", "QTY_JUAL", "qtyJual", default = 1.0)
                    val unitPrice = itNode.lng("HRG_JUAL", "hrgJual", "HRG_JUAL2", "hrgJual2", "harga", "price")
                    val subtotal = if (itNode.hasAny("SUBTOTAL", "subtotal", "TOTAL", "total")) {
                        itNode.lng("SUBTOTAL", "subtotal", "TOTAL", "total")
                    } else {
                        (qty * unitPrice).toLong()
                    }
                    ThermalReceiptLineItem(
                        name = itNode.str("NAMA_STRUK", "namaStruk", "NAMA_BARANG", "namaBarang", "nama", "name", default = "-"),
                        qty = qty,
                        unit = itNode.str("SATUAN_JUAL", "satuanJual", "SATUAN", "satuan", default = ""),
                        unitPrice = unitPrice,
                        discount = itNode.lng("DISKON", "diskon", "diskonNominal"),
                        subtotal = subtotal,
                        alias = itNode.str("ALIAS", "alias", default = "")
                    )
                }
                val voucherNode = root.obj("promoVoucher", "PROMO_VOUCHER", "voucherSlip", "VOUCHER_SLIP")
                val voucherSlip = voucherNode?.let { vn ->
                    val kodeV = vn.str("KODE_VOUCHER", "kodeVoucher", "kode", "code")
                    if (kodeV.isBlank()) null else ThermalReceiptVoucherSlip(
                        kodeVoucher = kodeV,
                        nominal = vn.lng("NOMINAL", "nominal", "nilai", "value"),
                        minBelanja = vn.lng("MIN_BELANJA", "minBelanja", "minBeli"),
                        berlakuSd = vn.isoDate("BERLAKU_SD", "berlakuSd", "expired", "tglExpired", default = ""),
                        keterangan = vn.str("KETERANGAN", "keterangan", "label")
                    )
                }
                val headerLines = listOf(
                    root.str("HEADER1", "header1", "headerStruk1"),
                    root.str("HEADER2", "header2", "headerStruk2"),
                    root.str("HEADER3", "header3", "headerStruk3")
                ).filter { it.isNotBlank() }.ifEmpty {
                    storeNode?.let { s ->
                        listOf(
                            s.str("HEADER1", "header1", "headerStruk1"),
                            s.str("HEADER2", "header2", "headerStruk2"),
                            s.str("HEADER3", "header3", "headerStruk3")
                        ).filter { it.isNotBlank() }
                    }.orEmpty()
                }
                val footerLines = listOf(
                    root.str("FOOTER1", "footer1", "footerStruk1"),
                    root.str("FOOTER2", "footer2", "footerStruk2"),
                    root.str("FOOTER3", "footer3", "footerStruk3")
                ).filter { it.isNotBlank() }.ifEmpty {
                    storeNode?.let { s ->
                        listOf(
                            s.str("FOOTER1", "footer1", "footerStruk1"),
                            s.str("FOOTER2", "footer2", "footerStruk2"),
                            s.str("FOOTER3", "footer3", "footerStruk3")
                        ).filter { it.isNotBlank() }
                    }.orEmpty()
                }
                val grand = summaryNode.lng("GRAND_TOTAL", "grandTotal", "TOTAL_JUAL", "totalJual", "total")
                val dibayar = summaryNode.lng("DIBAYAR", "dibayar", "jmlBayar", "bayar")
                val kembali = if (summaryNode.hasAny("KEMBALI", "kembali", "kembalian")) {
                    summaryNode.lng("KEMBALI", "kembali", "kembalian")
                } else {
                    (dibayar - grand).coerceAtLeast(0L)
                }
                ApiResult.Success(
                    ThermalReceiptPayload(
                        noTrans = headerNode.str("NOTRANS", "noTrans", "notrans", default = clean),
                        storeName = storeNode?.str("NAMA_PERUSAHAAN", "namaPerusahaan", "storeName")
                            ?: root.str("NAMA_PERUSAHAAN", "namaPerusahaan", "storeName"),
                        storeAddress = storeNode?.str("ALAMAT", "alamat", "storeAddress")
                            ?: root.str("ALAMAT", "alamat", "storeAddress"),
                        storePhone = storeNode?.str("TELP", "telp", "phone")
                            ?: root.str("TELP", "telp", "phone"),
                        headerLines = headerLines,
                        footerLines = footerLines,
                        fieldNamaStruk = root.str("FIELDNAMASTRUK", "fieldNamaStruk", default = storeNode?.str("FIELDNAMASTRUK", "fieldNamaStruk").orEmpty()),
                        tanggal = headerNode.isoDate("TGL", "tgl", "TGL_TRANS", "tglTrans", "tanggal", default = "-"),
                        kasir = headerNode.str("KASIR", "kasir", "KODE_KARYAWAN", "usrId", default = "-"),
                        pelanggan = headerNode.str("NAMA_PELANGGAN", "namaPelanggan", "pelanggan", "customer", default = "Tunai"),
                        caraBayar = headerNode.str("CARA_BAYAR", "caraBayar", "metode", default = "Tunai"),
                        items = items,
                        subtotal = summaryNode.lng("SUBTOTAL", "subtotal", default = items.sumOf { it.subtotal }),
                        diskon = summaryNode.lng("DISKON", "diskon", "POTONGAN", "potongan"),
                        pajak = summaryNode.lng("PAJAK", "pajak", "PPN", "ppn"),
                        pembulatan = summaryNode.lng("PEMBULATAN", "pembulatan"),
                        grandTotal = grand,
                        dibayar = dibayar,
                        kembali = kembali,
                        totalPoinPelanggan = root.int("TOTAL_POIN_PELANGGAN", "totalPoinPelanggan", "poinPelanggan", default = headerNode.int("TOTAL_POIN_PELANGGAN", "totalPoinPelanggan")),
                        poinDidapat = root.int("POIN_DIDAPAT", "poinDidapat", "poinTrans", default = headerNode.int("POIN_DIDAPAT", "poinDidapat")),
                        promoVoucher = voucherSlip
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
    suspend fun fetchInventoryOverview(
        catalogItems: List<MasterItemEntity>,
        lastOpnameAccuracyPercent: Int? = null,
        lastOpnameCountedCount: Int = 0
    ): InventoryOverviewSummary = withContext(Dispatchers.Default) {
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
                fromServer = false,
                lastOpnameAccuracyPercent = lastOpnameAccuracyPercent,
                lastOpnameCountedCount = lastOpnameCountedCount,
                assetValueUsesLocalFallback = localValue > 0L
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
        val serverVal = parsed?.stockValue?.takeIf { it > 0L }
        val resolvedValue = serverVal ?: localValue
        InventoryOverviewSummary(
            totalStockValue = resolvedValue,
            outOfStockCount = localOut,
            lowStockCount = parsed?.lowStockCount ?: localLow,
            needsReorderCount = localReorder,
            fromServer = parsed != null,
            lastOpnameAccuracyPercent = lastOpnameAccuracyPercent,
            lastOpnameCountedCount = lastOpnameCountedCount,
            assetValueUsesLocalFallback = serverVal == null && localValue > 0L,
            outOfStockUsesLocal = parsed != null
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

    fun observeGudangStockCache(): kotlinx.coroutines.flow.Flow<List<GudangStockCacheEntity>> =
        dao?.observeGudangStockCache() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun getGudangStockCacheMeta(): Pair<Int, Long> = withContext(Dispatchers.Default) {
        val d = dao ?: return@withContext (0 to 0L)
        val count = d.countGudangStockCache()
        val updated = d.getGudangStockCacheLastUpdated() ?: 0L
        count to updated
    }

    suspend fun clearGudangStockCache() = withContext(Dispatchers.Default) {
        dao?.clearGudangStockCache()
    }

    /**
     * Menarik seluruh halaman stok per gudang di latar belakang secara bertahap (batch ringan)
     * ke cache lokal Room (`gudang_stock_cache`) agar filter, pencarian, dan Select All
     * ribuan SKU berjalan instan meniru pola Master Barang.
     */
    suspend fun syncAllGudangStockToCache(
        pageSize: Int = 200,
        maxPages: Int = 200,
        onProgress: (loadedCount: Int, page: Int, latestRows: List<GudangStockCacheEntity>) -> Unit = { _, _, _ -> }
    ): ApiResult<Int> = withContext(Dispatchers.Default) {
        val syncStartedAt = System.currentTimeMillis()
        var totalLoaded = 0
        var lastPageReached = false
        for (page in 1..maxPages) {
            val res = safeJsonCall {
                apiClient.api.getGudangStock(
                    gudang = null,
                    q = null,
                    page = page,
                    limit = pageSize,
                    sortBy = null,
                    sortDir = null
                )
            }
            when (res) {
                is ApiResult.Success -> {
                    val lookup = MasterLookupStore.current
                    val batch = FlexibleJson.extractArray(res.data, "items", "data", "rows").mapNotNull { n ->
                        val kodeBarang = n.str("KODE_BARANG", "kodeBarang", "kode").trim().uppercase()
                        if (kodeBarang.isEmpty()) return@mapNotNull null
                        val rawGudang = n.str("KODE_GUDANG", "kodeGudang", "gudang", default = "").trim()
                        val kodeGudangNorm = rawGudang.uppercase()
                        GudangStockCacheEntity(
                            kodeBarang = kodeBarang,
                            kodeGudang = kodeGudangNorm,
                            warehouseLabel = lookup.resolveWarehouseName(rawGudang, fallback = rawGudang),
                            namaBarang = n.str("NAMA_BARANG", "namaBarang", "nama"),
                            stokAkhir = n.dbl("STOK_AKHIR", "stokAkhir", "stok", "stock"),
                            satuan = lookup.resolveUnitName(n.str("SATUAN", "satuan", default = "PCS")),
                            updatedAtMillis = syncStartedAt
                        )
                    }
                    if (batch.isNotEmpty()) {
                        dao?.upsertGudangStockCache(batch)
                        totalLoaded += batch.size
                        onProgress(totalLoaded, page, batch)
                    }
                    val hasMore = extractHasMore(res.data, batch.size, pageSize) && batch.isNotEmpty()
                    if (!hasMore) {
                        lastPageReached = true
                        break
                    }
                }
                is ApiResult.Unauthorized -> return@withContext res
                is ApiResult.HttpError -> return@withContext if (totalLoaded > 0) ApiResult.Success(totalLoaded) else res
                is ApiResult.NetworkError -> return@withContext if (totalLoaded > 0) ApiResult.Success(totalLoaded) else res
            }
        }
        if (lastPageReached && totalLoaded > 0) {
            dao?.deleteStaleGudangStockCache(syncStartedAt)
        }
        ApiResult.Success(totalLoaded)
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

    suspend fun submitQuickStockAdjustment(
        kodeGudang: String,
        kodeBarang: String,
        stokFisik: Int,
        alasan: String,
        catatan: String
    ): ApiResult<String> {
        val cleanReason = alasan.trim()
        if (cleanReason.isEmpty()) {
            return ApiResult.HttpError(400, "Alasan penyesuaian stok wajib dipilih.")
        }
        val cleanNote = catatan.trim()
        val auditNote = if (cleanNote.isNotEmpty()) {
            "Koreksi Cepat [$cleanReason] • $cleanNote"
        } else {
            "Koreksi Cepat [$cleanReason]"
        }
        val payload = StockAdjustmentRequest(
            kodeGudang = MasterLookupStore.current.resolveWarehouseCodeOrFallback(kodeGudang)
                ?: MasterLookupStore.current.defaultWarehouseCode()
                ?: kodeGudang.substringBefore(" - ").trim(),
            keterangan = auditNote,
            items = listOf(StockAdjustmentItem(kodeBarang = kodeBarang.trim(), stokFisik = stokFisik.coerceAtLeast(0).toDouble()))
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
                        noTrans = n.str("KODE_MUTASI", "kodeMutasi", "NOTRANS", "noTrans", "id", default = "-"),
                        tanggal = n.isoDate("TGL_TRANS", "tglTrans", "TGL", "tanggal", default = "-"),
                        jenis = n.str("JENIS", "jenis", default = "KIRIM"),
                        cabangAsal = n.str("CABANG_ASAL", "cabangAsal", default = "-"),
                        cabangTujuan = n.str("CABANG_TUJUAN", "cabangTujuan", default = "-"),
                        catatan = n.str("CATATAN", "catatan", "keterangan", default = ""),
                        status = n.str("STATUS", "status", default = "")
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
                        val potPctStr = n.str("POTONGAN_PERSEN", "potonganPersen", "DISKON_PERSEN", "DISKON")
                        val potPct = n.dbl("POTONGAN_PERSEN", "potonganPersen", "DISKON_PERSEN", "DISKON")
                        val hrgSat = n.lng("HARGA_SATUAN", "hargaSatuan", "HRG_PROMO", "HARGA_PROMO")
                        val bonusKode = n.str("KODE_BONUS", "kodeBonus", "BARANG_BONUS", "NAMA_BONUS")
                        val bonusQty = n.dbl("JML_BONUS", "jmlBonus", "QTY_BONUS")
                        val nilaiLabel = when {
                            cat == PromoCategory.BONUS && bonusKode.isNotBlank() ->
                                "Gratis ${if (bonusQty > 0) "${bonusQty.toInt()}x " else ""}$bonusKode"
                            potRp > 0 -> "-${FormatUtils.formatRupiah(potRp)}"
                            potPct > 0 -> "-${potPct.toInt()}%"
                            hrgSat > 0 -> "Harga ${FormatUtils.formatRupiah(hrgSat)}"
                            else -> n.str("JENIS_DISKON", "jenisDiskon", "KETERANGAN", "keterangan", default = cat.label)
                        }
                        val dari = n.isoDate("DARI_TGL", "dariTgl", "TGL_MULAI", "tglMulai")
                        val sampai = n.isoDate("SAMPAI_TGL", "sampaiTgl", "TGL_AKHIR", "tglAkhir")
                        val kodePromo = n.str("KODE_PROMO", "kodePromo", "KODE", "kode", default = "")
                        val kode = n.str("KODE_BARANG", "kodeBarang", "KODE_PROMO", "kodePromo", "KODE", "kode", default = if (cat == PromoCategory.TOTAL) "TOTAL BELANJA" else "-")
                        val minTotal = n.lng("MIN_TOTAL", "minTotal", "MIN_BELANJA", "TOTAL_MIN")
                        val jumlah = when {
                            cat == PromoCategory.TOTAL && minTotal > 0L -> minTotal.toDouble()
                            else -> n.dbl("JUMLAH", "jumlah", "QTY_MIN", "MIN_QTY", default = 1.0)
                        }
                        combined += PromoQtyRow(
                            kodeBarang = kode,
                            namaBarang = n.str("NAMA_BARANG", "namaBarang", "NAMA_PROMO", "namaPromo", "KETERANGAN", "keterangan", default = ""),
                            jenisDiskon = n.str("JENIS_DISKON", "jenisDiskon", default = cat.label),
                            operator = n.str("OPERATOR", "operator", default = ">="),
                            jumlah = jumlah,
                            nilaiLabel = nilaiLabel,
                            periodeLabel = if (dari.isNotBlank() && sampai.isNotBlank()) "$dari s/d $sampai" else n.str("JENIS_PERIODE", "jenisPeriode", default = "Berlaku Terus"),
                            isActive = n.bool("STATUS", "status", "AKTIF", "aktif", default = true),
                            category = cat,
                            kodePromo = kodePromo,
                            dariTgl = dari,
                            sampaiTgl = sampai,
                            potonganRp = potRp.toDouble(),
                            potonganPersen = potPctStr,
                            hargaSatuan = hrgSat.toDouble(),
                            kodeBonus = bonusKode,
                            jmlBonus = bonusQty,
                            minTotal = minTotal.toDouble(),
                            keterangan = n.str("KETERANGAN", "keterangan", default = "")
                        )
                    }
                }

                parseRows(root?.array("qtyDiscounts", "diskonJumlah", "DiskonJumlah", "qtyDiskon").orEmpty(), PromoCategory.QTY)
                parseRows(root?.array("promoDiscounts", "diskonPromo", "DiskonPromo", "promo").orEmpty(), PromoCategory.PROMO)
                parseRows(root?.array("totalDiscounts", "diskonTotal", "DiskonTotal", "total").orEmpty(), PromoCategory.TOTAL)
                parseRows(root?.array("bonusItems", "bonus", "Bonus", "barangBonus").orEmpty(), PromoCategory.BONUS)

                if (combined.isEmpty()) {
                    parseRows(FlexibleJson.extractArray(res.data, "qtyDiscounts", "diskonJumlah", "promos", "items", "data"), PromoCategory.QTY)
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
                        isActive = n.bool("STATUS", "status", "AKTIF", default = true),
                        penukaran = n.int("PENUKARAN", "penukaran", "terpakai", default = 0)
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

    // ─── Finance / Cash (delegated to OperationalFinanceRepositoryDelegate) ──
    suspend fun fetchPettyCash(kelompok: String): ApiResult<List<PettyCashRow>> =
        fetchPettyCashImpl(kelompok)

    suspend fun savePettyCash(req: PettyCashRequest): ApiResult<String> =
        savePettyCashImpl(req)

    suspend fun transferCash(from: String, to: String, nominal: Double, keterangan: String): ApiResult<String> =
        transferCashImpl(from, to, nominal, keterangan)

    suspend fun fetchDeposits(): ApiResult<List<CashDepositRow>> =
        fetchDepositsImpl()

    suspend fun openDeposit(saldoAwal: Double, keterangan: String): ApiResult<String> =
        openDepositImpl(saldoAwal, keterangan)

    suspend fun fetchDepositSummary(noTrans: String): ApiResult<CashDepositSummary> =
        fetchDepositSummaryImpl(noTrans)

    suspend fun fetchActiveDeposit(): ApiResult<CashDepositRow?> =
        fetchActiveDepositImpl()

    suspend fun fetchDepositReceiptPayload(noTrans: String): ApiResult<CashReportReceiptPayload> =
        fetchDepositReceiptPayloadImpl(noTrans)

    suspend fun saveDeposit(req: SetoranKasirRequest): ApiResult<String> =
        saveDepositImpl(req)

    // ─── Admin & Excel (delegated to OperationalAdminExcelRepositoryDelegate) ─
    suspend fun fetchAdminUsers(): ApiResult<List<AdminUserRow>> =
        fetchAdminUsersImpl()

    suspend fun saveAdminUser(req: UserCreateUpdateRequest): ApiResult<String> =
        saveAdminUserImpl(req)

    suspend fun deactivateAdminUser(usrId: String): ApiResult<String> =
        deactivateAdminUserImpl(usrId)

    suspend fun fetchAdminUserMenus(usrId: String): ApiResult<List<AdminMenuEntry>> =
        fetchAdminUserMenusImpl(usrId)

    suspend fun saveAdminUserMenus(usrId: String, entries: List<AdminMenuEntry>): ApiResult<String> =
        saveAdminUserMenusImpl(usrId, entries)

    suspend fun fetchStoreSettings(): ApiResult<ServerStoreSettings> =
        fetchStoreSettingsImpl()

    suspend fun saveStoreSettings(settings: ServerStoreSettings): ApiResult<String> =
        saveStoreSettingsImpl(settings)

    suspend fun fetchAdminLogs(
        query: String? = null,
        page: Int = 1,
        limit: Int = 50,
        sortDesc: Boolean = true
    ): ApiResult<PagedListResult<AuditLogRow>> =
        fetchAdminLogsImpl(query, page, limit, sortDesc)

    suspend fun fetchAdminBackups(): ApiResult<List<BackupFileRow>> =
        fetchAdminBackupsImpl()

    suspend fun runAdminBackup(): ApiResult<String> =
        runAdminBackupImpl()

    suspend fun closeAdminPeriod(kodePeriode: String): ApiResult<String> =
        closeAdminPeriodImpl(kodePeriode)

    suspend fun recalcKartuStok(): ApiResult<String> =
        recalcKartuStokImpl()

    suspend fun fetchAdminExcelMetadata(): ApiResult<ExcelMetadataResponse> =
        fetchAdminExcelMetadataImpl()

    suspend fun downloadAdminExcel(
        kind: ExcelTransferKind,
        sheets: String,
        format: String,
        includeInactive: Boolean,
        targetDir: File
    ): ApiResult<DownloadedExcelPayload> =
        downloadAdminExcelImpl(kind, sheets, format, includeInactive, targetDir)

    suspend fun importAdminExcel(
        file: File,
        fileName: String,
        format: String,
        dryRun: Boolean,
        sheets: String,
        updateExisting: Boolean,
        updateStock: Boolean
    ): ApiResult<ExcelImportResult> =
        importAdminExcelImpl(file, fileName, format, dryRun, sheets, updateExisting, updateStock)

    // ─── Auth, Pricing, Media & Purchasing (delegated to OperationalCatalogRepositoryDelegate) ─
    suspend fun changeMyPassword(newPassword: String): ApiResult<String> =
        changeMyPasswordImpl(newPassword)

    suspend fun fetchNextItemPlu(divisi: String?, kelompok: String?): ApiResult<String> =
        fetchNextItemPluImpl(divisi, kelompok)

    suspend fun fetchNextPartnerCode(entity: String): ApiResult<String> =
        fetchNextPartnerCodeImpl(entity)

    suspend fun previewBulkItemPricing(
        codes: List<String>,
        mode: String,
        value: Double,
        roundingStep: Int
    ): ApiResult<List<BulkPricingPreviewRow>> =
        previewBulkItemPricingImpl(codes, mode, value, roundingStep)

    suspend fun applyBulkItemPricingServer(
        codes: List<String>,
        mode: String,
        value: Double,
        roundingStep: Int
    ): ApiResult<String> =
        applyBulkItemPricingServerImpl(codes, mode, value, roundingStep)

    suspend fun fetchItemAdvancedDetail(kodeBarang: String): ApiResult<ItemAdvancedDetail> =
        fetchItemAdvancedDetailImpl(kodeBarang)

    suspend fun saveItemPricing(kodeBarang: String, pricing: ItemPricingRequest): ApiResult<String> =
        saveItemPricingImpl(kodeBarang, pricing)

    suspend fun upsertItemUnit(kodeBarang: String, req: UnitConversionRequest): ApiResult<String> =
        upsertItemUnitImpl(kodeBarang, req)

    suspend fun deleteItemUnit(kodeBarang: String, kodeSatuan: String): ApiResult<String> =
        deleteItemUnitImpl(kodeBarang, kodeSatuan)

    suspend fun saveItemBundle(
        kodeBarang: String,
        components: List<BundleComponentRequest>,
        syncHpp: Boolean = false
    ): ApiResult<String> =
        saveItemBundleImpl(kodeBarang, components, syncHpp)

    suspend fun fetchEntityImageBytes(entity: String, kode: String): ByteArray? =
        fetchEntityImageBytesImpl(entity, kode)

    suspend fun uploadEntityImage(
        context: Context,
        entity: String,
        kode: String,
        uri: Uri
    ): ApiResult<String> =
        uploadEntityImageImpl(context, entity, kode, uri)

    suspend fun deleteEntityImage(entity: String, kode: String): ApiResult<String> =
        deleteEntityImageImpl(entity, kode)

    suspend fun fetchLowStockSuggestions(
        supplierCodeOrName: String? = null,
        divisi: String? = null,
        kelompok: String? = null
    ): ApiResult<List<LowStockSuggestionRow>> =
        fetchLowStockSuggestionsImpl(supplierCodeOrName, divisi, kelompok)

    suspend fun fetchPayablesBySupplier(supplierCodeOrName: String): ApiResult<List<SupplierOpenPayableRow>> =
        fetchPayablesBySupplierImpl(supplierCodeOrName)

    internal fun extractHasMore(rawJson: String, fetchedCount: Int, limit: Int): Boolean {
        val root = FlexibleJson.parseRoot(rawJson) as? JSONObject ?: return fetchedCount >= limit
        val node = JsonNode(root)
        val meta = node.obj("meta", "pagination")
        if (meta != null && meta.hasAny("hasMore", "hasNext")) {
            return meta.bool("hasMore", "hasNext", default = false)
        }
        return fetchedCount >= limit
    }
}
