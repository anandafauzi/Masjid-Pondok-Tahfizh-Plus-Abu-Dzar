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
 * Layar Kompas Kiblat Digital Mewah Berbasis Sensor HP.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QiblaScreen(bundle: AppBundle) {
    val local = bundle.localLocation?.takeIf { bundle.localMode }
    val mosque = bundle.primary?.mosque
    val lat = local?.latitude
        ?: mosque?.latitude?.takeIf { it.isFinite() && it in -90.0..90.0 }
        ?: ReminderConfig.DEFAULT_LATITUDE
    val lon = local?.longitude
        ?: mosque?.longitude?.takeIf { it.isFinite() && it in -180.0..180.0 }
        ?: ReminderConfig.DEFAULT_LONGITUDE
    val bearing = QiblaCalculator.bearing(lat, lon)
    var sensorReady by remember { mutableStateOf(false) }
    val reportSensor = remember { { ready: Boolean -> sensorReady = ready } }

    Scaffold(
        containerColor = AppColors.Ivory,
        topBar = { ScreenTopBar("Arah Kiblat", "Kompas digital presisi Ka'bah") },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .background(AppColors.CanvasGradient)
                .padding(padding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Spacer(Modifier.height(10.dp))
                PremiumSurface(
                    modifier = Modifier.fillMaxWidth(),
                    gradient = AppColors.HeroGradient,
                    borderColor = AppColors.Gold.copy(alpha = 0.5f),
                    elevation = 10.dp,
                    contentPadding = 12.dp,
                ) {
                    ScreenEnter {
                        QiblaCompass(
                            latitude = lat,
                            longitude = lon,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(296.dp),
                            onSensorAvailabilityChange = reportSensor,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))

                // Banner sudut kiblat dengan hierarchy yang lebih kuat.
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.45f)),
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .background(AppColors.HeroGradient)
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EyebrowText(
                            text = if (bundle.localMode) "ARAH KIBLAT DARI LOKASI ANDA" else "ARAH KIBLAT DARI MASJID",
                            color = AppColors.GoldSoft.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(
                                Locale.ROOT,
                                "%.0f°",
                                bearing,
                            ),
                            fontSize = 36.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCF7EE),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = QiblaCalculator.direction(bearing),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.GoldSoft,
                        )
                        Spacer(Modifier.height(12.dp))
                        StatusPill(
                            text = if (sensorReady) {
                                "Sensor aktif · kalibrasi bila perlu"
                            } else {
                                "Sensor tidak tersedia · mode koordinat"
                            },
                            color = if (sensorReady) AppColors.Emerald900 else Color(0xFFFFB0A8),
                            background = if (sensorReady) {
                                AppColors.GoldSoft.copy(alpha = 0.9f)
                            } else {
                                AppColors.Alert.copy(alpha = 0.28f)
                            },
                            borderColor = Color.White.copy(alpha = 0.14f),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            item {
                SectionCard(title = if (bundle.localMode) "Lokasi Jadwal Lokal" else "Koordinat Masjid") {
                    InfoLine("Koordinat", String.format(Locale.ROOT, "%.4f, %.4f", lat, lon))
                    Spacer(Modifier.height(10.dp))
                    GoldRule()
                    Spacer(Modifier.height(10.dp))
                    InfoLine(
                        "Lokasi",
                        if (bundle.localMode) {
                            bundle.localLocation?.label.orEmpty()
                        } else {
                            mosque?.address?.takeIf { it.isNotBlank() }
                                ?: "Rumpin, Kabupaten Bogor, Jawa Barat"
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    GoldRule()
                    Spacer(Modifier.height(10.dp))
                    InfoLine(
                        "Zona Waktu",
                        "${bundle.timeZone} (${bundle.zoneLabel()})",
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
