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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ActiveSheet
import com.example.ui.AppDestination
import com.example.ui.BulkActionType
import com.example.ui.MainViewModel
import com.example.ui.theme.FluentTheme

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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = FluentTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()

    val supplierNames = suppliers.map { it.name }.ifEmpty { listOf("PT Sumber Pangan Jaya", "CV Maju Distribusi") }
    val selectedItems = items.filter { it.id in uiState.selectedItemIds }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeSheet() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() }
    ) {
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
                    onOpenSettings = {
                        viewModel.closeSheet()
                        viewModel.navigateTo(AppDestination.SETTINGS)
                    },
                    onLogout = { viewModel.logout() }
                )

                is ActiveSheet.ItemEditor -> ItemEditorSheetContent(
                    item = sheet.item,
                    suggestedCode = viewModel.nextCode("B", items.map { it.id }),
                    supplierOptions = supplierNames,
                    onGenerateCode = { viewModel.nextCode("B", items.map { it.id }) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity, saveAndNew ->
                        viewModel.saveItem(entity, isEdit = sheet.item != null, saveAndNew = saveAndNew)
                    }
                )

                is ActiveSheet.CustomerEditor -> CustomerEditorSheetContent(
                    customer = sheet.customer,
                    suggestedCode = viewModel.nextCode("C", customers.map { it.id }),
                    onGenerateCode = { viewModel.nextCode("C", customers.map { it.id }) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity -> viewModel.saveCustomer(entity) }
                )

                ActiveSheet.CustomerBulkOptions -> CustomerBulkOptionsSheetContent(
                    customerCount = customers.size,
                    onCancel = { viewModel.closeSheet() },
                    onApply = { patch -> viewModel.applyCustomerBulkPatch(patch) },
                    onExportCsv = {
                        viewModel.closeSheet()
                        viewModel.showToast("Export daftar pelanggan CSV selesai.")
                    }
                )

                is ActiveSheet.SupplierEditor -> SupplierEditorSheetContent(
                    supplier = sheet.supplier,
                    suggestedCode = viewModel.nextCode("S", suppliers.map { it.id }),
                    onGenerateCode = { viewModel.nextCode("S", suppliers.map { it.id }) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity -> viewModel.saveSupplier(entity) }
                )

                is ActiveSheet.EmployeeEditor -> EmployeeEditorSheetContent(
                    employee = sheet.employee,
                    suggestedCode = viewModel.nextCode("E", employees.map { it.id }),
                    onGenerateCode = { viewModel.nextCode("E", employees.map { it.id }) },
                    onCancel = { viewModel.closeSheet() },
                    onSave = { entity -> viewModel.saveEmployee(entity) }
                )

                is ActiveSheet.BulkAction -> when (sheet.type) {
                    BulkActionType.PRICING -> BulkPricingSheetContent(
                        selectedItems = selectedItems,
                        onCancel = { viewModel.closeSheet() },
                        onApply = { updates -> viewModel.applyBulkPriceUpdates(updates) }
                    )

                    BulkActionType.ATTRIBUTES -> BulkAttributesSheetContent(
                        count = selectedItems.size.coerceAtLeast(selectedCount),
                        supplierOptions = supplierNames,
                        onCancel = { viewModel.closeSheet() },
                        onApply = { patch -> viewModel.applyBulkAttributes(patch) }
                    )

                    BulkActionType.BARCODE -> BulkBarcodeSheetContent(
                        selectedItems = selectedItems,
                        labelSize = labelSize,
                        printerDpi = printerDpi,
                        onPreviewPdf = { total ->
                            viewModel.closeSheet()
                            viewModel.showToast("Pratinjau PDF dibuat ($total label barcode).")
                        },
                        onPrintDirect = { total ->
                            viewModel.closeSheet()
                            viewModel.showToast("Mencetak $total label barcode langsung...")
                        },
                        onClose = { viewModel.closeSheet() }
                    )
                }

                is ActiveSheet.SaleDetail -> SaleDetailSheetContent(
                    sale = sheet.sale,
                    onPrint = {
                        viewModel.closeSheet()
                        viewModel.showToast("Struk dikirim ke printer thermal.")
                    },
                    onClose = { viewModel.closeSheet() }
                )

                ActiveSheet.NewPo -> NewPoSheetContent(
                    supplierOptions = supplierNames,
                    onCancel = { viewModel.closeSheet() },
                    onCreate = { sup, method, eta, notes, total ->
                        viewModel.createPurchaseOrder(sup, method, eta, notes, total)
                    }
                )

                is ActiveSheet.PoDetail -> PoDetailSheetContent(
                    po = sheet.po,
                    onReceive = { viewModel.receivePo(sheet.po.poNumber) },
                    onClose = { viewModel.closeSheet() }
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
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = FluentTheme.colors.inputBackground,
        border = BorderStroke(FluentTheme.alias.strokeWidthDefault, FluentTheme.colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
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
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit
) {
    val colors = FluentTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FluentPersonaAvatar(initials = "AD", size = 46.dp, showPresence = true)
        Column {
            Text("Asif Dzaki", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Super Administrator • Kasir API v2", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(modifier = Modifier.height(18.dp))
    SheetActionTile("Pengaturan & Printer Barcode", FluentIcons.Settings, onClick = onOpenSettings)
    Spacer(modifier = Modifier.height(10.dp))
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onLogout),
        shape = RoundedCornerShape(8.dp),
        color = colors.roseBg,
        border = BorderStroke(FluentTheme.alias.strokeWidthDefault, colors.roseBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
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
