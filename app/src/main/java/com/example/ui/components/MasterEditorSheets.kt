package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.MasterItemEntity
import com.example.data.SupplierEntity
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import java.util.Locale

private val DIVISION_GROUPS = mapOf(
    "Sembako" to listOf("Beras & Biji", "Minyak & Bumbu", "Umum"),
    "Minuman" to listOf("Kopi & Susu", "Teh & Herbal", "Air Mineral"),
    "Snack" to listOf("Keripik & Biskuit", "Cokelat & Permen", "Umum"),
    "Operasional" to listOf("Kemasan", "Layanan", "Umum")
)

@Composable
private fun EditorActiveStatusSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDesc: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (checked) "Aktif" else "Nonaktif",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (checked) FluentTheme.alias.statusSuccessFg else FluentTheme.alias.neutralForeground2
        )
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = contentDesc
        )
    }
}

@Composable
fun ItemEditorSheetContent(
    item: MasterItemEntity?,
    suggestedCode: String,
    supplierOptions: List<String>,
    onGenerateCode: () -> String,
    onCancel: () -> Unit,
    onSave: (MasterItemEntity, Boolean) -> Unit
) {
    val isNew = item == null
    var code by remember(item) { mutableStateOf(item?.id ?: suggestedCode) }
    var sku by remember(item) { mutableStateOf(item?.sku.orEmpty()) }
    var name by remember(item) { mutableStateOf(item?.name.orEmpty()) }
    var alias by remember(item) { mutableStateOf(item?.alias.orEmpty()) }
    var unit by remember(item) { mutableStateOf(item?.unit ?: "PCS") }
    var itemType by remember(item) { mutableStateOf(item?.itemType ?: "Barang") }
    var category by remember(item) { mutableStateOf(item?.category ?: "Sembako") }
    var groupName by remember(item) { mutableStateOf(item?.groupName ?: "Beras & Biji") }
    var rack by remember(item) { mutableStateOf(item?.rack ?: "R-A1") }
    var supplier by remember(item) { mutableStateOf(item?.supplier ?: supplierOptions.firstOrNull().orEmpty().ifBlank { "-" }) }
    var costText by remember(item) { mutableStateOf((item?.cost ?: 0L).toString()) }
    var priceText by remember(item) { mutableStateOf(item?.price?.toString().orEmpty()) }
    var stockText by remember(item) { mutableStateOf((item?.stock ?: 0).toString()) }
    var isConsignment by remember(item) { mutableStateOf(item?.isConsignment ?: false) }
    var isActive by remember(item) { mutableStateOf(item?.isActive ?: true) }
    var promoNote by remember(item) { mutableStateOf(item?.promoQtyNote.orEmpty()) }
    var showPromo by remember(item) { mutableStateOf(item?.promoQtyNote?.isNotBlank() == true) }
    var errorMessage by remember(item) { mutableStateOf<String?>(null) }

    val costVal = costText.toLongOrNull() ?: 0L
    val priceVal = priceText.toLongOrNull() ?: 0L
    val profit = priceVal - costVal
    val pct = if (costVal > 0) (profit.toDouble() / costVal) * 100.0 else 0.0
    val pctText = String.format(Locale.US, "%.1f", pct)
    val groupChoices = remember(category, groupName) {
        val base = DIVISION_GROUPS[category] ?: listOf("Umum")
        if (groupName.isNotBlank() && groupName !in base) listOf(groupName) + base else base
    }
    val itemSupplierChoices = remember(supplierOptions, item?.supplier) {
        (supplierOptions + listOfNotNull(item?.supplier?.takeIf { it.isNotBlank() }) + "-").distinct()
    }

    fun submit(saveAndNew: Boolean) {
        when {
            code.isBlank() -> errorMessage = "Kode barang wajib diisi."
            name.isBlank() -> errorMessage = "Nama barang wajib diisi."
            priceVal <= 0L -> errorMessage = "Harga jual harus lebih besar dari Rp 0."
            else -> {
                errorMessage = null
                val finalSku = sku.ifBlank { "899${(100000..999999).random()}" }
                onSave(
                    MasterItemEntity(
                        id = code.trim(),
                        sku = finalSku.trim(),
                        name = name.trim(),
                        alias = alias.trim(),
                        unit = unit,
                        itemType = itemType,
                        category = category,
                        groupName = groupName,
                        rack = rack.trim().ifBlank { "-" },
                        supplier = supplier,
                        price = priceVal,
                        cost = costVal,
                        stock = stockText.toIntOrNull() ?: 0,
                        isConsignment = isConsignment,
                        isActive = isActive,
                        promoQtyNote = promoNote.trim()
                    ),
                    saveAndNew
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header Tetap ala WinUI 3 ItemEditorDialog
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (isNew) "Tambah Barang Baru" else "Edit Data Barang", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Barang, BHP, Gabungan & Jasa • tanda * wajib diisi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif barang"
            )
        }

        if (errorMessage != null) {
            FluentInfoBar(
                message = errorMessage.orEmpty(),
                severity = InfoBarSeverity.ERROR,
                onDismiss = { errorMessage = null }
            )
        }
        if (costVal > 0 && priceVal in 1 until costVal) {
            FluentInfoBar(
                message = "Harga jual lebih rendah dari harga beli (potensi rugi ${FormatUtils.formatRupiah(profit)}).",
                severity = InfoBarSeverity.WARNING
            )
        }

        // Section 1: Identitas & Foto
        FluentFormSection(title = "Identitas & Foto Barang") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                FluentPhotoPlaceholder(label = "Foto", iconRes = FluentIcons.BoxRegular)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentCodeFieldWithAuto(
                        label = "Kode Barang [Auto]",
                        value = code,
                        onValueChange = { code = it },
                        placeholder = "B0009",
                        onGenerateAuto = { code = onGenerateCode() }
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FluentFieldLabel("Nama Barang", required = true)
                FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Contoh: Beras Pandan Wangi 5kg")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Nama Alias / Pendek")
                    FluentTextBox(value = alias, onValueChange = { alias = it }, placeholder = "Opsional...")
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Barcode / PLU")
                    FluentTextBox(value = sku, onValueChange = { sku = it }, placeholder = "Auto jika kosong", leadingIcon = FluentIcons.BarcodeScanner)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jenis Barang")
                    FluentDropdownChip(
                        selectedLabel = itemType,
                        options = listOf("Barang", "BHP", "Barang Gabungan", "Jasa"),
                        onSelect = { itemType = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Satuan")
                    FluentDropdownChip(
                        selectedLabel = unit,
                        options = listOf("PCS", "SAK", "PCH", "BTL", "BOX", "PAK", "PAKET"),
                        onSelect = { unit = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Section 2: Klasifikasi, Lokasi & Pemasok
        FluentFormSection(title = "Klasifikasi & Lokasi Rak") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Divisi / Kategori")
                    FluentDropdownChip(
                        selectedLabel = category,
                        options = DIVISION_GROUPS.keys.toList(),
                        onSelect = {
                            category = it
                            groupName = DIVISION_GROUPS[it]?.firstOrNull() ?: "Umum"
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kelompok")
                    FluentDropdownChip(
                        selectedLabel = groupName,
                        options = groupChoices,
                        onSelect = { groupName = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kode Rak")
                    FluentTextBox(value = rack, onValueChange = { rack = it }, placeholder = "R-A1")
                }
                Column(modifier = Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Pemasok Utama")
                    FluentDropdownChip(
                        selectedLabel = supplier,
                        options = itemSupplierChoices,
                        onSelect = { supplier = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { isConsignment = !isConsignment },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = isConsignment, onCheckedChange = { isConsignment = it }, contentDesc = "Barang Konsinyasi")
                Text("Barang Konsinyasi (titipan pemasok)", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Section 3: Harga, Margin & Stok
        FluentFormSection(title = "Harga, Margin & Stok") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Beli (Rp)")
                    FluentTextBox(
                        value = costText,
                        onValueChange = { if (it.all(Char::isDigit)) costText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Harga Jual (Rp)", required = true)
                    FluentTextBox(
                        value = priceText,
                        onValueChange = { if (it.all(Char::isDigit)) priceText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Margin: ${FormatUtils.formatRupiah(profit)} ($pctText%)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (profit >= 0) FluentTheme.alias.statusSuccessFg else FluentTheme.alias.statusDangerFg
                )
                StatusBadge(
                    text = if (isActive) "Aktif" else "Nonaktif",
                    textColor = if (isActive) FluentTheme.alias.statusSuccessFg else FluentTheme.alias.neutralForeground2,
                    backgroundColor = if (isActive) FluentTheme.alias.statusSuccessBg else FluentTheme.alias.neutralBackground3
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel(if (itemType == "Jasa") "Stok Awal (Opsional)" else "Stok Awal")
                    FluentTextBox(
                        value = stockText,
                        onValueChange = { if (it.all(Char::isDigit)) stockText = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Promo Qty")
                    FluentSecondaryButton(
                        text = if (showPromo) "Tutup Promo" else "Atur Promo Qty",
                        leadingIcon = FluentIcons.Tag,
                        onClick = { showPromo = !showPromo },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            AnimatedVisibility(visible = showPromo) {
                FluentTextBox(
                    value = promoNote,
                    onValueChange = { promoNote = it },
                    placeholder = "Mis: Beli ≥5 disc 3%",
                    leadingIcon = FluentIcons.Tag
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(0.8f))
            if (isNew) {
                FluentSecondaryButton(
                    text = "Simpan & Baru",
                    onClick = { submit(saveAndNew = true) },
                    modifier = Modifier.weight(1.15f).testTag("item_save_new_button")
                )
            }
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = { submit(saveAndNew = false) },
                modifier = Modifier.weight(1f).testTag("item_save_button")
            )
        }
    }
}

@Composable
fun CustomerEditorSheetContent(
    customer: CustomerEntity?,
    suggestedCode: String,
    onGenerateCode: () -> String,
    onCancel: () -> Unit,
    onSave: (CustomerEntity) -> Unit
) {
    var code by remember(customer) { mutableStateOf(customer?.id ?: suggestedCode) }
    var barcode by remember(customer) { mutableStateOf(customer?.cardBarcode.orEmpty()) }
    var name by remember(customer) { mutableStateOf(customer?.name.orEmpty()) }
    var address by remember(customer) { mutableStateOf(customer?.address.orEmpty()) }
    var city by remember(customer) { mutableStateOf(customer?.city ?: "Semarang") }
    var email by remember(customer) { mutableStateOf(customer?.email.orEmpty()) }
    var phone by remember(customer) { mutableStateOf(customer?.phone.orEmpty()) }
    var whatsapp by remember(customer) { mutableStateOf(customer?.whatsapp.orEmpty()) }
    var tier by remember(customer) { mutableStateOf(customer?.tier ?: "Level 1") }
    var pointsText by remember(customer) { mutableStateOf((customer?.points ?: 0).toString()) }
    var creditLimitText by remember(customer) { mutableStateOf((customer?.creditLimit ?: 0L).toString()) }
    var joinDate by remember(customer) { mutableStateOf(customer?.joinDate ?: "2026-12-20") }
    var expiryDate by remember(customer) { mutableStateOf(customer?.expiryDate ?: "2027-12-20") }
    var birthDate by remember(customer) { mutableStateOf(customer?.birthDate.orEmpty()) }
    var isActive by remember(customer) { mutableStateOf(customer?.isActive ?: true) }
    var discountEnabled by remember(customer) { mutableStateOf(customer?.discountEnabled ?: true) }
    var pointsEnabled by remember(customer) { mutableStateOf(customer?.pointsEnabled ?: false) }
    var errorMessage by remember(customer) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (customer != null) "Edit Pelanggan" else "Tambah Pelanggan", style = MaterialTheme.typography.titleMedium)
                Text("Tanda * wajib diisi • profil member lengkap", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif pelanggan"
            )
        }

        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        // Sakelar Diskon & Poin ala header CustomerEditorDialog
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { discountEnabled = !discountEnabled },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = discountEnabled, onCheckedChange = { discountEnabled = it }, contentDesc = "Aktif Diskon")
                Text("Aktif Diskon", style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { pointsEnabled = !pointsEnabled },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = pointsEnabled, onCheckedChange = { pointsEnabled = it }, contentDesc = "Aktif Poin")
                Text("Aktif Poin", style = MaterialTheme.typography.bodySmall)
            }
        }

        FluentFormSection(title = "Identitas & Kontak") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                FluentPhotoPlaceholder(label = "Member", iconRes = FluentIcons.Person)
                FluentCodeFieldWithAuto(
                    label = "Kode Member [Auto]",
                    value = code,
                    onValueChange = { code = it },
                    placeholder = "C0005",
                    onGenerateAuto = { code = onGenerateCode() },
                    modifier = Modifier.weight(1f)
                )
            }
            FluentFieldLabel("Barcode Kartu")
            FluentTextBox(value = barcode, onValueChange = { barcode = it }, placeholder = "Opsional scan...", leadingIcon = FluentIcons.BarcodeScanner)
            FluentFieldLabel("Nama Pelanggan", required = true)
            FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Nama lengkap member...", leadingIcon = FluentIcons.Person)
            FluentFieldLabel("Alamat")
            FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Alamat domisili...", leadingIcon = FluentIcons.Location)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kota")
                    FluentTextBox(value = city, onValueChange = { city = it }, placeholder = "Semarang")
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Email")
                    FluentTextBox(value = email, onValueChange = { email = it }, placeholder = "email@mail.id", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Telepon", required = true)
                    FluentTextBox(value = phone, onValueChange = { phone = it }, placeholder = "024-...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. HP / WA")
                    FluentTextBox(value = whatsapp, onValueChange = { whatsapp = it }, placeholder = "08xx...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            }
        }

        FluentFormSection(title = "Membership, Kredit & Tanggal") {
            FluentFieldLabel("Level Harga Member")
            FluentDropdownChip(
                selectedLabel = tier,
                options = listOf("Level 1", "Level 2", "Level 3", "Level 4", "Level 5"),
                onSelect = { tier = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(0.8f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Poin")
                    FluentTextBox(value = pointsText, onValueChange = { if (it.all(Char::isDigit)) pointsText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Column(modifier = Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Batas Kredit (Rp)")
                    FluentTextBox(value = creditLimitText, onValueChange = { if (it.all(Char::isDigit)) creditLimitText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tgl. Daftar")
                    FluentTextBox(value = joinDate, onValueChange = { joinDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Expired")
                    FluentTextBox(value = expiryDate, onValueChange = { expiryDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
            }
            FluentFieldLabel("Tgl. Lahir")
            FluentTextBox(value = birthDate, onValueChange = { birthDate = it }, placeholder = "YYYY-MM-DD (opsional)", leadingIcon = FluentIcons.Calendar)
            if (customer != null) {
                val creditLimitVal = creditLimitText.toLongOrNull() ?: 0L
                val isOverLimit = creditLimitVal > 0L && customer.balance > creditLimitVal
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Piutang Berjalan",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = FluentTheme.alias.neutralForeground2
                    )
                    Text(
                        text = FormatUtils.formatRupiah(customer.balance),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isOverLimit -> FluentTheme.alias.statusDangerFg
                            customer.balance > 0L -> FluentTheme.alias.statusWarningFg
                            else -> FluentTheme.alias.statusSuccessFg
                        }
                    )
                }
                if (isOverLimit) {
                    FluentInfoBar(
                        message = "Piutang melebihi batas kredit sebesar ${FormatUtils.formatRupiah(customer.balance - creditLimitVal)}.",
                        severity = InfoBarSeverity.WARNING
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val cleanJoin = joinDate.trim()
                    val cleanExpiry = expiryDate.trim()
                    val cleanBirth = birthDate.trim()
                    when {
                        name.isBlank() || phone.isBlank() -> {
                            errorMessage = "Nama pelanggan dan no. telepon wajib diisi."
                        }
                        cleanJoin.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanJoin) -> {
                            errorMessage = "Format Tgl. Daftar tidak valid. Gunakan YYYY-MM-DD."
                        }
                        cleanExpiry.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanExpiry) -> {
                            errorMessage = "Format Tgl. Expired tidak valid. Gunakan YYYY-MM-DD."
                        }
                        cleanBirth.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanBirth) -> {
                            errorMessage = "Format Tgl. Lahir tidak valid. Gunakan YYYY-MM-DD."
                        }
                        else -> {
                            onSave(
                                CustomerEntity(
                                    id = code.trim().ifBlank { suggestedCode },
                                    cardBarcode = barcode.trim(),
                                    name = name.trim(),
                                    address = address.trim(),
                                    city = city.trim().ifBlank { "Semarang" },
                                    email = email.trim(),
                                    phone = phone.trim(),
                                    whatsapp = whatsapp.trim().ifBlank { phone.trim() },
                                    tier = tier,
                                    points = pointsText.toIntOrNull() ?: 0,
                                    creditLimit = creditLimitText.toLongOrNull() ?: 0L,
                                    balance = customer?.balance ?: 0L,
                                    joinDate = cleanJoin,
                                    expiryDate = cleanExpiry,
                                    birthDate = cleanBirth,
                                    isActive = isActive,
                                    discountEnabled = discountEnabled,
                                    pointsEnabled = pointsEnabled
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SupplierEditorSheetContent(
    supplier: SupplierEntity?,
    suggestedCode: String,
    onGenerateCode: () -> String,
    onCancel: () -> Unit,
    onSave: (SupplierEntity) -> Unit
) {
    var code by remember(supplier) { mutableStateOf(supplier?.id ?: suggestedCode) }
    var name by remember(supplier) { mutableStateOf(supplier?.name.orEmpty()) }
    var address by remember(supplier) { mutableStateOf(supplier?.address.orEmpty()) }
    var city by remember(supplier) { mutableStateOf(supplier?.city ?: "Semarang") }
    var contact by remember(supplier) { mutableStateOf(supplier?.contact.orEmpty()) }
    var whatsapp by remember(supplier) { mutableStateOf(supplier?.whatsapp.orEmpty()) }
    var email by remember(supplier) { mutableStateOf(supplier?.email.orEmpty()) }
    var terms by remember(supplier) { mutableStateOf(supplier?.terms ?: "Tempo 14 Hari") }
    var establishedDate by remember(supplier) { mutableStateOf(supplier?.establishedDate.orEmpty()) }
    var creditLimitText by remember(supplier) { mutableStateOf((supplier?.creditLimit ?: 0L).toString()) }
    var debtText by remember(supplier) { mutableStateOf((supplier?.debt ?: 0L).toString()) }
    var isActive by remember(supplier) { mutableStateOf(supplier?.isActive ?: true) }
    var errorMessage by remember(supplier) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (supplier != null) "Edit Pemasok" else "Tambah Pemasok", style = MaterialTheme.typography.titleMedium)
                Text("Tanda * wajib diisi • kontak & batas kredit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif pemasok"
            )
        }

        val creditLimitVal = creditLimitText.toLongOrNull() ?: 0L
        val debtVal = debtText.toLongOrNull() ?: 0L
        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }
        if (creditLimitVal > 0L && debtVal > creditLimitVal) {
            FluentInfoBar(
                message = "Sisa hutang melebihi batas kredit sebesar ${FormatUtils.formatRupiah(debtVal - creditLimitVal)}.",
                severity = InfoBarSeverity.WARNING
            )
        }

        FluentFormSection(title = "Identitas Pemasok") {
            FluentCodeFieldWithAuto(
                label = "Kode Pemasok [Auto]",
                value = code,
                onValueChange = { code = it },
                placeholder = "S0005",
                onGenerateAuto = { code = onGenerateCode() }
            )
            FluentFieldLabel("Nama Pemasok", required = true)
            FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Nama perusahaan / distributor...", leadingIcon = FluentIcons.BuildingShop)
            FluentFieldLabel("Alamat")
            FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Jalan, kelurahan, kecamatan...", leadingIcon = FluentIcons.Location)
            FluentFieldLabel("Kota")
            FluentTextBox(value = city, onValueChange = { city = it }, placeholder = "Semarang")
        }

        FluentFormSection(title = "Kontak, Termin & Kredit") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Telepon", required = true)
                    FluentTextBox(value = contact, onValueChange = { contact = it }, placeholder = "024-...", leadingIcon = FluentIcons.Call)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. HP / WA")
                    FluentTextBox(value = whatsapp, onValueChange = { whatsapp = it }, placeholder = "08xx...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            }
            FluentFieldLabel("Email")
            FluentTextBox(value = email, onValueChange = { email = it }, placeholder = "email@supplier.com", leadingIcon = FluentIcons.Mail)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Termin Bayar")
                    FluentDropdownChip(
                        selectedLabel = terms,
                        options = listOf("Cash", "Tempo 7 Hari", "Tempo 14 Hari", "Tempo 30 Hari"),
                        onSelect = { terms = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tgl. Berdiri / Lahir")
                    FluentTextBox(value = establishedDate, onValueChange = { establishedDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Batas Kredit (Rp)")
                    FluentTextBox(value = creditLimitText, onValueChange = { if (it.all(Char::isDigit)) creditLimitText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Sisa Hutang (Rp)")
                    FluentTextBox(value = debtText, onValueChange = { if (it.all(Char::isDigit)) debtText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val cleanEstDate = establishedDate.trim()
                    when {
                        name.isBlank() || contact.isBlank() -> {
                            errorMessage = "Nama pemasok dan nomor telepon wajib diisi."
                        }
                        cleanEstDate.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanEstDate) -> {
                            errorMessage = "Format Tgl. Berdiri / Lahir tidak valid. Gunakan YYYY-MM-DD."
                        }
                        else -> {
                            onSave(
                                SupplierEntity(
                                    id = code.trim().ifBlank { suggestedCode },
                                    name = name.trim(),
                                    address = address.trim(),
                                    city = city.trim().ifBlank { "Semarang" },
                                    contact = contact.trim(),
                                    whatsapp = whatsapp.trim(),
                                    email = email.trim(),
                                    terms = terms,
                                    establishedDate = cleanEstDate,
                                    creditLimit = creditLimitText.toLongOrNull() ?: 0L,
                                    debt = debtText.toLongOrNull() ?: 0L,
                                    isActive = isActive
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun EmployeeEditorSheetContent(
    employee: EmployeeEntity?,
    suggestedCode: String,
    onGenerateCode: () -> String,
    onCancel: () -> Unit,
    onSave: (EmployeeEntity) -> Unit
) {
    var code by remember(employee) { mutableStateOf(employee?.id ?: suggestedCode) }
    var name by remember(employee) { mutableStateOf(employee?.name.orEmpty()) }
    var role by remember(employee) { mutableStateOf(employee?.role ?: "Kasir") }
    var shift by remember(employee) { mutableStateOf(employee?.shift ?: "Shift Pagi") }
    var address by remember(employee) { mutableStateOf(employee?.address.orEmpty()) }
    var city by remember(employee) { mutableStateOf(employee?.city ?: "Semarang") }
    var phone by remember(employee) { mutableStateOf(employee?.phone.orEmpty()) }
    var whatsapp by remember(employee) { mutableStateOf(employee?.whatsapp.orEmpty()) }
    var email by remember(employee) { mutableStateOf(employee?.email.orEmpty()) }
    var birthDate by remember(employee) { mutableStateOf(employee?.birthDate.orEmpty()) }
    var isActive by remember(employee) { mutableStateOf(employee?.isActive ?: true) }
    var commissionEnabled by remember(employee) { mutableStateOf(employee?.commissionEnabled ?: false) }
    var commissionBasis by remember(employee) { mutableStateOf(employee?.commissionBasis ?: "Per Faktur Jual") }
    var commissionPctText by remember(employee) { mutableStateOf((employee?.commissionPct ?: 0.0).toString()) }
    var errorMessage by remember(employee) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(if (employee != null) "Edit Karyawan" else "Tambah Karyawan", style = MaterialTheme.typography.titleMedium)
                Text("Tanda * wajib diisi • profil & skema komisi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            EditorActiveStatusSwitch(
                checked = isActive,
                onCheckedChange = { isActive = it },
                contentDesc = "Status aktif karyawan"
            )
        }

        if (errorMessage != null) {
            FluentInfoBar(errorMessage.orEmpty(), InfoBarSeverity.ERROR, onDismiss = { errorMessage = null })
        }

        FluentFormSection(title = "Identitas & Jabatan") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                FluentPhotoPlaceholder(label = "Foto", iconRes = FluentIcons.PersonBadge)
                FluentCodeFieldWithAuto(
                    label = "Kode Karyawan [Auto]",
                    value = code,
                    onValueChange = { code = it },
                    placeholder = "E0005",
                    onGenerateAuto = { code = onGenerateCode() },
                    modifier = Modifier.weight(1f)
                )
            }
            FluentFieldLabel("Nama Karyawan", required = true)
            FluentTextBox(value = name, onValueChange = { name = it }, placeholder = "Nama lengkap...", leadingIcon = FluentIcons.PersonBadge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Jabatan")
                    FluentDropdownChip(
                        selectedLabel = role,
                        options = listOf("Kasir", "Gudang", "Manager Toko", "Super Admin"),
                        onSelect = { role = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Shift")
                    FluentDropdownChip(
                        selectedLabel = shift,
                        options = listOf("Shift Pagi", "Shift Sore", "Full Time"),
                        onSelect = { shift = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            FluentFieldLabel("Alamat")
            FluentTextBox(value = address, onValueChange = { address = it }, placeholder = "Alamat domisili...", leadingIcon = FluentIcons.Location)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Kota")
                    FluentTextBox(value = city, onValueChange = { city = it }, placeholder = "Semarang")
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Tgl. Lahir")
                    FluentTextBox(value = birthDate, onValueChange = { birthDate = it }, placeholder = "YYYY-MM-DD", leadingIcon = FluentIcons.Calendar)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. Telepon")
                    FluentTextBox(value = phone, onValueChange = { phone = it }, placeholder = "024-...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), leadingIcon = FluentIcons.Call)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("No. HP / WA")
                    FluentTextBox(value = whatsapp, onValueChange = { whatsapp = it }, placeholder = "08xx...", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            }
            FluentFieldLabel("Email")
            FluentTextBox(value = email, onValueChange = { email = it }, placeholder = "email@toko.id", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), leadingIcon = FluentIcons.Mail)
        }

        // Section Komisi Penjualan (persis EmployeeEditorDialog)
        FluentFormSection(title = "Komisi Penjualan") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Checkbox) { commissionEnabled = !commissionEnabled },
                verticalAlignment = Alignment.CenterVertically
            ) {
                FluentCheckBox(checked = commissionEnabled, onCheckedChange = { commissionEnabled = it }, contentDesc = "Aktifkan Komisi Penjualan")
                Text("Aktifkan Komisi Penjualan (%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (commissionEnabled) 1f else 0.45f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1.35f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Dasar Komisi")
                    FluentDropdownChip(
                        selectedLabel = commissionBasis,
                        options = listOf("Per Faktur Jual", "Per Item Barang"),
                        onSelect = { commissionBasis = it },
                        enabled = commissionEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(0.75f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FluentFieldLabel("Komisi (%)")
                    FluentTextBox(
                        value = commissionPctText,
                        onValueChange = { raw ->
                            if (commissionEnabled && raw.all { c -> c.isDigit() || c == '.' }) {
                                commissionPctText = raw
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FluentSecondaryButton("Batal", onClick = onCancel, modifier = Modifier.weight(1f))
            FluentPrimaryButton(
                text = "Simpan",
                leadingIcon = FluentIcons.Save,
                onClick = {
                    val pct = (commissionPctText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                    val cleanBirth = birthDate.trim()
                    when {
                        name.isBlank() -> {
                            errorMessage = "Nama karyawan wajib diisi."
                        }
                        cleanBirth.isNotBlank() && !FilterDateUtils.isValidIsoDate(cleanBirth) -> {
                            errorMessage = "Format Tgl. Lahir tidak valid. Gunakan YYYY-MM-DD."
                        }
                        else -> {
                            onSave(
                                EmployeeEntity(
                                    id = code.trim().ifBlank { suggestedCode },
                                    name = name.trim(),
                                    role = role,
                                    shift = shift,
                                    address = address.trim(),
                                    city = city.trim().ifBlank { "Semarang" },
                                    phone = phone.trim(),
                                    whatsapp = whatsapp.trim(),
                                    email = email.trim(),
                                    birthDate = cleanBirth,
                                    isActive = isActive,
                                    commissionEnabled = commissionEnabled,
                                    commissionBasis = commissionBasis,
                                    commissionPct = if (commissionEnabled) pct else 0.0
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
