package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.api.CartPromoResult
import com.example.data.api.ScannedProductResult
import com.example.ui.FormatUtils
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentCompactIconButton
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentSheetHandle
import com.example.ui.components.FluentTextBox
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PromoSimulationSheet(
    scannedProduct: ScannedProductResult?,
    isScanLoading: Boolean,
    scanError: String?,
    cartPromo: CartPromoResult?,
    isCartPromoLoading: Boolean,
    cartPromoError: String?,
    onScanLookup: (String) -> Unit,
    onCheckCartPromo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FluentTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        dragHandle = { FluentSheetHandle() },
        modifier = Modifier.testTag("promo_simulation_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simulasi Promo & Multi-Satuan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Uji harga barcode satuan & potongan otomatis keranjang",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FluentCompactIconButton(
                    iconRes = FluentIcons.Dismiss,
                    contentDesc = "Tutup simulasi promo",
                    onClick = onDismiss,
                    modifier = Modifier.testTag("promo_simulation_close_btn")
                )
            }
            HorizontalDivider(color = colors.dividerColor)
            PromoSimulationTab(
                scannedProduct = scannedProduct,
                isScanLoading = isScanLoading,
                scanError = scanError,
                cartPromo = cartPromo,
                isCartPromoLoading = isCartPromoLoading,
                cartPromoError = cartPromoError,
                onScanLookup = onScanLookup,
                onCheckCartPromo = onCheckCartPromo
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PromoSimulationTab(
    scannedProduct: ScannedProductResult?,
    isScanLoading: Boolean,
    scanError: String?,
    cartPromo: CartPromoResult?,
    isCartPromoLoading: Boolean,
    cartPromoError: String?,
    onScanLookup: (String) -> Unit,
    onCheckCartPromo: (Long) -> Unit
) {
    val colors = FluentTheme.colors
    var barcodeInput by remember { mutableStateOf("") }
    var cartTotalInput by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("promo_sim_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Cek Barcode Multi-Satuan & Bonus Barang
        item {
            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Cek Barcode Multi-Satuan & Promo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pindai barcode utama atau barcode satuan (dus/pack) untuk memverifikasi konversi satuan dasar, harga level, dan barang bonus.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FluentTextBox(
                            value = barcodeInput,
                            onValueChange = { barcodeInput = it },
                            placeholder = "Masukkan barcode / PLU...",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("promo_sim_barcode_input")
                        )
                        FluentCompactIconButton(
                            iconRes = FluentIcons.BarcodeScanner,
                            contentDesc = "Scan barcode multi-satuan",
                            onClick = { showScanner = true },
                            modifier = Modifier.testTag("promo_sim_scan_icon_btn")
                        )
                    }

                    FluentPrimaryButton(
                        text = if (isScanLoading) "Memeriksa..." else "Cek Barcode",
                        enabled = barcodeInput.isNotBlank() && !isScanLoading,
                        onClick = { onScanLookup(barcodeInput.trim()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("promo_sim_scan_btn")
                    )

                    if (isScanLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    } else if (!scanError.isNullOrBlank()) {
                        FluentInfoBar(scanError, InfoBarSeverity.WARNING)
                    } else if (scannedProduct != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inputBackground,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promo_sim_scan_result")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = scannedProduct.namaBarang,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${scannedProduct.kodeBarang} • Stok Sistem ${scannedProduct.stokSistem} ${scannedProduct.satuanDasar.ifBlank { scannedProduct.satuan }}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusBadge(
                                        text = "Satuan: ${scannedProduct.satuan}",
                                        textColor = colors.accentBlue,
                                        backgroundColor = MaterialTheme.colorScheme.surface
                                    )
                                    val baseUnit = scannedProduct.satuanDasar.ifBlank { scannedProduct.satuan }
                                    StatusBadge(
                                        text = if (scannedProduct.jmlKonversi > 1) {
                                            "1 ${scannedProduct.satuan} = ${scannedProduct.jmlKonversi} $baseUnit"
                                        } else {
                                            "Satuan Dasar: $baseUnit"
                                        },
                                        textColor = colors.emeraldText,
                                        backgroundColor = colors.emeraldBg
                                    )
                                    if (scannedProduct.sumberHarga.isNotBlank()) {
                                        StatusBadge(
                                            text = scannedProduct.sumberHarga,
                                            textColor = colors.amberText,
                                            backgroundColor = colors.amberBg
                                        )
                                    }
                                }
                                HorizontalDivider(color = colors.dividerColor)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Harga Jual Aktif", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = FormatUtils.formatRupiah(scannedProduct.hargaJual),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.emeraldText
                                    )
                                }
                                if (scannedProduct.bonusItems.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Barang Bonus Terdeteksi:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accentBlue
                                        )
                                        scannedProduct.bonusItems.forEach { b ->
                                            Text(
                                                text = "• ${b.namaBarang} (${b.qty.toInt()} ${b.satuan})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Cek Promo Total Belanja (/api/pos/cart-promo?total=)
        item {
            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Simulasi Promo Total Belanja",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Uji diskon total keranjang atau bonus barang yang otomatis aktif pada nominal belanja tertentu.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FluentFieldLabel("Total Belanja (Rp)")
                    FluentTextBox(
                        value = cartTotalInput,
                        onValueChange = { if (it.all(Char::isDigit)) cartTotalInput = it },
                        placeholder = "Contoh: 250000",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.testTag("promo_sim_cart_total_input")
                    )

                    FluentPrimaryButton(
                        text = if (isCartPromoLoading) "Menghitung..." else "Cek Promo Belanja",
                        enabled = (cartTotalInput.toLongOrNull() ?: 0L) > 0L && !isCartPromoLoading,
                        onClick = { onCheckCartPromo(cartTotalInput.toLongOrNull() ?: 0L) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("promo_sim_cart_check_btn")
                    )

                    if (isCartPromoLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    } else if (!cartPromoError.isNullOrBlank()) {
                        FluentInfoBar(cartPromoError, InfoBarSeverity.WARNING)
                    } else if (cartPromo != null) {
                        val hasBenefit = cartPromo.diskonNominal > 0L ||
                            cartPromo.diskonPersen > 0.0 ||
                            cartPromo.bonusItems.isNotEmpty() ||
                            cartPromo.voucherCode.isNotBlank()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (hasBenefit) colors.emeraldBg.copy(alpha = 0.55f) else colors.inputBackground,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promo_sim_cart_result")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = if (hasBenefit) {
                                        cartPromo.keterangan.ifBlank { "Promo Total Belanja Aktif" }
                                    } else {
                                        "Belum ada promo untuk ${FormatUtils.formatRupiah(cartPromo.totalBelanja)}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasBenefit) colors.emeraldText else MaterialTheme.colorScheme.onSurface
                                )
                                if (cartPromo.diskonNominal > 0L) {
                                    Text(
                                        text = "Potongan: ${FormatUtils.formatRupiah(cartPromo.diskonNominal)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.emeraldText
                                    )
                                }
                                if (cartPromo.diskonPersen > 0.0) {
                                    Text(
                                        text = "Diskon: ${cartPromo.diskonPersen}%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = colors.emeraldText
                                    )
                                }
                                if (cartPromo.voucherCode.isNotBlank()) {
                                    Text(
                                        text = "Voucher Otomatis: ${cartPromo.voucherCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentBlue
                                    )
                                }
                                if (cartPromo.bonusItems.isNotEmpty()) {
                                    Text(
                                        text = "Bonus Barang:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    cartPromo.bonusItems.forEach { b ->
                                        Text(
                                            text = "• ${b.namaBarang} (${b.qty.toInt()} ${b.satuan})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan Barcode Multi-Satuan",
            subtitle = "Pindai barcode utama atau barcode dus/pack untuk cek konversi & harga promo.",
            onDismiss = { showScanner = false },
            onScanned = { code ->
                showScanner = false
                barcodeInput = code.trim()
                onScanLookup(code.trim())
            }
        )
    }
}
