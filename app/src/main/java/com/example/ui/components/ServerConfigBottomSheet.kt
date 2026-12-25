package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.api.DiscoveredServer
import com.example.data.api.KasirApiClient
import com.example.data.api.LanScanEvent
import com.example.data.api.LanServerScanner
import com.example.data.api.ServerHealthResult
import com.example.data.api.ServerHealthStatus
import com.example.ui.theme.FluentBlue
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Bottom sheet pengaturan server (Fluent 2):
 * - Input URL manual / tunnel dengan normalisasi cerdas (http:// untuk IP/port 5050, https:// untuk tunnel)
 * - Auto-scan jaringan lokal pada port 5050 begitu sheet dibuka
 * - Setiap server yang dipilih diverifikasi melalui `/api/app/health` sebelum disimpan
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerConfigBottomSheet(
    currentServerUrl: String,
    activeHealthStatus: ServerHealthStatus,
    onServerVerifiedAndSaved: (normalizedUrl: String, health: ServerHealthResult) -> Unit,
    onDismiss: () -> Unit,
    healthChecker: suspend (String) -> ServerHealthResult = { LanServerScanner.checkServerHealth(it) },
    lanScanner: (Int) -> Flow<LanScanEvent> = { port -> LanServerScanner.scanLan(port) }
) {
    val colors = FluentTheme.colors
    val alias = FluentTheme.alias
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var urlDraft by remember(currentServerUrl) { mutableStateOf(currentServerUrl) }
    var isVerifying by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    var scanTrigger by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var scanTotal by remember { mutableIntStateOf(0) }
    var scanError by remember { mutableStateOf<String?>(null) }
    val discoveredServers = remember { mutableStateListOf<DiscoveredServer>() }

    // Auto-scan port 5050 begitu bottom sheet dibuka (dan dibatalkan otomatis saat sheet ditutup)
    LaunchedEffect(scanTrigger) {
        isScanning = true
        scannedCount = 0
        scanTotal = 0
        scanError = null
        discoveredServers.clear()
        try {
            lanScanner(LanServerScanner.DEFAULT_LAN_PORT).collect { event ->
                when (event) {
                    is LanScanEvent.Progress -> {
                        scannedCount = event.scanned
                        scanTotal = event.total
                    }
                    is LanScanEvent.Found -> {
                        if (discoveredServers.none { it.baseUrl == event.server.baseUrl }) {
                            discoveredServers.add(event.server)
                        }
                    }
                    is LanScanEvent.Completed -> {
                        scanError = event.errorMessage
                        isScanning = false
                    }
                }
            }
        } finally {
            isScanning = false
        }
    }

    fun verifyAndSave(rawUrl: String) {
        if (isVerifying) return
        val normalized = KasirApiClient.normalizeBaseUrl(rawUrl)
        if (normalized == null) {
            feedbackMessage = "Format alamat tidak valid. Contoh: https://kasir.domain.com atau 192.168.1.10:5050"
            feedbackIsError = true
            return
        }
        scope.launch {
            isVerifying = true
            feedbackMessage = null
            feedbackIsError = false
            val health = healthChecker(normalized)
            isVerifying = false
            if (health.isOnline) {
                onServerVerifiedAndSaved(health.normalizedUrl, health)
            } else {
                feedbackMessage = health.errorMessage ?: "Server tidak merespons pada /api/app/health."
                feedbackIsError = true
            }
        }
    }

    val normalizedActive = remember(currentServerUrl) {
        KasirApiClient.normalizeBaseUrl(currentServerUrl).orEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("server_config_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.navPillActiveBg,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FluentIcon(
                            resId = FluentIcons.Server,
                            contentDescription = null,
                            tint = alias.brandForeground1,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengaturan Server",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val dotColor = when (activeHealthStatus) {
                            ServerHealthStatus.ONLINE -> colors.emeraldText
                            ServerHealthStatus.OFFLINE -> colors.roseText
                            ServerHealthStatus.CHECKING -> MaterialTheme.colorScheme.outline
                        }
                        val statusLabel = when (activeHealthStatus) {
                            ServerHealthStatus.ONLINE -> "Server aktif & terjangkau"
                            ServerHealthStatus.OFFLINE -> "Server tidak terjangkau"
                            ServerHealthStatus.CHECKING -> "Memeriksa koneksi..."
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("server_config_close_button")
                ) {
                    FluentIcon(
                        resId = FluentIcons.Dismiss,
                        contentDescription = "Tutup pengaturan server",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Section 1: Manual / Tunnel URL
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "URL Server (Tunnel atau Manual)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FluentTextBox(
                    value = urlDraft,
                    onValueChange = {
                        if (!isVerifying) {
                            urlDraft = it
                            if (feedbackMessage != null) feedbackMessage = null
                        }
                    },
                    leadingIcon = FluentIcons.Server,
                    placeholder = "https://kasir.domain.com atau 192.168.1.10:5050",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.testTag("server_config_url_input")
                )
                Text(
                    text = "Otomatis memakai http:// untuk IP lokal atau port 5050, dan https:// untuk domain tunnel.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!feedbackMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (feedbackIsError) colors.roseBg else colors.emeraldBg,
                        border = BorderStroke(
                            1.dp,
                            (if (feedbackIsError) colors.roseText else colors.emeraldText).copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("server_config_feedback")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FluentIcon(
                                resId = if (feedbackIsError) FluentIcons.ErrorCircleFilled else FluentIcons.CheckmarkCircleFilled,
                                contentDescription = null,
                                tint = if (feedbackIsError) colors.roseText else colors.emeraldText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = feedbackMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (feedbackIsError) colors.roseText else colors.emeraldText
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                FluentPrimaryButton(
                    text = if (isVerifying) "Memeriksa..." else "Uji & Simpan",
                    enabled = !isVerifying && urlDraft.isNotBlank(),
                    onClick = { verifyAndSave(urlDraft) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_config_save_button")
                )
            }

            HorizontalDivider(color = colors.dividerColor)

            // Section 2: LAN Auto-Discovery (Port 5050)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Server Lokal (Port ${LanServerScanner.DEFAULT_LAN_PORT})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subtitle = when {
                            isScanning && scanTotal > 0 -> "Memindai jaringan lokal... $scannedCount/$scanTotal"
                            isScanning -> "Memindai jaringan lokal..."
                            discoveredServers.isNotEmpty() -> "${discoveredServers.size} server ditemukan"
                            !scanError.isNullOrBlank() -> scanError.orEmpty()
                            else -> "Tidak ada server aktif di port ${LanServerScanner.DEFAULT_LAN_PORT}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                enabled = !isScanning && !isVerifying,
                                role = Role.Button,
                                onClick = { scanTrigger += 1 }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("server_config_rescan_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FluentIcon(
                            resId = FluentIcons.ArrowSync,
                            contentDescription = null,
                            tint = if (isScanning || isVerifying) MaterialTheme.colorScheme.onSurfaceVariant else alias.brandForeground1,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Pindai Ulang",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isScanning || isVerifying) MaterialTheme.colorScheme.onSurfaceVariant else alias.brandForeground1
                        )
                    }
                }

                if (isScanning) {
                    if (scanTotal > 0) {
                        LinearProgressIndicator(
                            progress = { (scannedCount.toFloat() / scanTotal.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = FluentBlue,
                            trackColor = colors.dividerColor
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = FluentBlue,
                            trackColor = colors.dividerColor
                        )
                    }
                }

                if (discoveredServers.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inputBackground.copy(alpha = if (alias.isDark) 0.55f else 0.7f),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            discoveredServers.forEachIndexed { idx, server ->
                                if (idx > 0) HorizontalDivider(color = colors.dividerColor)
                                val isCurrent = normalizedActive.equals(server.baseUrl, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .clickable(enabled = !isVerifying) {
                                            urlDraft = server.baseUrl.removeSuffix("/")
                                            verifyAndSave(server.baseUrl)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("server_discovered_${server.host}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(colors.emeraldText)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = server.host,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isCurrent) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = colors.emeraldBg
                                                ) {
                                                    Text(
                                                        text = "Aktif",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.emeraldText,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${server.label} • ${server.latencyMs} ms",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    FluentIcon(
                                        resId = if (isCurrent) FluentIcons.CheckmarkCircleFilled else FluentIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = if (isCurrent) colors.emeraldText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (!isScanning) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inputBackground.copy(alpha = if (alias.isDark) 0.45f else 0.65f),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("server_config_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = scanError ?: "Belum ada server lokal ditemukan",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Pastikan perangkat terhubung ke Wi-Fi toko yang sama dengan komputer Kasir API (port 5050), atau masukkan URL tunnel di atas.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
