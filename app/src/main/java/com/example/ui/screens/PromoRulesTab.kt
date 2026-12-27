package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.LoyaltySettings
import com.example.data.SettingsCatalog
import com.example.data.api.ServerStoreSettings
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentDropdownChip
import com.example.ui.components.FluentFieldLabel
import com.example.ui.components.FluentFormSection
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentInfoBar
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.FluentToggleSwitch
import com.example.ui.components.InfoBarSeverity
import com.example.ui.components.SettingsAccordionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tab terpusat Aturan Promo, Voucher, Poin & Member di halaman Promo & Voucher,
 * mengadopsi gaya visual halaman Pengaturan (kartu status berheader kapital,
 * kotak ikon kiri pada tiap baris, divider tipis, dan akordeon rapi).
 */
@Composable
internal fun PromoRulesTab(
    loyaltySettings: LoyaltySettings,
    serverStoreSettings: ServerStoreSettings,
    canEditServerSettings: Boolean,
    isStoreSettingsLoading: Boolean,
    isSaving: Boolean,
    onLoadServerSettings: () -> Unit,
    onSaveRules: (LoyaltySettings, masaAktifMemberBulan: String) -> Unit
) {
    val colors = FluentTheme.colors
    var draft by remember { mutableStateOf(loyaltySettings) }
    var memberMonthsDraft by remember { mutableStateOf(serverStoreSettings.masaAktifMemberBulan.ifBlank { "12" }) }

    LaunchedEffect(Unit) {
        onLoadServerSettings()
    }
    LaunchedEffect(loyaltySettings) {
        draft = loyaltySettings
    }
    LaunchedEffect(serverStoreSettings.masaAktifMemberBulan) {
        if (serverStoreSettings.masaAktifMemberBulan.isNotBlank()) {
            memberMonthsDraft = serverStoreSettings.masaAktifMemberBulan
        }
    }

    var expandPoints by rememberSaveable { mutableStateOf(true) }
    var expandVoucher by rememberSaveable { mutableStateOf(true) }
    var expandMember by rememberSaveable { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val idFormat = remember { NumberFormat.getNumberInstance(Locale.Builder().setLanguage("id").setRegion("ID").build()) }

    Box(modifier = Modifier.fillMaxSize().testTag("promo_rules_tab")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!statusMessage.isNullOrBlank()) {
                item {
                    FluentInfoBar(
                        message = statusMessage.orEmpty(),
                        severity = InfoBarSeverity.SUCCESS,
                        onDismiss = { statusMessage = null }
                    )
                }
            }

            if (isStoreSettingsLoading) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "  Menyelaraskan aturan server...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (!canEditServerSettings) {
                item {
                    FluentInfoBar(
                        message = "Akun Anda hanya mengubah aturan lokal perangkat. Sinkronisasi ke tabel SETING server memerlukan izin Pengaturan Toko.",
                        severity = InfoBarSeverity.INFO
                    )
                }
            }

            // Kartu Ringkasan Status Global (gaya kartu grup Pengaturan)
            item {
                FluentCard(contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxWidth()) {
                    PromoSectionHeaderLabel(
                        text = "STATUS ATURAN GLOBAL",
                        trailingText = if (canEditServerSettings) "Sinkron SETING" else "Lokal"
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PromoIconBox(
                                iconRes = FluentIcons.Tag,
                                tint = if (draft.aktifPromo) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = if (draft.aktifPromo) colors.emeraldBg else colors.inputBackground
                            )
                            Column {
                                Text("Promo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                StatusBadge(
                                    text = if (draft.aktifPromo) "Aktif" else "Off",
                                    textColor = if (draft.aktifPromo) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                    backgroundColor = if (draft.aktifPromo) colors.emeraldBg else colors.inputBackground
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .width(1.dp)
                                .height(28.dp)
                                .background(colors.dividerColor)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PromoIconBox(
                                iconRes = FluentIcons.Money,
                                tint = if (draft.poinDariTotalJual) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = if (draft.poinDariTotalJual) colors.navPillActiveBg.copy(alpha = 0.72f) else colors.inputBackground
                            )
                            Column {
                                Text("Poin", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                StatusBadge(
                                    text = if (draft.poinDariTotalJual) "Aktif" else "Off",
                                    textColor = if (draft.poinDariTotalJual) colors.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    backgroundColor = if (draft.poinDariTotalJual) colors.navPillActiveBg.copy(alpha = 0.72f) else colors.inputBackground
                                )
                            }
                        }
                    }
                }
            }

            // 1. Poin Belanja & Nilai Tukar
            item {
                SettingsAccordionCard(
                    iconRes = FluentIcons.Money,
                    title = "Poin Belanja & Nilai Tukar",
                    subtitle = "Rumus perolehan poin otomatis dan nilai tukar ke rupiah",
                    badgeText = if (draft.poinDariTotalJual) "Aktif" else "Nonaktif",
                    expanded = expandPoints,
                    onToggle = { expandPoints = !expandPoints },
                    modifier = Modifier.testTag("promo_rules_points_expander")
                ) {
                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.Money,
                        title = "Poin dari Total Belanja",
                        subtitle = "Member otomatis memperoleh poin saat total nota memenuhi syarat",
                        checked = draft.poinDariTotalJual,
                        onCheckedChange = { draft = draft.copy(poinDariTotalJual = it) }
                    )

                    HorizontalDivider(color = colors.dividerColor)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel(text = "Syarat Minimum Belanja Dapat Poin")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FluentDropdownChip(
                                selectedLabel = draft.operatorPoin,
                                options = SettingsCatalog.pointOperators,
                                onSelect = { draft = draft.copy(operatorPoin = it) },
                                modifier = Modifier.width(86.dp)
                            )
                            FluentTextBox(
                                value = draft.nominalPoin.toString(),
                                onValueChange = { raw ->
                                    draft = draft.copy(nominalPoin = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                                },
                                placeholder = "20000",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel(text = "Jumlah Poin Didapat")
                            FluentTextBox(
                                value = draft.poinBonus.toString(),
                                onValueChange = { raw ->
                                    draft = draft.copy(poinBonus = raw.filter { it.isDigit() }.toIntOrNull() ?: 0)
                                },
                                placeholder = "1",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentFieldLabel(text = "Nilai Tukar 1 Poin (Rp)")
                            FluentTextBox(
                                value = draft.nilaiPoin.toString(),
                                onValueChange = { raw ->
                                    draft = draft.copy(nilaiPoin = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                                },
                                placeholder = "750",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }

                    val sampleSpend = 100_000L
                    val earnedPoints = if (draft.poinDariTotalJual && draft.nominalPoin > 0L) {
                        (sampleSpend / draft.nominalPoin).toInt() * draft.poinBonus
                    } else 0
                    val redeemValue = earnedPoints * draft.nilaiPoin
                    FluentInfoBar(
                        title = "Simulasi Nota Rp ${idFormat.format(sampleSpend)}",
                        message = if (draft.poinDariTotalJual) {
                            "Belanja ${draft.operatorPoin} Rp ${idFormat.format(draft.nominalPoin)} → dapat $earnedPoints poin (senilai Rp ${idFormat.format(redeemValue)})."
                        } else {
                            "Pemberian poin otomatis dari total belanja sedang nonaktif."
                        },
                        severity = InfoBarSeverity.INFO
                    )
                }
            }

            // 2. Voucher Otomatis & Minimum Belanja
            item {
                SettingsAccordionCard(
                    iconRes = FluentIcons.Tag,
                    title = "Voucher Belanja & Otomatis",
                    subtitle = "Batas minimum pakai voucher dan penerbitan otomatis",
                    badgeText = if (draft.promoVcrAktif) "Otomatis On" else "Manual",
                    expanded = expandVoucher,
                    onToggle = { expandVoucher = !expandVoucher },
                    modifier = Modifier.testTag("promo_rules_voucher_expander")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel(text = "Minimum Belanja Pakai Voucher (Rp)")
                        FluentTextBox(
                            value = draft.minBeliVoucher.toString(),
                            onValueChange = { raw ->
                                draft = draft.copy(minBeliVoucher = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                            },
                            placeholder = "100000",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }

                    HorizontalDivider(color = colors.dividerColor)

                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.Tag,
                        title = "Promo Voucher Otomatis",
                        subtitle = "Terbitkan voucher otomatis saat pelanggan mencapai syarat belanja",
                        checked = draft.promoVcrAktif,
                        onCheckedChange = { draft = draft.copy(promoVcrAktif = it) }
                    )

                    AnimatedVisibility(visible = draft.promoVcrAktif) {
                        FluentFormSection(title = "Rincian Voucher Otomatis") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FluentFieldLabel(text = "Min. Belanja (Rp)")
                                    FluentTextBox(
                                        value = draft.promoVcrMinTrans.toString(),
                                        onValueChange = { raw ->
                                            draft = draft.copy(promoVcrMinTrans = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                                        },
                                        placeholder = "100000",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FluentFieldLabel(text = "Nominal (Rp)")
                                    FluentTextBox(
                                        value = draft.promoVcrNominal.toString(),
                                        onValueChange = { raw ->
                                            draft = draft.copy(promoVcrNominal = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
                                        },
                                        placeholder = "5000",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FluentFieldLabel(text = "Masa Berlaku Voucher (Hari)")
                                FluentTextBox(
                                    value = draft.promoVcrMasa.toString(),
                                    onValueChange = { raw ->
                                        draft = draft.copy(promoVcrMasa = (raw.filter { it.isDigit() }.toIntOrNull() ?: 1).coerceAtLeast(1))
                                    },
                                    placeholder = "30",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Member, Hadiah & Sakelar Promo / Diskon
            item {
                SettingsAccordionCard(
                    iconRes = FluentIcons.People,
                    title = "Promo Global, Member & Diskon Kasir",
                    subtitle = "Sakelar promo otomatis, level harga member, hadiah & izin diskon",
                    badgeText = if (draft.aktifPromo) "Promo On" else "Promo Off",
                    expanded = expandMember,
                    onToggle = { expandMember = !expandMember },
                    modifier = Modifier.testTag("promo_rules_member_expander")
                ) {
                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.Tag,
                        title = "Aktifkan Promo Penjualan",
                        subtitle = "Otomatis terapkan diskon jumlah, promo periode & bonus barang",
                        checked = draft.aktifPromo,
                        onCheckedChange = { draft = draft.copy(aktifPromo = it) }
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.Edit,
                        title = "Izin Kasir Ubah Diskon",
                        subtitle = "Izinkan kasir mengubah diskon manual langsung di transaksi",
                        checked = draft.ijinUserUpdateDiskon,
                        onCheckedChange = { draft = draft.copy(ijinUserUpdateDiskon = it) }
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.Sparkle,
                        title = "Hadiah Member Ulang Tahun",
                        subtitle = "Aktifkan pemberian hadiah khusus saat member berulang tahun",
                        checked = draft.hadiahMember,
                        onCheckedChange = { draft = draft.copy(hadiahMember = it) }
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.People,
                        title = "Aktifkan Level Harga Member",
                        subtitle = "Gunakan skema harga bertingkat (Level 1–5) sesuai level pelanggan",
                        checked = draft.aktifLevel,
                        onCheckedChange = { draft = draft.copy(aktifLevel = it) }
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    PromoRuleSwitchRow(
                        iconRes = FluentIcons.Calculator,
                        title = "Harga Level Menggunakan Persen (%)",
                        subtitle = "Hitung harga level sebagai persentase dari harga jual normal",
                        checked = draft.hrgLevelDgnPersen,
                        onCheckedChange = { draft = draft.copy(hrgLevelDgnPersen = it) }
                    )
                    HorizontalDivider(color = colors.dividerColor)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentFieldLabel(text = "Masa Berlaku Member (Bulan)")
                        FluentTextBox(
                            value = memberMonthsDraft,
                            onValueChange = { s -> if (s.all(Char::isDigit)) memberMonthsDraft = s },
                            placeholder = "12",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.testTag("promo_rules_member_months_input")
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(6.dp)) }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                FluentPrimaryButton(
                    text = if (isSaving) "Menyimpan..." else "Simpan Aturan",
                    leadingIcon = FluentIcons.Save,
                    enabled = !isSaving,
                    onClick = {
                        val cleanedMonths = memberMonthsDraft.ifBlank { "12" }
                        onSaveRules(draft, cleanedMonths)
                        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                        statusMessage = if (canEditServerSettings) {
                            "Aturan promo, voucher & poin tersimpan dan diselaraskan ke server ($time)."
                        } else {
                            "Aturan promo, voucher & poin tersimpan di perangkat ($time)."
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("promo_rules_save_button")
                )
            }
        }
    }
}

@Composable
private fun PromoRuleSwitchRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PromoIconBox(iconRes = iconRes)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = title
        )
    }
}
