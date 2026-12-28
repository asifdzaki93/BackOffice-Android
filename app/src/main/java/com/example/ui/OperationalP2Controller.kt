package com.example.ui

import com.example.data.api.ApiResult
import com.example.data.api.ConsignmentRow
import com.example.data.api.ConsignmentSettleRequest
import com.example.data.api.ItemHistoryReportRow
import com.example.data.api.LoyaltyRedemptionRow
import com.example.data.api.PromoBonusRequest
import com.example.data.api.PromoCategory
import com.example.data.api.PromoGroupRequest
import com.example.data.api.PromoQtyRequest
import com.example.data.api.SalesmanCommissionRow
import com.example.data.api.ServiceOrderReportRow
import com.example.data.api.StockAdjustmentDetail
import com.example.data.api.StockAdjustmentHistoryRow
import com.example.data.api.UpdateGiroRequest
import com.example.data.api.VoucherRequest
import com.example.data.api.WarehouseMutationDetail
import com.example.data.api.WarehouseMutationHistoryRow
import com.example.data.createPromoBonus
import com.example.data.createPromoGroup
import com.example.data.createPromoTotal
import com.example.data.deletePromoBonus
import com.example.data.deletePromoGroup
import com.example.data.deletePromoQty
import com.example.data.deletePromoTotal
import com.example.data.deleteVoucher
import com.example.data.fetchConsignments
import com.example.data.fetchItemHistoryReport
import com.example.data.fetchLoyaltyRedemptionsReport
import com.example.data.fetchSalesmanCommissionReport
import com.example.data.fetchServiceOrdersReport
import com.example.data.fetchStockAdjustmentDetail
import com.example.data.fetchStockAdjustments
import com.example.data.fetchWarehouseMutationDetail
import com.example.data.fetchWarehouseMutations
import com.example.data.receiveBranchMutation
import com.example.data.settleConsignment
import com.example.data.updateGiroRemote
import com.example.data.api.ConsignmentReceiveRequest
import com.example.data.api.ConsignmentReturnRequest
import com.example.data.api.ConsignmentSettlementHistoryRow
import com.example.data.downloadConsignmentSalesPdf
import com.example.data.fetchConsignmentSettlements
import com.example.data.receiveConsignment
import com.example.data.returnConsignment
import com.example.data.updatePromoBonus
import com.example.data.updatePromoGroup
import com.example.data.updatePromoQty
import com.example.data.updatePromoTotal
import com.example.data.updateVoucher
import kotlinx.coroutines.launch

data class OperationalP2State(
    // Consignments
    val consignments: List<ConsignmentRow> = emptyList(),
    val isConsignmentsLoading: Boolean = false,
    val consignmentError: String? = null,
    val consignmentSupplierFilter: String = "",
    val consignmentFromIso: String = "",
    val consignmentToIso: String = "",
    val consignmentSettlements: List<ConsignmentSettlementHistoryRow> = emptyList(),
    val isConsignmentSettlementsLoading: Boolean = false,

    // Stock Adjustment History
    val adjustmentHistory: List<StockAdjustmentHistoryRow> = emptyList(),
    val isAdjustmentHistoryLoading: Boolean = false,
    val adjustmentHistoryError: String? = null,
    val selectedAdjustmentDetail: StockAdjustmentDetail? = null,
    val isAdjustmentDetailLoading: Boolean = false,

    // Warehouse Mutation History
    val warehouseMutationHistory: List<WarehouseMutationHistoryRow> = emptyList(),
    val isWarehouseMutationHistoryLoading: Boolean = false,
    val warehouseMutationHistoryError: String? = null,
    val selectedWarehouseMutationDetail: WarehouseMutationDetail? = null,
    val isWarehouseMutationDetailLoading: Boolean = false,

    // 4 Granular Reports
    val salesmanCommissions: List<SalesmanCommissionRow> = emptyList(),
    val loyaltyRedemptions: List<LoyaltyRedemptionRow> = emptyList(),
    val itemHistoryRows: List<ItemHistoryReportRow> = emptyList(),
    val serviceOrderReports: List<ServiceOrderReportRow> = emptyList(),
    val isGranularReportLoading: Boolean = false,
    val granularReportError: String? = null
)

// ─── Promo & Voucher CRUD ────────────────────────────────────────────────────

