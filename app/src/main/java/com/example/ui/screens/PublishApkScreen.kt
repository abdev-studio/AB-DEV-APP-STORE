package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppCategory
import com.example.model.InspectedApkInfo
import com.example.model.StoreApp
import com.example.ui.components.formatBytes
import com.example.ui.components.shortSha256
import com.example.ui.theme.AbEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublishApkScreen(
    existingAppToUpdate: StoreApp?,
    inspectedApk: InspectedApkInfo?,
    isInspectingApk: Boolean,
    cloudUploadProgress: Float?,
    uploadedApkUrl: String?,
    isBusy: Boolean,
    isAdmin: Boolean,
    onInspectApkUri: (android.net.Uri) -> Unit,
    onUploadApkToCloud: () -> Unit,
    onSubmitNewApp: (
        title: String,
        summary: String,
        description: String,
        category: AppCategory,
        apkUrl: String,
        iconUrl: String?,
        changelog: String?,
        publishVerifiedIfAdmin: Boolean
    ) -> Unit,
    onSubmitAppUpdate: (
        existingApp: StoreApp,
        title: String,
        summary: String,
        description: String,
        category: AppCategory,
        apkUrl: String,
        changelog: String?
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var title by remember(existingAppToUpdate) { mutableStateOf(existingAppToUpdate?.title ?: "") }
    var summary by remember(existingAppToUpdate) { mutableStateOf(existingAppToUpdate?.summary ?: "") }
    var description by remember(existingAppToUpdate) { mutableStateOf(existingAppToUpdate?.description ?: "") }
    var category by remember(existingAppToUpdate) {
        mutableStateOf(existingAppToUpdate?.categoryEnum ?: AppCategory.TOOLS)
    }
    var apkUrl by remember(existingAppToUpdate) { mutableStateOf(existingAppToUpdate?.apkUrl ?: "") }
    var iconUrl by remember(existingAppToUpdate) { mutableStateOf(existingAppToUpdate?.iconUrl ?: "") }
    var changelog by remember(existingAppToUpdate) { mutableStateOf("") }
    var publishVerifiedNow by remember { mutableStateOf(isAdmin) }

    LaunchedEffect(inspectedApk) {
        if (inspectedApk != null && title.isBlank()) {
            title = inspectedApk.appLabel.take(50)
        }
    }

    LaunchedEffect(uploadedApkUrl) {
        if (!uploadedApkUrl.isNullOrBlank()) {
            apkUrl = uploadedApkUrl
        }
    }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectApkUri(uri)
    }

    val isUpdateMode = existingAppToUpdate != null
    val canSubmit = inspectedApk != null &&
        title.trim().length in 2..50 &&
        summary.trim().length in 5..120 &&
        description.trim().length in 10..2000 &&
        apkUrl.trim().startsWith("https://") &&
        !isBusy &&
        cloudUploadProgress == null

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isUpdateMode) "Push Release Update" else "Publish New App")
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("publish_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Step 1: Select & Cryptographically Inspect APK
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
                        Text(
                            text = "1. Select & Inspect Signed APK",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isUpdateMode) {
                                "Select your updated APK for ${existingAppToUpdate?.packageName}. Signing certificate must match the original release."
                            } else {
                                "We extract package name, version, permissions, SHA-256 checksum, and signing certificate directly from your APK."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = {
                                apkPicker.launch(
                                    arrayOf(
                                        "application/vnd.android.package-archive",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            enabled = !isInspectingApk,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_apk_button")
                        ) {
                            if (isInspectingApk) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Inspecting APK...")
                            } else {
                                Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (inspectedApk == null) "Choose .apk File" else "Replace .apk (${inspectedApk.fileName})")
                            }
                        }

                        if (inspectedApk != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Package: ${inspectedApk.packageName}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "Version: v${inspectedApk.versionName} (${inspectedApk.versionCode}) • ${formatBytes(inspectedApk.sizeBytes)} • API ${inspectedApk.minSdk}+",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(14.dp), tint = AbEmerald)
                                    Text(
                                        text = "SHA-256: ${shortSha256(inspectedApk.sha256)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text(
                                    text = "Cert: ${shortSha256(inspectedApk.signingCertSha256)} • ${inspectedApk.permissions.size} permissions (${inspectedApk.sensitivePermissions.size} sensitive)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Host APK on Company Cloud Storage or Verified HTTPS URL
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
                        Text(
                            text = "2. Host APK on AB Dev Cloud",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onUploadApkToCloud,
                            enabled = inspectedApk != null && cloudUploadProgress == null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("upload_apk_cloud_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (cloudUploadProgress != null) {
                                    "Uploading ${(cloudUploadProgress * 100).toInt()}%"
                                } else {
                                    "Upload APK to Company Storage"
                                }
                            )
                        }

                        if (cloudUploadProgress != null) {
                            LinearProgressIndicator(
                                progress = { cloudUploadProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = AbEmerald
                            )
                        }

                        OutlinedTextField(
                            value = apkUrl,
                            onValueChange = { apkUrl = it },
                            label = { Text("Hosted HTTPS APK URL") },
                            placeholder = { Text("Auto-filled after upload, or paste verified https:// URL") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_apk_url_input")
                        )
                    }
                }
            }

            // Step 3: Store Listing Metadata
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
                        Text(
                            text = "3. Store Listing Details",
                            style = MaterialTheme.typography.titleMedium
                        )
                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 50) title = it },
                            label = { Text("App Name (2–50 chars)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_title_input")
                        )
                        OutlinedTextField(
                            value = summary,
                            onValueChange = { if (it.length <= 120) summary = it },
                            label = { Text("Short Tagline (5–120 chars)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_summary_input")
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { if (it.length <= 2000) description = it },
                            label = { Text("Full Description (min 10 chars)") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_description_input")
                        )

                        Text("Category", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppCategory.entries) { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat.label) }
                                )
                            }
                        }

                        if (!isUpdateMode) {
                            OutlinedTextField(
                                value = iconUrl,
                                onValueChange = { iconUrl = it },
                                label = { Text("Optional HTTPS Icon URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = changelog,
                            onValueChange = { if (it.length <= 600) changelog = it },
                            label = { Text("Release Notes / Changelog") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isAdmin && !isUpdateMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AbEmerald)
                                    Text("Publish as Verified Immediately", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = publishVerifiedNow,
                                    onCheckedChange = { publishVerifiedNow = it }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (isUpdateMode && existingAppToUpdate != null) {
                                    onSubmitAppUpdate(
                                        existingAppToUpdate,
                                        title,
                                        summary,
                                        description,
                                        category,
                                        apkUrl,
                                        changelog
                                    )
                                } else {
                                    onSubmitNewApp(
                                        title,
                                        summary,
                                        description,
                                        category,
                                        apkUrl,
                                        iconUrl.takeIf { it.isNotBlank() },
                                        changelog,
                                        publishVerifiedNow
                                    )
                                }
                            },
                            enabled = canSubmit,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("submit_publish_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isUpdateMode) "Publish Update" else "Submit to AB Dev Apps Store")
                            }
                        }
                    }
                }
            }
        }
    }
}
