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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenTopBar(
    title: String,
    subtitle: String,
    onRefresh: (() -> Unit)? = null,
    titleTextSize: Int = 18,
    subtitleTextSize: Int = 12,
    logoUrl: String? = null,
) {
    var refreshRequest by remember { mutableIntStateOf(0) }
    val rotation = remember { Animatable(0f) }
    val press = rememberPressSource()
    LaunchedEffect(refreshRequest) {
        if (refreshRequest > 0) {
            rotation.snapTo(0f)
            rotation.animateTo(360f, animationSpec = tween(durationMillis = 520))
            rotation.snapTo(0f)
        }
    }

    TopAppBar(
        modifier = Modifier.shadow(
            elevation = 5.dp,
            shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
            spotColor = AppColors.SoftShadow,
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                if (logoUrl != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(AppColors.Emerald900, AppColors.Emerald700),
                                ),
                            )
                            .background(Color.White)
                            .border(
                                BorderStroke(1.2.dp, AppColors.Gold.copy(alpha = 0.65f)),
                                RoundedCornerShape(13.dp),
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MosqueLogo(
                            logoUrl = logoUrl,
                            modifier = Modifier.size(29.dp),
                            fallbackTint = AppColors.GoldSoft,
                            contentDescription = null,
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                }
                Column {
                    Text(
                        text = title,
                        fontSize = titleTextSize.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        color = AppColors.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = subtitleTextSize.sp,
                        color = AppColors.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        actions = {
            if (onRefresh != null) {
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .pressScale(press)
                        .clickable(
                            interactionSource = press,
                            indication = null,
                        ) {
                            refreshRequest++
                            onRefresh()
                        }
                        .background(AppColors.Ivory2)
                        .border(
                            BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.38f)),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Segarkan",
                        tint = AppColors.Emerald800,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(rotation.value),
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = AppColors.Ivory.copy(alpha = 0.95f),
            titleContentColor = AppColors.Ink,
        ),
    )
}

@Composable
internal fun SectionCard(
    title: String,
    titleTextSize: Int = 12,
    titleColor: Color = AppColors.Emerald800,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    PremiumSurface(
        modifier = Modifier.fillMaxWidth(),
        gradient = AppColors.CardGradient,
        elevation = 3.dp,
    ) {
        SectionHeading(
            title = title,
            titleSize = titleTextSize.sp,
            titleColor = titleColor,
            action = action,
        )
        Spacer(Modifier.height(13.dp))
        content()
    }
}

@Composable
internal fun FlatSectionCard(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 3.dp, height = 16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(AppColors.GoldGradient),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                color = AppColors.Emerald800,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(9.dp))
        content()
        Spacer(Modifier.height(12.dp))
        SoftGoldDivider()
    }
}

@Composable
internal fun GoldRule() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppColors.Gold.copy(alpha = 0.35f)),
    )
}

@Composable
internal fun Avatar(initials: String, gold: Boolean = false, textSize: Int = 14) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .shadow(4.dp, RoundedCornerShape(14.dp), spotColor = AppColors.SoftShadow)
            .background(
                if (gold) {
                    Brush.linearGradient(listOf(AppColors.GoldSoft, AppColors.Gold))
                } else {
                    Brush.linearGradient(listOf(AppColors.Emerald100, AppColors.Beige))
                },
            )
            .border(
                BorderStroke(
                    1.2.dp,
                    if (gold) AppColors.GoldDeep.copy(alpha = 0.55f) else AppColors.Emerald700.copy(alpha = 0.28f),
                ),
                RoundedCornerShape(14.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            fontSize = textSize.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (gold) AppColors.Emerald950 else AppColors.Emerald800,
        )
    }
}


internal fun initials(name: String): String = name
    .replace("Ust.", "", ignoreCase = true)
    .replace("Ustzh.", "", ignoreCase = true)
    .trim()
    .split(Regex("\\s+"))
    .take(2)
    .joinToString("") { it.firstOrNull()?.uppercase() ?: "" }
    .ifBlank { "-" }


internal fun kajianScheduleLabel(startDateTime: String, now: Long): String {
    val start = ApiParser.instant(startDateTime) ?: return "Jadwal belum tersedia"
    val day = if (ApiParser.ymd(start) == ApiParser.ymd(now)) {
        "Hari ini"
    } else {
        ApiParser.shortDate(start)
    }
    return "$day · ${ApiParser.wallTime(start)}"
}

