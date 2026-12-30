package com.example.data

import android.content.Context
import android.net.Uri
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Uploads APK binaries and app icons directly to the company's configured Cloud Storage
 * (Firebase Storage bucket from google-services.json or a custom HTTPS R2/CDN upload endpoint)
 * authenticated with the signed-in user's Firebase ID Token.
 */
class CloudApkHostingClient(private val context: Context) {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun uploadApkToCloud(
        apkUri: Uri,
        packageName: String,
        versionCode: Long,
        sizeBytes: Long,
        customEndpoint: String,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val user = Firebase.auth.currentUser
                ?: error("Sign in with Google before uploading APK files.")
            val idToken = user.getIdToken(false).await().token
                ?: error("Could not obtain Firebase auth token for cloud upload.")

            val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val objectPath = "apks/${user.uid}/${safePkg}_v${versionCode}.apk"

            val uploadUrl = if (customEndpoint.isNotBlank()) {
                require(customEndpoint.startsWith("https://")) {
                    "Custom hosting endpoint must use HTTPS."
                }
                val base = customEndpoint.trimEnd('/')
                "$base?name=${URLEncoder.encode(objectPath, "UTF-8")}"
            } else {
                val bucket = resolveStorageBucket()
                "https://firebasestorage.googleapis.com/v0/b/$bucket/o?uploadType=media&name=${URLEncoder.encode(objectPath, "UTF-8")}"
            }

            val requestBody = object : RequestBody() {
                override fun contentType() = "application/vnd.android.package-archive".toMediaType()
                override fun contentLength(): Long = sizeBytes

                override fun writeTo(sink: BufferedSink) {
                    var uploaded = 0L
                    context.contentResolver.openInputStream(apkUri)?.use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            sink.write(buffer, 0, read)
                            uploaded += read
                            if (sizeBytes > 0L) {
                                onProgress((uploaded.toFloat() / sizeBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    } ?: error("Unable to read selected APK stream.")
                }
            }

            val request = Request.Builder()
                .url(uploadUrl)
                .addHeader("Authorization", "Firebase $idToken")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val hint = when (response.code) {
                        403, 404 -> "Company Cloud Storage bucket is not enabled yet. Enable Firebase Storage in Firebase Console (or configure your HTTPS R2/CDN upload endpoint in Account > Hosting Settings), or paste a verified HTTPS release APK URL below."
                        else -> "Cloud upload failed (HTTP ${response.code})."
                    }
                    error(hint)
                }

                val json = runCatching { JSONObject(rawBody) }.getOrNull()
                if (customEndpoint.isNotBlank() && json?.has("downloadUrl") == true) {
                    val url = json.getString("downloadUrl")
                    require(url.startsWith("https://")) { "Returned download URL must be HTTPS." }
                    return@runCatching url
                }

                val bucket = resolveStorageBucket()
                val encodedName = URLEncoder.encode(objectPath, "UTF-8")
                val downloadToken = json?.optString("downloadTokens")
                    ?.split(",")
                    ?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }

                if (downloadToken != null) {
                    "https://firebasestorage.googleapis.com/v0/b/$bucket/o/$encodedName?alt=media&token=$downloadToken"
                } else {
                    "https://firebasestorage.googleapis.com/v0/b/$bucket/o/$encodedName?alt=media"
                }
            }
        }
    }

    private fun resolveStorageBucket(): String {
        val resId = context.resources.getIdentifier("google_storage_bucket", "string", context.packageName)
        if (resId != 0) {
            val fromRes = context.getString(resId)
            if (fromRes.isNotBlank()) return fromRes
        }
        return "gen-lang-client-0084024538.firebasestorage.app"
    }
}
