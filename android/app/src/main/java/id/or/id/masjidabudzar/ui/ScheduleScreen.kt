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
 * Layar Jadwal Shalat dengan Tab Geser Mulus (AnimatedContent Slide).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleScreen(
    bundle: AppBundle,
    stateHolder: State<CountdownState?>,
    onRefresh: () -> Unit,
) {
    val state by stateHolder
    var tab by remember { mutableIntStateOf(0) }
    val data = bundle.primary
    val now = bundle.now()
    val tabLabels = listOf("Hari Ini", "7 Hari", "Iqamah")

    Scaffold(
        containerColor = AppColors.Ivory,
        topBar = {
            ScreenTopBar(
                title = "Jadwal Shalat",
                subtitle = if (bundle.localMode) {
                    "${ApiParser.gregorian(now, bundle.zone())} · ${bundle.zoneLabel()}"
                } else {
                    ApiParser.gregorian(now, bundle.zone())
                },
                onRefresh = onRefresh,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .background(AppColors.CanvasGradient)
                .padding(padding),
        ) {
            Spacer(Modifier.height(10.dp))
            SlidingSegmentedControl(
                items = tabLabels,
                selectedIndex = tab,
                onSelect = { tab = it },
            )
            Spacer(Modifier.height(14.dp))

            AnimatedContent(
                modifier = Modifier.fillMaxSize(),
                targetState = tab,
                transitionSpec = {
                    if (targetState > initialState) {
                        slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ) { it } + fadeIn() togetherWith
                            slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            ) { -it } + fadeOut()
                    } else {
                        slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ) { -it } + fadeIn() togetherWith
                            slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            ) { it } + fadeOut()
                    }
                },
                label = "scheduleTabContent",
            ) { currentTab ->
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) {
                    when (currentTab) {
                        0 -> {
                            val events = data?.iqamahEvents.orEmpty().sortedBy { it.adhanTime }
                            val imsak = data?.prayerTimes?.imsak?.takeIf { it.isNotBlank() }
                            val showRamadhanImsak =
                                imsak != null && (data?.isRamadhan == true || data?.tarawihToday != null)
                            if (events.isEmpty() && !showRamadhanImsak) {
                                item { EmptyState("Jadwal hari ini belum tersedia.") }
                            } else {
                                if (showRamadhanImsak) {
                                    item {
                                        ImsakScheduleRow(imsak = imsak!!)
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }
                                items(events.size) { index ->
                                    val event = events[index]
                                    ScheduleRow(
                                        label = event.label,
                                        adhan = event.adhanTime,
                                        iqamah = event.iqamahTime,
                                        active = state?.prayerLabel?.contains(
                                            event.label,
                                            ignoreCase = true,
                                        ) == true,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                            item {
                                Spacer(Modifier.height(10.dp))
                                DataStatus(bundle)
                            }
                        }

                        1 -> {
                            val apiWeek = data?.prayerTimesWeek.orEmpty()
                            val week = apiWeek.ifEmpty {
                                val base = data?.prayerTimes
                                if (base == null) {
                                    emptyList()
                                } else {
                                    (0..6).map { index ->
                                        val dateMillis = now + index * 86_400_000L
                                        PrayerDay(
                                            date = ApiParser.ymd(dateMillis),
                                            fajr = base.fajr,
                                            dhuhr = base.dhuhr,
                                            asr = base.asr,
                                            maghrib = base.maghrib,
                                            isha = base.isha,
                                        )
                                    }
                                }
                            }
                            if (week.isEmpty()) {
                                item { EmptyState("Jadwal 7 hari belum tersedia.") }
                            } else {
                                items(week.size) { index ->
                                    val day = week[index]
                                    val dateMillis = ApiParser.atWallTime(day.date, "00:00", bundle.zone())
                                        ?: (now + index * 86_400_000L)
                                    val dayTitle = if (index == 0) {
                                        "Hari Ini · ${ApiParser.shortDate(dateMillis, bundle.zone())}"
                                    } else {
                                        ApiParser.shortDate(dateMillis, bundle.zone())
                                    }
                                    FlatSectionCard(title = dayTitle) {
                                        if (day.imsak.isNotBlank() && (data?.isRamadhan == true || data?.tarawihToday != null || data?.tarawihMonth.orEmpty().isNotEmpty())) {
                                            Text(
                                                text = "Imsak ${day.imsak}",
                                                fontSize = 12.sp,
                                                color = AppColors.GoldDeep,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        val prayers = listOf(
                                            "Shubuh" to day.fajr,
                                            "Dzuhur" to day.dhuhr,
                                            "Ashar" to day.asr,
                                            "Maghrib" to day.maghrib,
                                            "Isya" to day.isha,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            prayers.forEach { (label, time) ->
                                                Column(
                                                    Modifier.weight(1f),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                ) {
                                                    Text(
                                                        label,
                                                        fontSize = 11.5.sp,
                                                        color = AppColors.Muted,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Spacer(Modifier.height(3.dp))
                                                    Text(
                                                        time.ifBlank { "--:--" },
                                                        fontSize = 13.5.sp,
                                                        color = AppColors.Ink,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }

                        2 -> {
                            val events = data?.iqamahEvents.orEmpty().sortedBy { it.iqamahTime }
                            if (events.isEmpty()) {
                                item { EmptyState("Jadwal jeda iqamah belum tersedia.") }
                            } else {
                                items(events.size) { index ->
                                    val event = events[index]
                                    FlatSectionCard(title = event.label) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text("Waktu Adzan", fontSize = 12.sp, color = AppColors.Muted)
                                                Text(
                                                    event.adhanTime,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = AppColors.Ink,
                                                )
                                            }
                                            Text("➔", fontSize = 16.sp, color = AppColors.GoldDeep)
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    "Waktu Iqamah",
                                                    fontSize = 12.sp,
                                                    color = AppColors.Emerald800,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    event.iqamahTime,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = AppColors.Emerald800,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

/**
 * Komponen Tab Geser (Sliding Segmented Control) dengan Pil Bergerak Halus.
 */
@Composable
internal fun SlidingSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = AppColors.Beige.copy(alpha = 0.48f),
        border = BorderStroke(1.dp, AppColors.GoldLine),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            val tabWidth = maxWidth / items.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "segmentOffset",
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.EmeraldGlassGradient)
                    .shadow(3.dp, RoundedCornerShape(14.dp), spotColor = AppColors.SoftShadow)
                    .border(
                        BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.5f)),
                        RoundedCornerShape(14.dp),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, label ->
                    val press = rememberPressSource()
                    val selected = selectedIndex == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .pressScale(press)
                            .clickable(
                                interactionSource = press,
                                indication = null,
                            ) { onSelect(index) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color(0xFFFBF6EA) else AppColors.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImsakScheduleRow(imsak: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(listOf(AppColors.GoldSoft.copy(alpha = 0.45f), Color(0xFFFFF8EE))),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(width = 4.dp, height = 34.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(AppColors.GoldGradient),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Imsak",
                    fontSize = 15.5.sp,
                    color = AppColors.Ink,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Batas sahur Ramadhan",
                    fontSize = 11.sp,
                    color = AppColors.GoldDeep,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = imsak,
                fontSize = 15.5.sp,
                color = AppColors.Ink,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.height(6.dp))
        SoftGoldDivider()
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
internal fun ScheduleRow(label: String, adhan: String, iqamah: String, active: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    brush = if (active) {
                        Brush.linearGradient(
                            listOf(AppColors.Emerald50, Color(0xFFE8F3EB)),
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.Transparent),
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(width = 4.dp, height = 34.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .then(
                        if (active) {
                            Modifier.background(AppColors.GoldGradient)
                        } else {
                            Modifier.background(AppColors.Emerald100)
                        },
                    ),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 15.5.sp,
                    color = AppColors.Ink,
                    fontWeight = FontWeight.Bold,
                )
                if (active) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sedang berlangsung",
                        fontSize = 11.sp,
                        color = AppColors.Emerald700,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = adhan,
                    fontSize = 15.5.sp,
                    color = AppColors.Ink,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = "iqamah $iqamah",
                    fontSize = 10.5.sp,
                    color = if (active) AppColors.Emerald700 else AppColors.GoldDeep,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        SoftGoldDivider()
        Spacer(Modifier.height(6.dp))
    }
}
