package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.model.InspectedApkInfo
import com.example.model.InstalledPackageStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class ApkInspectorAndInstaller(private val context: Context) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun inspectApkUri(uri: Uri): Result<InspectedApkInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val fileName = queryDisplayName(uri) ?: "uploaded_app.apk"
            val inspectDir = File(context.cacheDir, "inspect").apply { mkdirs() }
            val tempApk = File(inspectDir, "inspect_${System.currentTimeMillis()}.apk")

            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var totalBytes = 0L

                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempApk).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            totalBytes += read
                        }
                    }
                } ?: error("Unable to open selected APK file.")

                require(totalBytes >= 1024L) { "Selected file is too small to be a valid APK." }

                val sha256Hex = digest.digest().toHexString()
                val pm = context.packageManager

                val flags = PackageManager.GET_PERMISSIONS or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        PackageManager.GET_SIGNING_CERTIFICATES
                    } else {
                        @Suppress("DEPRECATION")
                        PackageManager.GET_SIGNATURES
                    }

                val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(
                        tempApk.absolutePath,
                        PackageManager.PackageInfoFlags.of(flags.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(tempApk.absolutePath, flags)
                } ?: error("Invalid APK archive: could not read AndroidManifest.")

                val appInfo = pkgInfo.applicationInfo
                appInfo?.sourceDir = tempApk.absolutePath
                appInfo?.publicSourceDir = tempApk.absolutePath

                val appLabel = appInfo?.let { pm.getApplicationLabel(it)?.toString() }
                    ?.takeIf { it.isNotBlank() } ?: fileName.removeSuffix(".apk")
                val packageName = pkgInfo.packageName
                    ?: error("APK is missing a valid packageName.")
                val versionName = pkgInfo.versionName ?: "1.0.0"
                val versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo).coerceAtLeast(1L)
                val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    (appInfo?.minSdkVersion ?: 24).coerceIn(21, 36)
                } else {
                    24
                }

                val requestedPermissions = (pkgInfo.requestedPermissions?.toList() ?: emptyList())
                    .distinct()
                    .take(40)
                val sensitivePermissions = requestedPermissions.filter { perm ->
                    SENSITIVE_PERMISSION_TOKENS.any { token -> perm.contains(token, ignoreCase = true) }
                }

                val signingCertSha256 = extractSigningCertSha256(pkgInfo)
                    ?: error("APK is unsigned. Unsigned APKs are blocked for security.")

                InspectedApkInfo(
                    sourceUri = uri,
                    fileName = fileName,
                    packageName = packageName,
                    appLabel = appLabel,
                    versionName = versionName,
                    versionCode = versionCode,
                    minSdk = minSdk,
                    sizeBytes = totalBytes,
                    sha256 = sha256Hex,
                    signingCertSha256 = signingCertSha256,
                    permissions = requestedPermissions,
                    sensitivePermissions = sensitivePermissions
                )
            } finally {
                tempApk.delete()
            }
        }
    }

    suspend fun downloadAndVerifyApk(
        apkUrl: String,
        expectedSha256: String,
        strictSha256: Boolean,
        httpsOnly: Boolean,
        packageName: String,
        onProgress: (Float) -> Unit,
        onVerifying: () -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (httpsOnly) {
                require(apkUrl.startsWith("https://", ignoreCase = true)) {
                    "Blocked insecure download: HTTPS is required."
                }
            }

            val apksDir = File(context.cacheDir, "apks").apply { mkdirs() }
            val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(apksDir, "$safeName.apk")
            if (targetFile.exists()) targetFile.delete()

            val request = Request.Builder().url(apkUrl).build()
            httpClient.newCall(request).execute().use { response ->
                require(response.isSuccessful) {
                    "Download failed (HTTP ${response.code}). Ensure the APK is hosted at a reachable HTTPS URL."
                }
                val body = response.body ?: error("Empty response from APK host.")
                val contentLength = body.contentLength()
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (contentLength > 0L) {
                                onProgress((downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            onVerifying()
            val actualSha256 = computeSha256(targetFile)
            if (strictSha256 && !actualSha256.equals(expectedSha256, ignoreCase = true)) {
                targetFile.delete()
                error(
                    "Security Alert: SHA-256 checksum mismatch! Expected ${expectedSha256.take(12)}…, got ${actualSha256.take(12)}…. Install aborted."
                )
            }

            targetFile
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildManageUnknownSourcesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildInstallApkIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildLaunchAppIntent(packageName: String): Intent? {
        return context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun getInstalledStatus(packageName: String): InstalledPackageStatus {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            InstalledPackageStatus(
                isInstalled = true,
                installedVersionCode = PackageInfoCompat.getLongVersionCode(info),
                installedVersionName = info.versionName
            )
        } catch (_: PackageManager.NameNotFoundException) {
            InstalledPackageStatus(isInstalled = false)
        }
    }

    private fun extractSigningCertSha256(pkgInfo: PackageInfo): String? {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures
        }
        val firstCertBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(firstCertBytes)
        return digest.toHexString()
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexString()
    }

    private fun queryDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return null
    }

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02x".format(it) }

    companion object {
        private val SENSITIVE_PERMISSION_TOKENS = listOf(
            "CAMERA",
            "RECORD_AUDIO",
            "ACCESS_FINE_LOCATION",
            "ACCESS_COARSE_LOCATION",
            "ACCESS_BACKGROUND_LOCATION",
            "READ_CONTACTS",
            "WRITE_CONTACTS",
            "READ_SMS",
            "RECEIVE_SMS",
            "READ_CALL_LOG",
            "READ_PHONE_STATE",
            "REQUEST_INSTALL_PACKAGES",
            "SYSTEM_ALERT_WINDOW",
            "MANAGE_EXTERNAL_STORAGE"
        )
    }
}