fun OperationalController.updatePromoQty(kode: String, req: PromoQtyRequest, onSuccess: () -> Unit) {
    runP2Mutation("Diskon Qty berhasil diperbarui.", { repo.updatePromoQty(kode, req) }) {
        loadPromos()
        onSuccess()
    }
}

fun OperationalController.savePromoGroup(
    category: PromoCategory,
    editKode: String?,
    req: PromoGroupRequest,
    onSuccess: () -> Unit
) {
    val label = if (editKode.isNullOrBlank()) "ditambahkan" else "diperbarui"
    val call: suspend () -> ApiResult<String> = when (category) {
        PromoCategory.TOTAL -> if (editKode.isNullOrBlank()) {
            { repo.createPromoTotal(req) }
        } else {
            { repo.updatePromoTotal(editKode, req) }
        }
        else -> if (editKode.isNullOrBlank()) {
            { repo.createPromoGroup(req) }
        } else {
            { repo.updatePromoGroup(editKode, req) }
        }
    }
    runP2Mutation("${category.label} berhasil $label.", call) {
        loadPromos()
        onSuccess()
    }
}

fun OperationalController.savePromoBonus(
    editKode: String?,
    req: PromoBonusRequest,
    onSuccess: () -> Unit
) {
    val label = if (editKode.isNullOrBlank()) "ditambahkan" else "diperbarui"
    val call: suspend () -> ApiResult<String> = if (editKode.isNullOrBlank()) {
        { repo.createPromoBonus(req) }
    } else {
        { repo.updatePromoBonus(editKode, req) }
    }
    runP2Mutation("Bonus Barang berhasil $label.", call) {
        loadPromos()
        onSuccess()
    }
}

fun OperationalController.deletePromo(category: PromoCategory, kode: String, onSuccess: () -> Unit = {}) {
    val call: suspend () -> ApiResult<String> = when (category) {
        PromoCategory.QTY -> { { repo.deletePromoQty(kode) } }
        PromoCategory.PROMO -> { { repo.deletePromoGroup(kode) } }
        PromoCategory.TOTAL -> { { repo.deletePromoTotal(kode) } }
        PromoCategory.BONUS -> { { repo.deletePromoBonus(kode) } }
    }
    runP2Mutation("Promo berhasil dihapus.", call) {
        loadVouchers()
        onSuccess()
    }
}

fun OperationalController.updateVoucher(kode: String, req: VoucherRequest, onSuccess: () -> Unit) {
    runP2Mutation("Voucher $kode berhasil diperbarui.", { repo.updateVoucher(kode, req) }) {
        loadVouchers()
        onSuccess()
    }
}

fun OperationalController.deleteVoucher(kode: String, onSuccess: () -> Unit = {}) {
    runP2Mutation("Voucher $kode berhasil dihapus.", { repo.deleteVoucher(kode) }) {
        loadVouchers()
        onSuccess()
    }
}

// ─── Giro Edit & Consignment ─────────────────────────────────────────────────

fun OperationalController.updateGiro(
    noBg: String,
    req: UpdateGiroRequest,
    onSuccess: () -> Unit
) {
    runP2Mutation("Bilyet Giro $noBg berhasil diperbarui.", { repo.updateGiroRemote(noBg, req) }) {
        onSuccess()
    }
}

fun OperationalController.loadConsignments(
    supplier: String? = null,
    from: String? = null,
    to: String? = null
) {
    val filter = supplier ?: state.value.p2.consignmentSupplierFilter
    val fromVal = from ?: state.value.p2.consignmentFromIso
    val toVal = to ?: state.value.p2.consignmentToIso
    scope.launch {
        updateState {
            it.copy(
                p2 = it.p2.copy(
                    isConsignmentsLoading = true,
                    consignmentError = null,
                    consignmentSupplierFilter = filter,
                    consignmentFromIso = fromVal,
                    consignmentToIso = toVal
                )
            )
        }
        when (val res = repo.fetchConsignments(filter.ifBlank { null }, fromVal.ifBlank { null }, toVal.ifBlank { null })) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(consignments = res.data, isConsignmentsLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isConsignmentsLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isConsignmentsLoading = false, consignmentError = res.message))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isConsignmentsLoading = false, consignmentError = res.message))
            }
        }
    }
}

