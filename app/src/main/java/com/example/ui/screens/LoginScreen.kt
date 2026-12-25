package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.api.LanScanEvent
import com.example.data.api.LanServerScanner
import com.example.data.api.ServerHealthResult
import com.example.data.api.ServerHealthStatus
import com.example.ui.components.FluentBackdrop
import com.example.ui.components.FluentCard
import com.example.ui.components.FluentIcon
import com.example.ui.components.FluentIcons
import com.example.ui.components.FluentLogoBadge
import com.example.ui.components.FluentPrimaryButton
import com.example.ui.components.FluentTextBox
import com.example.ui.components.ServerConfigBottomSheet
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.flow.Flow

@Composable
fun LoginScreen(
    initialServerUrl: String,
    isLoading: Boolean = false,
    onServerUrlSaved: (String) -> Unit = {},
    onLogin: (serverUrl: String, username: String, password: String) -> Unit,
    healthChecker: suspend (String) -> ServerHealthResult = { LanServerScanner.checkServerHealth(it) },
    lanScanner: (Int) -> Flow<LanScanEvent> = { port -> LanServerScanner.scanLan(port) }
) {
    val colors = FluentTheme.colors
    var serverUrl by rememberSaveable(initialServerUrl) { mutableStateOf(initialServerUrl) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showServerSheet by remember { mutableStateOf(false) }
    var healthStatus by remember { mutableStateOf(ServerHealthStatus.CHECKING) }

    // Cek status koneksi server aktif di latar belakang untuk titik hijau/merah pada ikon gerigi
    LaunchedEffect(serverUrl) {
        if (serverUrl.isBlank()) {
            healthStatus = ServerHealthStatus.OFFLINE
            return@LaunchedEffect
        }
        healthStatus = ServerHealthStatus.CHECKING
        val result = healthChecker(serverUrl)
        healthStatus = if (result.isOnline) ServerHealthStatus.ONLINE else ServerHealthStatus.OFFLINE
    }

    val statusDotColor = when (healthStatus) {
        ServerHealthStatus.ONLINE -> colors.emeraldText
        ServerHealthStatus.OFFLINE -> colors.roseText
        ServerHealthStatus.CHECKING -> MaterialTheme.colorScheme.outline
    }
    val statusDescription = when (healthStatus) {
        ServerHealthStatus.ONLINE -> "Pengaturan server, terhubung"
        ServerHealthStatus.OFFLINE -> "Pengaturan server, tidak terhubung"
        ServerHealthStatus.CHECKING -> "Pengaturan server, memeriksa koneksi"
    }

    FluentBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FluentLogoBadge(size = 58.dp, cornerRadius = 14.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.login_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.login_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                FluentCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .padding(vertical = 24.dp),
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.login_username_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FluentTextBox(
                        value = username,
                        onValueChange = { if (!isLoading) username = it },
                        leadingIcon = FluentIcons.Person,
                        placeholder = "User ID",
                        modifier = Modifier.testTag("login_username_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.login_password_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FluentTextBox(
                        value = password,
                        onValueChange = { if (!isLoading) password = it },
                        leadingIcon = FluentIcons.LockClosed,
                        placeholder = "Password",
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingContent = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                FluentIcon(
                                    resId = if (passwordVisible) FluentIcons.EyeOff else FluentIcons.Eye,
                                    contentDescription = if (passwordVisible) "Sembunyikan password" else "Tampilkan password",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag("login_password_input")
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    FluentPrimaryButton(
                        text = if (isLoading) "Menghubungkan..." else stringResource(R.string.login_button),
                        enabled = !isLoading,
                        onClick = { onLogin(serverUrl, username, password) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_submit_button")
                    )
                }

                Box(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = stringResource(R.string.login_footer),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            // Ikon gerigi pengaturan server di sudut kanan atas dengan titik indikator hijau/merah
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = { if (!isLoading) showServerSheet = true },
                    modifier = Modifier.testTag("login_server_settings_button")
                ) {
                    FluentIcon(
                        resId = FluentIcons.Settings,
                        contentDescription = statusDescription,
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-10).dp, y = 10.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                        .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .testTag("login_server_status_dot")
                )
            }
        }
    }

    if (showServerSheet) {
        ServerConfigBottomSheet(
            currentServerUrl = serverUrl,
            activeHealthStatus = healthStatus,
            onServerVerifiedAndSaved = { normalizedUrl, _ ->
                serverUrl = normalizedUrl
                healthStatus = ServerHealthStatus.ONLINE
                showServerSheet = false
                onServerUrlSaved(normalizedUrl)
            },
            onDismiss = { showServerSheet = false },
            healthChecker = healthChecker,
            lanScanner = lanScanner
        )
    }
}
