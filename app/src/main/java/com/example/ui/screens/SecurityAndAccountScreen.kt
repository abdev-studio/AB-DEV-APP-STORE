package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppSecurityStatus
import com.example.model.InspectedApkInfo
import com.example.model.ReportStatus
import com.example.model.SecurityReport
import com.example.model.SecuritySettings
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.ui.components.SecurityStatusPill
import com.example.ui.components.formatBytes
import com.example.ui.components.shortSha256
import com.example.ui.theme.AbDanger
import com.example.ui.theme.AbEmerald

@Composable
fun SecurityAndAccountScreen(
    displayName: String,
    email: String,
    isAdmin: Boolean,
    securitySettings: SecuritySettings,
    standaloneInspectedApk: InspectedApkInfo?,
    adminAppsState: UiState<List<StoreApp>>,
    adminReportsState: UiState<List<SecurityReport>>,
    onToggleStrictSha256: (Boolean) -> Unit,
    onToggleHttpsOnly: (Boolean) -> Unit,
    onToggleSigningKeyMatch: (Boolean) -> Unit,
    onSaveHostingEndpoint: (String) -> Unit,
    onInspectLocalApk: (Uri) -> Unit,
    onModerateApp: (StoreApp, AppSecurityStatus, Boolean, String) -> Unit,
    onResolveReport: (String, ReportStatus) -> Unit,
    onSignOut: () -> Unit
) {
    var endpointDraft by remember(securitySettings.customHostingEndpoint) {
        mutableStateOf(securitySettings.customHostingEndpoint)
    }

    val apkScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectLocalApk(uri)
    }

    val pendingOrFlaggedApps = (adminAppsState as? UiState.Success)?.data
        ?.filter { it.statusEnum != AppSecurityStatus.VERIFIED }
        .orEmpty()
    val openReports = (adminReportsState as? UiState.Success)?.data
        ?.filter { it.statusEnum == ReportStatus.OPEN }
        .orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Account Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "A",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(displayName, style = MaterialTheme.typography.titleMedium)
                            if (isAdmin) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "ADMIN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AbEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Security Policy Controls
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = AbEmerald)
                        Text("AB Dev Store Security Policy", style = MaterialTheme.typography.titleMedium)
                    }

                    PolicySwitchRow(
                        title = "Strict SHA-256 Verification",
                        subtitle = "Abort APK installation if file hash differs from store ledger.",
                        checked = securitySettings.strictSha256Verification,
                        onCheckedChange = onToggleStrictSha256
                    )
                    HorizontalDivider()
                    PolicySwitchRow(
                        title = "HTTPS-Only Downloads",
                        subtitle = "Reject cleartext HTTP mirrors during download.",
                        checked = securitySettings.httpsOnlyDownloads,
                        onCheckedChange = onToggleHttpsOnly
                    )
                    HorizontalDivider()
                    PolicySwitchRow(
                        title = "Require Signing Key Match",
                        subtitle = "Block developer updates signed with a different certificate.",
                        checked = securitySettings.requireSigningKeyMatch,
                        onCheckedChange = onToggleSigningKeyMatch
                    )
                }
            }
        }

        // Local APK Pre-Install Scanner
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AbEmerald)
                        Text("Local APK Security Scanner", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Inspect any .apk file on your phone for SHA-256 fingerprint, signing certificate, and sensitive permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            apkScannerLauncher.launch(
                                arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("local_apk_scanner_button")
                    ) {
                        Text("Scan Local .apk File")
                    }

                    if (standaloneInspectedApk != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(standaloneInspectedApk.appLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${standaloneInspectedApk.packageName} • v${standaloneInspectedApk.versionName} • ${formatBytes(standaloneInspectedApk.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "File SHA-256: ${shortSha256(standaloneInspectedApk.sha256)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                "Signer Cert: ${shortSha256(standaloneInspectedApk.signingCertSha256)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                "Sensitive Permissions (${standaloneInspectedApk.sensitivePermissions.size}): " +
                                    if (standaloneInspectedApk.sensitivePermissions.isEmpty()) "None"
                                    else standaloneInspectedApk.sensitivePermissions.joinToString { it.substringAfterLast(".") },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        // Hosting Endpoint Settings
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = AbEmerald)
                        Text("Company APK Hosting Config", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Defaults to your Firebase Storage bucket. Optionally set a custom HTTPS Cloudflare R2 / S3 upload worker URL.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = endpointDraft,
                        onValueChange = { endpointDraft = it },
                        label = { Text("Custom HTTPS Upload Endpoint (Optional)") },
                        placeholder = { Text("https://uploads.yourcompany.com/upload") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveHostingEndpoint(endpointDraft) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Hosting Endpoint")
                    }
                }
            }
        }

        // Admin Moderation Panel
        if (isAdmin) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AbEmerald)
                    Text(
                        text = "Admin Trust & Moderation (${pendingOrFlaggedApps.size} pending)",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            if (pendingOrFlaggedApps.isEmpty()) {
                item {
                    Text(
                        text = "All submitted apps are currently verified.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(pendingOrFlaggedApps, key = { "mod_${it.id}" }) { app ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${app.packageName} • by ${app.developerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SecurityStatusPill(status = app.statusEnum)
                            }
                            Text(
                                "SHA-256: ${shortSha256(app.apkSha256)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onModerateApp(
                                            app,
                                            AppSecurityStatus.VERIFIED,
                                            true,
                                            "Verified by AB Dev Security Team"
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onModerateApp(
                                            app,
                                            AppSecurityStatus.QUARANTINED,
                                            false,
                                            "Quarantined by security moderation"
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = null, tint = AbDanger, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Quarantine", color = AbDanger)
                                }
                            }
                        }
                    }
                }
            }

            if (openReports.isNotEmpty()) {
                item {
                    Text("Open Safety Reports (${openReports.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(openReports, key = { it.id }) { report ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("${report.appTitle} — ${report.reasonEnum.label}", style = MaterialTheme.typography.titleSmall)
                            Text(report.details, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onResolveReport(report.id, ReportStatus.RESOLVED) }) {
                                    Text("Dismiss")
                                }
                                Button(
                                    onClick = { onResolveReport(report.id, ReportStatus.ACTIONED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AbDanger, contentColor = Color.White)
                                ) {
                                    Text("Mark Actioned")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
