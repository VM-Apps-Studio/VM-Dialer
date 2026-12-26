package com.vm.dialer.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.vm.dialer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val releaseNotes: String = ""
)

object AppUpdater {

    const val APP_KEY = "vm-dialer"
    private const val VERSIONS_URL =
        "https://raw.githubusercontent.com/VM-Apps-Studio/vm-app-releases/main/versions.json"
    private const val PREFS_NAME = "vm_dialer_updater"
    private const val KEY_PENDING_APK_PATH = "pending_apk_path"
    private const val KEY_PENDING_VERSION_CODE = "pending_version_code"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun updatesDir(context: Context): File {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun apkFileFor(context: Context, info: UpdateInfo): File {
        val safeName = info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(updatesDir(context), "$safeName-b${info.versionCode}.apk")
    }

    fun isApkCachedAndValid(context: Context, file: File, expectedVersionCode: Int): Boolean {
        if (!file.exists() || file.length() <= 1024L) return false
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            } ?: return@runCatching false

            val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
            info.packageName == context.packageName && archiveVersionCode >= expectedVersionCode
        }.getOrDefault(false)
    }

    suspend fun checkForUpdate(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("$VERSIONS_URL?t=${System.currentTimeMillis()}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Cache-Control", "no-cache")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val entry = root.optJSONObject(APP_KEY) ?: return@runCatching null
                val remoteCode = entry.optInt("versionCode", 0)
                val remoteName = entry.optString("versionName", "").trim()
                val apkUrl = entry.optString("apkUrl", entry.optString("url", "")).trim()
                val notes = entry.optString("notes", entry.optString("releaseNotes", "")).trim()
                if (remoteCode > BuildConfig.VERSION_CODE && remoteName.isNotEmpty() && apkUrl.startsWith("https://")) {
                    UpdateInfo(remoteName, remoteCode, apkUrl, notes)
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadApkAtomically(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = apkFileFor(context, info)
            if (isApkCachedAndValid(context, targetFile, info.versionCode)) {
                savePendingApk(context, targetFile.absolutePath, info.versionCode)
                onProgress(100)
                return@runCatching targetFile
            }

            // Clean old cached APKs/partials to save storage
            updatesDir(context).listFiles()?.forEach { old ->
                if (old.name != targetFile.name) old.delete()
            }

            val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
            if (partFile.exists()) partFile.delete()

            val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            try {
                check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode}" }
                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                var lastPct = -1

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                        output.fd.sync()
                    }
                }
            } finally {
                conn.disconnect()
            }

            check(partFile.renameTo(targetFile)) { "Failed to finalize downloaded APK" }
            check(isApkCachedAndValid(context, targetFile, info.versionCode)) {
                targetFile.delete()
                "Downloaded APK verification failed"
            }

            savePendingApk(context, targetFile.absolutePath, info.versionCode)
            withContext(Dispatchers.Main) { onProgress(100) }
            targetFile
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun createUnknownSourcesIntent(context: Context): Intent {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun savePendingApk(context: Context, path: String, versionCode: Int) {
        prefs(context).edit()
            .putString(KEY_PENDING_APK_PATH, path)
            .putInt(KEY_PENDING_VERSION_CODE, versionCode)
            .apply()
    }

    fun clearPendingApk(context: Context) {
        prefs(context).edit()
            .remove(KEY_PENDING_APK_PATH)
            .remove(KEY_PENDING_VERSION_CODE)
            .apply()
    }

    /**
     * Called from MainActivity.onResume() so the installer launches automatically
     * the instant the user grants "Install unknown apps" and presses Back.
     */
    fun tryResumePendingInstall(context: Context): Boolean {
        if (!canRequestPackageInstalls(context)) return false
        val path = prefs(context).getString(KEY_PENDING_APK_PATH, null) ?: return false
        val versionCode = prefs(context).getInt(KEY_PENDING_VERSION_CODE, 0)
        val file = File(path)
        if (!isApkCachedAndValid(context, file, versionCode)) {
            clearPendingApk(context)
            return false
        }
        clearPendingApk(context)
        return launchInstaller(context, file)
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
