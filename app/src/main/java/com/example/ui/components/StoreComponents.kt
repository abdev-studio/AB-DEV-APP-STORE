package com.example.ui.components

import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ApkInspectorAndInstaller
import com.example.model.AppSecurityStatus
import com.example.model.DownloadInstallState
import com.example.model.InstalledPackageStatus
import com.example.model.StoreApp
import com.example.ui.theme.AbCyan
import com.example.ui.theme.AbDanger
import com.example.ui.theme.AbEmerald
import com.example.ui.theme.AbNavy
import com.example.ui.theme.AbWarning
import java.io.File
import java.util.Locale
import kotlin.math.abs

@Composable
fun AppIconTile(
    title: String,
    iconUrl: String?,
    size: Dp = 56.dp,
    cornerRadius: Dp = 14.dp
) {
    val palette = TILE_GRADIENTS[abs(title.hashCode()) % TILE_GRADIENTS.size]
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(palette))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        val initials = title.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "AB" }

        Text(
            text = initials,
            style = if (size >= 64.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        if (!iconUrl.isNullOrBlank() && iconUrl.startsWith("https://")) {
            AsyncImage(
                model = iconUrl,
                contentDescription = "$title icon",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
fun SecurityStatusPill(
    status: AppSecurityStatus,
    modifier: Modifier = Modifier
) {
    val (bgColor, fgColor, icon) = when (status) {
        AppSecurityStatus.VERIFIED -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            Icons.Default.VerifiedUser
        )
        AppSecurityStatus.PENDING_REVIEW -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            AbWarning,
            Icons.Default.HourglassTop
        )
        AppSecurityStatus.QUARANTINED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            AbDanger,
            Icons.Default.Block
        )
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                color = fgColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun VerifiedInlineBadge(contentDescription: String = "Verified") {
    Icon(
        imageVector = Icons.Default.Verified,
        contentDescription = contentDescription,
        tint = AbEmerald,
        modifier = Modifier.size(16.dp)
    )
}

@Composable
fun RatingSummaryChip(rating: Float, count: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = AbWarning,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (count > 0) String.format(Locale.US, "%.1f", rating) else "New",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun InstallActionButton(
    app: StoreApp,
    downloadState: DownloadInstallState,
    installedStatus: InstalledPackageStatus,
    downloadedFile: File?,
    apkTools: ApkInspectorAndInstaller,
    context: Context,
    fullWidth: Boolean = false,
    onStartDownload: () -> Unit,
    onInstallRequested: (File) -> Unit
) {
    val isQuarantined = app.statusEnum == AppSecurityStatus.QUARANTINED
    val hasUpdate = installedStatus.isInstalled && app.versionCode > installedStatus.installedVersionCode
    val isUpToDate = installedStatus.isInstalled && !hasUpdate

    val widthMod = if (fullWidth) Modifier.fillMaxWidth() else Modifier

    when (downloadState) {
        is DownloadInstallState.Downloading -> {
            FilledTonalButton(
                onClick = {},
                enabled = false,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = widthMod.height(48.dp)
            ) {
                CircularProgressIndicator(
                    progress = { downloadState.progress.coerceIn(0.05f, 1f) },
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.5.dp
                )
                Spacer(Modifier.width(8.dp))
                Text("${(downloadState.progress * 100).toInt()}%")
            }
        }
        DownloadInstallState.VerifyingSha256 -> {
            FilledTonalButton(
                onClick = {},
                enabled = false,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = widthMod.height(48.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Verifying SHA-256")
            }
        }
        DownloadInstallState.ReadyToInstall -> {
            Button(
                onClick = {
                    if (downloadedFile != null && downloadedFile.exists()) {
                        onInstallRequested(downloadedFile)
                    } else {
                        onStartDownload()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                modifier = widthMod
                    .height(48.dp)
                    .testTag("install_ready_${app.id}")
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Install Verified APK")
            }
        }
        is DownloadInstallState.Idle, is DownloadInstallState.Failed -> {
            when {
                isQuarantined -> {
                    FilledTonalButton(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(14.dp),
                        modifier = widthMod.height(48.dp)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Blocked")
                    }
                }
                isUpToDate -> {
                    FilledTonalButton(
                        onClick = {
                            apkTools.buildLaunchAppIntent(app.packageName)?.let {
                                context.startActivity(it)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = widthMod
                            .height(48.dp)
                            .testTag("open_app_${app.id}")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open")
                    }
                }
                hasUpdate -> {
                    Button(
                        onClick = onStartDownload,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AbCyan, contentColor = Color.White),
                        modifier = widthMod
                            .height(48.dp)
                            .testTag("update_app_${app.id}")
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update")
                    }
                }
                else -> {
                    Button(
                        onClick = onStartDownload,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = widthMod
                            .height(48.dp)
                            .testTag("install_app_${app.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (fullWidth) "Install Free (${formatBytes(app.apkSizeBytes)})" else "Get")
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", kb)
}

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

fun shortSha256(hash: String): String {
    val clean = hash.trim()
    return if (clean.length <= 16) clean else "${clean.take(8)}…${clean.takeLast(8)}"
}

private val TILE_GRADIENTS = listOf(
    listOf(Color(0xFF0A2540), Color(0xFF00B873)),
    listOf(Color(0xFF0F172A), Color(0xFF0284C7)),
    listOf(Color(0xFF1E293B), Color(0xFF10B981)),
    listOf(Color(0xFF064E3B), Color(0xFF0EA5E9)),
    listOf(AbNavy, Color(0xFF6366F1))
)
