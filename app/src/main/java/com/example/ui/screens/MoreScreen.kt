package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DraftBannerSummary
import com.example.data.api.RbacPermissions
import com.example.ui.AppDestination
import com.example.ui.components.DraftResumeBanner
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.theme.FluentTheme

private data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val destination: AppDestination,
    val allowed: Boolean = true,
    val badgeText: String? = null
)

private data class MoreMenuSection(
    val title: String,
    val items: List<MoreMenuItem>
)

@Composable
fun MoreScreen(
    rbac: RbacPermissions = RbacPermissions(),
    stockOpnameDraftSummary: DraftBannerSummary? = null,
    onDiscardStockOpnameDraft: () -> Unit = {},
    onOpenModule: (AppDestination) -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias

    val sections = remember(rbac, stockOpnameDraftSummary) {
        listOf(
            MoreMenuSection(
                title = "OPERASIONAL & STOK",
                items = listOf(
                    MoreMenuItem(
                        title = "Stok Opname",
                        subtitle = "Scan barcode & hitung stok fisik",
                        iconRes = FluentIcons.BarcodeScanner,
                        destination = AppDestination.STOCK_OPNAME,
                        allowed = rbac.canOpname,
                        badgeText = stockOpnameDraftSummary?.let { "Draf (${it.itemCount})" }
                    ),
                    MoreMenuItem(
                        title = "Inventori & Mutasi",
                        subtitle = "Stok gudang, kartu stok & mutasi cabang",
                        iconRes = FluentIcons.BoxRegular,
                        destination = AppDestination.INVENTORY,
                        allowed = rbac.canViewInventory
                    ),
                    MoreMenuItem(
                        title = "Promo & Voucher",
                        subtitle = "Diskon qty bertingkat & kode voucher",
                        iconRes = FluentIcons.Tag,
                        destination = AppDestination.PROMO_VOUCHER,
                        allowed = rbac.canViewPromoVoucher
                    ),
                    MoreMenuItem(
                        title = "Referensi Master",
                        subtitle = "Divisi, kelompok, satuan, gudang & rak",
                        iconRes = FluentIcons.Layer,
                        destination = AppDestination.REFERENCES,
                        allowed = rbac.canViewMaster
                    )
                ).filter { it.allowed }
            ),
            MoreMenuSection(
                title = "KEUANGAN & LAPORAN",
                items = listOf(
                    MoreMenuItem(
                        title = "Asisten AI",
                        subtitle = "Analis data stok, opname, PO & margin",
                        iconRes = FluentIcons.DataTrending,
                        destination = AppDestination.AI_ASSISTANT,
                        allowed = true,
                        badgeText = "Analis Data"
                    ),
                    MoreMenuItem(
                        title = "Keuangan",
                        subtitle = "Petty cash, shift & setoran kasir",
                        iconRes = FluentIcons.Wallet,
                        destination = AppDestination.FINANCE,
                        allowed = rbac.canViewFinance
                    ),
                    MoreMenuItem(
                        title = "Laporan Analitik",
                        subtitle = "14 ringkasan performa & grafik",
                        iconRes = FluentIcons.DataTrending,
                        destination = AppDestination.REPORTS,
                        allowed = rbac.canViewReports
                    ),
                    MoreMenuItem(
                        title = "Laporan PDF",
                        subtitle = "15 dokumen A4 siap cetak & bagikan",
                        iconRes = FluentIcons.DocumentPdf,
                        destination = AppDestination.PDF_REPORTS,
                        allowed = rbac.canViewPdfReports
                    )
                ).filter { it.allowed }
            ),
            MoreMenuSection(
                title = "SISTEM & PENGATURAN",
                items = listOf(
                    MoreMenuItem(
                        title = "Admin",
                        subtitle = "User, hak akses, toko, log & backup",
                        iconRes = FluentIcons.ShieldKeyhole,
                        destination = AppDestination.ADMIN,
                        allowed = rbac.canViewAdmin
                    ),
                    MoreMenuItem(
                        title = "Pengaturan",
                        subtitle = "Tema, server, printer & loyalitas",
                        iconRes = FluentIcons.Settings,
                        destination = AppDestination.SETTINGS,
                        allowed = true
                    ),
                    MoreMenuItem(
                        title = "Tentang",
                        subtitle = "Versi aplikasi, pustaka & info sistem",
                        iconRes = FluentIcons.InfoFilled,
                        destination = AppDestination.ABOUT,
                        allowed = true
                    )
                ).filter { it.allowed }
            )
        ).filter { it.items.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (stockOpnameDraftSummary != null && rbac.canOpname) {
            item(key = "more_opname_draft_banner") {
                DraftResumeBanner(
                    summary = stockOpnameDraftSummary,
                    onResume = { onOpenModule(AppDestination.STOCK_OPNAME) },
                    onDiscard = onDiscardStockOpnameDraft,
                    tagPrefix = "more_opname_draft_banner"
                )
            }
        }

        sections.forEach { section ->
            item(key = "section_${section.title}") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .semantics { heading() }
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardBackground,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            section.items.forEachIndexed { index, item ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = colors.dividerColor,
                                        modifier = Modifier.padding(start = 58.dp)
                                    )
                                }
                                MoreMenuRow(
                                    item = item,
                                    isSystemSection = section.title.startsWith("SISTEM"),
                                    onClick = { onOpenModule(item.destination) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    item: MoreMenuItem,
    isSystemSection: Boolean,
    onClick: () -> Unit
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val iconBg = if (isSystemSection) {
        colors.inputBackground
    } else {
        alias.brandBackground2.copy(alpha = if (alias.isDark) 0.28f else 0.55f)
    }
    val iconTint = if (isSystemSection) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        alias.brandForeground1
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("more_tile_${item.destination.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            FluentIcon(
                resId = item.iconRes,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!item.badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = alias.brandBackground2.copy(alpha = if (alias.isDark) 0.35f else 0.65f)
            ) {
                Text(
                    text = item.badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = alias.brandForeground1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        FluentIcon(
            resId = FluentIcons.ChevronRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(16.dp)
        )
    }
}
