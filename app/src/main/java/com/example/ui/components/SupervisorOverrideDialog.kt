package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.SupervisorOverridePrompt
import com.example.ui.theme.FluentTheme

/**
 * Dialog verifikasi Administrator/Supervisor untuk aksi sensitif oleh user non-Administrator.
 * Tidak mengganti sesi login utama — hanya memanggil POST /api/auth/verify-supervisor.
 */
@Composable
fun SupervisorOverrideDialog(
    prompt: SupervisorOverridePrompt,
    isVerifying: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (usrId: String, password: String) -> Unit
) {
    val colors = FluentTheme.colors
    var supervisorId by remember(prompt) { mutableStateOf("") }
    var supervisorPassword by remember(prompt) { mutableStateOf("") }
    var showPassword by remember(prompt) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !isVerifying,
            dismissOnClickOutside = !isVerifying,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .testTag("supervisor_override_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 0.dp,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FluentIcon(
                        resId = FluentIcons.ShieldKeyhole,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Persetujuan Atasan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.amberBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Tindakan: ${prompt.actionLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.amberText
                            )
                            Text(
                                text = prompt.description.ifBlank {
                                    "Minta Supervisor atau Admin memasukkan akun untuk melanjutkan. Akun Anda yang sedang masuk tidak akan berubah."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.amberText.copy(alpha = 0.9f)
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        FluentInfoBar(
                            message = errorMessage,
                            severity = InfoBarSeverity.ERROR,
                            modifier = Modifier.testTag("supervisor_override_error")
                        )
                    }

                    FluentFieldLabel("Username Atasan / Admin", required = true)
                    FluentTextBox(
                        value = supervisorId,
                        onValueChange = { if (!isVerifying) supervisorId = it },
                        placeholder = "Contoh: admin",
                        leadingIcon = FluentIcons.Person,
                        modifier = Modifier.testTag("supervisor_id_input")
                    )

                    FluentFieldLabel("Kata Sandi", required = true)
                    FluentTextBox(
                        value = supervisorPassword,
                        onValueChange = { if (!isVerifying) supervisorPassword = it },
                        placeholder = "Masukkan kata sandi",
                        leadingIcon = FluentIcons.LockClosed,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                FluentIcon(
                                    resId = if (showPassword) FluentIcons.EyeOff else FluentIcons.Eye,
                                    contentDescription = if (showPassword) "Sembunyikan sandi" else "Lihat sandi",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag("supervisor_password_input")
                    )

                    if (isVerifying) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Memeriksa akun atasan...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FluentSecondaryButton(
                        text = "Batal",
                        enabled = !isVerifying,
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("supervisor_cancel_button")
                    )
                    FluentPrimaryButton(
                        text = if (isVerifying) "Memeriksa..." else "Setujui & Lanjut",
                        enabled = !isVerifying && supervisorId.isNotBlank() && supervisorPassword.isNotBlank(),
                        onClick = { onSubmit(supervisorId.trim(), supervisorPassword) },
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("supervisor_submit_button")
                    )
                }
            }
        }
    }
}
