package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MasterItemEntity
import com.example.data.api.BundleComponentRequest
import com.example.data.api.BundleComponentRow
import com.example.data.api.ItemPricingRequest
import com.example.data.api.UnitConversionRequest
import com.example.data.api.UnitConversionRow
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Kartu manajemen foto untuk entitas Master (Barang, Pelanggan, Karyawan) di dalam sheet editor.
 * Menggunakan Android Photo Picker (ActivityResultContracts.PickVisualMedia) tanpa izin storage.
 */
@Composable
fun MasterEntityPhotoCard(
    entityLabel: String,
    entityApiKey: String,
    code: String,
    isNewRecord: Boolean,
    isBusy: Boolean,
    onLoadBytes: suspend (entity: String, kode: String) -> ByteArray?,
    onUploadUri: (context: Context, entity: String, kode: String, uri: Uri, onDone: (Boolean) -> Unit) -> Unit,
    onDeletePhoto: (entity: String, kode: String, onDone: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val alias = FluentTheme.alias
    var bitmap by remember(entityApiKey, code) { mutableStateOf<ImageBitmap?>(null) }
    var isLoadingPhoto by remember(entityApiKey, code) { mutableStateOf(false) }
    var refreshKey by remember(entityApiKey, code) { mutableIntStateOf(0) }

    LaunchedEffect(entityApiKey, code, isNewRecord, refreshKey) {
        if (isNewRecord || code.isBlank()) {
            bitmap = null
            isLoadingPhoto = false
            return@LaunchedEffect
        }
        isLoadingPhoto = true
        val bytes = onLoadBytes(entityApiKey, code)
        bitmap = if (bytes != null && bytes.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        } else {
            null
        }
        isLoadingPhoto = false
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && !isNewRecord && code.isNotBlank()) {
            onUploadUri(context, entityApiKey, code, uri) { ok ->
                if (ok) refreshKey++
            }
        }
    }

    FluentFormSection(title = "Foto $entityLabel", modifier = modifier) {
        if (isNewRecord) {
            FluentInfoBar(
                message = "Simpan data $entityLabel terlebih dahulu agar foto dapat diunggah ke server.",
                severity = InfoBarSeverity.INFO
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(96.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = alias.neutralBackground3,
                    border = BorderStroke(1.dp, alias.neutralStroke1)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        val loadedBitmap = bitmap
                        when {
                            isLoadingPhoto -> CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                            loadedBitmap != null -> Image(
                                bitmap = loadedBitmap,
                                contentDescription = "Foto $entityLabel $code",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                            )
                            else -> Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FluentIcon(
                                    resId = FluentIcons.Image,
                                    tint = alias.neutralForeground2,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "Belum ada",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = alias.neutralForeground2
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (bitmap != null) "Foto tersimpan di server" else "Unggah foto dari galeri",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = alias.neutralForeground1
                    )
                    Text(
                        text = "Otomatis dikompres (maks 1600px JPEG) tanpa perlu izin akses penuh penyimpanan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = alias.neutralForeground2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FluentPrimaryButton(
                            text = if (bitmap != null) "Ganti Foto" else "Pilih Foto",
                            leadingIcon = FluentIcons.Image,
                            enabled = !isBusy,
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("photo_upload_${entityApiKey}_button")
                        )
                        if (bitmap != null) {
                            FluentSecondaryButton(
                                text = "Hapus",
                                leadingIcon = FluentIcons.Delete,
                                enabled = !isBusy,
                                onClick = {
                                    onDeletePhoto(entityApiKey, code) { ok ->
                                        if (ok) {
                                            bitmap = null
                                            refreshKey++
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("photo_delete_${entityApiKey}_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab "Harga/Level" di dalam ItemEditorSheetContent:
 * Mengatur Level Harga Member 1–5 (Margin % & Harga) dan Harga Bertingkat Qty 1–5.
 */
@Composable
fun ItemPricingLevelTab(
    isNewRecord: Boolean,
    costVal: Long,
    initialPricing: ItemPricingRequest,
    isLoading: Boolean,
    isBusy: Boolean,
    onSavePricing: (ItemPricingRequest) -> Unit
) {
    fun fmtDouble(v: Double): String =
        if (v == 0.0) "" else if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

    var m1 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.margin1)) }
    var m2 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.margin2)) }
    var m3 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.margin3)) }
    var m4 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.margin4)) }
    var m5 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.margin5)) }

    var p1 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.levelHrg1)) }
    var p2 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.levelHrg2)) }
    var p3 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.levelHrg3)) }
    var p4 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.levelHrg4)) }
    var p5 by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.levelHrg5)) }

    var t1Min by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat1Min)) }
    var t1Max by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat1Max)) }
    var t1Hrg by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat1)) }
    var t2Min by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat2Min)) }
    var t2Max by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat2Max)) }
    var t2Hrg by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat2)) }
    var t3Min by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat3Min)) }
    var t3Max by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat3Max)) }
    var t3Hrg by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat3)) }
    var t4Min by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat4Min)) }
    var t4Max by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat4Max)) }
    var t4Hrg by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat4)) }
    var t5Min by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat5Min)) }
    var t5Max by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat5Max)) }
    var t5Hrg by remember(initialPricing) { mutableStateOf(fmtDouble(initialPricing.hrgTingkat5)) }

    if (isNewRecord) {
        FluentInfoBar(
            message = "Simpan barang terlebih dahulu di tab Info untuk mengatur Level Harga 1–5 dan Harga Bertingkat.",
            severity = InfoBarSeverity.INFO
        )
        return
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FluentFormSection(title = "Level Harga Member (1–5)") {
            Text(
                text = "Harga beli acuan: ${FormatUtils.formatRupiah(costVal)} • Isi margin (%) untuk hitung otomatis atau isi harga langsung.",
                style = MaterialTheme.typography.labelSmall,
                color = FluentTheme.alias.neutralForeground2
            )
            LevelPriceRow("Level 1", m1, p1, costVal, { m1 = it }, { p1 = it })
            LevelPriceRow("Level 2", m2, p2, costVal, { m2 = it }, { p2 = it })
            LevelPriceRow("Level 3", m3, p3, costVal, { m3 = it }, { p3 = it })
            LevelPriceRow("Level 4", m4, p4, costVal, { m4 = it }, { p4 = it })
            LevelPriceRow("Level 5", m5, p5, costVal, { m5 = it }, { p5 = it })
        }

        FluentFormSection(title = "Harga Bertingkat Berdasarkan Qty (1–5)") {
            TierQtyPriceRow("Tingkat 1", t1Min, t1Max, t1Hrg, { t1Min = it }, { t1Max = it }, { t1Hrg = it })
            TierQtyPriceRow("Tingkat 2", t2Min, t2Max, t2Hrg, { t2Min = it }, { t2Max = it }, { t2Hrg = it })
            TierQtyPriceRow("Tingkat 3", t3Min, t3Max, t3Hrg, { t3Min = it }, { t3Max = it }, { t3Hrg = it })
            TierQtyPriceRow("Tingkat 4", t4Min, t4Max, t4Hrg, { t4Min = it }, { t4Max = it }, { t4Hrg = it })
            TierQtyPriceRow("Tingkat 5", t5Min, t5Max, t5Hrg, { t5Min = it }, { t5Max = it }, { t5Hrg = it })
        }

        FluentPrimaryButton(
            text = if (isBusy) "Menyimpan..." else "Simpan Level & Harga Bertingkat",
            leadingIcon = FluentIcons.Save,
            enabled = !isBusy,
            onClick = {
                onSavePricing(
                    ItemPricingRequest(
                        margin1 = m1.toDoubleOrNull() ?: 0.0,
                        margin2 = m2.toDoubleOrNull() ?: 0.0,
                        margin3 = m3.toDoubleOrNull() ?: 0.0,
                        margin4 = m4.toDoubleOrNull() ?: 0.0,
                        margin5 = m5.toDoubleOrNull() ?: 0.0,
                        levelHrg1 = p1.toDoubleOrNull() ?: 0.0,
                        levelHrg2 = p2.toDoubleOrNull() ?: 0.0,
                        levelHrg3 = p3.toDoubleOrNull() ?: 0.0,
                        levelHrg4 = p4.toDoubleOrNull() ?: 0.0,
                        levelHrg5 = p5.toDoubleOrNull() ?: 0.0,
                        hrgTingkat1Min = t1Min.toDoubleOrNull() ?: 0.0,
                        hrgTingkat1Max = t1Max.toDoubleOrNull() ?: 0.0,
                        hrgTingkat1 = t1Hrg.toDoubleOrNull() ?: 0.0,
                        hrgTingkat2Min = t2Min.toDoubleOrNull() ?: 0.0,
                        hrgTingkat2Max = t2Max.toDoubleOrNull() ?: 0.0,
                        hrgTingkat2 = t2Hrg.toDoubleOrNull() ?: 0.0,
                        hrgTingkat3Min = t3Min.toDoubleOrNull() ?: 0.0,
                        hrgTingkat3Max = t3Max.toDoubleOrNull() ?: 0.0,
                        hrgTingkat3 = t3Hrg.toDoubleOrNull() ?: 0.0,
                        hrgTingkat4Min = t4Min.toDoubleOrNull() ?: 0.0,
                        hrgTingkat4Max = t4Max.toDoubleOrNull() ?: 0.0,
                        hrgTingkat4 = t4Hrg.toDoubleOrNull() ?: 0.0,
                        hrgTingkat5Min = t5Min.toDoubleOrNull() ?: 0.0,
                        hrgTingkat5Max = t5Max.toDoubleOrNull() ?: 0.0,
                        hrgTingkat5 = t5Hrg.toDoubleOrNull() ?: 0.0
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("item_save_pricing_button")
        )
    }
}

@Composable
private fun LevelPriceRow(
    label: String,
    marginText: String,
    priceText: String,
    costVal: Long,
    onMarginChange: (String) -> Unit,
    onPriceChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(56.dp)
        )
        FluentTextBox(
            value = marginText,
            onValueChange = { raw ->
                if (raw.all { it.isDigit() || it == '.' }) {
                    onMarginChange(raw)
                    val pct = raw.toDoubleOrNull()
                    if (pct != null && costVal > 0L) {
                        val calc = (costVal * (1.0 + pct / 100.0)).roundToLong()
                        onPriceChange(calc.toString())
                    }
                }
            },
            placeholder = "%",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(0.75f)
        )
        FluentTextBox(
            value = priceText,
            onValueChange = { raw ->
                if (raw.all(Char::isDigit)) {
                    onPriceChange(raw)
                    val pr = raw.toLongOrNull()
                    if (pr != null && costVal > 0L) {
                        val m = ((pr - costVal).toDouble() / costVal) * 100.0
                        onMarginChange(String.format(Locale.US, "%.1f", m))
                    }
                }
            },
            placeholder = "Harga Rp",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1.25f)
        )
    }
}

