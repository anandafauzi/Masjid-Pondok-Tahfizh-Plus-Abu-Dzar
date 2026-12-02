package id.or.id.masjidabudzar

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Manifest pembaruan yang dikirim server (lihat /api/public/app-update). */
data class AppUpdateInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val sha256: String = "",
    val notes: String? = null,
)

/** Hasil unduhan APK pembaruan. */
data class UpdateDownloadResult(
    val file: File? = null,
    val error: String? = null,
)

/**
 * Pemeriksa, pengunduh, dan pemasang pembaruan APK tanpa Play Store.
 *
 * APK diunduh langsung ke penyimpanan privat aplikasi, diverifikasi
 * SHA-256/nama paket/versi, lalu dibuka lewat package installer Android.
 * Jika file unduhan dihapus, aplikasi akan mengunduhnya lagi (tidak bergantung
 * pada riwayat DownloadManager).
 */
object AppUpdater {
    private const val USER_AGENT = "MasjidAbuDzarApp/1.0"
    private const val UPDATE_DIR = "updates"
    private const val APK_MIME = "application/vnd.android.package-archive"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** Mengembalikan info pembaruan, atau null bila sudah versi terbaru/gagal. */
    suspend fun check(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(ReminderConfig.APP_UPDATE_URL)
                .header("User-Agent", USER_AGENT)
                .header("Cache-Control", "no-cache")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val payload = response.body?.string().orEmpty()
                if (payload.isBlank()) return@withContext null
                val info = Gson().fromJson(payload, AppUpdateInfo::class.java)
                    ?: return@withContext null
                if (info.versionCode <= BuildConfig.VERSION_CODE || info.apkUrl.isBlank()) {
                    null
                } else {
                    info
                }
            }
        }.getOrNull()
    }

    /** URL unduhan APK yang aman (hanya https). */
    fun downloadUrl(info: AppUpdateInfo): String? {
        val raw = info.apkUrl.trim()
        if (raw.isBlank()) return null
        val url = if (raw.startsWith("http://") || raw.startsWith("https://")) {
            raw
        } else {
            ReminderConfig.APP_URL + raw
        }
        return url.takeIf { it.startsWith("https://") }
    }

    private fun updateFile(context: Context, info: AppUpdateInfo): File {
        val dir = File(context.filesDir, UPDATE_DIR).apply { mkdirs() }
        val version = info.versionName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "Masjid-Abu-Dzar-v$version.apk")
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") {
            String.format(Locale.US, "%02x", it)
        }
    }

    private fun normalizedHash(info: AppUpdateInfo): String =
        info.sha256.trim().lowercase(Locale.US)

    /** File APK yang sudah ada dan lolos verifikasi hash (bila hash tersedia). */
    suspend fun existingDownload(context: Context, info: AppUpdateInfo): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = updateFile(context, info)
                if (!file.exists() || file.length() <= 0L) return@withContext null
                val expected = normalizedHash(info)
                if (expected.isNotEmpty() && expected != sha256(file)) {
                    file.delete()
                    return@withContext null
                }
                file
            }.getOrNull()
        }

    /**
     * Unduh APK pembaruan. File lama untuk versi lain dibersihkan. Bila file
     * untuk versi ini sudah ada (mis. unduhan sebelumnya), file dipakai ulang.
     */
    suspend fun download(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int?) -> Unit,
    ): UpdateDownloadResult = withContext(Dispatchers.IO) {
        existingDownload(context, info)?.let { file ->
            onProgress(100)
            return@withContext UpdateDownloadResult(file = file)
        }
        val url = downloadUrl(info)
            ?: return@withContext UpdateDownloadResult(
                error = "URL pembaruan tidak valid.",
            )
        runCatching {
            val target = updateFile(context, info)
            val dir = target.parentFile
                ?: return@withContext UpdateDownloadResult(
                    error = "Penyimpanan pembaruan tidak tersedia.",
                )
            dir.listFiles()?.forEach { file ->
                if (file.name != target.name &&
                    (file.name.endsWith(".apk") || file.name.endsWith(".part"))
                ) {
                    file.delete()
                }
            }
            val temp = File(dir, "${target.name}.part")
            if (temp.exists()) temp.delete()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateDownloadResult(
                        error = "Unduhan gagal (${response.code}). Coba lagi.",
                    )
                }
                val body = response.body
                    ?: return@withContext UpdateDownloadResult(
                        error = "Unduhan kosong. Coba lagi.",
                    )
                val total = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                temp.outputStream().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var written = 0L
                        var lastPercent = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            written += read
                            if (total > 0) {
                                val percent =
                                    ((written * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    withContext(Dispatchers.Main) { onProgress(percent) }
                                }
                            }
                        }
                    }
                }

                val actualHash = digest.digest().joinToString("") {
                    String.format(Locale.US, "%02x", it)
                }
                val expectedHash = normalizedHash(info)
                if (expectedHash.isNotEmpty() && expectedHash != actualHash) {
                    temp.delete()
                    return@withContext UpdateDownloadResult(
                        error = "File unduhan tidak valid (SHA-256 tidak cocok). Coba lagi.",
                    )
                }

                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }

                validateApk(context, target, info)?.let { problem ->
                    target.delete()
                    return@withContext UpdateDownloadResult(error = problem)
                }

                withContext(Dispatchers.Main) { onProgress(100) }
                UpdateDownloadResult(file = target)
            }
        }.getOrElse {
            UpdateDownloadResult(error = "Unduhan gagal. Periksa koneksi lalu coba lagi.")
        }
    }

    /** Pastikan APK yang diunduh benar-benar paket aplikasi ini dengan versi yang diminta. */
    private fun validateApk(context: Context, file: File, info: AppUpdateInfo): String? {
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            ?: return "File APK tidak valid."
        if (archive.packageName != context.packageName) {
            return "Paket APK tidak cocok dengan aplikasi ini."
        }
        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        if (versionCode != info.versionCode.toLong()) {
            return "Versi APK tidak cocok dengan manifest pembaruan."
        }
        return null
    }

    /** True bila aplikasi boleh membuka package installer. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Intent pengaturan "Install unknown apps" untuk aplikasi ini (null bila tidak tersedia). */
    fun installPermissionIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
        return intent.takeIf {
            context.packageManager.resolveActivity(it, 0) != null
        }
    }

    /** Buka pengaturan "Install unknown apps" untuk aplikasi ini. */
    fun requestInstallPermission(context: Context): Boolean {
        val intent = installPermissionIntent(context) ?: return false
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    /** Buka package installer untuk APK yang sudah diverifikasi. */
    fun install(context: Context, file: File): Boolean {
        if (!canInstall(context)) {
            requestInstallPermission(context)
            return false
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
