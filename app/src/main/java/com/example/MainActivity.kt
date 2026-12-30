package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ApkInspectorAndInstaller
import com.example.data.CloudApkHostingClient
import com.example.data.SecuritySettingsStore
import com.example.data.StoreRepository
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.DeveloperConsoleScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PublishApkScreen
import com.example.ui.screens.SecurityAndAccountScreen
import com.example.ui.theme.AbDevStoreTheme
import com.example.viewmodel.StoreViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AbDevStoreTheme {
                AppContent()
            }
        }
    }
}

private enum class StoreTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    EXPLORE("Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    LIBRARY("Library", Icons.Filled.Apps, Icons.Outlined.Apps, "nav_library"),
    DEVELOPER("Developer", Icons.Filled.Code, Icons.Outlined.Code, "nav_developer"),
    SECURITY("Account", Icons.Filled.Security, Icons.Outlined.Security, "nav_security")
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            StoreShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "AB Store User",
                userEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun StoreShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val apkTools = remember(context) { ApkInspectorAndInstaller(context.applicationContext) }

    val viewModel: StoreViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                StoreViewModel(
                    repository = StoreRepository(db),
                    apkTools = ApkInspectorAndInstaller(app),
                    cloudHosting = CloudApkHostingClient(app),
                    settingsStore = SecuritySettingsStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    var selectedTab by remember { mutableStateOf(StoreTab.EXPLORE) }
    var activeDetailApp by remember { mutableStateOf<StoreApp?>(null) }
    var isPublishScreenOpen by remember { mutableStateOf(false) }
    var appToUpdate by remember { mutableStateOf<StoreApp?>(null) }

    val catalogState by viewModel.filteredCatalogState.collectAsStateWithLifecycle()
    val myDevAppsState by viewModel.myDeveloperAppsState.collectAsStateWithLifecycle()
    val developerProfile by viewModel.developerProfile.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val downloadedFiles by viewModel.downloadedFiles.collectAsStateWithLifecycle()
    val installedPackages by viewModel.installedPackages.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val verifiedOnly by viewModel.verifiedAppsOnlyFilter.collectAsStateWithLifecycle()
    val inspectedApk by viewModel.inspectedApk.collectAsStateWithLifecycle()
    val standaloneInspectedApk by viewModel.standaloneInspectedApk.collectAsStateWithLifecycle()
    val isInspectingApk by viewModel.isInspectingApk.collectAsStateWithLifecycle()
    val cloudUploadProgress by viewModel.cloudUploadProgress.collectAsStateWithLifecycle()
    val uploadedApkUrl by viewModel.uploadedApkUrl.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusyAction.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val reviewsState by viewModel.selectedAppReviewsState.collectAsStateWithLifecycle()
    val adminAppsState by viewModel.adminAppsState.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(catalogState) {
        val apps = (catalogState as? UiState.Success)?.data
        if (apps != null) {
            viewModel.refreshInstalledStatuses(apps)
            val currentDetail = activeDetailApp
            if (currentDetail != null) {
                apps.firstOrNull { it.id == currentDetail.id }?.let { activeDetailApp = it }
            }
        }
    }

    fun launchApkInstaller(file: File, appContext: Context) {
        if (!apkTools.canRequestPackageInstalls()) {
            viewModel.showStatusMessage("Allow 'Install unknown apps' for AB Dev Apps Store, then tap Install Verified APK.")
            appContext.startActivity(apkTools.buildManageUnknownSourcesIntent())
        } else {
            appContext.startActivity(apkTools.buildInstallApkIntent(file))
        }
    }

    if (isPublishScreenOpen) {
        PublishApkScreen(
            existingAppToUpdate = appToUpdate,
            inspectedApk = inspectedApk,
            isInspectingApk = isInspectingApk,
            cloudUploadProgress = cloudUploadProgress,
            uploadedApkUrl = uploadedApkUrl,
            isBusy = isBusy,
            isAdmin = viewModel.isAdmin,
            onInspectApkUri = viewModel::inspectDeveloperApk,
            onUploadApkToCloud = viewModel::uploadInspectedApkToCompanyCloud,
            onSubmitNewApp = { title, summary, desc, cat, url, iconUrl, changelog, verifiedNow ->
                viewModel.publishApp(
                    title = title,
                    summary = summary,
                    description = desc,
                    category = cat,
                    apkUrl = url,
                    iconUrl = iconUrl,
                    changelog = changelog,
                    publishVerifiedIfAdmin = verifiedNow,
                    onPublished = {
                        isPublishScreenOpen = false
                        appToUpdate = null
                    }
                )
            },
            onSubmitAppUpdate = { existing, title, summary, desc, cat, url, changelog ->
                viewModel.pushUpdateForApp(
                    existingApp = existing,
                    title = title,
                    summary = summary,
                    description = desc,
                    category = cat,
                    apkUrl = url,
                    changelog = changelog,
                    onUpdated = {
                        isPublishScreenOpen = false
                        appToUpdate = null
                    }
                )
            },
            onBack = {
                viewModel.clearInspectedDeveloperApk()
                isPublishScreenOpen = false
                appToUpdate = null
            }
        )
        return
    }

    val detailApp = activeDetailApp
    if (detailApp != null) {
        BackHandler { activeDetailApp = null }
        AppDetailScreen(
            app = detailApp,
            currentUserId = currentUserId,
            isWishlisted = userProfile?.wishlistAppIds?.contains(detailApp.id) == true,
            reviewsState = reviewsState,
            downloadState = downloadStates[detailApp.id] ?: com.example.model.DownloadInstallState.Idle,
            downloadedFile = downloadedFiles[detailApp.id],
            installedStatus = installedPackages[detailApp.packageName] ?: com.example.model.InstalledPackageStatus(),
            apkTools = apkTools,
            context = context,
            onBack = { activeDetailApp = null },
            onToggleWishlist = { viewModel.toggleWishlist(detailApp.id) },
            onStartDownload = {
                viewModel.downloadAndVerifyApp(detailApp) { file ->
                    launchApkInstaller(file, context)
                }
            },
            onInstallApkFile = { file -> launchApkInstaller(file, context) },
            onSubmitReview = { rating, comment, hasExisting ->
                viewModel.submitReview(detailApp, rating, comment, hasExisting)
            },
            onSubmitReport = { reason, details ->
                viewModel.submitReport(detailApp, reason, details)
            },
            onCopiedMessage = viewModel::showStatusMessage
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        StoreTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        StoreTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val containerModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)

                    androidx.compose.foundation.layout.Box(modifier = containerModifier) {
                        when (selectedTab) {
                            StoreTab.EXPLORE -> {
                                ExploreScreen(
                                    catalogState = catalogState,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    verifiedOnly = verifiedOnly,
                                    downloadStates = downloadStates,
                                    downloadedFiles = downloadedFiles,
                                    installedPackages = installedPackages,
                                    apkTools = apkTools,
                                    context = context,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onCategorySelected = viewModel::selectCategory,
                                    onToggleVerifiedOnly = viewModel::toggleVerifiedOnlyFilter,
                                    onOpenAppDetail = { app ->
                                        viewModel.selectAppForDetail(app.id)
                                        activeDetailApp = app
                                    },
                                    onStartDownload = { app ->
                                        viewModel.downloadAndVerifyApp(app) { file ->
                                            launchApkInstaller(file, context)
                                        }
                                    },
                                    onInstallApkFile = { file -> launchApkInstaller(file, context) },
                                    onNavigateToDeveloper = { selectedTab = StoreTab.DEVELOPER }
                                )
                            }
                            StoreTab.LIBRARY -> {
                                LibraryScreen(
                                    catalogState = catalogState,
                                    wishlistIds = userProfile?.wishlistAppIds.orEmpty(),
                                    downloadStates = downloadStates,
                                    downloadedFiles = downloadedFiles,
                                    installedPackages = installedPackages,
                                    apkTools = apkTools,
                                    context = context,
                                    onOpenAppDetail = { app ->
                                        viewModel.selectAppForDetail(app.id)
                                        activeDetailApp = app
                                    },
                                    onStartDownload = { app ->
                                        viewModel.downloadAndVerifyApp(app) { file ->
                                            launchApkInstaller(file, context)
                                        }
                                    },
                                    onInstallApkFile = { file -> launchApkInstaller(file, context) },
                                    onBrowseExplore = { selectedTab = StoreTab.EXPLORE }
                                )
                            }
                            StoreTab.DEVELOPER -> {
                                DeveloperConsoleScreen(
                                    developerProfile = developerProfile,
                                    myAppsState = myDevAppsState,
                                    isBusy = isBusy,
                                    defaultDisplayName = userDisplayName,
                                    defaultEmail = userEmail,
                                    onSaveDeveloperProfile = viewModel::registerOrUpdateDeveloper,
                                    onOpenPublishNew = {
                                        appToUpdate = null
                                        viewModel.clearInspectedDeveloperApk()
                                        isPublishScreenOpen = true
                                    },
                                    onOpenPushUpdate = { app ->
                                        appToUpdate = app
                                        viewModel.clearInspectedDeveloperApk()
                                        isPublishScreenOpen = true
                                    },
                                    onOpenAppDetail = { app ->
                                        viewModel.selectAppForDetail(app.id)
                                        activeDetailApp = app
                                    }
                                )
                            }
                            StoreTab.SECURITY -> {
                                SecurityAndAccountScreen(
                                    displayName = userDisplayName,
                                    email = userEmail,
                                    isAdmin = viewModel.isAdmin,
                                    securitySettings = securitySettings,
                                    standaloneInspectedApk = standaloneInspectedApk,
                                    adminAppsState = adminAppsState,
                                    adminReportsState = adminReportsState,
                                    onToggleStrictSha256 = viewModel::setStrictSha256,
                                    onToggleHttpsOnly = viewModel::setHttpsOnly,
                                    onToggleSigningKeyMatch = viewModel::setRequireSigningKeyMatch,
                                    onSaveHostingEndpoint = viewModel::saveCustomHostingEndpoint,
                                    onInspectLocalApk = viewModel::inspectStandaloneApk,
                                    onModerateApp = viewModel::moderateApp,
                                    onResolveReport = viewModel::resolveReport,
                                    onSignOut = { signOut(credentialManager, scope) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
