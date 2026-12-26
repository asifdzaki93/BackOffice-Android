package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PrintableTransactionDoc
import com.example.data.ReportExporter
import com.example.data.TransactionExporter
import com.example.ui.ActiveSheet
import com.example.ui.AppDestination
import com.example.ui.BulkActionType
import com.example.ui.FilterDateUtils
import com.example.ui.MainViewModel
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackOfficeSheetHost(
    sheet: ActiveSheet?,
    selectedCount: Int,
    labelSize: String,
    printerDpi: String,
    viewModel: MainViewModel
) {
    if (sheet == null) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = FluentTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val purchaseOrders by viewModel.purchaseOrders.collectAsStateWithLifecycle()
    val installments by viewModel.installments.collectAsStateWithLifecycle()
    val purchasePriceHistory by viewModel.purchasePriceHistory.collectAsStateWithLifecycle()
    val opState by viewModel.operational.state.collectAsStateWithLifecycle()
    var thermalSaleReceiptTarget by remember { mutableStateOf<com.example.data.SaleEntity?>(null) }

    val supplierNames = suppliers.map { it.name }.filter { it.isNotBlank() }.distinct()
    val selectedItems = items.filter { it.id in uiState.selectedItemIds }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeSheet() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
        if (sheet is ActiveSheet.GoodsReceipt) {
            val whNames = com.example.data.api.MasterLookupStore.current.warehouses.codeToName.values.distinct()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            GoodsReceiptSheet(
                draft = sheet.draft,
                catalogItems = items,
                suppliers = suppliers,
                warehouseOptions = whNames,
                aiBaseUrl = prefs.aiBaseUrl,
                aiApiKey = prefs.effectiveAiApiKey,
                aiApiKeyOverride = prefs.aiApiKey,
                aiKeyFromSecrets = prefs.isAiApiKeyFromSecrets,
                aiModel = prefs.aiModel,
                isAiScanning = uiState.isAiScanningReceipt,
                aiStatusBanner = uiState.aiScanStatusBanner,
                aiNeedsConfig = uiState.aiScanNeedsConfig,
                isBusy = uiState.isBulkBusy,
                submitStepLabel = uiState.goodsReceiptSubmitStep,
                submitError = uiState.goodsReceiptSubmitError,
                onDraftChange = { viewModel.updateActiveGoodsReceiptDraft(it) },
                onScanReceiptUri = { uri, draft -> viewModel.scanReceiptPhotoForDraft(context, uri, draft) },
                onSaveAiConfig = { base, key, model -> viewModel.saveAiProviderConfig(base, key, model) },
                onDismissAiBanner = { viewModel.dismissAiScanBanner() },
                onCancel = {
                    if (sheet.draft.source == com.example.data.ai.GoodsReceiptSource.PO) {
                        val poMatch = purchaseOrders.firstOrNull { it.poNumber == sheet.draft.poNumber }
                        if (poMatch != null) viewModel.openSheet(ActiveSheet.PoDetail(poMatch))
                        else viewModel.closeSheet()
                    } else {
                        viewModel.closeSheet()
                    }
                },
                onSubmitManual = { finalized -> viewModel.submitGoodsReceiptDraft(finalized) }
            )
            return@ModalBottomSheet
        }
        if (sheet is ActiveSheet.BundleEditor) {
            BundleEditorSheetContent(
                item = sheet.item,
                initialDetail = sheet.initialDetail,
                catalogItems = items,
                isBusy = uiState.isBulkBusy,
                onLoadAdvancedDetail = { kode -> viewModel.fetchItemAdvancedDetail(kode) },
                onCancel = {
                    if (sheet.returnToItemEditor) {
                        if (uiState.destination == AppDestination.MASTER_EDITOR) {
                            viewModel.closeSheet()
                        } else {
                            viewModel.openSheet(ActiveSheet.ItemEditor(sheet.item))
                        }
                    } else {
                        viewModel.openSheet(ActiveSheet.ItemDetail(sheet.item))
                    }
                },
                onSave = { components, syncHpp ->
                    viewModel.saveItemBundle(sheet.item.id, components, syncHpp = syncHpp) { ok ->
                        if (ok) {
                            val updatedItem = items.firstOrNull { it.id == sheet.item.id } ?: sheet.item
                            if (sheet.returnToItemEditor) {
                                if (uiState.destination == AppDestination.MASTER_EDITOR) {
                                    viewModel.closeSheet()
                                } else {
                                    viewModel.openSheet(ActiveSheet.ItemEditor(updatedItem))
                                }
                            } else {
                                viewModel.openSheet(ActiveSheet.ItemDetail(updatedItem))
                            }
                        }
                    }
                }
            )
            return@ModalBottomSheet
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp)
        ) {
            when (sheet) {
                ActiveSheet.Profile -> ProfileSheetContent(
                    displayName = uiState.authUserName,
                    roleLabel = uiState.authUserRole,
                    onOpenSettings = {
                        viewModel.closeSheet()
                        viewModel.navigateTo(AppDestination.SETTINGS)
                    },
                    onChangePassword = { viewModel.openSheet(ActiveSheet.ChangePassword) },
                    onLogout = { viewModel.logout() }
                )

                ActiveSheet.ChangePassword -> ChangePasswordSheetContent(
                    usrId = uiState.authUsrId.ifBlank { uiState.authUserName },
                    isBusy = uiState.isBulkBusy,
                    onCancel = { viewModel.closeSheet() },
                    onSubmit = { newPwd -> viewModel.changePassword(newPwd) {} }
                )

                is ActiveSheet.ItemDetail -> ProductDetailSheetContent(
                    item = sheet.item,
                    catalogItems = items,
                    onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                    onLoadAdvancedDetail = { kode -> viewModel.fetchItemAdvancedDetail(kode) },
                    onManageBundle = { adv ->
                        viewModel.openSheet(ActiveSheet.BundleEditor(sheet.item, adv, returnToItemEditor = false))
                    },
                    onEdit = { viewModel.openMasterEditorForItem(sheet.item) },
                    onViewKartuStok = {
                        viewModel.closeSheet()
                        viewModel.openKartuStokForItem(sheet.item.id)
                    },
                    onPrintLabel = {
                        viewModel.clearAllMasterSelections()
                        viewModel.toggleMasterSelection(com.example.ui.MasterTab.ITEMS, sheet.item.id)
                        viewModel.openSheet(ActiveSheet.BulkAction(BulkActionType.BARCODE))
                    }
                )

                is ActiveSheet.BundleEditor -> Unit

                is ActiveSheet.ItemEditor -> ItemEditorSheetContent(
                    item = sheet.item,
                    supplierOptions = supplierNames,
                    catalogItems = items,
                    isBusy = uiState.isBulkBusy,
                    onGenerateCode = { div, grp -> viewModel.fetchNextItemPlu(div, grp) },
                    onLoadAdvancedDetail = { kode -> viewModel.fetchItemAdvancedDetail(kode) },
                    onSavePricing = { kode, req, onDone -> viewModel.saveItemPricing(kode, req, onDone) },
                    onUpsertUnit = { kode, req, onDone -> viewModel.upsertItemUnit(kode, req, onDone) },
                    onDeleteUnit = { kode, sat, onDone -> viewModel.deleteItemUnit(kode, sat, onDone) },
                    onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                    onUploadPhoto = { ctx, entity, kode, uri, onDone -> viewModel.uploadEntityImage(ctx, entity, kode, uri, onDone) },
                    onDeletePhoto = { entity, kode, onDone -> viewModel.deleteEntityImage(entity, kode, onDone) },
                    onViewKartuStok = { code -> viewModel.openKartuStokForItem(code) },
                    onOpenBundleEditor = sheet.item?.let { target ->
                        { adv -> viewModel.openSheet(ActiveSheet.BundleEditor(target, adv, returnToItemEditor = true)) }
                    },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity, saveAndNew ->
                        viewModel.saveItem(entity, isEdit = sheet.item != null, saveAndNew = saveAndNew)
                    }
                )

                is ActiveSheet.CustomerDetail -> CustomerDetailSheetContent(
                    customer = sheet.customer,
                    memberStatus = opState.customerMemberStatus,
                    isMemberStatusLoading = opState.isCustomerStatusLoading,
                    isRenewingMember = opState.isRenewingMember,
                    onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                    onLoadMemberStatus = { kode -> viewModel.operational.loadCustomerStatus(kode) },
                    onRenewMember = { kode, months -> viewModel.operational.renewCustomerMember(kode, months) },
                    onEdit = { viewModel.openMasterEditorForCustomer(sheet.customer) },
                    onViewLoyaltyHistory = { viewModel.openSheet(ActiveSheet.CustomerLoyaltyHistorySheet(sheet.customer)) },
                    onExtendExpired = {
                        viewModel.openSheet(
                            ActiveSheet.CustomerExtendExpired(
                                codes = listOf(sheet.customer.id),
                                targetLabel = "${sheet.customer.name} (${sheet.customer.id})"
                            )
                        )
                    }
                )

                is ActiveSheet.CustomerEditor -> CustomerEditorSheetContent(
                    customer = sheet.customer,
                    suggestedCode = viewModel.nextCode("C", customers.map { it.id }),
                    isBusy = uiState.isBulkBusy,
                    onGenerateCode = { viewModel.fetchNextPartnerCode("customers", "C", customers.map { it.id }) },
                    onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                    onUploadPhoto = { ctx, entity, kode, uri, onDone -> viewModel.uploadEntityImage(ctx, entity, kode, uri, onDone) },
                    onDeletePhoto = { entity, kode, onDone -> viewModel.deleteEntityImage(entity, kode, onDone) },
                    onOpenLoyalty = { cust -> viewModel.openSheet(ActiveSheet.CustomerLoyaltyHistorySheet(cust)) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity -> viewModel.saveCustomer(entity) }
                )

                ActiveSheet.CustomerBulkOptions -> {
                    val targetCount = uiState.selectedCustomerIds.size.takeIf { it > 0 } ?: customers.size
                    CustomerBulkOptionsSheetContent(
                        customerCount = targetCount,
                        onCancel = { viewModel.closeSheet() },
                        onApply = { patch -> viewModel.applyCustomerBulkPatch(patch) },
                        onExportCsv = {
                            viewModel.exportSelectedMasterCsv(context, com.example.ui.MasterTab.CUSTOMERS)
                        }
                    )
                }

                is ActiveSheet.SupplierDetail -> SupplierDetailSheetContent(
                    supplier = sheet.supplier,
                    onEdit = { viewModel.openMasterEditorForSupplier(sheet.supplier) }
                )

                is ActiveSheet.SupplierEditor -> SupplierEditorSheetContent(
                    supplier = sheet.supplier,
                    suggestedCode = viewModel.nextCode("S", suppliers.map { it.id }),
                    onGenerateCode = { viewModel.fetchNextPartnerCode("suppliers", "S", suppliers.map { it.id }) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity -> viewModel.saveSupplier(entity) }
                )

                ActiveSheet.SupplierBulkOptions -> SupplierBulkOptionsSheetContent(
                    supplierCount = uiState.selectedSupplierIds.size,
                    onCancel = { viewModel.closeSheet() },
                    onApply = { patch -> viewModel.applySupplierBulkPatch(patch) }
                )

                is ActiveSheet.EmployeeDetail -> EmployeeDetailSheetContent(
                    employee = sheet.employee,
                    onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                    onEdit = { viewModel.openMasterEditorForEmployee(sheet.employee) },
                    onAdjustPoints = { viewModel.openSheet(ActiveSheet.EmployeePointAdjust(sheet.employee)) }
                )

                is ActiveSheet.EmployeeEditor -> EmployeeEditorSheetContent(
                    employee = sheet.employee,
                    suggestedCode = viewModel.nextCode("E", employees.map { it.id }),
                    isBusy = uiState.isBulkBusy,
                    onGenerateCode = { viewModel.fetchNextPartnerCode("employees", "E", employees.map { it.id }) },
                    onLoadPhotoBytes = { entity, kode -> viewModel.fetchEntityImageBytes(entity, kode) },
                    onUploadPhoto = { ctx, entity, kode, uri, onDone -> viewModel.uploadEntityImage(ctx, entity, kode, uri, onDone) },
                    onDeletePhoto = { entity, kode, onDone -> viewModel.deleteEntityImage(entity, kode, onDone) },
                    onAdjustPoints = { emp -> viewModel.openSheet(ActiveSheet.EmployeePointAdjust(emp)) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity -> viewModel.saveEmployee(entity) }
                )

                ActiveSheet.EmployeeBulkOptions -> EmployeeBulkOptionsSheetContent(
                    employeeCount = uiState.selectedEmployeeIds.size,
                    onCancel = { viewModel.closeSheet() },
                    onApply = { patch -> viewModel.applyEmployeeBulkPatch(patch) }
                )

                ActiveSheet.BulkBundleCreate -> CreateBundleFromSelectionSheetContent(
                    selectedItems = selectedItems,
                    catalogItems = items,
                    isBusy = uiState.isBulkBusy,
                    onGenerateCode = { div, grp -> viewModel.fetchNextItemPlu(div, grp) },
                    onCancel = { viewModel.closeSheet() },
                    onCreateBundle = { bundleEntity, comps ->
                        viewModel.createBundleFromSelection(bundleEntity, comps)
                    }
                )

                is ActiveSheet.MassPoSupplierConfirm -> MultiSupplierPoConfirmSheetContent(
                    selectedItems = sheet.items,
                    distinctSuppliers = sheet.distinctSuppliers,
                    allSuppliers = supplierNames,
                    recommendedSupplier = sheet.recommendedSupplier,
                    onRejectAndClearSelection = {
                        viewModel.clearAllMasterSelections()
                        viewModel.closeSheet()
                    },
                    onConfirmProceed = { targetSupplier ->
                        viewModel.confirmMassPoWithSupplier(targetSupplier, sheet.items)
                    }
                )

                is ActiveSheet.BulkDeleteConfirm -> TypedConfirmSheetContent(
                    keyword = "HAPUS ${sheet.count}",
                    message = "Anda akan menghapus permanen ${sheet.count} data ${sheet.tab.label.lowercase()} terpilih.",
                    warningNote = "Tindakan ini tidak dapat dibatalkan setelah dikonfirmasi.",
                    accentRose = colors.roseText,
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { viewModel.confirmBulkDelete(sheet.tab) }
                )

                is ActiveSheet.BulkDeactivateConfirm -> TypedConfirmSheetContent(
                    keyword = sheet.count.toString(),
                    message = "Anda akan menonaktifkan ${sheet.count} data ${sheet.tab.label.lowercase()} terpilih sekaligus.",
                    warningNote = "Data nonaktif tidak akan muncul di transaksi kasir sampai diaktifkan kembali.",
                    accentRose = colors.roseText,
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { viewModel.bulkSetMasterActiveStatus(sheet.tab, isActive = false) }
                )

                is ActiveSheet.BulkExportPicker -> BulkExportPickerSheetContent(
                    title = "Ekspor ${sheet.tab.label} Terpilih",
                    subtitle = "Pilih format dokumen untuk ${uiState.activeMasterSelectedCount} data ${sheet.tab.label.lowercase()}.",
                    supportsPdf = sheet.tab != com.example.ui.MasterTab.EMPLOYEES,
                    isBusy = uiState.isBulkBusy,
                    onExportPdf = { viewModel.exportSelectedMasterPdf(context, sheet.tab) },
                    onExportCsv = { viewModel.exportSelectedMasterCsv(context, sheet.tab) },
                    onClose = { viewModel.closeSheet() }
                )

                is ActiveSheet.CustomerExtendExpired -> CustomerExtendExpiredSheetContent(
                    targetLabel = sheet.targetLabel,
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { addMonths, newDate ->
                        viewModel.extendCustomersExpired(sheet.codes, addMonths, newDate)
                    }
                )

                is ActiveSheet.ResetPointsConfirm -> ResetPointsConfirmSheetContent(
                    title = if (sheet.isEmployee) "Reset Poin Karyawan" else "Reset Poin Member",
                    targetCount = sheet.codes.size,
                    targetLabel = sheet.targetLabel,
                    defaultReason = if (sheet.isEmployee) "Reset periode poin karyawan" else "Reset periode poin member",
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { reason ->
                        viewModel.resetSelectedPoints(sheet.isEmployee, sheet.codes, reason)
                    }
                )

                is ActiveSheet.CustomerLoyaltyHistorySheet -> CustomerLoyaltyHistorySheetContent(
                    customerCode = sheet.customer.id,
                    customerName = sheet.customer.name,
                    fallbackPoints = sheet.customer.points,
                    fallbackExpired = sheet.customer.expiryDate,
                    onFetchHistory = { viewModel.fetchCustomerLoyaltyHistory(sheet.customer) },
                    onPrintMemberCard = { viewModel.printMemberCardsPdf(context, listOf(sheet.customer.id)) },
                    onExtendExpired = {
                        viewModel.openSheet(
                            ActiveSheet.CustomerExtendExpired(
                                codes = listOf(sheet.customer.id),
                                targetLabel = "${sheet.customer.name} (${sheet.customer.id})"
                            )
                        )
                    },
                    onResetPoints = {
                        viewModel.openSheet(
                            ActiveSheet.ResetPointsConfirm(
                                isEmployee = false,
                                codes = listOf(sheet.customer.id),
                                targetLabel = "${sheet.customer.name} (${sheet.customer.id})"
                            )
                        )
                    },
                    onClose = { viewModel.closeSheet() }
                )

                is ActiveSheet.EmployeePointAdjust -> EmployeePointAdjustSheetContent(
                    employeeName = "${sheet.employee.name} (${sheet.employee.id})",
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { delta, alasan ->
                        viewModel.adjustEmployeePoints(sheet.employee, delta, alasan)
                    }
                )

                is ActiveSheet.BulkReceivePoWarehouse -> {
                    val whNames = com.example.data.api.MasterLookupStore.current.warehouses.codeToName.values.distinct()
                    BulkReceiveWarehouseSheetContent(
                        pendingCount = sheet.pendingCount,
                        warehouseOptions = whNames,
                        onCancel = { viewModel.closeSheet() },
                        onConfirm = { warehouse -> viewModel.bulkReceiveSelectedPos(warehouse) }
                    )
                }

                is ActiveSheet.BulkDeletePoConfirm -> TypedConfirmSheetContent(
                    keyword = "HAPUS ${sheet.pendingCount}",
                    message = "Anda akan menghapus permanen ${sheet.pendingCount} PO berstatus Menunggu / Dikirim.",
                    warningNote = "PO yang sudah berstatus Diterima akan otomatis dilewati.",
                    accentRose = colors.roseText,
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { viewModel.bulkDeleteSelectedPendingPos() }
                )

                is ActiveSheet.BulkAction -> when (sheet.type) {
                    BulkActionType.PRICING -> CrossEditableBulkPricingSheetContent(
                        selectedItems = selectedItems,
                        isBusy = uiState.isBulkBusy,
                        onCancel = { viewModel.closeSheet() },
                        onApplyPrices = { updates -> viewModel.applyBulkPriceUpdates(updates) }
                    )

                    BulkActionType.ATTRIBUTES -> UnifiedBulkEditSheetContent(
                        selectedCount = selectedItems.size.coerceAtLeast(selectedCount),
                        supplierOptions = supplierNames,
                        catalogItems = items,
                        isBusy = uiState.isBulkBusy,
                        onCancel = { viewModel.closeSheet() },
                        onApply = { patch -> viewModel.applyBulkAttributes(patch) }
                    )

                    BulkActionType.BARCODE, BulkActionType.PRICETAG -> {
                        val isPriceTag = sheet.type == BulkActionType.PRICETAG
                        BulkBarcodeSheetContent(
                            selectedItems = selectedItems,
                            labelSize = labelSize,
                            printerDpi = printerDpi,
                            template = if (isPriceTag) "pricetag" else "barcode_label",
                            storeName = viewModel.preferences.value.printerSettings.storeName,
                            isBusy = uiState.isBulkBusy,
                            onPreviewPdf = { req, _ ->
                                viewModel.printBarcodeOrPriceTagPdf(context, req, isPriceTag = isPriceTag, printDirect = false)
                            },
                            onPrintDirect = { req, _ ->
                                viewModel.printBarcodeOrPriceTagPdf(context, req, isPriceTag = isPriceTag, printDirect = true)
                            },
                            onClose = { viewModel.closeSheet() }
                        )
                    }
                }

                is ActiveSheet.SaleDetail -> {
                    val saleInstallments = installments
                        .filter { it.txType == "RECEIVABLE" && it.refNumber == sheet.sale.id }
                        .distinctBy { it.id }
                    val creditSummary = uiState.saleCreditSummaries[sheet.sale.id]
                    val scheduleRows = uiState.saleInstallmentSchedules[sheet.sale.id].orEmpty()
                    EnhancedSaleDetailSheet(
                        sale = sheet.sale,
                        installments = saleInstallments,
                        catalogItems = items,
                        creditSummary = creditSummary,
                        scheduleRows = scheduleRows,
                        onPrintPdf = { viewModel.openSalePdfPreview(sheet.sale) },
                        onOpenThermalReceipt = {
                            thermalSaleReceiptTarget = sheet.sale
                            viewModel.operational.loadSaleReceipt(sheet.sale.id)
                        },
                        onOpenReturn = {
                            viewModel.operational.requireSupervisorOrRun(
                                isAdmin = uiState.rbac.isUnrestricted,
                                actionLabel = "Retur Penjualan",
                                description = "Perlu persetujuan atasan untuk memproses retur nota ${sheet.sale.id}."
                            ) {
                                viewModel.openSheet(ActiveSheet.SaleReturnForm(sheet.sale))
                            }
                        },
                        onOpenInstallment = {
                            viewModel.openSheet(
                                ActiveSheet.ReceivablePaymentForm(
                                    sale = sheet.sale,
                                    selectedSetoranKe = scheduleRows.firstOrNull { !it.isPaid }?.setoranKe,
                                    scheduleRows = scheduleRows,
                                    creditSummary = creditSummary
                                )
                            )
                        },
                        onPayInstallmentRow = { row ->
                            viewModel.openSheet(
                                ActiveSheet.ReceivablePaymentForm(
                                    sale = sheet.sale,
                                    selectedSetoranKe = row.setoranKe,
                                    scheduleRows = scheduleRows,
                                    creditSummary = creditSummary
                                )
                            )
                        },
                        onClose = { viewModel.closeSheet() }
                    )
                }

                is ActiveSheet.SaleReturnForm -> TransactionReturnSheet(
                    isSaleReturn = true,
                    docNumber = sheet.sale.id,
                    partyName = sheet.sale.customer,
                    rawItems = sheet.sale.itemsList,
                    catalogItems = items,
                    isCreditDoc = sheet.sale.remainingBalance > 0L || sheet.sale.method.contains("Kredit", true),
                    onCancel = { viewModel.openSheet(ActiveSheet.SaleDetail(sheet.sale)) },
                    onSubmit = { returnedQtys, totalRet, reason, settlementMethod, tglRetur ->
                        viewModel.submitSaleReturn(sheet.sale, returnedQtys, totalRet, reason, settlementMethod, tglRetur)
                    }
                )

                is ActiveSheet.ReceivablePaymentForm -> {
                    val effectiveRows = sheet.scheduleRows.ifEmpty {
                        uiState.saleInstallmentSchedules[sheet.sale.id].orEmpty()
                    }
                    val effectiveSummary = sheet.creditSummary ?: uiState.saleCreditSummaries[sheet.sale.id]
                    ReceivableInstallmentPaymentSheet(
                        docNumber = sheet.sale.id,
                        partyName = sheet.sale.customer,
                        remainingNotaAmount = sheet.sale.remainingBalance,
                        scheduleRows = effectiveRows,
                        initialSetoranKe = sheet.selectedSetoranKe,
                        creditSummary = effectiveSummary,
                        onCancel = { viewModel.openSheet(ActiveSheet.SaleDetail(sheet.sale)) },
                        onSubmitSingle = { setoranKe, amount, maxAllowedAmount, method, dateIso, kodeBank, noRef, notes, potongan, denda ->
                            viewModel.payReceivableInstallment(
                                sale = sheet.sale,
                                amount = amount,
                                method = method,
                                notes = notes,
                                potongan = potongan,
                                denda = denda,
                                setoranKe = setoranKe,
                                dateIso = dateIso,
                                kodeBank = kodeBank,
                                noRef = noRef,
                                maxAllowedAmount = maxAllowedAmount
                            )
                        },
                        onSubmitAllTermins = { unpaidRows, method, dateIso, kodeBank, noRef, notes, potongan, denda ->
                            viewModel.payAllReceivableTermins(
                                sale = sheet.sale,
                                unpaidRows = unpaidRows,
                                method = method,
                                notes = notes,
                                potongan = potongan,
                                denda = denda,
                                dateIso = dateIso,
                                kodeBank = kodeBank,
                                noRef = noRef
                            )
                        }
                    )
                }

                is ActiveSheet.ReturnDetail -> ReturnDetailSheet(
                    ret = sheet.ret,
                    onLoadDetail = { viewModel.fetchReturnDetail(sheet.ret) },
                    onJumpToRef = {
                        if (sheet.ret.returnType == "SALE") {
                            viewModel.openReferencedSale(sheet.ret.refNumber)
                        } else {
                            viewModel.openReferencedPo(sheet.ret.refNumber)
                        }
                    },
                    onPrintPdf = { viewModel.openReturnPdfPreview(sheet.ret) },
                    onClose = { viewModel.closeSheet() }
                )

                is ActiveSheet.NewPo -> EnhancedNewPoSheet(
                    supplierOptions = supplierNames,
                    employeeOptions = employees.filter { it.isActive }.map { it.name },
                    catalogItems = items,
                    initialSupplier = sheet.prefillSupplier,
                    initialItems = sheet.prefillItems,
                    defaultReceiveImmediately = sheet.defaultReceiveImmediately,
                    initialDraftSession = sheet.initialDraftSession,
                    onOpenAiReceipt = { viewModel.openDirectReceiptAiDrawer() },
                    onPickFromMaster = { session ->
                        viewModel.startPickingItemsFromMasterForPurchaseDraft(session)
                    },
                    onFetchLowStockSuggestions = { sup -> viewModel.fetchLowStockSuggestions(sup) },
                    onCancel = {
                        viewModel.clearPurchaseDraftSession()
                        viewModel.closeSheet()
                    },
                    onCreate = { sub ->
                        viewModel.createPurchaseOrder(
                            supplier = sub.supplier,
                            warehouse = sub.warehouse,
                            paymentMethod = sub.paymentMethod,
                            eta = sub.eta,
                            notes = sub.notes,
                            itemsSummary = sub.itemsSummary,
                            total = sub.total,
                            receiveImmediately = sub.receiveImmediately,
                            noFaktur = sub.noFaktur,
                            potongan = sub.potongan,
                            biayaLain = sub.biayaLain,
                            jmlBayar = sub.jmlBayar,
                            jmlCicilan = sub.jmlCicilan,
                            dueDateIso = sub.dueDateIso,
                            assignedBuyer = sub.assignedBuyer,
                            openPdfAfterSave = sub.openPdfAfterSave
                        )
                    }
                )

                is ActiveSheet.PoDetail -> {
                    val poInstallments = installments
                        .filter { it.txType == "PAYABLE" && it.refNumber == sheet.po.poNumber }
                        .distinctBy { it.id }
                    EnhancedPoDetailSheet(
                        po = sheet.po,
                        installments = poInstallments,
                        catalogItems = items,
                        priceHistory = purchasePriceHistory,
                        onReceiveGrn = { viewModel.openPoGoodsReceipt(sheet.po) },
                        onDeletePending = { viewModel.deletePendingPo(sheet.po.poNumber) },
                        onOpenReturn = { viewModel.openSheet(ActiveSheet.PurchaseReturnForm(sheet.po)) },
                        onOpenInstallment = { viewModel.openSheet(ActiveSheet.PayablePaymentForm(sheet.po)) },
                        onPrintPdf = { viewModel.openPurchasePdfPreview(sheet.po) },
                        onClose = { viewModel.closeSheet() }
                    )
                }

                is ActiveSheet.ReceivePoDetail -> {
                    LaunchedEffect(sheet.po.poNumber) {
                        viewModel.openPoGoodsReceipt(sheet.po)
                    }
                }

                is ActiveSheet.GoodsReceipt -> Unit

                is ActiveSheet.PurchaseReturnForm -> TransactionReturnSheet(
                    isSaleReturn = false,
                    docNumber = sheet.po.poNumber,
                    partyName = sheet.po.supplier,
                    rawItems = sheet.po.itemsList,
                    catalogItems = items,
                    isCreditDoc = sheet.po.remainingDebt > 0L,
                    onCancel = { viewModel.openSheet(ActiveSheet.PoDetail(sheet.po)) },
                    onSubmit = { returnedQtys, totalRet, reason, settlementMethod, tglRetur ->
                        viewModel.submitPurchaseReturn(sheet.po, returnedQtys, totalRet, reason, settlementMethod, tglRetur)
                    }
                )

                is ActiveSheet.PayablePaymentForm -> InstallmentPaymentSheet(
                    title = "Bayar Cicilan Hutang",
                    docNumber = sheet.po.poNumber,
                    partyName = sheet.po.supplier,
                    remainingAmount = sheet.po.remainingDebt,
                    onCancel = { viewModel.openSheet(ActiveSheet.PoDetail(sheet.po)) },
                    onSubmit = { amount, method, notes, potongan, denda ->
                        viewModel.payPayableInstallment(sheet.po, amount, method, notes, potongan, denda)
                    }
                )

                ActiveSheet.ResetCacheConfirm -> TypedConfirmSheetContent(
                    keyword = "RESET DATA",
                    message = "Tindakan ini akan mereset cache lokal & mengisi ulang data contoh awal.",
                    warningNote = "Semua perubahan lokal yang belum dicadangkan akan diganti dengan data awal.",
                    accentRose = colors.roseText,
                    onCancel = { viewModel.closeSheet() },
                    onConfirm = { viewModel.resetLocalCache() }
                )
            }
        }
    }

    thermalSaleReceiptTarget?.let { sale ->
        val payload = opState.saleReceiptPayload
        ThermalReceiptBottomSheet(
            title = "Struk Penjualan #${sale.id}",
            isLoading = opState.isSaleReceiptLoading,
            errorMessage = opState.saleReceiptError,
            receiptText = payload?.let(::formatSaleThermalText),
            voucherSlip = payload?.promoVoucher?.let { v ->
                {
                    PromoVoucherSlipCard(
                        kodeVoucher = v.kodeVoucher,
                        nominal = v.nominal,
                        minBelanja = v.minBelanja,
                        berlakuSd = v.berlakuSd,
                        keterangan = v.keterangan
                    )
                }
            },
            onRetry = { viewModel.operational.loadSaleReceipt(sale.id) },
            onOpenPdf = {
                thermalSaleReceiptTarget = null
                viewModel.operational.clearSaleReceipt()
                viewModel.openSalePdfPreview(sale)
            },
            onNotify = { viewModel.showToast(it) },
            onDismiss = {
                thermalSaleReceiptTarget = null
                viewModel.operational.clearSaleReceipt()
            }
        )
    }
}

