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
import java.util.concurrent.TimeUnit

/** Manifest pembaruan yang dikirim server (lihat /api/public/app-update). */
data class AppUpdateInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val notes: String? = null,
)

/**
 * Pemeriksa dan pemasang pembaruan APK tanpa Play Store.
 *
 * Server hanya memberi tahu versi terbaru dan URL APK. Unduhan disimpan di
 * cache aplikasi lalu dibuka lewat package installer Android. Pengguna tetap
 * perlu menyetujui pemasangan karena Android tidak mengizinkan update senyap
 * untuk aplikasi yang dipasang manual.
 */
object AppUpdater {
    private const val UPDATE_DIR = "updates"
    private const val USER_AGENT = "MasjidAbuDzarApp/1.0"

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

    /** True bila aplikasi boleh membuka package installer. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Buka pengaturan "Install unknown apps" untuk aplikasi ini. */
    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /**
     * Unduh APK pembaruan ke cache. Bila file sudah ada, langsung dipakai ulang.
     * [onProgress] bernilai 0..100, atau null saat selesai/tidak diketahui.
     */
    suspend fun download(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Int?) -> Unit = {},
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
            val fileName = "masjid-abu-dzar-${info.versionName}.apk"
            val target = File(dir, fileName)
            dir.listFiles()?.forEach { if (it.absolutePath != target.absolutePath) it.delete() }
            if (target.exists() && target.length() > 0) {
                withContext(Dispatchers.Main) { onProgress(null) }
                return@withContext target
            }

            val url = if (info.apkUrl.startsWith("http")) {
                info.apkUrl
            } else {
                ReminderConfig.APP_URL + info.apkUrl
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val total = body.contentLength()
                val temp = File(dir, "$fileName.part")
                var lastPercent = -1
                temp.outputStream().use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        var written = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0) {
                                val percent = ((written * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    withContext(Dispatchers.Main) { onProgress(percent) }
                                }
                            }
                        }
                    }
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                withContext(Dispatchers.Main) { onProgress(null) }
                target
            }
        }.getOrNull()
    }

    /** Buka package installer untuk APK yang sudah diunduh. */
    fun install(context: Context, file: File): Boolean {
        if (!canInstall(context)) {
            requestInstallPermission(context)
            return false
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
