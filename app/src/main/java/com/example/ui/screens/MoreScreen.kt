package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.api.RbacPermissions
import com.example.ui.AppDestination
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.theme.FluentTheme

private data class ModuleTile(
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val iconTint: Color,
    val iconBg: Color,
    val destination: AppDestination,
    val allowed: Boolean = true
)

@Composable
fun MoreScreen(
    rbac: RbacPermissions = RbacPermissions(),
    onOpenModule: (AppDestination) -> Unit
) {
    val colors = FluentTheme.colors
    val tiles = listOf(
        ModuleTile(
            title = "Stok Opname",
            subtitle = "Scan barcode & hitung fisik",
            iconRes = FluentIcons.BarcodeScanner,
            iconTint = colors.accentBlue,
            iconBg = colors.navPillActiveBg.copy(alpha = 0.78f),
            destination = AppDestination.STOCK_OPNAME,
            allowed = rbac.canOpname
        ),
        ModuleTile(
            title = "Inventori & Mutasi",
            subtitle = "Stok gudang, kartu & mutasi",
            iconRes = FluentIcons.BoxRegular,
            iconTint = colors.indigoText,
            iconBg = colors.indigoBg,
            destination = AppDestination.INVENTORY,
            allowed = rbac.canViewInventory
        ),
        ModuleTile(
            title = "Promo & Voucher",
            subtitle = "Diskon qty & kode voucher",
            iconRes = FluentIcons.Tag,
            iconTint = colors.purpleText,
            iconBg = colors.purpleBg,
            destination = AppDestination.PROMO_VOUCHER,
            allowed = rbac.canViewPromoVoucher
        ),
        ModuleTile(
            title = "Referensi Master",
            subtitle = "Divisi, rak, satuan & lainnya",
            iconRes = FluentIcons.Layer,
            iconTint = colors.amberText,
            iconBg = colors.amberBg,
            destination = AppDestination.REFERENCES,
            allowed = rbac.canViewMaster
        ),
        ModuleTile(
            title = "Keuangan",
            subtitle = "Petty cash, shift & setoran",
            iconRes = FluentIcons.Wallet,
            iconTint = colors.emeraldText,
            iconBg = colors.emeraldBg,
            destination = AppDestination.FINANCE,
            allowed = rbac.canViewFinance
        ),
        ModuleTile(
            title = "Laporan Analitik",
            subtitle = "14 ringkasan & grafik",
            iconRes = FluentIcons.DataTrending,
            iconTint = colors.accentBlue,
            iconBg = colors.navPillActiveBg.copy(alpha = 0.72f),
            destination = AppDestination.REPORTS,
            allowed = rbac.canViewReports
        ),
        ModuleTile(
            title = "Laporan PDF",
            subtitle = "15 dokumen A4 siap cetak",
            iconRes = FluentIcons.DocumentPdf,
            iconTint = colors.amberText,
            iconBg = colors.amberBg,
            destination = AppDestination.PDF_REPORTS,
            allowed = rbac.canViewPdfReports
        ),
        ModuleTile(
            title = "Admin",
            subtitle = "User, hak akses & backup",
            iconRes = FluentIcons.ShieldKeyhole,
            iconTint = colors.roseText,
            iconBg = colors.roseBg,
            destination = AppDestination.ADMIN,
            allowed = rbac.canViewAdmin
        ),
        ModuleTile(
            title = "Pengaturan",
            subtitle = "Tema, printer & loyalitas",
            iconRes = FluentIcons.Settings,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            iconBg = colors.inputBackground,
            destination = AppDestination.SETTINGS,
            allowed = true
        )
    ).filter { it.allowed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "MODUL BACKOFFICE LAINNYA",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .semantics { heading() }
            )
        }

        val pairs = tiles.chunked(2)
        items(pairs.size) { rowIdx ->
            val rowItems = pairs[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { tile ->
                    FluentCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("more_tile_${tile.destination.name.lowercase()}"),
                        onClick = { onOpenModule(tile.destination) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(tile.iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            FluentIcon(
                                resId = tile.iconRes,
                                tint = tile.iconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = tile.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tile.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