@Composable
private fun SheetActionTile(
    text: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FluentTheme.controls.button.height)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = FluentTheme.colors.inputBackground,
        border = BorderStroke(FluentTheme.alias.strokeWidthDefault, FluentTheme.colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FluentIcon(resId = iconRes, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ProfileSheetContent(
    displayName: String,
    roleLabel: String,
    onOpenSettings: () -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = FluentTheme.colors
    val initials = displayName.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "AD" }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FluentPersonaAvatar(initials = initials, size = 46.dp, showPresence = true)
        Column {
            Text(displayName.ifBlank { "Admin" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("${roleLabel.ifBlank { "Administrator" }} • Kasir API", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(modifier = Modifier.height(18.dp))
    SheetActionTile("Pengaturan & Printer Barcode", FluentIcons.Settings, onClick = onOpenSettings)
    Spacer(modifier = Modifier.height(8.dp))
    SheetActionTile("Ganti Password Akun", FluentIcons.LockClosed, onClick = onChangePassword)
    Spacer(modifier = Modifier.height(10.dp))
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FluentTheme.controls.button.height)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onLogout),
        shape = RoundedCornerShape(8.dp),
        color = colors.roseBg,
        border = BorderStroke(FluentTheme.alias.strokeWidthDefault, colors.roseBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FluentIcon(resId = FluentIcons.SignOut, tint = colors.roseText, modifier = Modifier.size(18.dp))
            Text(
                text = "Keluar (Logout)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.roseText
            )
        }
    }
}
