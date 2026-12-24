package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentLogoBadge
import com.example.ui.components.SettingsAccordionCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FluentTheme

@Composable
fun AboutScreen(
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val colors = FluentTheme.colors
    var expandDeps by rememberSaveable { mutableStateOf(false) }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            onNotify("Tidak dapat membuka tautan di browser.")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_screen_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FluentCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FluentLogoBadge(size = 46.dp, cornerRadius = 12.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BackOffice Mobile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Versi 2.4.0 • Fluent 2 Design System",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(
                        text = "Terbaru",
                        textColor = colors.emeraldText,
                        backgroundColor = colors.emeraldBg
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Aplikasi pengelolaan inventori, master data, transaksi, 14 laporan analitik, cetak 15 PDF A4, serta aturan loyalitas & label retail terintegrasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            FluentCard(contentPadding = PaddingValues(0.dp)) {
                AboutSectionHeaderLabel("TAUTAN & DUKUNGAN")
                HorizontalDivider(color = colors.dividerColor)
                AboutLinkRow(
                    title = "Repositori Sumber",
                    subtitle = "github.com/asifdzaki93/BackOffice",
                    onClick = { openUrl("https://github.com/asifdzaki93/BackOffice") }
                )
                HorizontalDivider(color = colors.dividerColor)
                AboutLinkRow(
                    title = "Masukan & Laporan Masalah",
                    subtitle = "Laporkan bug atau usulan fitur di GitHub Issues",
                    onClick = { openUrl("https://github.com/asifdzaki93/BackOffice/issues") }
                )
            }
        }

        item {
            SettingsAccordionCard(
                iconRes = FluentIcons.DocumentTable,
                title = "Pustaka & Referensi Terbuka",
                subtitle = "Komponen UI, database lokal & ikon sistem yang digunakan",
                badgeText = "6 paket",
                expanded = expandDeps,
                onToggle = { expandDeps = !expandDeps }
            ) {
                val libs = listOf(
                    "Jetpack Compose & Material 3" to "Antarmuka deklaratif Android modern",
                    "Microsoft Fluent System Icons" to "Ikon resmi Regular & Filled Fluent 2",
                    "AndroidX Room Database" to "Penyimpanan lokal terstruktur & kueri analitik",
                    "AndroidX DataStore Preferences" to "Preferensi tema, printer & aturan loyalitas",
                    "Android PdfDocument & PdfRenderer" to "Cetak PDF A4 Portrait & label retail",
                    "Kotlin Coroutines & Flow" to "Pemrosesan asinkron reaktif"
                )
                libs.forEachIndexed { idx, (name, desc) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (idx != libs.lastIndex) {
                        HorizontalDivider(color = colors.dividerColor)
                    }
                }
            }
        }

        item {
            FluentCard {
                Text(
                    text = "Hak Cipta © 2026 SIMPOS BackOffice",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Diadaptasi dari BackOffice WinUI 3 Desktop untuk pengalaman operasional retail mobile yang konsisten.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AboutLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = FluentTheme.colors.accentBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FluentIcon(
            resId = FluentIcons.ChevronRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun AboutSectionHeaderLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { heading() }
    )
}
