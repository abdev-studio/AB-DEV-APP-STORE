package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkInspectorAndInstaller
import com.example.model.AppCategory
import com.example.model.AppSecurityStatus
import com.example.model.DownloadInstallState
import com.example.model.InstalledPackageStatus
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.ui.components.AppIconTile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InstallActionButton
import com.example.ui.components.RatingSummaryChip
import com.example.ui.components.SecurityStatusPill
import com.example.ui.components.VerifiedInlineBadge
import com.example.ui.components.formatBytes
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.AbEmerald
import com.example.ui.theme.AbNavy
import java.io.File

@Composable
fun ExploreScreen(
    catalogState: UiState<List<StoreApp>>,
    searchQuery: String,
    selectedCategory: AppCategory?,
    verifiedOnly: Boolean,
    downloadStates: Map<String, DownloadInstallState>,
    downloadedFiles: Map<String, File>,
    installedPackages: Map<String, InstalledPackageStatus>,
    apkTools: ApkInspectorAndInstaller,
    context: Context,
    onSearchChange: (String) -> Unit,
    onCategorySelected: (AppCategory?) -> Unit,
    onToggleVerifiedOnly: () -> Unit,
    onOpenAppDetail: (StoreApp) -> Unit,
    onStartDownload: (StoreApp) -> Unit,
    onInstallApkFile: (File) -> Unit,
    onNavigateToDeveloper: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ab_store_icon),
                        contentDescription = "AB Dev Apps Store",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text(
                            text = "AB Dev Apps Store",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Verified Free Global Marketplace",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "SHA-256",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search verified apps, developers, packages...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = verifiedOnly,
                        onClick = onToggleVerifiedOnly,
                        label = { Text("Verified Only") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("filter_verified_only")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text("All") },
                        modifier = Modifier.testTag("filter_category_all")
                    )
                }
                items(AppCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onCategorySelected(if (selectedCategory == cat) null else cat) },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("filter_category_${cat.name.lowercase()}")
                    )
                }
            }
        }

        item {
            StoreSpotlightBanner(onPublishClick = onNavigateToDeveloper)
        }

        when (catalogState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AbEmerald)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Shield,
                        title = "Unable to Load Storefront",
                        subtitle = catalogState.message
                    )
                }
            }
            is UiState.Success -> {
                val apps = catalogState.data
                if (apps.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Apps,
                            title = if (searchQuery.isNotBlank() || selectedCategory != null) {
                                "No Matching Apps"
                            } else {
                                "Global Storefront Ready"
                            },
                            subtitle = if (searchQuery.isNotBlank() || selectedCategory != null) {
                                "Try clearing your search or category filter to view available apps."
                            } else {
                                "Be the first developer on AB Dev Apps Store. Upload your signed APK in the Developer tab with cryptographic SHA-256 verification."
                            },
                            actionLabel = "Open Developer Console",
                            onAction = onNavigateToDeveloper
                        )
                    }
                } else {
                    val featured = apps.filter { it.statusEnum == AppSecurityStatus.VERIFIED }.take(6)
                    if (featured.isNotEmpty() && searchQuery.isBlank() && selectedCategory == null) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Verified Spotlight",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(featured, key = { "spot_${it.id}" }) { app ->
                                        FeaturedAppCard(
                                            app = app,
                                            onClick = { onOpenAppDetail(app) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Global Apps (${apps.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    items(apps, key = { it.id }) { app ->
                        val dlState = downloadStates[app.id] ?: DownloadInstallState.Idle
                        val installed = installedPackages[app.packageName] ?: InstalledPackageStatus()
                        val file = downloadedFiles[app.id]
                        AppCatalogRowCard(
                            app = app,
                            downloadState = dlState,
                            installedStatus = installed,
                            downloadedFile = file,
                            apkTools = apkTools,
                            context = context,
                            onClick = { onOpenAppDetail(app) },
                            onStartDownload = { onStartDownload(app) },
                            onInstallApkFile = onInstallApkFile
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreSpotlightBanner(onPublishClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onPublishClick)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_store_hero),
            contentDescription = "AB Dev Security Spotlight",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(AbNavy.copy(alpha = 0.94f), AbNavy.copy(alpha = 0.45f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = AbEmerald.copy(alpha = 0.22f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "AB DEV CLOUD TRUST",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6EE7B7),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Publish Your App Worldwide — Free",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "Host your APK, lock signing keys, and distribute globally with zero platform fees.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.84f),
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun FeaturedAppCard(
    app: StoreApp,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(188.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("featured_card_${app.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                AppIconTile(title = app.title, iconUrl = app.iconUrl, size = 52.dp, cornerRadius = 14.dp)
                RatingSummaryChip(rating = app.averageRating, count = app.ratingCount)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = app.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.statusEnum == AppSecurityStatus.VERIFIED) {
                        VerifiedInlineBadge()
                    }
                }
                Text(
                    text = "${app.categoryEnum.label} • ${formatBytes(app.apkSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AppCatalogRowCard(
    app: StoreApp,
    downloadState: DownloadInstallState,
    installedStatus: InstalledPackageStatus,
    downloadedFile: File?,
    apkTools: ApkInspectorAndInstaller,
    context: Context,
    onClick: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallApkFile: (File) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("app_card_${app.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconTile(title = app.title, iconUrl = app.iconUrl, size = 56.dp, cornerRadius = 14.dp)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = app.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.statusEnum == AppSecurityStatus.VERIFIED) {
                        VerifiedInlineBadge()
                    }
                }
                Text(
                    text = app.developerName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RatingSummaryChip(rating = app.averageRating, count = app.ratingCount)
                    Text(
                        text = "• ${formatBytes(app.apkSizeBytes)} • ${formatCompactCount(app.downloadCount)} installs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (app.statusEnum != AppSecurityStatus.VERIFIED) {
                    SecurityStatusPill(status = app.statusEnum)
                }
            }

            InstallActionButton(
                app = app,
                downloadState = downloadState,
                installedStatus = installedStatus,
                downloadedFile = downloadedFile,
                apkTools = apkTools,
                context = context,
                fullWidth = false,
                onStartDownload = onStartDownload,
                onInstallRequested = onInstallApkFile
            )
        }
    }
}
