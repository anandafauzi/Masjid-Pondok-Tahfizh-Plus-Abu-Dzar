package id.or.id.masjidabudzar

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Manifest pembaruan yang dikirim server (lihat /api/public/app-update). */
data class AppUpdateInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val apkUrl: String = "",
    val notes: String? = null,
)

/**
 * Pemeriksa pembaruan APK tanpa Play Store.
 *
 * Aplikasi hanya mengecek versi terbaru, lalu membuka tautan unduhan di
 * browser. APK sengaja tidak lagi diunduh dan dipasang dari dalam aplikasi:
 * Play Protect menandai aplikasi non-Play yang mengunduh + memasang APK
 * sebagai "hostile downloader" sehingga muncul peringatan aplikasi berbahaya.
 * Dengan browser sebagai pemasang, Play Protect tidak lagi mencurigai aplikasi
 * ini dan pengguna tetap memasang pembaruan dari sumber resmi (GitHub Release).
 */
object AppUpdater {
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

    /**
     * Buka tautan APK di browser. Browser yang mengunduh dan memasang APK,
     * bukan aplikasi ini, sehingga Play Protect tidak memblokir aplikasi.
     */
    fun openDownload(context: Context, info: AppUpdateInfo): Boolean {
        val url = downloadUrl(info) ?: return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
