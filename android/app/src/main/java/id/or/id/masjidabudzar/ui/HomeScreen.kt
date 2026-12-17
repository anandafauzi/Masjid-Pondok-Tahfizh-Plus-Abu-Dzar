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
import id.or.id.masjidabudzar.RamadhanUtil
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

@Composable
internal fun HomeScreen(
    bundle: AppBundle,
    stateHolder: State<CountdownState?>,
    onRefresh: () -> Unit,
    updateInfo: AppUpdateInfo?,
    updateMessage: String?,
    updateMessageIsError: Boolean,
    updateProgress: Int?,
    updateReady: Boolean,
    onUpdate: () -> Unit,
) {
    val state by stateHolder
    val primary = bundle.primary
    val now = bundle.now()
    Scaffold(
        containerColor = AppColors.Ivory,
        topBar = {
            ScreenTopBar(
                title = bundle.primary?.mosque?.name?.takeIf { it.isNotBlank() }
                    ?: "Masjid Pondok Tahfizh Plus Abu Dzar",
                subtitle = when {
                    bundle.localMode -> "Jadwal lokal · ${bundle.localLocation?.label.orEmpty()} (${bundle.zoneLabel()})"
                    bundle.offline -> "Mode Offline · Data tersimpan"
                    else -> "Rumpin, Kab. Bogor · Waktu Indonesia Barat"
                },
                onRefresh = onRefresh,
                titleTextSize = 16,
                subtitleTextSize = 12,
                logoUrl = primary?.mosque?.logoUrl,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.CanvasGradient)
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                ScreenEnter {
                    HeroCard(bundle = bundle, state = state, now = now)
                }
                Spacer(Modifier.height(14.dp))
            }
            updateInfo?.let { info ->
                item {
                    UpdateAvailableCard(
                        info = info,
                        message = updateMessage,
                        messageIsError = updateMessageIsError,
                        progress = updateProgress,
                        ready = updateReady,
                        onUpdate = onUpdate,
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
            item {
                PrayerStrip(data = primary, activeLabel = state?.prayerLabel)
                Spacer(Modifier.height(14.dp))
            }
            if (!bundle.localMode) {
                item {
                    SectionCard(
                        title = "Petugas Shalat ${state?.prayerLabel ?: "Hari Ini"}",
                        titleTextSize = 12,
                        titleColor = AppColors.Emerald800,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DutyCard(label = "Imam", name = state?.imamName.orEmpty())
                            DutyCard(label = "Muadzin", name = state?.muadzinName.orEmpty(), gold = true)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            // Server mengisi isRamadhan/tarawihToday pada bulan Ramadhan, termasuk
            // malam sebelum 1 Ramadhan. Tampilkan kartu Ramadhan saat data tersedia.
            val tarawihToday = primary?.tarawihToday
            val isRamadhanMode = primary?.isRamadhan == true || tarawihToday != null
            val imsakTime = primary?.prayerTimes?.imsak?.takeIf { it.isNotBlank() }
            val maghribTime = primary?.prayerTimes?.maghrib?.takeIf { it.isNotBlank() }
            if (isRamadhanMode) {
                item {
                    SectionCard(
                        title = "Mode Ramadhan",
                        titleTextSize = 12,
                        titleColor = AppColors.Emerald800,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.42f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.background(AppColors.DutyGoldGradient)) {
                                Box(
                                    Modifier
                                        .width(4.dp)
                                        .heightIn(min = 58.dp)
                                        .background(AppColors.GoldGradient),
                                )
                                Column(Modifier.padding(14.dp).fillMaxWidth()) {
                                    StatusPill(
                                        text = "Ramadhan · ${ApiParser.gregorian(now, bundle.zone()).substringBefore(",")}",
                                        color = AppColors.GoldDeep,
                                        background = Color.White.copy(alpha = 0.58f),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (imsakTime != null) {
                                            RamadhanTimeChip(
                                                label = "Imsak",
                                                time = imsakTime,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (maghribTime != null) {
                                            RamadhanTimeChip(
                                                label = "Berbuka",
                                                time = maghribTime,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    if (tarawihToday != null) {
                                        Spacer(Modifier.height(12.dp))
                                        GoldRule()
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "Imam Tarawih Malam Ini",
                                            fontSize = 11.5.sp,
                                            color = AppColors.Muted,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = tarawihImamLabel(
                                                tarawihToday.imamName,
                                                tarawihToday.imamName2,
                                            ),
                                            fontSize = 17.sp,
                                            fontFamily = FontFamily.Serif,
                                            color = AppColors.Ink,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (!tarawihToday.notes.isNullOrBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = tarawihToday.notes,
                                                fontSize = 13.sp,
                                                color = AppColors.Muted,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            item {
                val khatibName = primary?.khutbah?.khatibName
                    ?: primary?.jumat?.khatibName?.takeIf { it.isNotBlank() }
                    ?: primary?.khatibUpcoming?.firstOrNull()?.khatibName
                    ?: "-"
                val khatibTopic = primary?.khutbah?.sermonTopic
                    ?: primary?.jumat?.sermonTopic
                    ?: primary?.khatibUpcoming?.firstOrNull()?.sermonTopic
                val fridayDate = primary?.jumat?.fridayDate.orEmpty()
                val khatibDate = if (fridayDate.isBlank()) {
                    "Jumat mendatang"
                } else {
                    ApiParser.shortDate(ApiParser.instant("${fridayDate}T00:00:00Z") ?: now)
                }
                SectionCard(
                    title = "Khatib Shalat Jumat",
                    titleTextSize = 12,
                    titleColor = AppColors.Emerald800,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.background(AppColors.DutyGoldGradient)) {
                            Box(
                                Modifier
                                    .width(4.dp)
                                    .height(58.dp)
                                    .background(AppColors.GoldGradient),
                            )
                            Column(Modifier.padding(14.dp).fillMaxWidth()) {
                                StatusPill(
                                    text = "Khatib · $khatibDate",
                                    color = AppColors.GoldDeep,
                                    background = Color.White.copy(alpha = 0.58f),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = khatibName.ifBlank { "-" },
                                    fontSize = 18.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = AppColors.Ink,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!khatibTopic.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "“$khatibTopic”",
                                        fontSize = 13.sp,
                                        color = AppColors.Muted,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                val kajian = kajianWeekItems(primary?.kajian.orEmpty(), now)
                SectionCard(
                    title = "Agenda Kajian Pekan Ini",
                    titleTextSize = 12,
                    titleColor = AppColors.Emerald800,
                ) {
                    if (kajian.isEmpty()) {
                        EmptyState("Belum ada agenda kajian terjadwal.")
                    } else {
                        kajian.forEachIndexed { index, item ->
                            if (index > 0) {
                                Spacer(Modifier.height(10.dp))
                                GoldRule()
                                Spacer(Modifier.height(10.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .width(4.dp)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(AppColors.GoldGradient),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    val schedule = kajianScheduleLabel(item.startDateTime, now)
                                    StatusPill(text = schedule)
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        text = item.title,
                                        fontSize = 15.5.sp,
                                        color = AppColors.Ink,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    val speaker = item.speakerName.trim()
                                    val speakerLabel = if (
                                        speaker.isEmpty() ||
                                        speaker.equals("libur", ignoreCase = true)
                                    ) {
                                        "Pemateri belum dijadwalkan"
                                    } else {
                                        speaker
                                    }
                                    Text(
                                        text = listOf(speakerLabel, item.location)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        fontSize = 13.sp,
                                        color = AppColors.Muted,
                                    )
                                    val topic = item.bookOrTopic?.trim().orEmpty()
                                    if (topic.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = topic,
                                            fontSize = 12.5.sp,
                                            color = AppColors.Muted,
                                        )
                                    }
                                    if (item.kajianType == "LIBUR") {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "Kajian diliburkan",
                                            fontSize = 12.sp,
                                            color = AppColors.GoldDeep,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun UpdateAvailableCard(
    info: AppUpdateInfo,
    message: String?,
    messageIsError: Boolean,
    progress: Int?,
    ready: Boolean,
    onUpdate: () -> Unit,
) {
    val press = rememberPressSource()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = AppColors.GoldLight,
        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.5f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBubble(Icons.Filled.Refresh)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Pembaruan tersedia",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Ink,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Versi ${info.versionName} · terpasang ${BuildConfig.VERSION_NAME}",
                    fontSize = 12.sp,
                    color = AppColors.Muted,
                )
                if (!info.notes.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Yang baru:",
                        fontSize = 11.5.sp,
                        color = AppColors.Ink,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        info.notes,
                        fontSize = 11.5.sp,
                        color = AppColors.Muted,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "APK diunduh di dalam aplikasi, lalu installer Android langsung terbuka.",
                    fontSize = 11.5.sp,
                    color = AppColors.Muted,
                )
                if (!message.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        message,
                        fontSize = 11.5.sp,
                        color = if (messageIsError) AppColors.Alert else AppColors.Emerald700,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AppColors.Emerald800,
                modifier = Modifier
                    .pressScale(press)
                    .clickable(
                        interactionSource = press,
                        indication = null,
                    ) { onUpdate() },
            ) {
                Text(
                    text = when {
                        ready -> "Pasang"
                        progress != null -> "…"
                        else -> "Unduh"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Hero Card Mewah dengan Gradasi Zamrud Gelap, Aksen Emas, dan Timer Berpendar.
 */
@Composable
internal fun HeroCard(bundle: AppBundle, state: CountdownState?, now: Long) {
    val hijri = state?.hijri ?: HijriUtil.format(now, bundle.hijriCorrection)
    val ramadhanLabel = RamadhanUtil.label(
        RamadhanUtil.countdown(now, bundle.hijriCorrection, bundle.zone())
    )
    val mosqueName = bundle.primary?.mosque?.name?.takeIf { it.isNotBlank() }
        ?: "Masjid Pondok Tahfizh Plus Abu Dzar"
    val urgent = state?.isUrgent == true

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(26.dp),
                spotColor = AppColors.Emerald950,
            ),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.45f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(AppColors.HeroGradient)
                .padding(20.dp),
        ) {
            // Dekorasi halus: bukan gambar, hanya layer ringan untuk kedalaman.
            Box(
                Modifier
                    .size(168.dp)
                    .offset(x = 138.dp, y = (-58).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.055f)),
            )
            Box(
                Modifier
                    .size(120.dp)
                    .offset(x = (-48).dp, y = 150.dp)
                    .clip(CircleShape)
                    .background(AppColors.Gold.copy(alpha = 0.07f)),
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AppColors.Gold.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Place,
                            contentDescription = null,
                            tint = AppColors.GoldSoft,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (bundle.localMode) {
                            bundle.localLocation?.label.orEmpty().uppercase(Locale.ROOT)
                        } else {
                            mosqueName.uppercase(Locale.ROOT)
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.GoldSoft,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (bundle.offline) "OFFLINE" else "ONLINE",
                        color = if (bundle.offline) Color(0xFFFFB0A8) else AppColors.GoldSoft,
                        background = if (bundle.offline) {
                            AppColors.Alert.copy(alpha = 0.22f)
                        } else {
                            AppColors.Gold.copy(alpha = 0.18f)
                        },
                        borderColor = Color.White.copy(alpha = 0.14f),
                    )
                }

                Spacer(Modifier.height(16.dp))

                EyebrowText(
                    text = "TANGGAL HIJRI",
                    color = AppColors.GoldSoft.copy(alpha = 0.78f),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = hijri,
                    fontSize = 25.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFFCF7EE),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ApiParser.gregorian(now, bundle.zone()),
                    fontSize = 13.sp,
                    color = AppColors.WhiteSoft.copy(alpha = 0.82f),
                )
                if (ramadhanLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = ramadhanLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.GoldSoft,
                    )
                }
                if (bundle.localMode) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Jadwal lokal · ${bundle.zoneLabel()}",
                        fontSize = 12.sp,
                        color = AppColors.GoldSoft.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium,
                    )
                }

                Spacer(Modifier.height(20.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (urgent) Color(0xFFFF8A7F) else AppColors.Gold),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = state?.title?.uppercase(Locale.ROOT) ?: "MENUNGGU JADWAL SHALAT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (urgent) Color(0xFFFFADA5) else AppColors.GoldSoft,
                        letterSpacing = 0.9.sp,
                    )
                }

                Spacer(Modifier.height(2.dp))

                Text(
                    text = state?.countdown ?: "--:--:--",
                    fontSize = 46.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (urgent) Color(0xFFFF8A7F) else Color(0xFFFFF9EC),
                    letterSpacing = 1.sp,
                )

                Spacer(Modifier.height(16.dp))
                SoftGoldDivider()
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeroPill(
                        label = "WAKTU ADZAN",
                        value = state?.adhanTime ?: "--:--",
                    )
                    HeroPill(
                        label = "WAKTU IQAMAH",
                        value = state?.iqamahTime ?: "--:--",
                    )
                }
            }
        }
    }
}

@Composable
internal fun RowScope.HeroPill(label: String, value: String) {
    Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(15.dp),
        color = AppColors.GlassWhite,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = AppColors.WhiteSoft.copy(alpha = 0.72f),
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 16.sp,
                color = Color(0xFFF9F4EB),
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
internal fun RamadhanTimeChip(label: String, time: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.52f),
        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.28f)),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = AppColors.Muted,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = time,
                fontSize = 20.sp,
                fontFamily = FontFamily.Serif,
                color = AppColors.Ink,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun RowScope.DutyCard(label: String, name: String, gold: Boolean = false) {
    val press = rememberPressSource()
    Surface(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .pressScale(press)
            .clickable(
                interactionSource = press,
                indication = null,
            ) { },
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (gold) AppColors.Gold.copy(alpha = 0.45f) else AppColors.Emerald100,
        ),
    ) {
        Box(
            Modifier
                .background(if (gold) AppColors.DutyGoldGradient else AppColors.DutyEmeraldGradient)
                .padding(12.dp),
        ) {
            Column {
                StatusPill(
                    text = label,
                    color = if (gold) AppColors.GoldDeep else AppColors.Emerald700,
                    background = if (gold) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.62f),
                    borderColor = if (gold) AppColors.GoldSoft else AppColors.Emerald100,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = name.ifBlank { "-" },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Strip Jadwal Shalat 5 Waktu di Beranda dengan Highlight Emas untuk Waktu Aktif.
 */
@Composable
internal fun PrayerStrip(data: TvData?, activeLabel: String?) {
    val events = data?.iqamahEvents.orEmpty().sortedBy { it.adhanTime }
    val items = if (events.isNotEmpty()) {
        events.map { it.label to it.adhanTime }
    } else {
        val times = data?.prayerTimes
        listOf(
            "Shubuh" to (times?.fajr ?: "--:--"),
            "Dzuhur" to (times?.dhuhr ?: "--:--"),
            "Ashar" to (times?.asr ?: "--:--"),
            "Maghrib" to (times?.maghrib ?: "--:--"),
            "Isya" to (times?.isha ?: "--:--"),
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (label, time) ->
            // Data TvData lama masih memakai "Subuh/Zuhur"; cocokkan slotnya.
            val active = activeLabel?.let { PrayerEngine.samePrayer(it, label) } == true
            val scale by animateFloatAsState(
                targetValue = if (active) 1.035f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "prayerTileScale",
            )
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = if (active) 8.dp else 2.dp,
                        shape = RoundedCornerShape(16.dp),
                        spotColor = AppColors.SoftShadow,
                    ),
                shape = RoundedCornerShape(16.dp),
                color = if (active) AppColors.Emerald800 else AppColors.Ivory2,
                border = BorderStroke(
                    width = if (active) 1.4.dp else 0.8.dp,
                    color = if (active) AppColors.Gold else AppColors.GoldLine,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (active) {
                        Box(
                            Modifier
                                .size(width = 22.dp, height = 2.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(AppColors.Gold),
                        )
                        Spacer(Modifier.height(5.dp))
                    }
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color(0xFFFCF6EA) else AppColors.Muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = time,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) AppColors.GoldSoft else AppColors.Ink,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}
