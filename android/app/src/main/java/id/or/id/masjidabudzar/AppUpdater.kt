package id.or.id.masjidabudzar

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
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

enum class UpdateDownloadStatus { RUNNING, PAUSED, SUCCESS, FAILED }

data class UpdateDownloadState(
    val status: UpdateDownloadStatus,
    val progress: Int? = null,
)

/**
 * Pemeriksa dan pengunduh pembaruan APK tanpa Play Store.
 *
 * Versi 2.7.10 sempat mengunduh lalu membuka package installer langsung dari
 * aplikasi. Pola itu membuat Play Protect menandai aplikasi sebagai "hostile
 * downloader" karena aplikasi non-Play memasang APK sendiri. Mulai versi ini
 * APK diunduh lewat [DownloadManager] sistem: notifikasi unduhan diposting oleh
 * aplikasi Downloads bawaan Android, dan installer dibuka dari notifikasi itu.
 * Aplikasi ini tidak meminta izin REQUEST_INSTALL_PACKAGES sehingga tidak
 * dianggap sebagai pemasang APK.
 */
object AppUpdater {
    private const val USER_AGENT = "MasjidAbuDzarApp/1.0"
    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val FILE_PREFIX = "Masjid-Abu-Dzar-v"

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

    private fun fileName(info: AppUpdateInfo): String {
        val version = info.versionName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "$FILE_PREFIX$version.apk"
    }

    /**
     * Mulai unduhan lewat DownloadManager sistem. Notifikasi progres dan
     * notifikasi "unduhan selesai" diposting oleh aplikasi Downloads Android,
     * jadi paket installer tidak dijalankan oleh aplikasi ini.
     *
     * @return ID unduhan, atau null bila gagal memulai.
     */
    suspend fun enqueueDownload(context: Context, info: AppUpdateInfo): Long? =
        withContext(Dispatchers.IO) {
            val url = downloadUrl(info) ?: return@withContext null
            runCatching {
                val name = fileName(info)
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { dir ->
                    dir.listFiles()?.forEach { file ->
                        if (file.name.startsWith(FILE_PREFIX) && file.name != name) {
                            file.delete()
                        }
                    }
                    File(dir, name).takeIf { it.exists() }?.delete()
                }
                val manager = context.getSystemService(DownloadManager::class.java)
                    ?: return@withContext null
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle("Pembaruan Masjid Abu Dzar ${info.versionName}")
                    .setDescription(
                        "Mengunduh APK pembaruan. Ketuk notifikasi setelah selesai untuk memasang.",
                    )
                    .setMimeType(APK_MIME)
                    .setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                    )
                    .setDestinationInExternalFilesDir(
                        context,
                        Environment.DIRECTORY_DOWNLOADS,
                        name,
                    )
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(false)
                    .addRequestHeader("User-Agent", USER_AGENT)
                manager.enqueue(request)
            }.getOrNull()
        }

    /** Baca progres unduhan dari DownloadManager. */
    suspend fun downloadState(context: Context, id: Long): UpdateDownloadState =
        withContext(Dispatchers.IO) {
            runCatching {
                val manager = context.getSystemService(DownloadManager::class.java)
                    ?: return@withContext UpdateDownloadState(UpdateDownloadStatus.FAILED)
                manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                    if (!cursor.moveToFirst()) {
                        return@withContext UpdateDownloadState(UpdateDownloadStatus.FAILED)
                    }
                    val status = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS),
                    )
                    val downloaded = cursor.getLong(
                        cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR,
                        ),
                    )
                    val total = cursor.getLong(
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
                    )
                    val progress = if (total > 0) {
                        ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                    } else {
                        null
                    }
                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL ->
                            UpdateDownloadState(UpdateDownloadStatus.SUCCESS, 100)
                        DownloadManager.STATUS_FAILED ->
                            UpdateDownloadState(UpdateDownloadStatus.FAILED)
                        DownloadManager.STATUS_PAUSED ->
                            UpdateDownloadState(UpdateDownloadStatus.PAUSED, progress)
                        else ->
                            UpdateDownloadState(UpdateDownloadStatus.RUNNING, progress)
                    }
                }
            }.getOrElse { UpdateDownloadState(UpdateDownloadStatus.FAILED) }
        }

    /**
     * Cari unduhan versi ini yang masih berjalan atau sudah selesai, misalnya
     * setelah aplikasi dibuka ulang. Notifikasi DownloadManager tetap bisa
     * diketuk untuk memasang.
     */
    suspend fun findDownload(context: Context, info: AppUpdateInfo): Long? =
        withContext(Dispatchers.IO) {
            runCatching {
                val manager = context.getSystemService(DownloadManager::class.java)
                    ?: return@withContext null
                val name = fileName(info)
                manager.query(DownloadManager.Query()).use { cursor ->
                    val statusIdx = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
                    val localIdx =
                        cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)
                    val idIdx = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
                    var found: Long? = null
                    while (cursor.moveToNext()) {
                        val status = cursor.getInt(statusIdx)
                        val usable = status == DownloadManager.STATUS_SUCCESSFUL ||
                            status == DownloadManager.STATUS_RUNNING ||
                            status == DownloadManager.STATUS_PAUSED ||
                            status == DownloadManager.STATUS_PENDING
                        if (!usable) continue
                        val local = cursor.getString(localIdx).orEmpty()
                        if (!local.endsWith("/$name")) continue
                        val id = cursor.getLong(idIdx)
                        if (found == null || id > found) found = id
                    }
                    found
                }
            }.getOrNull()
        }

    /**
     * Buka daftar unduhan sistem sebagai cadangan bila notifikasi unduhan tidak
     * terlihat. Ini bukan browser; pemasangan tetap lewat aplikasi Downloads.
     */
    fun openDownloads(context: Context): Boolean {
        val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
