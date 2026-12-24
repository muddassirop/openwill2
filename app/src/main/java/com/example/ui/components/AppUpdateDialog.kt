package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurface
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextSecondary
import com.example.update.AppUpdateState
import java.util.Locale

private fun formatBytesMb(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes.toFloat() / (1024f * 1024f))

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallSettings: () -> Unit,
    onInstallNow: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val shouldShow = state is AppUpdateState.Available ||
        state is AppUpdateState.Downloading ||
        state is AppUpdateState.NeedsInstallPermission ||
        state is AppUpdateState.ReadyToInstall

    if (!shouldShow) return

    AlertDialog(
        onDismissRequest = {
            if (state !is AppUpdateState.Downloading) onDismiss()
        },
        containerColor = VeloSurface,
        titleContentColor = FrostWhite,
        textContentColor = VeloTextSecondary,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        when (state) {
                            is AppUpdateState.NeedsInstallPermission -> Color(0xFF2B2214)
                            is AppUpdateState.ReadyToInstall -> Color(0xFF132620)
                            is AppUpdateState.Error -> Color(0xFF2A141C)
                            else -> Color(0xFF171C28)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (state) {
                        is AppUpdateState.Downloading -> Icons.Outlined.Download
                        is AppUpdateState.NeedsInstallPermission -> Icons.Outlined.Security
                        is AppUpdateState.ReadyToInstall -> Icons.Outlined.InstallMobile
                        is AppUpdateState.Error -> Icons.Outlined.ErrorOutline
                        else -> Icons.Outlined.SystemUpdate
                    },
                    contentDescription = null,
                    tint = when (state) {
                        is AppUpdateState.ReadyToInstall -> VeloEmerald
                        is AppUpdateState.Error -> VeloRose
                        else -> FrostWhite
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        title = {
            Text(
                text = when (state) {
                    is AppUpdateState.Available -> "Update Available"
                    is AppUpdateState.Downloading -> "Downloading Update…"
                    is AppUpdateState.NeedsInstallPermission -> "Allow App Installs"
                    is AppUpdateState.ReadyToInstall -> "Ready to Install"
                    is AppUpdateState.Error -> "Update Failed"
                    else -> "App Update"
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = FrostWhite
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val info = when (state) {
                    is AppUpdateState.Available -> state.info
                    is AppUpdateState.Downloading -> state.info
                    is AppUpdateState.NeedsInstallPermission -> state.info
                    is AppUpdateState.ReadyToInstall -> state.info
                    else -> null
                }

                if (info != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill("Current v${BuildConfig.VERSION_CODE}", VeloTextSecondary)
                        Text("→", color = VeloTextSecondary)
                        StatusPill("${info.latestVersionName} (v${info.latestVersionCode})", VeloEmerald)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0B0E14),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Release Notes",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = FrostWhite.copy(alpha = 0.85f)
                            )
                            Text(
                                text = info.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = VeloTextSecondary
                            )
                        }
                    }
                }

                when (state) {
                    is AppUpdateState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.progress >= 0f) {
                                LinearProgressIndicator(
                                    progress = { state.progress },
                                    color = FrostWhite,
                                    trackColor = VeloSurfaceHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = FrostWhite,
                                    trackColor = VeloSurfaceHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                            val sizeLabel = if (state.totalBytes > 0) {
                                "${formatBytesMb(state.downloadedBytes)} / ${formatBytesMb(state.totalBytes)} (${(state.progress * 100).toInt()}%)"
                            } else {
                                formatBytesMb(state.downloadedBytes)
                            }
                            Text(
                                text = sizeLabel,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = FrostWhite.copy(alpha = 0.8f)
                            )
                        }
                    }
                    is AppUpdateState.NeedsInstallPermission -> {
                        Text(
                            text = "The APK finished downloading. Allow Openwill to install unknown apps in Settings, then return here to finish installing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VeloTextSecondary
                        )
                    }
                    is AppUpdateState.ReadyToInstall -> {
                        Text(
                            text = "Update downloaded and verified as a valid Android package. Tap Install Update to launch Android's package installer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VeloEmerald
                        )
                    }
                    is AppUpdateState.Error -> {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = VeloRose
                        )
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (state) {
                is AppUpdateState.Available -> Button(
                    onClick = onStartDownload,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    modifier = Modifier.testTag("update_download_button")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Update", fontWeight = FontWeight.SemiBold)
                }
                is AppUpdateState.NeedsInstallPermission -> Button(
                    onClick = onOpenInstallSettings,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    modifier = Modifier.testTag("update_allow_installs_button")
                ) {
                    Text("Allow Installs", fontWeight = FontWeight.SemiBold)
                }
                is AppUpdateState.ReadyToInstall -> Button(
                    onClick = onInstallNow,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    modifier = Modifier.testTag("update_install_now_button")
                ) {
                    Text("Install Update", fontWeight = FontWeight.SemiBold)
                }
                is AppUpdateState.Error -> Button(
                    onClick = onRetryCheck,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent)
                ) {
                    Text("Retry", fontWeight = FontWeight.SemiBold)
                }
                else -> Unit
            }
        },
        dismissButton = {
            when (state) {
                is AppUpdateState.Downloading -> OutlinedButton(
                    onClick = onCancelDownload,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.testTag("update_cancel_download_button")
                ) {
                    Text("Cancel", color = FrostWhite)
                }
                else -> TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("update_dismiss_button")
                ) {
                    Text(if (state is AppUpdateState.Available) "Later" else "Close", color = VeloTextSecondary)
                }
            }
        }
    )
}