@Composable
private fun TierQtyPriceRow(
    label: String,
    minText: String,
    maxText: String,
    priceText: String,
    onMinChange: (String) -> Unit,
    onMaxChange: (String) -> Unit,
    onPriceChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = FluentTheme.alias.neutralForeground2
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluentTextBox(
                value = minText,
                onValueChange = { if (it.all(Char::isDigit)) onMinChange(it) },
                placeholder = "Min",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.75f)
            )
            FluentTextBox(
                value = maxText,
                onValueChange = { if (it.all(Char::isDigit)) onMaxChange(it) },
                placeholder = "Max",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.75f)
            )
            FluentTextBox(
                value = priceText,
                onValueChange = { if (it.all(Char::isDigit)) onPriceChange(it) },
                placeholder = "Harga Rp",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

/**
 * Tab "Satuan" di dalam ItemEditorSheetContent:
 * Mengelola Multi-Satuan (Konversi) menggunakan daftar satuan dari database.
 * Pembuatan Paket / Bundle dilakukan melalui Mass Action di Master Barang.
 */
@Composable
fun ItemUnitsTab(
    isNewRecord: Boolean,
    units: List<UnitConversionRow>,
    unitOptions: List<String>,
    isLoading: Boolean,
    isBusy: Boolean,
    onUpsertUnit: (UnitConversionRequest) -> Unit,
    onDeleteUnit: (String) -> Unit
) {
    val alias = FluentTheme.alias
    val lookups = remember { com.example.data.api.MasterLookupStore.current }
    val dbUnits = remember(unitOptions, lookups) {
        (lookups.units.allNames() + unitOptions).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }
    var selectedUnit by remember(dbUnits) { mutableStateOf(dbUnits.firstOrNull().orEmpty()) }
    var unitConvText by remember { mutableStateOf("12") }
    var unitPriceText by remember { mutableStateOf("") }
    var unitBarcode by remember { mutableStateOf("") }

    if (isNewRecord) {
        FluentInfoBar(
            message = "Simpan barang terlebih dahulu di tab Info untuk mengelola Multi-Satuan.",
            severity = InfoBarSeverity.INFO
        )
        return
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FluentFormSection(title = "Multi-Satuan & Konversi (${units.size})") {
            if (units.isEmpty()) {
                Text(
                    text = "Belum ada satuan konversi tambahan untuk barang ini.",
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
            } else {
                units.forEach { u ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${lookups.resolveUnitName(u.kodeSatuan, u.kodeSatuan)} (×${u.jmlKonversi}) • ${FormatUtils.formatRupiah(u.hrgPersatuan)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (u.sBarcode.isNotBlank()) {
                                Text(
                                    text = "Barcode: ${u.sBarcode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = alias.neutralForeground2
                                )
                            }
                        }
                        IconButton(
                            enabled = !isBusy,
                            onClick = { onDeleteUnit(u.kodeSatuan) }
                        ) {
                            FluentIcon(
                                resId = FluentIcons.Delete,
                                contentDescription = "Hapus satuan ${u.kodeSatuan}",
                                tint = alias.statusDangerFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.5f))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1.05f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Satuan")
                    if (dbUnits.isNotEmpty()) {
                        FluentDropdownChip(
                            selectedLabel = selectedUnit.ifBlank { dbUnits.first() },
                            options = dbUnits,
                            onSelect = { selectedUnit = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        FluentTextBox(
                            value = selectedUnit,
                            onValueChange = { selectedUnit = it.uppercase() },
                            placeholder = "Kode satuan"
                        )
                    }
                }
                Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Isi / Konv")
                    FluentTextBox(
                        value = unitConvText,
                        onValueChange = { if (it.all(Char::isDigit)) unitConvText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = "12"
                    )
                }
                Column(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Satuan")
                    FluentTextBox(
                        value = unitPriceText,
                        onValueChange = { if (it.all(Char::isDigit)) unitPriceText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        placeholder = "Rp"
                    )
                }
            }

            var showUnitScanner by remember { mutableStateOf(false) }
            if (showUnitScanner) {
                BarcodeScannerDialog(
                    title = "Pindai Barcode Satuan",
                    subtitle = "Barcode khusus untuk satuan ${selectedUnit.ifBlank { "tambahan" }}",
                    onDismiss = { showUnitScanner = false },
                    onScanned = { scanned ->
                        unitBarcode = scanned
                        showUnitScanner = false
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentTextBox(
                    value = unitBarcode,
                    onValueChange = { unitBarcode = it },
                    placeholder = "Barcode khusus satuan ini (opsional)",
                    modifier = Modifier.weight(1f)
                )
                FluentCompactIconButton(
                    iconRes = FluentIcons.BarcodeScanner,
                    contentDesc = "Pindai barcode satuan",
                    onClick = { showUnitScanner = true },
                    modifier = Modifier.testTag("item_unit_scan_barcode")
                )
            }
            FluentSecondaryButton(
                text = "Simpan / Tambah Satuan",
                leadingIcon = FluentIcons.Add,
                enabled = !isBusy && selectedUnit.isNotBlank(),
                onClick = {
                    val conv = (unitConvText.toIntOrNull() ?: 1).coerceAtLeast(1)
                    val price = (unitPriceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val unitCode = lookups.resolveUnitCode(selectedUnit).ifBlank { selectedUnit.trim().uppercase() }
                    onUpsertUnit(
                        UnitConversionRequest(
                            kodeSatuan = unitCode,
                            jmlKonversi = conv,
                            hrgPersatuan = price,
                            sBarcode = unitBarcode.trim().ifBlank { null }
                        )
                    )
                    unitPriceText = ""
                    unitBarcode = ""
                },
                modifier = Modifier.fillMaxWidth().testTag("item_upsert_unit_button")
            )
        }
    }
}

