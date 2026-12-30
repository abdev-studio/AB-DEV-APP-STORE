package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ApkInspectorAndInstaller
import com.example.model.AppReview
import com.example.model.DownloadInstallState
import com.example.model.InstalledPackageStatus
import com.example.model.ReportReason
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.ui.components.AppIconTile
import com.example.ui.components.InstallActionButton
import com.example.ui.components.SecurityStatusPill
import com.example.ui.components.VerifiedInlineBadge
import com.example.ui.components.formatBytes
import com.example.ui.components.formatCompactCount
import com.example.ui.components.shortSha256
import com.example.ui.theme.AbDanger
import com.example.ui.theme.AbEmerald
import com.example.ui.theme.AbWarning
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    app: StoreApp,
    currentUserId: String,
    isWishlisted: Boolean,
    reviewsState: UiState<List<AppReview>>,
    downloadState: DownloadInstallState,
    downloadedFile: File?,
    installedStatus: InstalledPackageStatus,
    apkTools: ApkInspectorAndInstaller,
    context: Context,
    onBack: () -> Unit,
    onToggleWishlist: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallApkFile: (File) -> Unit,
    onSubmitReview: (Int, String, Boolean) -> Unit,
    onSubmitReport: (ReportReason, String) -> Unit,
    onCopiedMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showReviewDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val reviews = (reviewsState as? UiState.Success)?.data.orEmpty()
    val myExistingReview = reviews.firstOrNull { it.userId == currentUserId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Details", maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleWishlist,
                        modifier = Modifier.testTag("detail_wishlist_button")
                    ) {
                        Icon(
                            imageVector = if (isWishlisted) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Save to wishlist",
                            tint = if (isWishlisted) AbEmerald else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.testTag("detail_report_button")
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = "Report app safety issue")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AppIconTile(title = app.title, iconUrl = app.iconUrl, size = 76.dp, cornerRadius = 20.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = app.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = app.developerName,
                                style = MaterialTheme.typography.titleSmall,
                                color = AbEmerald
                            )
                            if (app.developerVerified) {
                                VerifiedInlineBadge("Verified Developer")
                            }
                        }
                        Text(
                            text = "${app.packageName} • v${app.versionName} (${app.versionCode})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatColumn(
                            value = if (app.ratingCount > 0) String.format(Locale.US, "%.1f ★", app.averageRating) else "New",
                            label = "${app.ratingCount} reviews"
                        )
                        StatColumn(
                            value = formatCompactCount(app.downloadCount),
                            label = "Downloads"
                        )
                        StatColumn(
                            value = formatBytes(app.apkSizeBytes),
                            label = "APK Size"
                        )
                        StatColumn(
                            value = "API ${app.minSdk}+",
                            label = "Min Android"
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InstallActionButton(
                        app = app,
                        downloadState = downloadState,
                        installedStatus = installedStatus,
                        downloadedFile = downloadedFile,
                        apkTools = apkTools,
                        context = context,
                        fullWidth = true,
                        onStartDownload = onStartDownload,
                        onInstallRequested = onInstallApkFile
                    )
                    if (downloadState is DownloadInstallState.Failed) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = downloadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Security & Privacy Audit Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Security,
                                    contentDescription = null,
                                    tint = AbEmerald
                                )
                                Text(
                                    text = "Security & Privacy Audit",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            SecurityStatusPill(status = app.statusEnum)
                        }

                        if (!app.securityNotes.isNullOrBlank()) {
                            Text(
                                text = app.securityNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HashCopyRow(
                            label = "APK SHA-256",
                            hash = app.apkSha256,
                            onCopy = {
                                clipboard.setText(AnnotatedString(app.apkSha256))
                                onCopiedMessage("APK SHA-256 copied.")
                            }
                        )
                        HashCopyRow(
                            label = "Signing Cert SHA-256",
                            hash = app.signingCertSha256,
                            onCopy = {
                                clipboard.setText(AnnotatedString(app.signingCertSha256))
                                onCopiedMessage("Signing certificate fingerprint copied.")
                            }
                        )

                        HorizontalDivider()

                        Text(
                            text = "Declared Permissions (${app.permissions.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (app.permissions.isEmpty()) {
                            Text(
                                text = "Zero Android system permissions requested.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AbEmerald
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                app.permissions.forEach { perm ->
                                    val shortPerm = perm.substringAfterLast(".")
                                    val isSensitive = SENSITIVE_TOKENS.any { perm.contains(it, ignoreCase = true) }
                                    Surface(
                                        color = if (isSensitive) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isSensitive) {
                                                Icon(
                                                    Icons.Default.Warning,
                                                    contentDescription = "Sensitive permission",
                                                    tint = AbWarning,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Text(
                                                text = shortPerm,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSensitive) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // About & What's New
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = "About this app", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = app.summary,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = app.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!app.changelog.isNullOrBlank()) {
                            HorizontalDivider()
                            Text(
                                text = "What's New in v${app.versionName}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = app.changelog,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Ratings & Reviews
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ratings & Reviews (${reviews.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    OutlinedButton(
                        onClick = { showReviewDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("write_review_button")
                    ) {
                        Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (myExistingReview != null) "Edit Review" else "Write Review")
                    }
                }
            }

            if (reviews.isEmpty()) {
                item {
                    Text(
                        text = "No verified reviews yet. Be the first to review ${app.title}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(reviews, key = { it.id }) { review ->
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = AbEmerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = review.authorName,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Row {
                                    repeat(5) { idx ->
                                        Icon(
                                            imageVector = if (idx < review.rating) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = null,
                                            tint = AbWarning,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = review.comment,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReviewDialog) {
        ReviewDialog(
            initialRating = myExistingReview?.rating?.toInt() ?: 5,
            initialComment = myExistingReview?.comment ?: "",
            isEditing = myExistingReview != null,
            onDismiss = { showReviewDialog = false },
            onSubmit = { rating, comment ->
                showReviewDialog = false
                onSubmitReview(rating, comment, myExistingReview != null)
            }
        )
    }

    if (showReportDialog) {
        ReportAppDialog(
            appTitle = app.title,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onSubmitReport(reason, details)
            }
        )
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HashCopyRow(
    label: String,
    hash: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .clickable(onClick = onCopy)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = AbEmerald)
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium)
                Text(
                    text = shortSha256(hash),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ReviewDialog(
    initialRating: Int,
    initialComment: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    var rating by remember { mutableIntStateOf(initialRating) }
    var comment by remember { mutableStateOf(initialComment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Update Your Review" else "Rate & Review") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "$star stars",
                                tint = AbWarning,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { if (it.length <= 600) comment = it },
                    label = { Text("Share your experience") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(rating, comment) },
                enabled = comment.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White)
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReportAppDialog(
    appTitle: String,
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(ReportReason.MALWARE_SUSPECTED) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $appTitle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportReason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Text(reason.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 500) details = it },
                    label = { Text("Describe the issue (min 5 chars)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details) },
                enabled = details.trim().length >= 5,
                colors = ButtonDefaults.buttonColors(containerColor = AbDanger, contentColor = Color.White)
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private val SENSITIVE_TOKENS = listOf(
    "CAMERA", "RECORD_AUDIO", "LOCATION", "CONTACTS", "SMS",
    "CALL_LOG", "PHONE_STATE", "REQUEST_INSTALL_PACKAGES", "SYSTEM_ALERT_WINDOW"
)
