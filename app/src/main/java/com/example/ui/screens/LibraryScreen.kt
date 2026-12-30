package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ApkInspectorAndInstaller
import com.example.model.DownloadInstallState
import com.example.model.InstalledPackageStatus
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import java.io.File

@Composable
fun LibraryScreen(
    catalogState: UiState<List<StoreApp>>,
    wishlistIds: List<String>,
    downloadStates: Map<String, DownloadInstallState>,
    downloadedFiles: Map<String, File>,
    installedPackages: Map<String, InstalledPackageStatus>,
    apkTools: ApkInspectorAndInstaller,
    context: Context,
    onOpenAppDetail: (StoreApp) -> Unit,
    onStartDownload: (StoreApp) -> Unit,
    onInstallApkFile: (File) -> Unit,
    onBrowseExplore: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val allApps = (catalogState as? UiState.Success)?.data.orEmpty()

    val installedApps = remember(allApps, installedPackages) {
        allApps.filter { installedPackages[it.packageName]?.isInstalled == true }
            .sortedByDescending { app ->
                val inst = installedPackages[app.packageName]
                inst != null && app.versionCode > inst.installedVersionCode
            }
    }
    val wishlistApps = remember(allApps, wishlistIds) {
        allApps.filter { wishlistIds.contains(it.id) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "My Library",
                style = MaterialTheme.typography.headlineMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Installed (${installedApps.size})") },
                    modifier = Modifier.testTag("library_tab_installed")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Wishlist (${wishlistApps.size})") },
                    modifier = Modifier.testTag("library_tab_wishlist")
                )
            }
        }

        val activeList = if (selectedTab == 0) installedApps else wishlistApps

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeList.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = if (selectedTab == 0) Icons.Default.SystemUpdate else Icons.Default.BookmarkBorder,
                        title = if (selectedTab == 0) "No Store Apps Installed Yet" else "Your Wishlist is Empty",
                        subtitle = if (selectedTab == 0) {
                            "Apps you install from AB Dev Apps Store appear here with automatic update checks and SHA-256 verification."
                        } else {
                            "Tap the bookmark icon on any app page to save it for later."
                        },
                        actionLabel = "Explore Apps",
                        onAction = onBrowseExplore
                    )
                }
            } else {
                items(activeList, key = { it.id }) { app ->
                    AppCatalogRowCard(
                        app = app,
                        downloadState = downloadStates[app.id] ?: DownloadInstallState.Idle,
                        installedStatus = installedPackages[app.packageName] ?: InstalledPackageStatus(),
                        downloadedFile = downloadedFiles[app.id],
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
