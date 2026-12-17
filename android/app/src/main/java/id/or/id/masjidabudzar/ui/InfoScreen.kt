package id.or.id.masjidabudzar.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.or.id.masjidabudzar.ApiParser
import id.or.id.masjidabudzar.BuildConfig
import id.or.id.masjidabudzar.AppBundle
import id.or.id.masjidabudzar.AppUpdateInfo
import id.or.id.masjidabudzar.AppUpdater
import id.or.id.masjidabudzar.CountdownState
import id.or.id.masjidabudzar.DonationInfo
import id.or.id.masjidabudzar.HijriUtil
import id.or.id.masjidabudzar.Kajian
import id.or.id.masjidabudzar.LocalPrayerLocation
import id.or.id.masjidabudzar.LocalPrayerLocator
import id.or.id.masjidabudzar.LocalPrayerTimes
import id.or.id.masjidabudzar.PrayerDay
import id.or.id.masjidabudzar.PrayerEngine
import id.or.id.masjidabudzar.ReminderConfig
import id.or.id.masjidabudzar.TvData
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Layar Informasi Masjid & Pengaturan Aplikasi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InfoScreen(
    bundle: AppBundle,
    onCorrectionChange: (Int) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onAdhanSoundChange: (Boolean) -> Unit,
    onMuadzinChange: (String) -> Unit,
    onRefresh: () -> Unit,
    locating: Boolean,
    locationMessage: String?,
    onLocalModeChange: (Boolean) -> Unit,
    onDetectLocation: () -> Unit,
    onOpenCityPicker: () -> Unit,
    updateInfo: AppUpdateInfo?,
    updateChecking: Boolean,
    updateChecked: Boolean,
    updateLastCheckedAt: Long?,
    updateMessage: String?,
    updateMessageIsError: Boolean,
    updateProgress: Int?,
    updateReady: Boolean,
    onCheckUpdate: () -> Unit,
    onUpdate: () -> Unit,
) {
    val context = LocalContext.current

    Scaffold(
        containerColor = AppColors.Ivory,
        topBar = { ScreenTopBar("Informasi", "Profil masjid & pengaturan") },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .background(AppColors.CanvasGradient)
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            item {
                Spacer(Modifier.height(10.dp))
                // Banner profil masjid: identitas utama dengan nuansa luxury.
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.5f)),
                    shadowElevation = 8.dp,
                ) {
                    Column(Modifier.background(AppColors.HeroGradient).padding(18.dp)) {
                        ScreenEnter {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(17.dp))
                                        .background(Color.White)
                                        .border(
                                            BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.6f)),
                                            RoundedCornerShape(17.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    MosqueLogo(
                                        logoUrl = bundle.primary?.mosque?.logoUrl,
                                        modifier = Modifier.size(34.dp),
                                        fallbackTint = AppColors.GoldSoft,
                                        contentDescription = null,
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = bundle.primary?.mosque?.name
                                            ?: "Masjid Pondok Tahfizh Plus Abu Dzar",
                                        fontSize = 16.5.sp,
                                        fontFamily = FontFamily.Serif,
                                        color = Color(0xFFFCF7EE),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = bundle.primary?.mosque?.address
                                            ?: "Rumpin, Kab. Bogor, Jawa Barat",
                                        fontSize = 12.5.sp,
                                        color = AppColors.WhiteSoft.copy(alpha = 0.78f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = if (bundle.offline) "Mode Offline" else "Terhubung",
                                color = if (bundle.offline) Color(0xFFFFB0A8) else AppColors.Emerald900,
                                background = if (bundle.offline) {
                                    AppColors.Alert.copy(alpha = 0.28f)
                                } else {
                                    AppColors.GoldSoft.copy(alpha = 0.9f)
                                },
                                borderColor = Color.White.copy(alpha = 0.14f),
                            )
                            StatusPill(
                                text = "Versi ${BuildConfig.VERSION_NAME}",
                                color = AppColors.GoldSoft,
                                background = AppColors.Gold.copy(alpha = 0.18f),
                                borderColor = Color.White.copy(alpha = 0.14f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            bundle.donation?.takeIf { it.isActive }?.let { donation ->
                item {
                    DonationCard(donation)
                    Spacer(Modifier.height(14.dp))
                }
            }

            item {
                LocalPrayerCard(
                    bundle = bundle,
                    locating = locating,
                    message = locationMessage,
                    onModeChange = onLocalModeChange,
                    onDetectLocation = onDetectLocation,
                    onOpenCityPicker = onOpenCityPicker,
                )
                Spacer(Modifier.height(14.dp))
            }

            item {
                SectionCard(title = "Pengaturan Aplikasi") {
                    // Koreksi Hijriah
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Filled.DateRange)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Koreksi Tanggal Hijriah",
                                fontSize = 14.5.sp,
                                color = AppColors.Ink,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Penyesuaian rukyat (-1, 0, +1)", fontSize = 12.5.sp, color = AppColors.Muted)
                        }
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.Beige),
                        ) {
                            listOf(-1, 0, 1).forEach { value ->
                                val selected = bundle.hijriCorrection == value
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .background(
                                            if (selected) AppColors.Gold else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onCorrectionChange(value) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (value > 0) "+1" else value.toString(),
                                        fontSize = 13.sp,
                                        color = if (selected) AppColors.Emerald950 else AppColors.Ink,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    GoldRule()
                    Spacer(Modifier.height(12.dp))

                    // Notifikasi Permanen
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Filled.Notifications)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Notifikasi Ongoing",
                                fontSize = 14.5.sp,
                                color = AppColors.Ink,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Countdown shalat di notification bar", fontSize = 12.5.sp, color = AppColors.Muted)
                        }
                        Switch(
                            checked = bundle.notificationsEnabled,
                            onCheckedChange = onNotificationsChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AppColors.Emerald800,
                                uncheckedThumbColor = AppColors.Muted,
                                uncheckedTrackColor = AppColors.Beige,
                            ),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    GoldRule()
                    Spacer(Modifier.height(12.dp))

                    // Audio Adzan
                    val muadzinOptions = listOf(
                        "makkah" to "Makkah",
                        "madinah" to "Madinah",
                        "alaqsa" to "Masjid Al-Aqsa",
                        "turkey" to "Turki",
                        "egypt" to "Mesir",
                        "indonesia" to "Indonesia",
                        "fajr-makkah" to "Fajr Makkah (khusus Shubuh)",
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Filled.Notifications)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Suara Adzan",
                                fontSize = 14.5.sp,
                                color = AppColors.Ink,
                                fontWeight = FontWeight.Bold,
                            )
                            Text("Putar audio adzan saat waktu masuk", fontSize = 12.5.sp, color = AppColors.Muted)
                        }
                        Switch(
                            checked = bundle.adhanSoundEnabled,
                            onCheckedChange = onAdhanSoundChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AppColors.Emerald800,
                                uncheckedThumbColor = AppColors.Muted,
                                uncheckedTrackColor = AppColors.Beige,
                            ),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Pilihan Audio Adzan",
                        fontSize = 12.5.sp,
                        color = AppColors.Muted,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        muadzinOptions.forEach { (id, label) ->
                            val selected = bundle.muadzinId == id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) AppColors.Emerald100 else AppColors.SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) AppColors.Emerald700 else AppColors.BorderSubtle,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMuadzinChange(id) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) AppColors.Emerald800 else AppColors.Ink,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (selected) {
                                        Text(
                                            text = "Dipilih",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AppColors.Emerald700,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    GoldRule()
                    Spacer(Modifier.height(12.dp))

                    // Sinkronisasi Data
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Filled.Refresh)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Sinkronisasi Server",
                                fontSize = 14.5.sp,
                                color = AppColors.Ink,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                when {
                                    bundle.fetchedAt == 0L -> "Belum pernah sinkron"
                                    bundle.offline -> "Offline · data cache lokal"
                                    else -> "Online · ${ApiParser.wallTime(bundle.fetchedAt, bundle.zone())} ${bundle.zoneLabel()}"
                                },
                                fontSize = 12.5.sp,
                                color = if (bundle.offline) AppColors.Alert else AppColors.Emerald700,
                            )
                        }
                        val syncPress = rememberPressSource()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppColors.Emerald100,
                            border = BorderStroke(1.dp, AppColors.GoldLine),
                            modifier = Modifier
                                .pressScale(syncPress)
                                .clickable(
                                    interactionSource = syncPress,
                                    indication = null,
                                ) { onRefresh() },
                        ) {
                            Text(
                                text = "Sinkronkan",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.Emerald800,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(12.dp))
                        GoldRule()
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppColors.SurfaceElevated,
                            border = BorderStroke(0.8.dp, AppColors.BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                                .setData(Uri.parse("package:${context.packageName}")),
                                        )
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                                    .setData(Uri.parse("package:${context.packageName}")),
                                            )
                                        }
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Izin Alarm Presisi",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.Ink,
                                    )
                                    Text(
                                        "Ketuk untuk memastikan waktu adzan tepat detik",
                                        fontSize = 12.sp,
                                        color = AppColors.Muted,
                                    )
                                }
                                Text("➔", fontSize = 14.sp, color = AppColors.Emerald800)
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        Spacer(Modifier.height(10.dp))
                        val power = context.getSystemService(PowerManager::class.java)
                        val ignored = power?.isIgnoringBatteryOptimizations(context.packageName) == true
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppColors.SurfaceElevated,
                            border = BorderStroke(0.8.dp, AppColors.BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                                                .setData(Uri.parse("package:${context.packageName}")),
                                        )
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                                            )
                                        }
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Optimasi Baterai OS",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.Ink,
                                    )
                                    Text(
                                        if (ignored) "Status: Dinonaktifkan (Optimal)" else "Status: Aktif (Ketuk untuk izin latar belakang)",
                                        fontSize = 12.sp,
                                        color = if (ignored) AppColors.Emerald700 else AppColors.Alert,
                                    )
                                }
                                Text("➔", fontSize = 14.sp, color = AppColors.Emerald800)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            item {
                SectionCard(title = "Pembaruan Aplikasi") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Icons.Filled.Refresh)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Versi terpasang ${BuildConfig.VERSION_NAME}",
                                fontSize = 14.5.sp,
                                color = AppColors.Ink,
                                fontWeight = FontWeight.Bold,
                            )
                            val lastCheckedLabel = updateLastCheckedAt?.let {
                                val fmt = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.forLanguageTag("id-ID"))
                                "Terakhir dicek: ${fmt.format(java.util.Date(it))}"
                            }
                            Text(
                                when {
                                    updateChecking -> "Memeriksa pembaruan…"
                                    updateInfo != null -> "Tersedia versi ${updateInfo.versionName} · unduh dalam aplikasi"
                                    !updateChecked -> "Ketuk Cek untuk memeriksa versi terbaru"
                                    else -> "Aplikasi sudah versi terbaru"
                                },
                                fontSize = 12.5.sp,
                                color = if (updateInfo != null) AppColors.GoldDeep else AppColors.Muted,
                            )
                            if (lastCheckedLabel != null && !updateChecking) {
                                Spacer(Modifier.height(2.dp))
                                Text(lastCheckedLabel, fontSize = 11.sp, color = AppColors.Muted)
                            }
                            val notes = updateInfo?.notes?.trim().orEmpty()
                            if (notes.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Yang baru:",
                                    fontSize = 11.5.sp,
                                    color = AppColors.Ink,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    notes,
                                    fontSize = 11.5.sp,
                                    color = AppColors.Muted,
                                )
                            }
                            if (updateInfo != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "APK diunduh di dalam aplikasi tanpa membuka browser, lalu " +
                                        "diperiksa keasliannya sebelum installer Android dibuka.",
                                    fontSize = 11.5.sp,
                                    color = AppColors.Muted,
                                )
                            }
                            if (!updateMessage.isNullOrBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    updateMessage,
                                    fontSize = 11.5.sp,
                                    color = if (updateMessageIsError) {
                                        AppColors.Alert
                                    } else {
                                        AppColors.Emerald700
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        val press = rememberPressSource()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (updateInfo != null) AppColors.Emerald800 else AppColors.Emerald100,
                            border = BorderStroke(1.dp, AppColors.GoldLine),
                            modifier = Modifier
                                .pressScale(press)
                                .clickable(
                                    enabled = !updateChecking,
                                    interactionSource = press,
                                    indication = null,
                                ) {
                                    if (updateInfo != null) onUpdate() else onCheckUpdate()
                                },
                        ) {
                            Text(
                                text = when {
                                    updateInfo != null && updateReady -> "Pasang"
                                    updateInfo != null && updateProgress != null -> "…"
                                    updateInfo != null -> "Unduh"
                                    updateChecking -> "Memeriksa…"
                                    else -> "Cek"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (updateInfo != null) Color.White else AppColors.Emerald800,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // Kartu Versi Aplikasi
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = AppColors.Ivory2,
                    border = BorderStroke(0.8.dp, AppColors.BorderSubtle),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "Masjid Pondok Abu Dzar Mobile",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Ink,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Versi ${BuildConfig.VERSION_NAME} · Modern Islamic Interface",
                            fontSize = 12.sp,
                            color = AppColors.Muted,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun DonationCard(donation: DonationInfo) {
    val context = LocalContext.current
    val accounts = donation.accounts.filter {
        it.bankName.isNotBlank() && it.accountNumber.isNotBlank()
    }
    val hasQr = !donation.qrImageUrl.isNullOrBlank()
    var showQrDialog by remember { mutableStateOf(false) }

    fun copyText(label: String, value: String) {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "$label tersalin", Toast.LENGTH_SHORT).show()
    }

    if (accounts.isNotEmpty() || hasQr) {
        SectionCard(title = donation.title.ifBlank { "Info Donasi" }) {
            donation.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Text(
                    text = notes,
                    fontSize = 12.5.sp,
                    color = AppColors.Muted,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
            }

            accounts.forEachIndexed { index, account ->
                if (index > 0) {
                    GoldRule()
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    text = "${account.bankName} · ${account.accountNumber}",
                    fontSize = 14.sp,
                    color = AppColors.Ink,
                    fontWeight = FontWeight.Bold,
                )
                if (account.accountName.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "a.n. ${account.accountName}",
                        fontSize = 12.sp,
                        color = AppColors.Muted,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallActionButton(text = "Salin Rekening") {
                        copyText("Nomor rekening", account.accountNumber)
                    }
                    if (account.accountName.isNotBlank()) {
                        SmallActionButton(text = "Salin Info") {
                            copyText(
                                "Info donasi",
                                "${account.bankName} ${account.accountNumber} a.n. ${account.accountName}",
                            )
                        }
                    }
                }
            }

            if (hasQr) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showQrDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.GoldLine),
                ) {
                    Column(
                        Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MosqueLogo(
                            logoUrl = donation.qrImageUrl,
                            modifier = Modifier.size(200.dp),
                            fallbackTint = AppColors.Emerald800,
                            contentDescription = "QR donasi masjid",
                            showFallback = false,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Ketuk QR untuk memperbesar",
                            fontSize = 11.5.sp,
                            color = AppColors.Muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (accounts.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SmallActionButton(text = "Bagikan Info Donasi") {
                    val shareText = buildString {
                        appendLine(donation.title.ifBlank { "Donasi Masjid" })
                        donation.notes?.takeIf { it.isNotBlank() }?.let {
                            appendLine(it)
                        }
                        accounts.forEach { account ->
                            appendLine("${account.bankName}: ${account.accountNumber} a.n. ${account.accountName}".trim())
                        }
                    }.trim()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Bagikan info donasi"))
                }
            }
        }
    }

    if (showQrDialog && hasQr) {
        Dialog(onDismissRequest = { showQrDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, AppColors.GoldLine),
            ) {
                Column(
                    Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = donation.title.ifBlank { "QR Donasi" },
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Ink,
                    )
                    Spacer(Modifier.height(14.dp))
                    MosqueLogo(
                        logoUrl = donation.qrImageUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        fallbackTint = AppColors.Emerald800,
                        contentDescription = "QR donasi masjid diperbesar",
                        showFallback = false,
                    )
                    Spacer(Modifier.height(14.dp))
                    SmallActionButton(text = "Tutup", filled = true) {
                        showQrDialog = false
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalPrayerCard(
    bundle: AppBundle,
    locating: Boolean,
    message: String?,
    onModeChange: (Boolean) -> Unit,
    onDetectLocation: () -> Unit,
    onOpenCityPicker: () -> Unit,
) {
    SectionCard(title = "Jadwal Shalat Lokal") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.Filled.Place)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Ikuti Lokasi Saya",
                    fontSize = 14.5.sp,
                    color = AppColors.Ink,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Jadwal & notifikasi ikut lokasi perangkat",
                    fontSize = 12.5.sp,
                    color = AppColors.Muted,
                )
            }
            Switch(
                checked = bundle.localMode,
                onCheckedChange = onModeChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AppColors.Emerald800,
                    uncheckedThumbColor = AppColors.Muted,
                    uncheckedTrackColor = AppColors.Beige,
                ),
            )
        }

        Spacer(Modifier.height(12.dp))
        GoldRule()
        Spacer(Modifier.height(12.dp))

        val location = bundle.localLocation
        Text(
            text = location?.label ?: "Belum ada lokasi lokal dipilih",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (location != null) AppColors.Ink else AppColors.Muted,
        )
        Text(
            text = if (location != null) {
                "${location.coordinatesLabel} · ${LocalPrayerTimes.zoneLabel(location.timeZone)}"
            } else {
                "Gunakan GPS atau pilih kota/kabupaten Indonesia."
            },
            fontSize = 12.5.sp,
            color = AppColors.Muted,
        )

        if (!message.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(message, fontSize = 12.sp, color = AppColors.Emerald700)
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val detectPress = rememberPressSource()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AppColors.Emerald800,
                modifier = Modifier
                    .pressScale(detectPress)
                    .clickable(interactionSource = detectPress, indication = null) {
                        onDetectLocation()
                    },
            ) {
                Text(
                    text = if (locating) "Mendeteksi…" else "Deteksi GPS",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            val pickPress = rememberPressSource()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AppColors.Emerald100,
                border = BorderStroke(1.dp, AppColors.GoldLine),
                modifier = Modifier
                    .pressScale(pickPress)
                    .clickable(interactionSource = pickPress, indication = null) {
                        onOpenCityPicker()
                    },
            ) {
                Text(
                    text = "Pilih Kota",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.Emerald800,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (bundle.localMode) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Data masjid (imam, kajian, donasi) tetap ditampilkan.",
                fontSize = 11.5.sp,
                color = AppColors.Muted,
            )
        }
    }
}

@Composable
internal fun CityPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (LocalPrayerLocation) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val cities = remember(query) {
        val q = query.trim().lowercase(Locale.getDefault())
        LocalPrayerTimes.indonesianCities().filter {
            q.isBlank() || it.label.lowercase(Locale.getDefault()).contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Pilih Kota/Kabupaten", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Cari kota…") },
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(cities) { city ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(city) }
                                .padding(vertical = 10.dp),
                        ) {
                            // Warna mengikuti tema dialog. Jangan pakai AppColors.Ink
                            // karena dialog Material3 memakai surface gelap saat mode
                            // malam, sehingga nama kota jadi tidak terlihat.
                            Text(
                                city.label,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "${city.coordinatesLabel} · ${LocalPrayerTimes.zoneLabel(city.timeZone)}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GoldRule()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}
