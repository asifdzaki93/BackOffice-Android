package com.example.ui

import com.example.data.api.ApiResult
import com.example.data.api.PettyCashRequest
import com.example.data.api.SetoranKasirRequest
import kotlinx.coroutines.launch

internal fun OperationalController.loadPettyCashImpl(kelompok: String = currentState.pettyCashGroup) {
    val clean = kelompok.trim().ifBlank { "Kantor" }
    scope.launch {
        updateState { it.copy(pettyCashGroup = clean, isPettyCashLoading = true) }
        when (val res = repo.fetchPettyCash(clean)) {
            is ApiResult.Success -> updateState { it.copy(pettyCashRows = res.data, isPettyCashLoading = false) }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isPettyCashLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState { it.copy(isPettyCashLoading = false) }
        }
    }
}

internal fun OperationalController.savePettyCashImpl(req: PettyCashRequest, onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.savePettyCash(req)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Transaksi kas ${req.jenis.lowercase()} berhasil dicatat.", false)
                loadPettyCash(req.kelompok)
                onSuccess()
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

internal fun OperationalController.transferCashImpl(
    from: String,
    to: String,
    nominal: Double,
    keterangan: String,
    onSuccess: () -> Unit
) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.transferCash(from, to, nominal, keterangan)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Transfer kas dari $from ke $to berhasil dicatat.", false)
                loadPettyCash(currentState.pettyCashGroup)
                onSuccess()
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

internal fun OperationalController.loadDepositsImpl() {
    scope.launch {
        updateState { it.copy(isDepositsLoading = true) }
        when (val res = repo.fetchDeposits()) {
            is ApiResult.Success -> updateState { it.copy(deposits = res.data, isDepositsLoading = false) }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isDepositsLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState { it.copy(isDepositsLoading = false) }
        }
    }
    loadActiveDeposit()
}

internal fun OperationalController.loadActiveDepositImpl() {
    scope.launch {
        updateState { it.copy(isActiveDepositLoading = true) }
        when (val res = repo.fetchActiveDeposit()) {
            is ApiResult.Success -> updateState {
                it.copy(activeDeposit = res.data, isActiveDepositLoading = false)
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isActiveDepositLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError, is ApiResult.NetworkError -> updateState {
                it.copy(isActiveDepositLoading = false)
            }
        }
    }
}

internal fun OperationalController.loadDepositReceiptImpl(noTrans: String) {
    scope.launch {
        updateState {
            it.copy(
                isDepositReceiptLoading = true,
                depositReceiptError = null,
                depositReceiptPayload = null
            )
        }
        when (val res = repo.fetchDepositReceiptPayload(noTrans)) {
            is ApiResult.Success -> updateState {
                it.copy(
                    depositReceiptPayload = res.data,
                    isDepositReceiptLoading = false,
                    depositReceiptError = null
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isDepositReceiptLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(isDepositReceiptLoading = false, depositReceiptError = res.message)
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(isDepositReceiptLoading = false, depositReceiptError = res.message)
            }
        }
    }
}

internal fun OperationalController.clearDepositReceiptImpl() {
    updateState {
        it.copy(depositReceiptPayload = null, isDepositReceiptLoading = false, depositReceiptError = null)
    }
}

internal fun OperationalController.loadSaleReceiptImpl(noTrans: String) {
    scope.launch {
        updateState {
            it.copy(
                isSaleReceiptLoading = true,
                saleReceiptError = null,
                saleReceiptPayload = null
            )
        }
        when (val res = repo.fetchSaleReceiptPayload(noTrans)) {
            is ApiResult.Success -> updateState {
                it.copy(
                    saleReceiptPayload = res.data,
                    isSaleReceiptLoading = false,
                    saleReceiptError = null
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSaleReceiptLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(isSaleReceiptLoading = false, saleReceiptError = res.message)
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(isSaleReceiptLoading = false, saleReceiptError = res.message)
            }
        }
    }
}

internal fun OperationalController.clearSaleReceiptImpl() {
    updateState {
        it.copy(saleReceiptPayload = null, isSaleReceiptLoading = false, saleReceiptError = null)
    }
}

internal fun OperationalController.loadCustomerStatusImpl(kode: String) {
    scope.launch {
        updateState {
            it.copy(
                isCustomerStatusLoading = true,
                customerStatusError = null,
                customerMemberStatus = null
            )
        }
        when (val res = repo.fetchCustomerStatus(kode)) {
            is ApiResult.Success -> updateState {
                it.copy(
                    customerMemberStatus = res.data,
                    isCustomerStatusLoading = false,
                    customerStatusError = null
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isCustomerStatusLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(isCustomerStatusLoading = false, customerStatusError = res.message)
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(isCustomerStatusLoading = false, customerStatusError = res.message)
            }
        }
    }
}

internal fun OperationalController.clearCustomerStatusImpl() {
    updateState {
        it.copy(customerMemberStatus = null, isCustomerStatusLoading = false, customerStatusError = null)
    }
}

internal fun OperationalController.renewCustomerMemberImpl(
    kode: String,
    months: Int = 12,
    onSuccess: () -> Unit = {}
) {
    scope.launch {
        updateState { it.copy(isRenewingMember = true) }
        when (val res = repo.renewCustomerMember(kode, months)) {
            is ApiResult.Success -> {
                updateState { it.copy(isRenewingMember = false) }
                onToast("Kartu member $kode berhasil diperpanjang $months bulan.", false)
                loadCustomerStatus(kode)
                onSuccess()
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isRenewingMember = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> {
                updateState { it.copy(isRenewingMember = false) }
                onToast(res.message, true)
            }
            is ApiResult.NetworkError -> {
                updateState { it.copy(isRenewingMember = false) }
                onToast(res.message, true)
            }
        }
    }
}

internal fun OperationalController.requireSupervisorOrRunImpl(
    isAdmin: Boolean,
    actionLabel: String,
    description: String = "",
    onAuthorized: () -> Unit
) {
    if (isAdmin) {
        onAuthorized()
        return
    }
    updateState {
        it.copy(
            supervisorPrompt = SupervisorOverridePrompt(
                actionLabel = actionLabel,
                description = description,
                onAuthorized = { _ -> onAuthorized() }
            ),
            supervisorError = null,
            isVerifyingSupervisor = false
        )
    }
}

internal fun OperationalController.submitSupervisorVerificationImpl(usrId: String, password: String) {
    val prompt = currentState.supervisorPrompt ?: return
    scope.launch {
        updateState { it.copy(isVerifyingSupervisor = true, supervisorError = null) }
        when (val res = repo.verifySupervisor(usrId, password, prompt.actionLabel)) {
            is ApiResult.Success -> {
                val info = res.data
                updateState {
                    it.copy(
                        supervisorPrompt = null,
                        isVerifyingSupervisor = false,
                        supervisorError = null,
                        lastSupervisorName = "${info.nama} (${info.usrLevel})"
                    )
                }
                onToast(info.message, false)
                prompt.onAuthorized(info.nama)
            }
            is ApiResult.Unauthorized -> {
                updateState {
                    it.copy(
                        isVerifyingSupervisor = false,
                        supervisorError = "Username atau kata sandi atasan salah. Silakan coba lagi."
                    )
                }
            }
            is ApiResult.HttpError -> updateState {
                it.copy(isVerifyingSupervisor = false, supervisorError = res.message)
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(isVerifyingSupervisor = false, supervisorError = res.message)
            }
        }
    }
}

internal fun OperationalController.dismissSupervisorPromptImpl() {
    updateState {
        it.copy(supervisorPrompt = null, isVerifyingSupervisor = false, supervisorError = null)
    }
}

internal fun OperationalController.openDepositImpl(saldoAwal: Double, keterangan: String, onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.openDeposit(saldoAwal, keterangan)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false) }
                onToast("Shift setoran kasir berhasil dibuka.", false)
                loadDeposits()
                onSuccess()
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

internal fun OperationalController.loadDepositSummaryImpl(noTrans: String) {
    scope.launch {
        updateState {
            it.copy(
                isDepositSummaryLoading = true,
                depositSummaryError = null,
                activeDepositSummary = null
            )
        }
        when (val res = repo.fetchDepositSummary(noTrans)) {
            is ApiResult.Success -> updateState {
                it.copy(
                    activeDepositSummary = res.data,
                    isDepositSummaryLoading = false,
                    depositSummaryError = null
                )
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isDepositSummaryLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(
                    isDepositSummaryLoading = false,
                    depositSummaryError = res.message
                )
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(
                    isDepositSummaryLoading = false,
                    depositSummaryError = res.message
                )
            }
        }
    }
}

internal fun OperationalController.clearDepositSummaryImpl() {
    updateState {
        it.copy(
            activeDepositSummary = null,
            isDepositSummaryLoading = false,
            depositSummaryError = null
        )
    }
}

internal fun OperationalController.simulateScanProductImpl(code: String) {
    val clean = code.trim()
    if (clean.isEmpty()) return
    scope.launch {
        updateState { it.copy(isSimScanLoading = true, simScanError = null) }
        when (val res = repo.scanItemByCode(clean)) {
            is ApiResult.Success -> updateState {
                it.copy(simScannedProduct = res.data, isSimScanLoading = false, simScanError = null)
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSimScanLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(simScannedProduct = null, isSimScanLoading = false, simScanError = res.message)
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(simScannedProduct = null, isSimScanLoading = false, simScanError = res.message)
            }
        }
    }
}

internal fun OperationalController.simulateCartPromoImpl(totalBelanja: Long) {
    scope.launch {
        updateState { it.copy(isSimCartPromoLoading = true, simCartPromoError = null) }
        when (val res = repo.fetchCartPromo(totalBelanja)) {
            is ApiResult.Success -> updateState {
                it.copy(simCartPromo = res.data, isSimCartPromoLoading = false, simCartPromoError = null)
            }
            is ApiResult.Unauthorized -> {
                updateState { it.copy(isSimCartPromoLoading = false) }
                onUnauthorized()
            }
            is ApiResult.HttpError -> updateState {
                it.copy(simCartPromo = null, isSimCartPromoLoading = false, simCartPromoError = res.message)
            }
            is ApiResult.NetworkError -> updateState {
                it.copy(simCartPromo = null, isSimCartPromoLoading = false, simCartPromoError = res.message)
            }
        }
    }
}

internal fun OperationalController.saveDepositImpl(req: SetoranKasirRequest, onSuccess: () -> Unit) {
    scope.launch {
        updateState { it.copy(isSubmitting = true) }
        when (val res = repo.saveDeposit(req)) {
            is ApiResult.Success -> {
                updateState { it.copy(isSubmitting = false, activeDepositSummary = null) }
                onToast("Setoran kasir berhasil disimpan.", false)
                loadDeposits()
                onSuccess()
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
