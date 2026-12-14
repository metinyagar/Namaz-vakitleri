package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @param:Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @param:Json(name = "html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    val name: String = "",
    @param:Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
    @param:Json(name = "content_type") val contentType: String? = null,
)

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
)

sealed interface AppUpdateCheckResult {
    data class UpToDate(val currentVersion: String) : AppUpdateCheckResult
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

object AppUpdateParser {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(GitHubReleaseDto::class.java)

    fun parseReleaseJson(rawJson: String): AppReleaseInfo? {
        val dto = runCatching { adapter.fromJson(rawJson) }.getOrNull() ?: return null
        if (dto.tagName.isBlank() || dto.draft) return null
        val apkAsset = dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        }
        val cleanVersion = normalizeVersionString(dto.tagName)
        return AppReleaseInfo(
            tagName = dto.tagName.trim(),
            versionName = cleanVersion,
            title = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: dto.tagName.trim(),
            releaseNotes = dto.body?.trim().orEmpty(),
            htmlUrl = dto.htmlUrl.ifBlank { GITHUB_RELEASES_WEB_URL },
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkFileName = apkAsset?.name,
            apkSizeBytes = apkAsset?.size ?: 0L,
        )
    }

    /**
     * Compares two semantic version strings (e.g. "v1.2.0" vs "1.1").
     * Returns > 0 when candidate is newer than current, 0 when equal, < 0 when older.
     */
    fun compareVersions(candidate: String, current: String): Int {
        val a = parseNumericParts(candidate)
        val b = parseNumericParts(current)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun normalizeVersionString(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    private fun parseNumericParts(raw: String): List<Int> {
        val core = normalizeVersionString(raw).substringBefore("-")
        if (core.isBlank()) return listOf(0)
        return core.split(".").map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    const val GITHUB_RELEASES_API_URL =
        "https://api.github.com/repos/metinyagar/Namaz-vakitleri/releases/latest"
    const val GITHUB_RELEASES_WEB_URL =
        "https://github.com/metinyagar/Namaz-vakitleri/releases/latest"
}

class AppUpdateRepository(
    private val okHttpClient: OkHttpClient,
    private val releasesApiUrl: String = AppUpdateParser.GITHUB_RELEASES_API_URL,
) {
    suspend fun checkForUpdate(currentVersionName: String): AppUpdateCheckResult =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(releasesApiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "NamazVaktiAndroid/$currentVersionName")
                .get()
                .build()

            val attempt = runCatching {
                okHttpClient.newCall(request).execute().use { response ->
                    if (response.code == 404) {
                        return@withContext AppUpdateCheckResult.UpToDate(currentVersionName)
                    }
                    if (!response.isSuccessful) {
                        throw IOException("GitHub API HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    AppUpdateParser.parseReleaseJson(body)
                        ?: throw IOException("Sürüm bilgisi okunamadı")
                }
            }

            if (attempt.isFailure) {
                val msg = when (attempt.exceptionOrNull()) {
                    is IOException -> "GitHub üzerinden güncelleme kontrol edilemedi. İnternet bağlantınızı kontrol edin."
                    else -> "Güncelleme denetlenirken bir hata oluştu."
                }
                return@withContext AppUpdateCheckResult.Error(msg)
            }

            val release = attempt.getOrThrow()
            if (AppUpdateParser.compareVersions(release.versionName, currentVersionName) > 0) {
                AppUpdateCheckResult.UpdateAvailable(release)
            } else {
                AppUpdateCheckResult.UpToDate(currentVersionName)
            }
        }

    suspend fun downloadApk(
        downloadUrl: String,
        fileName: String,
        cacheDir: File,
        onProgress: (Int) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
            // Clean previous downloaded APKs to keep cache tidy
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.endsWith(".apk", ignoreCase = true)) {
                    old.delete()
                }
            }

            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "namaz-vakti-update.apk" }
            val outFile = File(updatesDir, safeName)

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "NamazVaktiAndroid")
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("APK indirilemedi (HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("Boş APK yanıtı")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(100)
            }
            outFile
        }
    }
}

object ApkInstaller {
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstall(context: Context, apkFile: File): Boolean {
        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
        }.getOrNull() ?: return false

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
