package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomerEntity
import com.example.data.EmployeeEntity
import com.example.data.SupplierEntity
import com.example.data.api.CustomerMemberStatus
import com.example.ui.FilterDateUtils
import com.example.ui.FormatUtils
import com.example.ui.theme.FluentTheme
import java.util.Locale

@Composable
private fun PartnerMetricBox(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val alias = FluentTheme.alias
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = alias.neutralBackground2,
        border = BorderStroke(1.dp, alias.neutralStroke1)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = alias.neutralForeground2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = alias.neutralForeground2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PartnerInfoRow(label: String, value: String) {
    val alias = FluentTheme.alias
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = alias.neutralForeground2,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value.ifBlank { "-" },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = alias.neutralForeground1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tampilan Detail Pelanggan (View sebelum Edit) — konsisten dengan ProductDetailSheetContent.
 */
@Composable
fun CustomerDetailSheetContent(
    customer: CustomerEntity,
    memberStatus: CustomerMemberStatus? = null,
    isMemberStatusLoading: Boolean = false,
    isRenewingMember: Boolean = false,
    onLoadPhotoBytes: (suspend (String, String) -> ByteArray?)? = null,
    onLoadMemberStatus: ((String) -> Unit)? = null,
    onRenewMember: ((String, Int) -> Unit)? = null,
    onEdit: () -> Unit,
    onViewLoyaltyHistory: (() -> Unit)? = null,
    onExtendExpired: (() -> Unit)? = null
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var photoBytes by remember(customer.id) { mutableStateOf<ByteArray?>(null) }
    var showRenewChoices by remember(customer.id) { mutableStateOf(false) }

    LaunchedEffect(customer.id) {
        photoBytes = onLoadPhotoBytes?.invoke("customers", customer.id)
        onLoadMemberStatus?.invoke(customer.id)
    }

    val photoBitmap = remember(photoBytes) {
        photoBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val activeStatus = memberStatus?.takeIf { it.kodePelanggan.equals(customer.id, true) }
    val isExpired = activeStatus?.isExpired
        ?: (customer.expiryDate.isNotBlank() && customer.expiryDate < FilterDateUtils.REFERENCE_TODAY_ISO)
    val displayPoints = activeStatus?.poin ?: customer.points
    val displayLevel = activeStatus?.level?.takeIf { it.isNotBlank() } ?: customer.tier
    val displayLimit = activeStatus?.batasKredit ?: customer.creditLimit
    val displayReceivable = activeStatus?.piutangBerjalan ?: customer.balance
    val displayRemainingLimit = activeStatus?.sisaBatasKredit ?: (displayLimit - displayReceivable).coerceAtLeast(0L)
    val displayExpiry = activeStatus?.expiredDate?.takeIf { it.isNotBlank() } ?: customer.expiryDate

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_detail_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(58.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.navPillActiveBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, alias.neutralStroke1)
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "Foto ${customer.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        FluentIcon(
                            resId = FluentIcons.People,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(customer.id)
                        if (customer.cardBarcode.isNotBlank()) append(" • Kartu ${customer.cardBarcode}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(text = displayLevel, textColor = colors.accentBlue, backgroundColor = colors.navPillActiveBg)
                    StatusBadge(
                        text = if (customer.isActive) "Aktif" else "Nonaktif",
                        textColor = if (customer.isActive) alias.statusSuccessFg else alias.neutralForeground2,
                        backgroundColor = if (customer.isActive) alias.statusSuccessBg else alias.neutralBackground3
                    )
                    if (isExpired) {
                        StatusBadge(
                            text = "Habis Masa",
                            textColor = colors.roseText,
                            backgroundColor = colors.roseBg
                        )
                    }
                    if (activeStatus?.isBirthdayToday == true) {
                        StatusBadge(
                            text = if (activeStatus.age != null) "Ulang Tahun ke-${activeStatus.age}" else "Ulang Tahun!",
                            textColor = colors.amberText,
                            backgroundColor = colors.amberBg
                        )
                    }
                }
            }
        }

        if (activeStatus?.isBirthdayToday == true) {
            FluentInfoBar(
                message = "Hari ini ulang tahun pelanggan${activeStatus.age?.let { " (ke-$it tahun)" }.orEmpty()}. Anda bisa menawarkan promo atau bonus poin.",
                severity = InfoBarSeverity.INFO,
                modifier = Modifier.testTag("customer_birthday_banner")
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PartnerMetricBox(
                label = "Poin Member",
                value = "$displayPoints poin",
                sub = if (isMemberStatusLoading) "Memperbarui..." else if (customer.pointsEnabled) "Poin aktif" else "Poin nonaktif",
                valueColor = colors.accentBlue,
                modifier = Modifier.weight(1f)
            )
            PartnerMetricBox(
                label = "Sisa Limit Hutang",
                value = FormatUtils.formatRupiah(displayRemainingLimit),
                sub = "Terpakai ${FormatUtils.formatRupiah(displayReceivable)} dari ${FormatUtils.formatRupiah(displayLimit)}",
                valueColor = if (displayReceivable > 0L) colors.amberText else colors.emeraldText,
                modifier = Modifier.weight(1f).testTag("customer_credit_remaining_box")
            )
        }

        FluentFormSection(title = "Informasi & Kontak Pelanggan") {
            PartnerInfoRow("Telepon / WA", listOf(customer.phone, customer.whatsapp).filter { it.isNotBlank() && it != "-" }.distinct().joinToString(" • "))
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Email", customer.email)
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Kota / Alamat", listOf(customer.city, customer.address).filter { it.isNotBlank() && it != "-" }.joinToString(" — "))
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Masa Berlaku", "${customer.joinDate.ifBlank { "-" }} s/d ${displayExpiry.ifBlank { "-" }}")
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow(
                "Keuntungan Member",
                "Diskon: ${if (customer.discountEnabled) "Ya" else "Tidak"} • Poin: ${if (customer.pointsEnabled) "Ya" else "Tidak"}"
            )
        }

        if (showRenewChoices && onRenewMember != null) {
            FluentFormSection(title = "Pilih Lama Perpanjangan") {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("customer_renew_choices"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(6, 12, 24).forEach { months ->
                        FluentSecondaryButton(
                            text = "+$months Bulan",
                            enabled = !isRenewingMember,
                            onClick = {
                                onRenewMember(customer.id, months)
                                showRenewChoices = false
                            },
                            modifier = Modifier.weight(1f).testTag("customer_renew_${months}m_btn")
                        )
                    }
                }
            }
        }

        if (onViewLoyaltyHistory != null || onExtendExpired != null || onRenewMember != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onViewLoyaltyHistory != null) {
                    FluentSecondaryButton(
                        text = "Riwayat Poin",
                        leadingIcon = FluentIcons.PersonBadge,
                        onClick = onViewLoyaltyHistory,
                        modifier = Modifier.weight(1f).testTag("customer_detail_loyalty_btn")
                    )
                }
                if (onRenewMember != null) {
                    FluentSecondaryButton(
                        text = if (isRenewingMember) "Memproses..." else "Perpanjang",
                        leadingIcon = FluentIcons.Calendar,
                        enabled = !isRenewingMember,
                        onClick = { showRenewChoices = !showRenewChoices },
                        modifier = Modifier.weight(1f).testTag("customer_detail_extend_btn")
                    )
                } else if (onExtendExpired != null) {
                    FluentSecondaryButton(
                        text = "Perpanjang",
                        leadingIcon = FluentIcons.Calendar,
                        onClick = onExtendExpired,
                        modifier = Modifier.weight(1f).testTag("customer_detail_extend_btn")
                    )
                }
            }
        }

        FluentPrimaryButton(
            text = "Edit Pelanggan",
            leadingIcon = FluentIcons.Edit,
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().testTag("customer_detail_edit_button")
        )
    }
}