fun OperationalController.loadConsignmentSettlements(
    supplier: String? = null,
    from: String? = null,
    to: String? = null
) {
    val filter = supplier ?: state.value.p2.consignmentSupplierFilter
    val fromVal = from ?: state.value.p2.consignmentFromIso
    val toVal = to ?: state.value.p2.consignmentToIso
    scope.launch {
        updateState { it.copy(p2 = it.p2.copy(isConsignmentSettlementsLoading = true)) }
        when (val res = repo.fetchConsignmentSettlements(filter.ifBlank { null }, fromVal.ifBlank { null }, toVal.ifBlank { null })) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(consignmentSettlements = res.data, isConsignmentSettlementsLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isConsignmentSettlementsLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isConsignmentSettlementsLoading = false))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isConsignmentSettlementsLoading = false))
            }
        }
    }
}

fun OperationalController.receiveConsignment(
    req: ConsignmentReceiveRequest,
    onSuccess: () -> Unit
) {
    runP2Mutation("Penerimaan konsinyasi (KN) berhasil disimpan.", { repo.receiveConsignment(req) }) {
        loadConsignments()
        onSuccess()
    }
}

fun OperationalController.returnConsignment(
    req: ConsignmentReturnRequest,
    onSuccess: () -> Unit
) {
    runP2Mutation("Retur konsinyasi (KR) berhasil disimpan.", { repo.returnConsignment(req) }) {
        loadConsignments()
        onSuccess()
    }
}

fun OperationalController.settleConsignment(
    req: ConsignmentSettleRequest,
    onSuccess: () -> Unit
) {
    runP2Mutation("Settlement konsinyasi berhasil dicatat.", { repo.settleConsignment(req) }) {
        loadConsignments()
        loadConsignmentSettlements()
        onSuccess()
    }
}

fun OperationalController.shareConsignmentSalesPdf(
    context: android.content.Context,
    supplierCode: String? = null,
    onError: (String) -> Unit = {}
) {
    val fromVal = state.value.p2.consignmentFromIso.ifBlank { null }
    val toVal = state.value.p2.consignmentToIso.ifBlank { null }
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.downloadConsignmentSalesPdf(
            cacheDir = context.cacheDir,
            from = fromVal,
            to = toVal,
            supplierCode = supplierCode
        )) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                try {
                    com.example.data.ReportExporter.shareFile(
                        context = context,
                        file = res.data,
                        mimeType = "application/pdf",
                        chooserTitle = "Bagikan Laporan Konsinyasi"
                    )
                } catch (e: android.content.ActivityNotFoundException) {
                    onError("Tidak ada aplikasi untuk membuka atau membagikan PDF.")
                } catch (e: IllegalArgumentException) {
                    onError(e.message ?: "Gagal menyiapkan berkas PDF untuk dibagikan.")
                }
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onError(res.message)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onError(res.message)
            }
        }
    }
}

// ─── Inventory History & Branch Mutation Receive ─────────────────────────────

fun OperationalController.loadStockAdjustmentHistory() {
    scope.launch {
        updateState {
            it.copy(p2 = it.p2.copy(isAdjustmentHistoryLoading = true, adjustmentHistoryError = null))
        }
        when (val res = repo.fetchStockAdjustments()) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(adjustmentHistory = res.data, isAdjustmentHistoryLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isAdjustmentHistoryLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isAdjustmentHistoryLoading = false, adjustmentHistoryError = res.message))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isAdjustmentHistoryLoading = false, adjustmentHistoryError = res.message))
            }
        }
    }
}

fun OperationalController.loadStockAdjustmentDetail(noTrans: String) {
    scope.launch {
        updateState {
            it.copy(p2 = it.p2.copy(isAdjustmentDetailLoading = true, selectedAdjustmentDetail = null))
        }
        when (val res = repo.fetchStockAdjustmentDetail(noTrans)) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(selectedAdjustmentDetail = res.data, isAdjustmentDetailLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isAdjustmentDetailLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(p2 = it.p2.copy(isAdjustmentDetailLoading = false)) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(p2 = it.p2.copy(isAdjustmentDetailLoading = false)) }
                onToast(res.message, true)
            }
        }
    }
}

fun OperationalController.clearAdjustmentDetail() {
    updateState { it.copy(p2 = it.p2.copy(selectedAdjustmentDetail = null, isAdjustmentDetailLoading = false)) }
}

