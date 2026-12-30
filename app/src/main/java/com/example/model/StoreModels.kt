package com.example.model

import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppCategory(val label: String) {
    PRODUCTIVITY("Productivity"),
    TOOLS("Tools"),
    GAMES("Games"),
    FINANCE("Finance"),
    EDUCATION("Education"),
    SECURITY("Security"),
    SOCIAL("Social");

    companion object {
        fun fromRaw(raw: String?): AppCategory =
            entries.firstOrNull { it.name == raw } ?: TOOLS
    }
}

enum class AppSecurityStatus(val label: String) {
    PENDING_REVIEW("Pending Review"),
    VERIFIED("Verified"),
    QUARANTINED("Quarantined");

    companion object {
        fun fromRaw(raw: String?): AppSecurityStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_REVIEW
    }
}

enum class ReportReason(val label: String) {
    MALWARE_SUSPECTED("Suspected Malware"),
    BROKEN_APK("Broken or Corrupt APK"),
    IMPERSONATION("App Impersonation"),
    PRIVACY_VIOLATION("Privacy Violation"),
    OTHER("Other Safety Issue");

    companion object {
        fun fromRaw(raw: String?): ReportReason =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved"),
    ACTIONED("Actioned");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val wishlistAppIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeveloperProfile(
    val userId: String = "",
    val studioName: String = "",
    val handle: String = "",
    val bio: String = "",
    val websiteUrl: String? = null,
    val supportEmail: String? = null,
    val verified: Boolean = false,
    val totalDownloads: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoreApp(
    @DocumentId val id: String = "",
    val developerId: String = "",
    val developerName: String = "",
    val developerVerified: Boolean = false,
    val title: String = "",
    val packageName: String = "",
    val summary: String = "",
    val description: String = "",
    val category: String = AppCategory.TOOLS.name,
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val minSdk: Long = 24L,
    val apkUrl: String = "",
    val apkSizeBytes: Long = 0L,
    val apkSha256: String = "",
    val signingCertSha256: String = "",
    val permissions: List<String> = emptyList(),
    val iconUrl: String? = null,
    val changelog: String? = null,
    val securityNotes: String? = null,
    val status: String = AppSecurityStatus.PENDING_REVIEW.name,
    val downloadCount: Long = 0L,
    val ratingSum: Long = 0L,
    val ratingCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: AppCategory get() = AppCategory.fromRaw(category)
    val statusEnum: AppSecurityStatus get() = AppSecurityStatus.fromRaw(status)
    val averageRating: Float
        get() = if (ratingCount > 0L) ratingSum.toFloat() / ratingCount.toFloat() else 0f
}

@Keep
@IgnoreExtraProperties
data class AppReview(
    @DocumentId val id: String = "",
    val appId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityReport(
    @DocumentId val id: String = "",
    val appId: String = "",
    val appTitle: String = "",
    val reporterId: String = "",
    val reason: String = ReportReason.OTHER.name,
    val details: String = "",
    val status: String = ReportStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val reasonEnum: ReportReason get() = ReportReason.fromRaw(reason)
    val statusEnum: ReportStatus get() = ReportStatus.fromRaw(status)
}

data class InspectedApkInfo(
    val sourceUri: Uri,
    val fileName: String,
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val sizeBytes: Long,
    val sha256: String,
    val signingCertSha256: String,
    val permissions: List<String>,
    val sensitivePermissions: List<String>
)

sealed interface DownloadInstallState {
    data object Idle : DownloadInstallState
    data class Downloading(val progress: Float) : DownloadInstallState
    data object VerifyingSha256 : DownloadInstallState
    data object ReadyToInstall : DownloadInstallState
    data class Failed(val message: String) : DownloadInstallState
}

data class InstalledPackageStatus(
    val isInstalled: Boolean = false,
    val installedVersionCode: Long = 0L,
    val installedVersionName: String? = null
)

data class SecuritySettings(
    val strictSha256Verification: Boolean = true,
    val httpsOnlyDownloads: Boolean = true,
    val requireSigningKeyMatch: Boolean = true,
    val customHostingEndpoint: String = ""
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