/**
 * Tampilan Detail Pemasok (View sebelum Edit) — konsisten dengan ProductDetailSheetContent.
 */
@Composable
fun SupplierDetailSheetContent(
    supplier: SupplierEntity,
    onEdit: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supplier_detail_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.amberBg,
                border = BorderStroke(1.dp, alias.neutralStroke1)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    FluentIcon(
                        resId = FluentIcons.BuildingShop,
                        tint = colors.amberText,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = supplier.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${supplier.id} • ${supplier.city.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(text = supplier.terms.ifBlank { "Tunai" }, textColor = colors.indigoText, backgroundColor = colors.indigoBg)
                    StatusBadge(
                        text = if (supplier.isActive) "Aktif" else "Nonaktif",
                        textColor = if (supplier.isActive) alias.statusSuccessFg else alias.neutralForeground2,
                        backgroundColor = if (supplier.isActive) alias.statusSuccessBg else alias.neutralBackground3
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PartnerMetricBox(
                label = "Sisa Hutang",
                value = FormatUtils.formatRupiah(supplier.debt),
                sub = if (supplier.debt > 0L) "Belum lunas" else "Lunas",
                valueColor = if (supplier.debt > 0L) colors.roseText else colors.emeraldText,
                modifier = Modifier.weight(1f)
            )
            PartnerMetricBox(
                label = "Limit Kredit",
                value = FormatUtils.formatRupiah(supplier.creditLimit),
                sub = "Termin ${supplier.terms.ifBlank { "-" }}",
                valueColor = colors.accentBlue,
                modifier = Modifier.weight(1f)
            )
        }

        FluentFormSection(title = "Informasi & Kontak Pemasok") {
            PartnerInfoRow("Telepon / WA", listOf(supplier.contact, supplier.whatsapp).filter { it.isNotBlank() && it != "-" }.distinct().joinToString(" • "))
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Email", supplier.email)
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Kota / Alamat", listOf(supplier.city, supplier.address).filter { it.isNotBlank() && it != "-" }.joinToString(" — "))
            if (supplier.establishedDate.isNotBlank()) {
                HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
                PartnerInfoRow("Terdaftar Sejak", supplier.establishedDate)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        FluentPrimaryButton(
            text = "Edit Pemasok",
            leadingIcon = FluentIcons.Edit,
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().testTag("supplier_detail_edit_button")
        )
    }
}

/**
 * Tampilan Detail Karyawan (View sebelum Edit) — konsisten dengan ProductDetailSheetContent.
 */
@Composable
fun EmployeeDetailSheetContent(
    employee: EmployeeEntity,
    onLoadPhotoBytes: (suspend (String, String) -> ByteArray?)? = null,
    onEdit: () -> Unit,
    onAdjustPoints: (() -> Unit)? = null
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    var photoBytes by remember(employee.id) { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(employee.id) {
        photoBytes = onLoadPhotoBytes?.invoke("employees", employee.id)
    }

    val photoBitmap = remember(photoBytes) {
        photoBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_detail_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(58.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.indigoBg,
                border = BorderStroke(1.dp, alias.neutralStroke1)
            ) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "Foto ${employee.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        FluentIcon(
                            resId = FluentIcons.Person,
                            tint = colors.indigoText,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = employee.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${employee.id} • ${employee.role.ifBlank { "-" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = alias.neutralForeground2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(text = employee.shift.ifBlank { "Reguler" }, textColor = colors.indigoText, backgroundColor = colors.indigoBg)
                    StatusBadge(
                        text = if (employee.isActive) "Aktif" else "Nonaktif",
                        textColor = if (employee.isActive) alias.statusSuccessFg else alias.neutralForeground2,
                        backgroundColor = if (employee.isActive) alias.statusSuccessBg else alias.neutralBackground3
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PartnerMetricBox(
                label = "Komisi",
                value = if (employee.commissionEnabled) "${String.format(Locale.US, "%.1f", employee.commissionPct)}%" else "Nonaktif",
                sub = if (employee.commissionEnabled) employee.commissionBasis else "Tidak mendapat komisi",
                valueColor = if (employee.commissionEnabled) colors.emeraldText else alias.neutralForeground2,
                modifier = Modifier.weight(1f)
            )
            PartnerMetricBox(
                label = "Jabatan & Shift",
                value = employee.role.ifBlank { "-" },
                sub = employee.shift.ifBlank { "-" },
                valueColor = colors.accentBlue,
                modifier = Modifier.weight(1f)
            )
        }

        FluentFormSection(title = "Informasi & Kontak Karyawan") {
            PartnerInfoRow("Telepon / WA", listOf(employee.phone, employee.whatsapp).filter { it.isNotBlank() && it != "-" }.distinct().joinToString(" • "))
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Email", employee.email)
            HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
            PartnerInfoRow("Kota / Alamat", listOf(employee.city, employee.address).filter { it.isNotBlank() && it != "-" }.joinToString(" — "))
            if (employee.birthDate.isNotBlank()) {
                HorizontalDivider(color = alias.neutralStroke1.copy(alpha = 0.45f))
                PartnerInfoRow("Tanggal Lahir", employee.birthDate)
            }
        }

        if (onAdjustPoints != null) {
            FluentSecondaryButton(
                text = "Sesuaikan Poin Karyawan",
                leadingIcon = FluentIcons.Calculator,
                onClick = onAdjustPoints,
                modifier = Modifier.fillMaxWidth().testTag("employee_detail_points_btn")
            )
        }

        FluentPrimaryButton(
            text = "Edit Karyawan",
            leadingIcon = FluentIcons.Edit,
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().testTag("employee_detail_edit_button")
        )
    }
}