/** Format imam Tarawih, mendukung dua imam seperti tampilan web. */
internal fun tarawihImamLabel(imamName: String, imamName2: String?): String {
    val first = imamName.trim()
    val second = imamName2?.trim().orEmpty()
    return if (second.isEmpty()) first else "$first & $second"
}

private data class DatedKajian(val item: Kajian, val start: Long, val end: Long)

/**
 * Ambil seluruh kajian dalam satu pekan (Senin–Minggu). Pekan berikutnya
 * dipakai setelah kajian terakhir di pekan berjalan selesai.
 */
internal fun kajianWeekItems(all: List<Kajian>, now: Long): List<Kajian> {
    val dated = all.mapNotNull { item ->
        val start = ApiParser.instant(item.startDateTime) ?: return@mapNotNull null
        val end = ApiParser.instant(item.endDateTime) ?: (start + 90 * 60_000L)
        DatedKajian(item, start, maxOf(start, end))
    }.sortedBy { it.start }
    if (dated.isEmpty()) return emptyList()

    val currentWeek = ApiParser.zoned(now).toLocalDate().with(DayOfWeek.MONDAY)
    val groups = dated.groupBy {
        ApiParser.zoned(it.start).toLocalDate().with(DayOfWeek.MONDAY)
    }
    val current = groups[currentWeek].orEmpty()
    if (current.isNotEmpty() && current.any { it.end > now }) {
        return current.map { it.item }
    }
    return groups.filterKeys { it > currentWeek }
        .minByOrNull { it.key }
        ?.value
        ?.map { it.item }
        ?: emptyList()
}

@Composable
internal fun DataStatus(bundle: AppBundle) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, AppColors.GoldLine),
    ) {
        Row(
            Modifier
                .background(AppColors.DutyEmeraldGradient)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(AppColors.Emerald100),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = AppColors.Emerald800,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = if (bundle.localMode) {
                        "Jadwal dihitung di perangkat"
                    } else {
                        "Sumber Data Masjid Abu Dzar"
                    },
                    fontSize = 13.5.sp,
                    color = AppColors.Ink,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (bundle.localMode) {
                        "${bundle.localLocation?.label.orEmpty()} · ${bundle.zoneLabel()}"
                    } else if (bundle.fetchedAt == 0L) {
                        "Belum pernah sinkron"
                    } else {
                        "Sinkron terakhir ${ApiParser.wallTime(bundle.fetchedAt, bundle.zone())} ${bundle.zoneLabel()}"
                    },
                    fontSize = 12.5.sp,
                    color = AppColors.Muted,
                )
            }
        }
    }
}

@Composable
internal fun EmptyState(message: String) {
    PremiumSurface(
        modifier = Modifier.fillMaxWidth(),
        color = AppColors.SurfaceElevated,
        borderColor = AppColors.GoldLine,
        elevation = 2.dp,
    ) {
        Text(
            text = message,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontSize = 13.5.sp,
            color = AppColors.Muted,
        )
    }
}

internal data class KhatibView(
    val title: String,
    val name: String?,
    val topic: String?,
    val featured: Boolean = false,
)

@Composable
internal fun KhatibEntry(view: KhatibView) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(19.dp),
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (view.featured) AppColors.Gold.copy(alpha = 0.5f) else AppColors.GoldLine,
        ),
        shadowElevation = if (view.featured) 5.dp else 2.dp,
    ) {
        Row(
            Modifier.background(
                if (view.featured) AppColors.DutyGoldGradient else AppColors.DutyEmeraldGradient,
            ),
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(if (view.featured) 96.dp else 84.dp)
                    .background(AppColors.GoldGradient),
            )
            Column(Modifier.padding(15.dp)) {
                StatusPill(
                    text = view.title,
                    color = if (view.featured) AppColors.GoldDeep else AppColors.Emerald800,
                    background = Color.White.copy(alpha = 0.6f),
                )
                Spacer(Modifier.height(9.dp))
                Text(
                    text = view.name?.takeIf { it.isNotBlank() } ?: "-",
                    fontSize = if (view.featured) 20.sp else 17.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = view.topic?.takeIf { it.isNotBlank() }
                        ?: "Tema khutbah belum dijadwalkan",
                    fontSize = 13.sp,
                    color = AppColors.Muted,
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
internal fun InfoLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 13.5.sp, color = AppColors.Muted)
        Text(
            value,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SmallActionButton(
    text: String,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (filled) AppColors.Emerald800 else Color.White.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (filled) AppColors.Emerald800 else AppColors.GoldLine),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) Color(0xFFFCF6EA) else AppColors.Emerald800,
        )
    }
}
