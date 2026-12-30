package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkInspectorAndInstaller
import com.example.data.CloudApkHostingClient
import com.example.data.SecuritySettingsStore
import com.example.data.StoreRepository
import com.example.model.AppCategory
import com.example.model.AppReview
import com.example.model.AppSecurityStatus
import com.example.model.DeveloperProfile
import com.example.model.DownloadInstallState
import com.example.model.InspectedApkInfo
import com.example.model.InstalledPackageStatus
import com.example.model.ReportReason
import com.example.model.ReportStatus
import com.example.model.SecurityReport
import com.example.model.SecuritySettings
import com.example.model.StoreApp
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModel(
    private val repository: StoreRepository,
    private val apkTools: ApkInspectorAndInstaller,
    private val cloudHosting: CloudApkHostingClient,
    private val settingsStore: SecuritySettingsStore,
    private val currentUserId: String
) : ViewModel() {

    val isAdmin: Boolean = repository.isCurrentUserAdmin()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<AppCategory?>(null)
    val selectedCategory: StateFlow<AppCategory?> = _selectedCategory.asStateFlow()

    private val _verifiedAppsOnlyFilter = MutableStateFlow(false)
    val verifiedAppsOnlyFilter: StateFlow<Boolean> = _verifiedAppsOnlyFilter.asStateFlow()

    val securitySettings: StateFlow<SecuritySettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SecuritySettings())

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val developerProfile: StateFlow<DeveloperProfile?> = repository.observeDeveloperProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val verifiedAppsState: StateFlow<UiState<List<StoreApp>>> = repository.observeVerifiedApps()
        .asUiState("Failed to load store catalog")

    val myDeveloperAppsState: StateFlow<UiState<List<StoreApp>>> = repository.observeDeveloperApps(currentUserId)
        .asUiState("Failed to load your published apps")

    val adminAppsState: StateFlow<UiState<List<StoreApp>>> =
        if (isAdmin) repository.observeAllAppsForAdmin().asUiState("Failed to load moderation queue")
        else MutableStateFlow(UiState.Success(emptyList()))

    val adminReportsState: StateFlow<UiState<List<SecurityReport>>> =
        if (isAdmin) repository.observeAdminReports().asUiState("Failed to load reports")
        else MutableStateFlow(UiState.Success(emptyList()))

    val filteredCatalogState: StateFlow<UiState<List<StoreApp>>> = combine(
        verifiedAppsState,
        myDeveloperAppsState,
        searchQuery,
        selectedCategory,
        verifiedAppsOnlyFilter
    ) { verifiedState, myAppsState, query, category, verifiedOnly ->
        when (verifiedState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> verifiedState
            is UiState.Success -> {
                val myApps = (myAppsState as? UiState.Success)?.data.orEmpty()
                val combined = (verifiedState.data + myApps)
                    .distinctBy { it.id }
                    .filter { app ->
                        val matchesStatus = if (verifiedOnly) {
                            app.statusEnum == AppSecurityStatus.VERIFIED
                        } else {
                            app.statusEnum != AppSecurityStatus.QUARANTINED
                        }
                        val matchesCategory = category == null || app.categoryEnum == category
                        val q = query.trim()
                        val matchesQuery = q.isBlank() ||
                            app.title.contains(q, ignoreCase = true) ||
                            app.summary.contains(q, ignoreCase = true) ||
                            app.developerName.contains(q, ignoreCase = true) ||
                            app.packageName.contains(q, ignoreCase = true)
                        matchesStatus && matchesCategory && matchesQuery
                    }
                UiState.Success(combined)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _selectedAppId = MutableStateFlow<String?>(null)
    val selectedAppReviewsState: StateFlow<UiState<List<AppReview>>> = _selectedAppId
        .flatMapLatest { appId ->
            if (appId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeAppReviews(appId).asUiState("Failed to load reviews")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _downloadStates = MutableStateFlow<Map<String, DownloadInstallState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadInstallState>> = _downloadStates.asStateFlow()

    private val _downloadedFiles = MutableStateFlow<Map<String, File>>(emptyMap())
    val downloadedFiles: StateFlow<Map<String, File>> = _downloadedFiles.asStateFlow()

    private val _installedPackages = MutableStateFlow<Map<String, InstalledPackageStatus>>(emptyMap())
    val installedPackages: StateFlow<Map<String, InstalledPackageStatus>> = _installedPackages.asStateFlow()

    private val _inspectedApk = MutableStateFlow<InspectedApkInfo?>(null)
    val inspectedApk: StateFlow<InspectedApkInfo?> = _inspectedApk.asStateFlow()

    private val _standaloneInspectedApk = MutableStateFlow<InspectedApkInfo?>(null)
    val standaloneInspectedApk: StateFlow<InspectedApkInfo?> = _standaloneInspectedApk.asStateFlow()

    private val _isInspectingApk = MutableStateFlow(false)
    val isInspectingApk: StateFlow<Boolean> = _isInspectingApk.asStateFlow()

    private val _cloudUploadProgress = MutableStateFlow<Float?>(null)
    val cloudUploadProgress: StateFlow<Float?> = _cloudUploadProgress.asStateFlow()

    private val _uploadedApkUrl = MutableStateFlow<String?>(null)
    val uploadedApkUrl: StateFlow<String?> = _uploadedApkUrl.asStateFlow()

    private val _isBusyAction = MutableStateFlow(false)
    val isBusyAction: StateFlow<Boolean> = _isBusyAction.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        Firebase.auth.currentUser?.let { user ->
            viewModelScope.launch {
                repository.ensureUserProfile(user)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: AppCategory?) {
        _selectedCategory.value = category
    }

    fun toggleVerifiedOnlyFilter() {
        _verifiedAppsOnlyFilter.value = !_verifiedAppsOnlyFilter.value
    }

    fun selectAppForDetail(appId: String) {
        _selectedAppId.value = appId
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun refreshInstalledStatuses(apps: List<StoreApp>) {
        val updated = apps.associate { app ->
            app.packageName to apkTools.getInstalledStatus(app.packageName)
        }
        _installedPackages.value = updated
    }

    fun toggleWishlist(appId: String) {
        val current = userProfile.value?.wishlistAppIds.orEmpty()
        viewModelScope.launch {
            repository.toggleWishlist(appId, current)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update wishlist." }
        }
    }

    fun downloadAndVerifyApp(
        app: StoreApp,
        onReadyToPromptInstall: (File) -> Unit
    ) {
        val settings = securitySettings.value
        viewModelScope.launch {
            _downloadStates.update { it + (app.id to DownloadInstallState.Downloading(0f)) }
            val result = apkTools.downloadAndVerifyApk(
                apkUrl = app.apkUrl,
                expectedSha256 = app.apkSha256,
                strictSha256 = settings.strictSha256Verification,
                httpsOnly = settings.httpsOnlyDownloads,
                packageName = app.packageName,
                onProgress = { progress ->
                    _downloadStates.update { it + (app.id to DownloadInstallState.Downloading(progress)) }
                },
                onVerifying = {
                    _downloadStates.update { it + (app.id to DownloadInstallState.VerifyingSha256) }
                }
            )
            result.onSuccess { file ->
                _downloadedFiles.update { it + (app.id to file) }
                _downloadStates.update { it + (app.id to DownloadInstallState.ReadyToInstall) }
                repository.incrementDownloadCount(app)
                onReadyToPromptInstall(file)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Download or SHA-256 verification failed."
                _downloadStates.update { it + (app.id to DownloadInstallState.Failed(msg)) }
                _statusBanner.value = msg
            }
        }
    }

    fun inspectDeveloperApk(uri: Uri) {
        viewModelScope.launch {
            _isInspectingApk.value = true
            _uploadedApkUrl.value = null
            apkTools.inspectApkUri(uri)
                .onSuccess { info ->
                    _inspectedApk.value = info
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to inspect selected APK."
                }
            _isInspectingApk.value = false
        }
    }

    fun inspectStandaloneApk(uri: Uri) {
        viewModelScope.launch {
            _isInspectingApk.value = true
            apkTools.inspectApkUri(uri)
                .onSuccess { info ->
                    _standaloneInspectedApk.value = info
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to inspect APK file."
                }
            _isInspectingApk.value = false
        }
    }

    fun clearInspectedDeveloperApk() {
        _inspectedApk.value = null
        _uploadedApkUrl.value = null
        _cloudUploadProgress.value = null
    }

    fun uploadInspectedApkToCompanyCloud() {
        val apk = _inspectedApk.value ?: return
        val endpoint = securitySettings.value.customHostingEndpoint
        viewModelScope.launch {
            _cloudUploadProgress.value = 0f
            cloudHosting.uploadApkToCloud(
                apkUri = apk.sourceUri,
                packageName = apk.packageName,
                versionCode = apk.versionCode,
                sizeBytes = apk.sizeBytes,
                customEndpoint = endpoint,
                onProgress = { _cloudUploadProgress.value = it }
            ).onSuccess { downloadUrl ->
                _uploadedApkUrl.value = downloadUrl
                _statusBanner.value = "APK uploaded to Company Cloud Storage successfully."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Cloud APK upload failed."
            }
            _cloudUploadProgress.value = null
        }
    }

    fun registerOrUpdateDeveloper(
        studioName: String,
        handle: String,
        bio: String,
        websiteUrl: String,
        supportEmail: String
    ) {
        viewModelScope.launch {
            _isBusyAction.value = true
            repository.registerOrUpdateDeveloper(
                studioName = studioName,
                handle = handle,
                bio = bio,
                websiteUrl = websiteUrl,
                supportEmail = supportEmail,
                existing = developerProfile.value
            ).onSuccess {
                _statusBanner.value = "Developer studio account saved."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save developer profile."
            }
            _isBusyAction.value = false
        }
    }

    fun publishApp(
        title: String,
        summary: String,
        description: String,
        category: AppCategory,
        apkUrl: String,
        iconUrl: String?,
        changelog: String?,
        publishVerifiedIfAdmin: Boolean,
        onPublished: () -> Unit
    ) {
        val dev = developerProfile.value
        val apk = _inspectedApk.value
        if (dev == null || apk == null) {
            _statusBanner.value = "Developer account and inspected APK are required."
            return
        }
        viewModelScope.launch {
            _isBusyAction.value = true
            repository.publishNewApp(
                developer = dev,
                title = title,
                packageName = apk.packageName,
                summary = summary,
                description = description,
                category = category,
                versionName = apk.versionName,
                versionCode = apk.versionCode,
                minSdk = apk.minSdk.toLong(),
                apkUrl = apkUrl,
                apkSizeBytes = apk.sizeBytes,
                apkSha256 = apk.sha256,
                signingCertSha256 = apk.signingCertSha256,
                permissions = apk.permissions,
                iconUrl = iconUrl,
                changelog = changelog,
                publishVerifiedImmediatelyIfAdmin = publishVerifiedIfAdmin
            ).onSuccess {
                clearInspectedDeveloperApk()
                _statusBanner.value = if (isAdmin && publishVerifiedIfAdmin) {
                    "App published and verified globally."
                } else {
                    "App submitted to Security Review queue."
                }
                onPublished()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to publish app."
            }
            _isBusyAction.value = false
        }
    }

    fun pushUpdateForApp(
        existingApp: StoreApp,
        title: String,
        summary: String,
        description: String,
        category: AppCategory,
        apkUrl: String,
        changelog: String?,
        onUpdated: () -> Unit
    ) {
        val apk = _inspectedApk.value ?: run {
            _statusBanner.value = "Please select and inspect the updated APK first."
            return
        }
        if (!apk.packageName.equals(existingApp.packageName, ignoreCase = false)) {
            _statusBanner.value = "Package name mismatch: expected ${existingApp.packageName}, got ${apk.packageName}."
            return
        }
        if (securitySettings.value.requireSigningKeyMatch &&
            !apk.signingCertSha256.equals(existingApp.signingCertSha256, ignoreCase = true)
        ) {
            _statusBanner.value = "Signing certificate mismatch! Update blocked for security."
            return
        }
        viewModelScope.launch {
            _isBusyAction.value = true
            repository.pushAppUpdate(
                existingApp = existingApp,
                title = title,
                summary = summary,
                description = description,
                category = category,
                versionName = apk.versionName,
                versionCode = apk.versionCode,
                minSdk = apk.minSdk.toLong(),
                apkUrl = apkUrl,
                apkSizeBytes = apk.sizeBytes,
                apkSha256 = apk.sha256,
                newSigningCertSha256 = apk.signingCertSha256,
                permissions = apk.permissions,
                changelog = changelog
            ).onSuccess {
                clearInspectedDeveloperApk()
                _statusBanner.value = "Update v${apk.versionName} published cleanly."
                onUpdated()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to push update."
            }
            _isBusyAction.value = false
        }
    }

    fun submitReview(app: StoreApp, rating: Int, comment: String, hasExisting: Boolean) {
        val authorName = userProfile.value?.displayName
            ?: Firebase.auth.currentUser?.displayName
            ?: "Verified User"
        viewModelScope.launch {
            _isBusyAction.value = true
            repository.submitReview(app, rating, comment, authorName, hasExisting)
                .onSuccess { _statusBanner.value = "Review posted." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to post review." }
            _isBusyAction.value = false
        }
    }

    fun submitReport(app: StoreApp, reason: ReportReason, details: String) {
        viewModelScope.launch {
            _isBusyAction.value = true
            repository.submitSecurityReport(app, reason, details)
                .onSuccess { _statusBanner.value = "Security report submitted for review." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to submit report." }
            _isBusyAction.value = false
        }
    }

    fun moderateApp(app: StoreApp, status: AppSecurityStatus, verifyDev: Boolean, notes: String) {
        viewModelScope.launch {
            _isBusyAction.value = true
            repository.moderateAppStatus(app, status, verifyDev, notes)
                .onSuccess { _statusBanner.value = "${app.title} marked as ${status.label}." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Moderation action failed." }
            _isBusyAction.value = false
        }
    }

    fun resolveReport(reportId: String, status: ReportStatus) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status)
                .onSuccess { _statusBanner.value = "Report marked ${status.label}." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update report." }
        }
    }

    fun setStrictSha256(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setStrictSha256(enabled) }
    }

    fun setHttpsOnly(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHttpsOnly(enabled) }
    }

    fun setRequireSigningKeyMatch(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setRequireSigningKeyMatch(enabled) }
    }

    fun saveCustomHostingEndpoint(endpoint: String) {
        viewModelScope.launch {
            settingsStore.setCustomHostingEndpoint(endpoint)
            _statusBanner.value = "Hosting endpoint updated."
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    companion object {
        private const val TAG = "StoreViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
