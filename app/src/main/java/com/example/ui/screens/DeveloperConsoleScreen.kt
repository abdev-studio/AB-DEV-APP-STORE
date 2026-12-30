package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DeveloperProfile
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.ui.components.AppIconTile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SecurityStatusPill
import com.example.ui.components.VerifiedInlineBadge
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.AbEmerald

@Composable
fun DeveloperConsoleScreen(
    developerProfile: DeveloperProfile?,
    myAppsState: UiState<List<StoreApp>>,
    isBusy: Boolean,
    defaultDisplayName: String,
    defaultEmail: String,
    onSaveDeveloperProfile: (
        studioName: String,
        handle: String,
        bio: String,
        websiteUrl: String,
        supportEmail: String
    ) -> Unit,
    onOpenPublishNew: () -> Unit,
    onOpenPushUpdate: (StoreApp) -> Unit,
    onOpenAppDetail: (StoreApp) -> Unit
) {
    var isEditingProfile by remember { mutableStateOf(false) }

    if (developerProfile == null || isEditingProfile) {
        DeveloperRegistrationForm(
            existing = developerProfile,
            defaultStudio = defaultDisplayName,
            defaultEmail = defaultEmail,
            isBusy = isBusy,
            onSave = { studio, handle, bio, website, email ->
                onSaveDeveloperProfile(studio, handle, bio, website, email)
                isEditingProfile = false
            },
            onCancelEdit = if (developerProfile != null) ({ isEditingProfile = false }) else null
        )
        return
    }

    val myApps = (myAppsState as? UiState.Success)?.data.orEmpty()
    val totalInstalls = myApps.sumOf { it.downloadCount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = developerProfile.studioName,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                if (developerProfile.verified) {
                                    VerifiedInlineBadge("Verified Studio")
                                }
                            }
                            Text(
                                text = "@${developerProfile.handle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AbEmerald
                            )
                        }
                        IconButton(onClick = { isEditingProfile = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit studio profile")
                        }
                    }

                    if (developerProfile.bio.isNotBlank()) {
                        Text(
                            text = developerProfile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ConsoleMetric("Published", "${myApps.size}")
                        ConsoleMetric("Total Installs", formatCompactCount(totalInstalls))
                        ConsoleMetric("Trust Tier", if (developerProfile.verified) "Verified" else "Standard")
                    }

                    Button(
                        onClick = onOpenPublishNew,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("developer_publish_new_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload & Publish Free App")
                    }
                }
            }
        }

        item {
            Text(
                text = "Your Published Apps (${myApps.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (myApps.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.DeveloperMode,
                    title = "No Apps Uploaded Yet",
                    subtitle = "Upload a signed .apk file to distribute globally for free with SHA-256 verification and signing-key protection.",
                    actionLabel = "Publish First App",
                    onAction = onOpenPublishNew
                )
            }
        } else {
            items(myApps, key = { it.id }) { app ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppIconTile(title = app.title, iconUrl = app.iconUrl, size = 50.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${app.packageName} • v${app.versionName} (${app.versionCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SecurityStatusPill(status = app.statusEnum)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenAppDetail(app) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("View Page")
                            }
                            Button(
                                onClick = { onOpenPushUpdate(app) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push Update")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DeveloperRegistrationForm(
    existing: DeveloperProfile?,
    defaultStudio: String,
    defaultEmail: String,
    isBusy: Boolean,
    onSave: (String, String, String, String, String) -> Unit,
    onCancelEdit: (() -> Unit)?
) {
    var studioName by remember(existing) {
        mutableStateOf(existing?.studioName ?: defaultStudio.ifBlank { "AB Studio" })
    }
    var handle by remember(existing) {
        mutableStateOf(
            existing?.handle ?: defaultStudio.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "abdev" }
        )
    }
    var bio by remember(existing) { mutableStateOf(existing?.bio ?: "") }
    var websiteUrl by remember(existing) { mutableStateOf(existing?.websiteUrl ?: "") }
    var supportEmail by remember(existing) { mutableStateOf(existing?.supportEmail ?: defaultEmail) }

    val valid = studioName.trim().length in 2..60 &&
        handle.trim().length in 2..40 &&
        !isBusy

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AbEmerald)
                        Text(
                            text = if (existing == null) "Activate Free Developer Account" else "Edit Studio Profile",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = "Zero registration fee. Publish signed Android APKs globally with cryptographic key protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = studioName,
                        onValueChange = { if (it.length <= 60) studioName = it },
                        label = { Text("Studio / Company Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dev_studio_name_input")
                    )
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { if (it.length <= 40) handle = it },
                        label = { Text("Developer Handle") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dev_handle_input")
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 300) bio = it },
                        label = { Text("About Your Studio") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = websiteUrl,
                        onValueChange = { if (it.length <= 300) websiteUrl = it },
                        label = { Text("Optional Website (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = supportEmail,
                        onValueChange = { if (it.length <= 160) supportEmail = it },
                        label = { Text("Public Support Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onCancelEdit != null) {
                            OutlinedButton(
                                onClick = onCancelEdit,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Text("Cancel")
                            }
                        }
                        Button(
                            onClick = { onSave(studioName, handle, bio, websiteUrl, supportEmail) },
                            enabled = valid,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AbEmerald, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("save_developer_account_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text(if (existing == null) "Create Free Account" else "Save Changes")
                            }
                        }
                    }
                }
            }
        }
    }
}
