package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.AuditPolicyMode
import com.example.security.AuditSeverity
import com.example.security.AuditVerdict
import com.example.security.PendingSecurityAction
import com.example.security.SecurityAuditReport
import com.example.security.SecurityFinding
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloTextMuted
import com.example.ui.theme.VeloTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditGateSheet(
    report: SecurityAuditReport,
    policy: AuditPolicyMode,
    pendingAction: PendingSecurityAction?,
    onCancel: () -> Unit,
    onApproveAnyway: () -> Unit
) {
    val accentColor = when (report.verdict) {
        AuditVerdict.SAFE -> VeloEmerald
        AuditVerdict.CAUTION -> VeloAmber
        AuditVerdict.HIGH_RISK -> Color(0xFFFF926B)
        AuditVerdict.BLOCKED -> VeloRose
    }
    val verdictIcon = when (report.verdict) {
        AuditVerdict.SAFE -> Icons.Outlined.GppGood
        AuditVerdict.CAUTION -> Icons.Outlined.WarningAmber
        AuditVerdict.HIGH_RISK -> Icons.Outlined.Shield
        AuditVerdict.BLOCKED -> Icons.Outlined.Block
    }

    ModalBottomSheet(
        onDismissRequest = onCancel,
        containerColor = Color(0xFF0C0F16)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(verdictIcon, contentDescription = report.verdict.label, tint = accentColor, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (pendingAction != null) "Security Audit Gate" else "Last Security Audit",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = FrostWhite
                    )
                    Text(
                        text = "${report.sourceOrigin} • ${policy.label} • ${report.filesScanned} item(s) scanned",
                        style = MaterialTheme.typography.bodySmall,
                        color = VeloTextSecondary
                    )
                }
                StatusPill(label = report.verdict.label, dotColor = accentColor)
            }

            // Target & Risk Score Meter
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF121621),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = report.targetLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = FrostWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Risk ${report.riskScore}/100",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (report.riskScore / 100f).coerceIn(0.03f, 1f) },
                        color = accentColor,
                        trackColor = Color(0xFF1E2433),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = when {
                            report.verdict == AuditVerdict.BLOCKED ->
                                "Blocked before download/install. High-risk or malicious patterns were detected."
                            report.verdict == AuditVerdict.HIGH_RISK && policy == AuditPolicyMode.POWER_STRICT ->
                                "Blocked by Power Strict mode. Nothing was saved or equipped."
                            report.findings.isEmpty() ->
                                "Static audit passed cleanly with zero suspicious patterns detected."
                            else ->
                                "Review every finding below before allowing this skill or repo into Openwill."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VeloTextSecondary
                    )
                }
            }

            // Findings List
            if (report.findings.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0E1A16),
                    border = BorderStroke(1.dp, VeloEmerald.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.GppGood, contentDescription = null, tint = VeloEmerald, modifier = Modifier.size(20.dp))
                        Text(
                            "Checked for piped installers, secret theft, webhooks, destructive deletes, prompt injection, obfuscation, and unsafe paths.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FrostWhite.copy(alpha = 0.88f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(report.findings) { finding ->
                        AuditFindingRow(finding)
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            // Safe-by-default actions
            if (pendingAction != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pendingAction.canOverride) {
                        OutlinedButton(
                            onClick = onApproveAnyway,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("security_audit_allow_button")
                        ) {
                            Text("Allow Once", color = accentColor, fontWeight = FontWeight.Medium)
                        }
                    }
                    Button(
                        onClick = onCancel,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FrostWhite,
                            contentColor = VeloOnAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("security_audit_block_button")
                    ) {
                        Text(
                            if (pendingAction.canOverride) "Cancel & Block" else "Close (Blocked)",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Button(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun AuditFindingRow(finding: SecurityFinding) {
    val sevColor = when (finding.severity) {
        AuditSeverity.CRITICAL -> VeloRose
        AuditSeverity.HIGH -> Color(0xFFFF926B)
        AuditSeverity.MEDIUM -> VeloAmber
        AuditSeverity.LOW -> Color(0xFF94BDFF)
        AuditSeverity.INFO -> VeloTextSecondary
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF121621),
        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(sevColor)
                )
                Text(
                    text = finding.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = FrostWhite,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = finding.severity.label.uppercase(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = sevColor
                )
            }
            Text(
                text = finding.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = VeloTextSecondary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${finding.sourceFile}:${finding.lineNumber}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.5.sp,
                    color = VeloTextMuted
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = finding.category.uppercase(),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.5.sp,
                    color = sevColor.copy(alpha = 0.85f)
                )
            }
            if (finding.snippet.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF090B10),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = finding.snippet,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                        color = FrostWhite.copy(alpha = 0.82f),
                        maxLines = 2,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
