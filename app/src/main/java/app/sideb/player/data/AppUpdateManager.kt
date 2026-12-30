package app.sideb.player.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

data class InstalledAppVersion(
    val versionCode: Long,
    val versionName: String
)

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val sha256: String?,
    val sizeBytes: Long
)

sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult
    data object UpToDate : AppUpdateCheckResult
    data object NotPublishedYet : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
}

sealed interface AppUpdateDownloadResult {
    data class Success(val apkFile: File) : AppUpdateDownloadResult
    data class Error(val message: String) : AppUpdateDownloadResult
}

class AppUpdateManager(
    private val appContext: Context
) {
    private val client: OkHttpClient by lazy {
        SideBNetwork.client.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun getInstalledVersion(): InstalledAppVersion {
        return runCatching {
            val info = getPackageInfoCompat(appContext.packageName)
            InstalledAppVersion(
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                versionName = info.versionName.orEmpty().ifBlank { "1.0.0" }
            )
        }.getOrDefault(
            InstalledAppVersion(
                versionCode = 1L,
                versionName = "1.0.0"
            )
        )
    }

    fun canRequestPackageInstalls(): Boolean {
        return runCatching {
            appContext.packageManager.canRequestPackageInstalls()
        }.getOrDefault(false)
    }

    fun openInstallPermissionSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun getCachedApkIfValid(info: AppUpdateInfo): File? {
        val file = getApkFileForVersion(info.versionCode)
        if (!file.exists() || file.length() <= 0L) return null
        if (!isValidApkFile(file, info.sha256)) {
            runCatching { file.delete() }
            return null
        }
        return file
    }

    suspend fun cleanupOldUpdates() = withContext(Dispatchers.IO) {
        val dir = getUpdatesDir()
        if (!dir.exists()) return@withContext
        val installedCode = getInstalledVersion().versionCode
        val files = dir.listFiles() ?: return@withContext
        for (file in files) {
            if (file.name.endsWith(".part")) {
                runCatching { file.delete() }
                continue
            }
            val codeMatch = APK_VERSION_REGEX.find(file.name)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (codeMatch == null || codeMatch <= installedCode) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun checkForUpdate(): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(UPDATE_MANIFEST_URL)
            .header("User-Agent", HitmosRepository.USER_AGENT)
            .header("Accept", "application/json,*/*;q=0.5")
            .header("Cache-Control", "no-cache")
            .header("Pragma", "no-cache")
            .build()

        try {
            executeWithDohFallback(request).use { response ->
                if (response.code == 404) {
                    return@withContext AppUpdateCheckResult.NotPublishedYet
                }
                if (!response.isSuccessful) {
                    return@withContext AppUpdateCheckResult.Error(
                        "Сервер обновлений вернул ошибку HTTP ${response.code}"
                    )
                }

                val body = response.body?.string().orEmpty()
                val updateInfo = parseUpdateManifest(body)
                    ?: return@withContext AppUpdateCheckResult.Error(
                        "Не удалось прочитать информацию об обновлении"
                    )

                val current = getInstalledVersion()
                if (updateInfo.versionCode > current.versionCode) {
                    AppUpdateCheckResult.UpdateAvailable(updateInfo)
                } else {
                    AppUpdateCheckResult.UpToDate
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            AppUpdateCheckResult.Error("Нет подключения к интернету")
        } catch (_: SocketTimeoutException) {
            AppUpdateCheckResult.Error("Превышено время ожидания проверки обновлений")
        } catch (_: IOException) {
            AppUpdateCheckResult.Error("Ошибка сети при проверке обновлений")
        } catch (_: Exception) {
            AppUpdateCheckResult.Error("Не удалось проверить обновления")
        }
    }

    suspend fun downloadUpdateApk(
        info: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): AppUpdateDownloadResult = withContext(Dispatchers.IO) {
        if (!isAllowedApkUrl(info.apkUrl)) {
            return@withContext AppUpdateDownloadResult.Error("Недопустимая ссылка на обновление")
        }

        val updatesDir = getUpdatesDir()
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            return@withContext AppUpdateDownloadResult.Error("Не удалось создать папку для загрузки")
        }

        val targetFile = getApkFileForVersion(info.versionCode)
        if (targetFile.exists() && isValidApkFile(targetFile, info.sha256)) {
            onProgress(1f)
            return@withContext AppUpdateDownloadResult.Success(targetFile)
        }

        // Очищаем старые скачанные APK и временные файлы перед новой загрузкой
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != targetFile.name) {
                runCatching { file.delete() }
            }
        }

        val tempFile = File(updatesDir, "${targetFile.name}.part")
        if (tempFile.exists()) {
            runCatching { tempFile.delete() }
        }

        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", HitmosRepository.USER_AGENT)
            .header("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*;q=0.5")
            .header("Accept-Encoding", "identity")
            .build()

        var succeeded = false
        try {
            executeWithDohFallback(request).use { response ->
                if (!response.isSuccessful) {
                    return@withContext AppUpdateDownloadResult.Error(
                        "Ошибка загрузки обновления (HTTP ${response.code})"
                    )
                }
                val body = response.body
                    ?: return@withContext AppUpdateDownloadResult.Error("Пустой ответ сервера")

                val contentType = body.contentType()?.toString().orEmpty().lowercase(Locale.ROOT)
                if (contentType.contains("text/html")) {
                    return@withContext AppUpdateDownloadResult.Error("Сервер вернул страницу вместо файла APK")
                }

                val expectedTotal = body.contentLength().takeIf { it > 0L } ?: info.sizeBytes
                val buffer = ByteArray(16 * 1024)
                var downloadedBytes = 0L
                var lastEmitMs = 0L

                FileOutputStream(tempFile).use { output ->
                    body.byteStream().use { input ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = SystemClock.elapsedRealtime()
                            if (now - lastEmitMs >= PROGRESS_EMIT_INTERVAL_MS) {
                                lastEmitMs = now
                                val progress = if (expectedTotal > 0L) {
                                    (downloadedBytes.toFloat() / expectedTotal.toFloat()).coerceIn(0f, 0.99f)
                                } else {
                                    -1f
                                }
                                onProgress(progress)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloadedBytes <= 0L) {
                    return@withContext AppUpdateDownloadResult.Error("Скачан пустой файл обновления")
                }

                if (!isValidApkFile(tempFile, info.sha256)) {
                    return@withContext AppUpdateDownloadResult.Error(
                        "Файл обновления повреждён или не прошёл проверку"
                    )
                }

                if (targetFile.exists()) {
                    runCatching { targetFile.delete() }
                }
                if (!tempFile.renameTo(targetFile)) {
                    return@withContext AppUpdateDownloadResult.Error("Не удалось сохранить файл обновления")
                }

                succeeded = true
                onProgress(1f)
                AppUpdateDownloadResult.Success(targetFile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            AppUpdateDownloadResult.Error("Таймаут загрузки обновления")
        } catch (_: UnknownHostException) {
            AppUpdateDownloadResult.Error("Нет подключения к интернету")
        } catch (_: IOException) {
            AppUpdateDownloadResult.Error("Ошибка сети или записи файла")
        } catch (_: Exception) {
            AppUpdateDownloadResult.Error("Не удалось загрузить обновление")
        } finally {
            if (!succeeded) {
                runCatching { tempFile.delete() }
            }
        }
    }

    internal fun parseUpdateManifest(rawJson: String): AppUpdateInfo? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val obj = JSONObject(rawJson)
            val versionCode = obj.optLong("versionCode", 0L)
            val versionName = obj.optString("versionName").trim()
            val apkUrl = obj.optString("apkUrl").trim()
            if (versionCode <= 0L || versionName.isEmpty() || !isAllowedApkUrl(apkUrl)) {
                return null
            }
            val notes = obj.optString("notes").trim()
            val rawSha = obj.optString("sha256").trim().lowercase(Locale.ROOT)
            val sha256 = rawSha.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
            val sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L)

            AppUpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                notes = notes,
                apkUrl = apkUrl,
                sha256 = sha256,
                sizeBytes = sizeBytes
            )
        }.getOrNull()
    }

    private fun isValidApkFile(file: File, expectedSha256: String?): Boolean {
        if (!file.exists() || file.length() < 4L) return false

        val hasZipMagic = runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
        if (!hasZipMagic) return false

        if (!expectedSha256.isNullOrBlank()) {
            val actualSha = computeSha256(file) ?: return false
            if (!actualSha.equals(expectedSha256, ignoreCase = true)) {
                return false
            }
        }

        val archiveInfo = runCatching { getArchiveInfoCompat(file.absolutePath) }.getOrNull()
        if (archiveInfo != null && archiveInfo.packageName != appContext.packageName) {
            return false
        }

        return true
    }

    private fun computeSha256(file: File): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val bytes = digest.digest()
            buildString(bytes.size * 2) {
                for (b in bytes) {
                    val v = b.toInt() and 0xFF
                    append(HEX_CHARS[v ushr 4])
                    append(HEX_CHARS[v and 0x0F])
                }
            }
        }.getOrNull()
    }

    private fun getPackageInfoCompat(packageName: String): PackageInfo {
        val pm = appContext.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
    }

    private fun getArchiveInfoCompat(archivePath: String): PackageInfo? {
        val pm = appContext.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(archivePath, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(archivePath, 0)
        }
    }

    private suspend fun executeWithDohFallback(request: Request): Response {
        var activeCall: Call? = null
        try {
            currentCoroutineContext().ensureActive()
            val firstCall = client.newCall(request)
            activeCall = firstCall
            return firstCall.execute()
        } catch (e: CancellationException) {
            activeCall?.cancel()
            throw e
        } catch (firstError: IOException) {
            val shouldTryDoh = firstError is SocketTimeoutException ||
                firstError is UnknownHostException ||
                firstError is ConnectException ||
                firstError is SSLException
            if (!shouldTryDoh) throw firstError

            currentCoroutineContext().ensureActive()
            if (!SideBNetwork.tryRefreshDohForHost(request.url.host)) {
                throw firstError
            }

            currentCoroutineContext().ensureActive()
            val retryCall = client.newCall(request)
            activeCall = retryCall
            return try {
                retryCall.execute()
            } catch (e: CancellationException) {
                retryCall.cancel()
                throw e
            }
        }
    }

    private fun getUpdatesDir(): File = File(appContext.cacheDir, UPDATES_DIR_NAME)

    private fun getApkFileForVersion(versionCode: Long): File =
        File(getUpdatesDir(), "sideb-update-$versionCode.apk")

    private fun isAllowedApkUrl(url: String): Boolean {
        return url.startsWith(ALLOWED_RELEASE_DOWNLOAD_PREFIX, ignoreCase = true) ||
            url.startsWith(ALLOWED_LATEST_DOWNLOAD_PREFIX, ignoreCase = true)
    }

    companion object {
        private const val UPDATE_MANIFEST_URL =
            "https://github.com/ckuznecov/side-b/releases/latest/download/update.json"
        private const val ALLOWED_RELEASE_DOWNLOAD_PREFIX =
            "https://github.com/ckuznecov/side-b/releases/download/"
        private const val ALLOWED_LATEST_DOWNLOAD_PREFIX =
            "https://github.com/ckuznecov/side-b/releases/latest/download/"
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val PROGRESS_EMIT_INTERVAL_MS = 70L
        private const val HEX_CHARS = "0123456789abcdef"
        private val APK_VERSION_REGEX = Regex("^sideb-update-(\\d+)\\.apk$")
    }
}
