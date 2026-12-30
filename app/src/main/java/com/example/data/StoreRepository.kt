package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppCategory
import com.example.model.AppReview
import com.example.model.AppSecurityStatus
import com.example.model.DeveloperProfile
import com.example.model.ReportReason
import com.example.model.ReportStatus
import com.example.model.SecurityReport
import com.example.model.StoreApp
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required before accessing store data.")
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "AB Store User")
                .trim()
                .take(80)
                .ifBlank { "AB Store User" }

            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to user.email?.take(160),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "wishlistAppIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to displayName,
                    "email" to user.email?.take(160),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun toggleWishlist(appId: String, currentWishlist: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            requireUserId()
            val updated = if (currentWishlist.contains(appId)) {
                currentWishlist - appId
            } else {
                (currentWishlist + appId).distinct().take(100)
            }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "wishlistAppIds" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeVerifiedApps(): Flow<List<StoreApp>> = flow {
        val uid = requireUserId()
        val path = "apps"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", AppSecurityStatus.VERIFIED.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StoreApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.downloadCount }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDeveloperApps(developerId: String): Flow<List<StoreApp>> = flow {
        val uid = requireUserId()
        val path = "apps"
        emitAll(
            db.collection(path)
                .whereEqualTo("developerId", developerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StoreApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAllAppsForAdmin(): Flow<List<StoreApp>> = flow {
        val uid = requireUserId()
        val path = "apps"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StoreApp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDeveloperProfile(developerId: String): Flow<DeveloperProfile?> = flow {
        val uid = requireUserId()
        val path = "developers/$developerId"
        emitAll(
            db.collection("developers").document(developerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(DeveloperProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun registerOrUpdateDeveloper(
        studioName: String,
        handle: String,
        bio: String,
        websiteUrl: String?,
        supportEmail: String?,
        existing: DeveloperProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "developers/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val cleanStudio = studioName.trim()
            val cleanHandle = handle.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
            val cleanBio = bio.trim()
            val cleanWebsite = websiteUrl?.trim()?.takeIf { it.isNotBlank() }
            val cleanEmail = supportEmail?.trim()?.takeIf { it.isNotBlank() }

            require(cleanStudio.length in 2..60) { "Studio name must be 2–60 characters." }
            require(cleanHandle.length in 2..40) { "Developer handle must be 2–40 characters." }
            require(cleanBio.length <= 300) { "Bio must be at most 300 characters." }

            val docRef = db.collection("developers").document(activeUid)
            if (existing == null) {
                val payload = mapOf(
                    "userId" to activeUid,
                    "studioName" to cleanStudio,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "websiteUrl" to cleanWebsite?.take(300),
                    "supportEmail" to cleanEmail?.take(160),
                    "verified" to isCurrentUserAdmin(),
                    "totalDownloads" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "studioName" to cleanStudio,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
                    "websiteUrl" to cleanWebsite?.take(300),
                    "supportEmail" to cleanEmail?.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun publishNewApp(
        developer: DeveloperProfile,
        title: String,
        packageName: String,
        summary: String,
        description: String,
        category: AppCategory,
        versionName: String,
        versionCode: Long,
        minSdk: Long,
        apkUrl: String,
        apkSizeBytes: Long,
        apkSha256: String,
        signingCertSha256: String,
        permissions: List<String>,
        iconUrl: String?,
        changelog: String?,
        publishVerifiedImmediatelyIfAdmin: Boolean = false
    ): Result<String> {
        val appId = buildAppDocId(packageName)
        val path = "apps/$appId"
        return try {
            val uid = requireUserId()
            check(developer.userId == uid) { "Developer profile mismatch." }

            val cleanTitle = title.trim()
            val cleanPkg = packageName.trim()
            val cleanSummary = summary.trim()
            val cleanDesc = description.trim()
            val cleanVerName = versionName.trim()
            val cleanUrl = apkUrl.trim()
            val cleanSha = apkSha256.trim().lowercase()
            val cleanCert = signingCertSha256.trim().lowercase()

            require(cleanTitle.length in 2..50) { "App title must be 2–50 characters." }
            require(PACKAGE_REGEX.matches(cleanPkg)) { "Invalid Android package name." }
            require(cleanSummary.length in 5..120) { "Summary must be 5–120 characters." }
            require(cleanDesc.length in 10..2000) { "Description must be 10–2000 characters." }
            require(cleanVerName.length in 1..32) { "Version name must be 1–32 characters." }
            require(versionCode >= 1L) { "Version code must be >= 1." }
            require(cleanUrl.startsWith("https://")) { "APK download URL must use HTTPS." }
            require(apkSizeBytes >= 1024L) { "APK size must be at least 1 KB." }
            require(SHA256_REGEX.matches(cleanSha)) { "APK SHA-256 must be 64 hex characters." }
            require(SHA256_REGEX.matches(cleanCert)) { "Signing certificate SHA-256 must be 64 hex characters." }

            val initialStatus = if (isCurrentUserAdmin() && publishVerifiedImmediatelyIfAdmin) {
                AppSecurityStatus.VERIFIED.name
            } else {
                AppSecurityStatus.PENDING_REVIEW.name
            }

            val payload = mapOf(
                "developerId" to uid,
                "developerName" to developer.studioName.take(60),
                "developerVerified" to (developer.verified && isCurrentUserAdmin()),
                "title" to cleanTitle,
                "packageName" to cleanPkg,
                "summary" to cleanSummary,
                "description" to cleanDesc,
                "category" to category.name,
                "versionName" to cleanVerName,
                "versionCode" to versionCode,
                "minSdk" to minSdk.coerceIn(21L, 36L),
                "apkUrl" to cleanUrl.take(1000),
                "apkSizeBytes" to apkSizeBytes,
                "apkSha256" to cleanSha,
                "signingCertSha256" to cleanCert,
                "permissions" to permissions.take(40),
                "iconUrl" to iconUrl?.trim()?.takeIf { it.startsWith("https://") }?.take(1000),
                "changelog" to changelog?.trim()?.takeIf { it.isNotBlank() }?.take(600),
                "securityNotes" to "APK SHA-256 & signing certificate registered.",
                "status" to initialStatus,
                "downloadCount" to 0L,
                "ratingSum" to 0L,
                "ratingCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("apps").document(appId).set(payload).await()
            Result.success(appId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushAppUpdate(
        existingApp: StoreApp,
        title: String,
        summary: String,
        description: String,
        category: AppCategory,
        versionName: String,
        versionCode: Long,
        minSdk: Long,
        apkUrl: String,
        apkSizeBytes: Long,
        apkSha256: String,
        newSigningCertSha256: String,
        permissions: List<String>,
        changelog: String?
    ): Result<Unit> {
        val path = "apps/${existingApp.id}"
        return try {
            val uid = requireUserId()
            check(existingApp.developerId == uid) { "Only the app owner can push updates." }
            require(existingApp.statusEnum != AppSecurityStatus.QUARANTINED) {
                "Quarantined apps cannot be updated until cleared by security moderation."
            }
            require(newSigningCertSha256.equals(existingApp.signingCertSha256, ignoreCase = true)) {
                "Signing Key Mismatch! Updates must be signed with the exact same developer certificate (${existingApp.signingCertSha256.take(12)}…)."
            }
            require(versionCode >= existingApp.versionCode) {
                "New versionCode ($versionCode) must be >= current versionCode (${existingApp.versionCode})."
            }
            require(apkUrl.trim().startsWith("https://")) { "APK URL must use HTTPS." }

            val updates = mapOf(
                "title" to title.trim().take(50),
                "summary" to summary.trim().take(120),
                "description" to description.trim().take(2000),
                "category" to category.name,
                "versionName" to versionName.trim().take(32),
                "versionCode" to versionCode,
                "minSdk" to minSdk.coerceIn(21L, 36L),
                "apkUrl" to apkUrl.trim().take(1000),
                "apkSizeBytes" to apkSizeBytes,
                "apkSha256" to apkSha256.trim().lowercase(),
                "permissions" to permissions.take(40),
                "changelog" to changelog?.trim()?.takeIf { it.isNotBlank() }?.take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("apps").document(existingApp.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementDownloadCount(app: StoreApp): Result<Unit> {
        if (app.statusEnum != AppSecurityStatus.VERIFIED) return Result.success(Unit)
        val path = "apps/${app.id}"
        return try {
            requireUserId()
            db.collection("apps").document(app.id)
                .update(
                    mapOf(
                        "downloadCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAppReviews(appId: String): Flow<List<AppReview>> = flow {
        val uid = requireUserId()
        val path = "apps/$appId/reviews"
        emitAll(
            db.collection("apps").document(appId).collection("reviews")
                .whereEqualTo("appId", appId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AppReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun submitReview(
        app: StoreApp,
        rating: Int,
        comment: String,
        authorName: String,
        hasExistingReview: Boolean
    ): Result<Unit> {
        val path = "apps/${app.id}/reviews"
        return try {
            val uid = requireUserId()
            val cleanComment = comment.trim()
            val cleanAuthor = authorName.trim().ifBlank { "Verified User" }.take(80)
            require(rating in 1..5) { "Rating must be 1 to 5 stars." }
            require(cleanComment.length in 1..600) { "Review comment must be 1–600 characters." }

            val appRef = db.collection("apps").document(app.id)
            val reviewRef = appRef.collection("reviews").document(uid)

            if (hasExistingReview) {
                reviewRef.update(
                    mapOf(
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "authorName" to cleanAuthor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val batch = db.batch()
                batch.set(
                    reviewRef,
                    mapOf(
                        "appId" to app.id,
                        "userId" to uid,
                        "authorName" to cleanAuthor,
                        "rating" to rating.toLong(),
                        "comment" to cleanComment,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (app.statusEnum == AppSecurityStatus.VERIFIED) {
                    batch.update(
                        appRef,
                        mapOf(
                            "ratingCount" to FieldValue.increment(1L),
                            "ratingSum" to FieldValue.increment(rating.toLong()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitSecurityReport(
        app: StoreApp,
        reason: ReportReason,
        details: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            val cleanDetails = details.trim()
            require(cleanDetails.length in 5..500) { "Report details must be 5–500 characters." }

            val reportRef = db.collection("reports").document()
            reportRef.set(
                mapOf(
                    "appId" to app.id,
                    "appTitle" to app.title.take(60),
                    "reporterId" to uid,
                    "reason" to reason.name,
                    "details" to cleanDetails,
                    "status" to ReportStatus.OPEN.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAdminReports(): Flow<List<SecurityReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SecurityReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun moderateAppStatus(
        app: StoreApp,
        newStatus: AppSecurityStatus,
        verifyDeveloper: Boolean,
        securityNotes: String
    ): Result<Unit> {
        val path = "apps/${app.id}"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Admin privileges required." }

            val batch = db.batch()
            batch.update(
                db.collection("apps").document(app.id),
                mapOf(
                    "status" to newStatus.name,
                    "developerVerified" to verifyDeveloper,
                    "securityNotes" to securityNotes.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (verifyDeveloper) {
                batch.update(
                    db.collection("developers").document(app.developerId),
                    mapOf(
                        "verified" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: ReportStatus): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            check(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("reports").document(reportId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    companion object {
        const val ADMIN_EMAIL = "rebatibhusal3@gmail.com"
        private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
        private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")

        fun buildAppDocId(packageName: String): String {
            val sanitized = packageName.trim().replace(Regex("[^a-zA-Z0-9_]"), "_")
            return "app_${sanitized.take(96)}"
        }
    }
}