fun OperationalController.loadWarehouseMutationHistory() {
    scope.launch {
        updateState {
            it.copy(
                p2 = it.p2.copy(
                    isWarehouseMutationHistoryLoading = true,
                    warehouseMutationHistoryError = null
                )
            )
        }
        when (val res = repo.fetchWarehouseMutations()) {
            is ApiResult.Success -> updateState {
                it.copy(
                    p2 = it.p2.copy(
                        warehouseMutationHistory = res.data,
                        isWarehouseMutationHistoryLoading = false
                    )
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isWarehouseMutationHistoryLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(
                    p2 = it.p2.copy(
                        isWarehouseMutationHistoryLoading = false,
                        warehouseMutationHistoryError = res.message
                    )
                )
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(
                    p2 = it.p2.copy(
                        isWarehouseMutationHistoryLoading = false,
                        warehouseMutationHistoryError = res.message
                    )
                )
            }
        }
    }
}

fun OperationalController.loadWarehouseMutationDetail(kodeMutasi: String) {
    scope.launch {
        updateState {
            it.copy(
                p2 = it.p2.copy(
                    isWarehouseMutationDetailLoading = true,
                    selectedWarehouseMutationDetail = null
                )
            )
        }
        when (val res = repo.fetchWarehouseMutationDetail(kodeMutasi)) {
            is ApiResult.Success -> updateState {
                it.copy(
                    p2 = it.p2.copy(
                        selectedWarehouseMutationDetail = res.data,
                        isWarehouseMutationDetailLoading = false
                    )
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isWarehouseMutationDetailLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(p2 = it.p2.copy(isWarehouseMutationDetailLoading = false)) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(p2 = it.p2.copy(isWarehouseMutationDetailLoading = false)) }
                onToast(res.message, true)
            }
        }
    }
}

fun OperationalController.clearWarehouseMutationDetail() {
    updateState {
        it.copy(p2 = it.p2.copy(selectedWarehouseMutationDetail = null, isWarehouseMutationDetailLoading = false))
    }
}

fun OperationalController.confirmReceiveBranchMutation(kodeMutasi: String, onSuccess: () -> Unit = {}) {
    runP2Mutation("Mutasi cabang $kodeMutasi dikonfirmasi diterima.", { repo.receiveBranchMutation(kodeMutasi) }) {
        loadBranchMutations()
        onAfterStockChanged()
        onSuccess()
    }
}

// ─── 4 Granular Reports ──────────────────────────────────────────────────────

fun OperationalController.loadSalesmanCommissionReport(from: String?, to: String?) {
    scope.launch {
        updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = true, granularReportError = null)) }
        when (val res = repo.fetchSalesmanCommissionReport(from, to)) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(salesmanCommissions = res.data, isGranularReportLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
        }
    }
}

fun OperationalController.loadLoyaltyRedemptionsReport(from: String?, to: String?) {
    scope.launch {
        updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = true, granularReportError = null)) }
        when (val res = repo.fetchLoyaltyRedemptionsReport(from, to)) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(loyaltyRedemptions = res.data, isGranularReportLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
        }
    }
}

fun OperationalController.loadItemHistoryReport(kodeBarang: String, limit: Int = 100) {
    scope.launch {
        updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = true, granularReportError = null)) }
        when (val res = repo.fetchItemHistoryReport(kodeBarang, limit)) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(itemHistoryRows = res.data, isGranularReportLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
        }
    }
}

fun OperationalController.loadServiceOrdersReport(from: String?, to: String?, status: String? = null) {
    scope.launch {
        updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = true, granularReportError = null)) }
        when (val res = repo.fetchServiceOrdersReport(from, to, status)) {
            is ApiResult.Success -> updateState {
                it.copy(p2 = it.p2.copy(serviceOrderReports = res.data, isGranularReportLoading = false))
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(p2 = it.p2.copy(isGranularReportLoading = false)) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(p2 = it.p2.copy(isGranularReportLoading = false, granularReportError = res.message))
            }
        }
    }
}

// ─── Shared Helper ───────────────────────────────────────────────────────────

private fun OperationalController.runP2Mutation(
    successMessage: String,
    block: suspend () -> ApiResult<String>,
    onDone: () -> Unit
) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = block()) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(successMessage, false)
                onDone()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSubmitting = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isSubmitting = false) }
                onToast(res.message, true)
            }
        }
    }
}
