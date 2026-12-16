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
 * Layar Petugas dengan Tab Geser Ganda (Harian/Pekanan & Imam/Muadzin/Khatib).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OfficersScreen(bundle: AppBundle) {
    var period by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    val data = bundle.primary
    val now = bundle.now()
    // Daftar sebulan hanya muncul saat server mengirim rentang malam Tarawih
    // (Ramadhan berjalan atau terdekat).
    val hasTarawihMonth = data?.tarawihMonth.orEmpty().isNotEmpty()
    val shownPeriod = period.coerceIn(0, if (hasTarawihMonth) 2 else 1)

    val prayerOrder = mapOf(
        "subuh" to 0,
        "shubuh" to 0,
        "zuhur" to 1,
        "dzuhur" to 1,
        "asar" to 2,
        "ashar" to 2,
        "magrib" to 3,
        "maghrib" to 3,
        "isya" to 4,
    )

    val fridayDate = data?.jumat?.fridayDate.orEmpty()
    val currentKhatib = if (fridayDate.isNotBlank()) {
        KhatibView(
            title = "Jumat Ini · ${
                ApiParser.shortDate(
                    ApiParser.instant("${fridayDate}T00:00:00Z") ?: now,
                )
            }",
            name = data?.jumat?.khatibName,
            topic = data?.jumat?.sermonTopic,
            featured = true,
        )
    } else {
        null
    }
    val upcomingKhatibs = data?.khatibUpcoming.orEmpty()
        .filter { it.fridayDate != fridayDate }
        .distinctBy { it.fridayDate }
        .take(4)
        .map { item ->
            KhatibView(
                title = ApiParser.shortDate(
                    ApiParser.instant("${item.fridayDate}T00:00:00Z") ?: now,
                ),
                name = item.khatibName,
                topic = item.sermonTopic,
            )
        }

    Scaffold(
        containerColor = AppColors.Ivory,
        topBar = {
            ScreenTopBar(
                title = "Petugas Masjid",
                subtitle = when (shownPeriod) {
                    0 -> "Jadwal Harian · ${ApiParser.gregorian(now)}"
                    1 -> "Jadwal Pekanan · ${ApiParser.gregorian(now)}"
                    else -> "Jadwal Tarawih · ${ApiParser.gregorian(now)}"
                },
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
                items = if (hasTarawihMonth) {
                    listOf("Harian", "Pekanan", "Tarawih")
                } else {
                    listOf("Harian", "Pekanan")
                },
                selectedIndex = shownPeriod,
                onSelect = { period = it },
            )
            Spacer(Modifier.height(10.dp))
            if (shownPeriod != 2) {
                SlidingSegmentedControl(
                    items = listOf("Imam", "Muadzin", "Khatib"),
                    selectedIndex = tab,
                    onSelect = { tab = it },
                )
            }
            Spacer(Modifier.height(14.dp))

            AnimatedContent(
                modifier = Modifier.fillMaxSize(),
                targetState = Pair(shownPeriod, tab),
                transitionSpec = {
                    val direction = if (targetState.second != initialState.second) {
                        if (targetState.second > initialState.second) 1 else -1
                    } else {
                        if (targetState.first > initialState.first) 1 else -1
                    }
                    slideInHorizontally(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    ) { it * direction } + fadeIn() togetherWith
                        slideOutHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        ) { -it * direction } + fadeOut()
                },
                label = "officersSlideContent",
            ) { (currentPeriod, currentTab) ->
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) {
                    if (currentPeriod == 2) {
                        val nights = data?.tarawihMonth.orEmpty()
                        if (nights.isEmpty()) {
                            item {
                                EmptyState(
                                    "Jadwal Tarawih sebulan belum tersedia. " +
                                        "Jadwal muncul otomatis saat malam Ramadhan."
                                )
                            }
                        } else {
                            items(nights.size) { index ->
                                val night = nights[index]
                                val nightMillis =
                                    ApiParser.instant("${night.date}T00:00:00Z") ?: now
                                // Malam mendahului siang, jadi tanggal Hijriah
                                // malam ini dihitung dari hari berikutnya.
                                val hijri = HijriUtil.format(
                                    nightMillis + 86_400_000L,
                                    bundle.hijriCorrection,
                                )
                                val isTonight = night.date == ApiParser.ymd(now)
                                FlatSectionCard(
                                    title = if (isTonight) {
                                        "Malam Ini · $hijri"
                                    } else {
                                        "Malam $hijri"
                                    },
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(AppColors.DutyGoldGradient)
                                            .padding(11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Avatar(
                                            initials = initials(night.imamName),
                                            gold = true,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = tarawihImamLabel(
                                                    night.imamName,
                                                    night.imamName2,
                                                ),
                                                fontSize = 16.sp,
                                                color = AppColors.Ink,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = "${ApiParser.shortDate(nightMillis)} · ba'da Isya",
                                                fontSize = 12.5.sp,
                                                color = AppColors.Muted,
                                            )
                                            if (!night.notes.isNullOrBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = night.notes,
                                                    fontSize = 12.5.sp,
                                                    color = AppColors.Muted,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    } else if (currentTab < 2) {
                        if (currentPeriod == 0) {
                            val isTomorrow = data?.nextPrayer?.tomorrow == true
                            val duties = data?.effectiveDailyDuties().orEmpty()
                            if (duties.isEmpty()) {
                                item { EmptyState("Jadwal petugas hari ini belum tersedia.") }
                            } else {
                                items(duties.size) { index ->
                                    val duty = duties[index]
                                    FlatSectionCard(title = if (isTomorrow) "Besok · ${duty.prayerName}" else duty.prayerName) {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(
                                                    if (currentTab == 0) {
                                                        AppColors.DutyEmeraldGradient
                                                    } else {
                                                        AppColors.DutyGoldGradient
                                                    },
                                                )
                                                .padding(11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Avatar(
                                                initials = initials(
                                                    if (currentTab == 0) duty.imamName else duty.muadzinName,
                                                ),
                                                gold = currentTab == 1,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = if (currentTab == 0) duty.imamName else duty.muadzinName,
                                                    fontSize = 16.sp,
                                                    color = AppColors.Ink,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = if (currentTab == 0) {
                                                        "Muadzin: ${duty.muadzinName}"
                                                    } else {
                                                        "Imam: ${duty.imamName}"
                                                    },
                                                    fontSize = 12.5.sp,
                                                    color = AppColors.Muted,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                            // Tarawih hanya diketahui untuk hari ini, jadi tidak
                            // ditampilkan saat daftar sudah beralih ke besok.
                            val tarawih = data?.tarawihToday
                            if (currentTab == 0 && !isTomorrow && tarawih != null) {
                                item {
                                    FlatSectionCard(title = "Tarawih") {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(AppColors.DutyGoldGradient)
                                                .padding(11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Avatar(
                                                initials = initials(tarawih.imamName),
                                                gold = true,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = tarawihImamLabel(
                                                        tarawih.imamName,
                                                        tarawih.imamName2,
                                                    ),
                                                    fontSize = 16.sp,
                                                    color = AppColors.Ink,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                if (!tarawih.notes.isNullOrBlank()) {
                                                    Spacer(Modifier.height(3.dp))
                                                    Text(
                                                        text = tarawih.notes,
                                                        fontSize = 12.5.sp,
                                                        color = AppColors.Muted,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        } else {
                            val dayGroups = data?.imamWeek.orEmpty()
                                .groupBy { it.date }
                                .toSortedMap()
                                .toList()
                            if (dayGroups.isEmpty()) {
                                item { EmptyState("Jadwal petugas pekanan belum tersedia.") }
                            } else {
                                items(dayGroups.size) { index ->
                                    val (date, dayDuties) = dayGroups[index]
                                    val dateMillis = ApiParser.instant("${date}T00:00:00Z") ?: now
                                    val title = if (date == ApiParser.ymd(now)) {
                                        "Hari Ini · ${ApiParser.shortDate(dateMillis)}"
                                    } else {
                                        ApiParser.shortDate(dateMillis)
                                    }
                                    FlatSectionCard(title = title) {
                                        dayDuties
                                            .sortedBy { prayerOrder[it.prayerName.lowercase(Locale.ROOT)] ?: 99 }
                                            .forEachIndexed { dutyIndex, duty ->
                                                if (dutyIndex > 0) {
                                                    Spacer(Modifier.height(10.dp))
                                                    GoldRule()
                                                    Spacer(Modifier.height(10.dp))
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        duty.prayerName,
                                                        modifier = Modifier.weight(1f),
                                                        fontSize = 14.5.sp,
                                                        color = AppColors.Emerald800,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            if (currentTab == 0) duty.imamName else duty.muadzinName,
                                                            fontSize = 14.5.sp,
                                                            color = AppColors.Ink,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                        Text(
                                                            if (currentTab == 0) {
                                                                "Muadzin: ${duty.muadzinName}"
                                                            } else {
                                                                "Imam: ${duty.imamName}"
                                                            },
                                                            fontSize = 12.sp,
                                                            color = AppColors.Muted,
                                                        )
                                                    }
                                                }
                                            }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                    } else {
                        val khatibViews = listOfNotNull(currentKhatib) +
                            if (currentPeriod == 1) upcomingKhatibs else emptyList()
                        if (khatibViews.isEmpty()) {
                            item { EmptyState("Jadwal khatib belum tersedia.") }
                        } else {
                            items(khatibViews.size) { index ->
                                KhatibEntry(khatibViews[index])
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
