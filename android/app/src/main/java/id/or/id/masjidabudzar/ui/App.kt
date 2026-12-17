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

internal data class NavItem(val route: String, val label: String, val icon: ImageVector)

/**
 * Permintaan membuka sebuah tab. `requestId` unik memastikan efek di Compose
 * tetap terpicu walaupun tab yang diminta sama dengan tab sebelumnya.
 */
data class OpenTabRequest(val tab: String, val requestId: Long)

private val NAV_ITEMS = listOf(
    NavItem("home", "Beranda", Icons.Filled.Home),
    NavItem("schedule", "Jadwal", Icons.Filled.DateRange),
    NavItem("officers", "Petugas", Icons.Filled.Person),
    NavItem("qibla", "Kiblat", Icons.Filled.Place),
    NavItem("info", "Info", Icons.Filled.Info),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MasjidApp(
    viewModel: AppViewModel,
    initialTab: String = "home",
    openTabRequest: OpenTabRequest? = null,
    onEnableNotifications: () -> Unit = {},
    onNotificationsChange: ((Boolean) -> Unit)? = null,
) {
    val bundle by viewModel.bundle.collectAsState()

    val tabRequest = openTabRequest ?: OpenTabRequest(initialTab, 0L)
    val initialPage = NAV_ITEMS.indexOfFirst { it.route == tabRequest.tab }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { NAV_ITEMS.size })
    val pagerScrolling by remember { derivedStateOf { pagerState.isScrollInProgress } }
    val countdown = remember { mutableStateOf<CountdownState?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateChecked by remember { mutableStateOf(false) }
    var updateLastCheckedAt by remember { mutableStateOf<Long?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var updateMessageIsError by remember { mutableStateOf(false) }
    var updateFile by remember { mutableStateOf<File?>(null) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf<Int?>(null) }
    var updateReady by remember { mutableStateOf(false) }

    var locating by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    var showCityPicker by remember { mutableStateOf(false) }

    fun startLocationDetection() {
        if (locating) return
        locating = true
        locationMessage = null
        scope.launch {
            val location = LocalPrayerLocator.locate(context)
            locating = false
            if (location != null) {
                locationMessage = "Jadwal lokal: ${location.label}"
                viewModel.setLocalLocation(location)
            } else {
                locationMessage = "Lokasi tidak terdeteksi. Aktifkan GPS atau pilih kota manual."
            }
        }
    }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            startLocationDetection()
        } else {
            locationMessage = "Izin lokasi ditolak. Pilih kota secara manual."
        }
    }

    fun requestLocation() {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            startLocationDetection()
        } else {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    fun checkForUpdate() {
        if (updateChecking) return
        updateChecking = true
        updateMessage = null
        updateMessageIsError = false
        scope.launch {
            val found = AppUpdater.check()
            updateInfo = found
            updateChecking = false
            updateChecked = true
            updateLastCheckedAt = System.currentTimeMillis()
            if (found != null) {
                // File unduhan lama (bila belum dihapus) dipakai ulang setelah
                // diverifikasi SHA-256, jadi tidak perlu mengunduh lagi.
                val existing = AppUpdater.existingDownload(context, found)
                if (existing != null) {
                    updateFile = existing
                    updateReady = true
                    updateProgress = 100
                    updateMessage = "APK sudah siap. Ketuk Pasang."
                }
            }
        }
    }

    fun openInstaller(file: File) {
        if (AppUpdater.install(context, file)) {
            updateMessage = "Installer Android dibuka. Ikuti langkah pemasangan."
            updateMessageIsError = false
        } else {
            updateMessage =
                "Unduhan siap. Izinkan \"Pasang aplikasi tidak dikenal\" lalu ketuk Pasang lagi."
            updateMessageIsError = true
        }
    }

    // Setelah pengguna kembali dari layar izin, langsung buka installer bila
    // izin sudah diberikan sehingga tidak perlu menekan tombol lagi.
    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val file = updateFile
        if (file != null && AppUpdater.canInstall(context)) {
            openInstaller(file)
        }
    }

    fun installUpdate(file: File) {
        if (AppUpdater.canInstall(context)) {
            openInstaller(file)
            return
        }
        val intent = AppUpdater.installPermissionIntent(context)
        if (intent == null) {
            openInstaller(file)
            return
        }
        updateMessage = "Izinkan \"Pasang aplikasi tidak dikenal\" untuk aplikasi ini."
        updateMessageIsError = false
        installPermissionLauncher.launch(intent)
    }

    // APK diunduh langsung ke penyimpanan privat aplikasi, diverifikasi
    // SHA-256/nama paket/versi, lalu installer dibuka dari aplikasi. Tidak ada
    // browser dan tidak bergantung pada riwayat DownloadManager.
    fun startUpdateDownload() {
        val info = updateInfo ?: return
        val ready = updateFile
        if (ready != null) {
            installUpdate(ready)
            return
        }
        if (updateDownloading) return
        updateDownloading = true
        updateProgress = 0
        updateMessage = "Mengunduh pembaruan…"
        updateMessageIsError = false
        scope.launch {
            val result = AppUpdater.download(context, info) { percent ->
                updateProgress = percent
            }
            updateDownloading = false
            val file = result.file
            if (file == null) {
                updateProgress = null
                updateMessage = result.error
                    ?: "Unduhan gagal. Periksa koneksi lalu coba lagi."
                updateMessageIsError = true
            } else {
                updateFile = file
                updateReady = true
                updateProgress = 100
                updateMessage = "Unduhan selesai. Ketuk Pasang."
                installUpdate(file)
            }
        }
    }

    LaunchedEffect(Unit) {
        checkForUpdate()
    }

    // Animasi pergerakan slide mulus tanpa guncangan kasar (damping ratio 1.0 = no bouncy)
    val pageSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    // Ticker 1 detik ditahan saat pager bergerak supaya geseran tidak tersendat.
    LaunchedEffect(pagerScrolling) {
        if (!pagerScrolling) {
            viewModel.countdown.collect { countdown.value = it }
        }
    }

    LaunchedEffect(tabRequest) {
        val target = NAV_ITEMS.indexOfFirst { it.route == tabRequest.tab }
        if (target >= 0 && target != pagerState.currentPage) {
            pagerState.animateScrollToPage(target, animationSpec = pageSpec)
        }
    }

    Scaffold(
        containerColor = AppColors.Ivory,
        bottomBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                PremiumBottomNavBar(
                    items = NAV_ITEMS,
                    pagerState = pagerState,
                    onItemSelect = { index ->
                        scope.launch {
                            pagerState.animateScrollToPage(index, animationSpec = pageSpec)
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(AppColors.CanvasGradient),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = pageSpec,
                ),
            ) { page ->
                // Transformasi pager dibaca sebagai snapshot di dalam graphicsLayer:
                // geseran tetap mulus tanpa recomposition seluruh halaman.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pageOffset =
                                ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                            scaleX = 1f - (absOffset * 0.028f)
                            scaleY = 1f - (absOffset * 0.028f)
                            alpha = 1f - (absOffset * 0.24f)
                        },
                ) {
                    when (NAV_ITEMS[page].route) {
                        "home" -> HomeScreen(
                            bundle = bundle,
                            stateHolder = countdown,
                            onRefresh = { viewModel.refresh() },
                            updateInfo = updateInfo,
                            updateMessage = updateMessage,
                            updateMessageIsError = updateMessageIsError,
                            updateProgress = updateProgress,
                            updateReady = updateReady,
                            onUpdate = { startUpdateDownload() },
                        )
                        "schedule" -> ScheduleScreen(
                            bundle = bundle,
                            stateHolder = countdown,
                            onRefresh = { viewModel.refresh() },
                        )
                        "officers" -> OfficersScreen(bundle = bundle)
                        "qibla" -> QiblaScreen(bundle = bundle)
                        "info" -> InfoScreen(
                            bundle = bundle,
                            onCorrectionChange = { viewModel.setHijriCorrection(it) },
                            onNotificationsChange = { enabled ->
                                val handler = onNotificationsChange
                                if (handler != null) {
                                    handler(enabled)
                                } else {
                                    viewModel.setNotificationsEnabled(enabled)
                                    if (enabled) onEnableNotifications()
                                }
                            },
                            onAdhanSoundChange = { viewModel.setAdhanSoundEnabled(it) },
                            onMuadzinChange = { viewModel.setMuadzinId(it) },
                            onRefresh = { viewModel.refresh() },
                            locating = locating,
                            locationMessage = locationMessage,
                            onLocalModeChange = { enabled ->
                                if (!enabled) {
                                    viewModel.setLocalMode(false)
                                } else if (bundle.localLocation != null) {
                                    viewModel.setLocalMode(true)
                                } else {
                                    requestLocation()
                                }
                            },
                            onDetectLocation = { requestLocation() },
                            onOpenCityPicker = { showCityPicker = true },
                            updateInfo = updateInfo,
                            updateChecking = updateChecking,
                            updateChecked = updateChecked,
                            updateLastCheckedAt = updateLastCheckedAt,
                            updateMessage = updateMessage,
                            updateMessageIsError = updateMessageIsError,
                            updateProgress = updateProgress,
                            updateReady = updateReady,
                            onCheckUpdate = { checkForUpdate() },
                            onUpdate = { startUpdateDownload() },
                        )
                    }
                }
            }
        }
    }

    if (showCityPicker) {
        CityPickerDialog(
            onDismiss = { showCityPicker = false },
            onSelect = { location ->
                showCityPicker = false
                locationMessage = "Jadwal lokal: ${location.label}"
                viewModel.setLocalLocation(location)
            },
        )
    }
}

/**
 * Floating bottom navigation dengan pill aktif yang mengikuti gestur pager.
 * Permukaannya melayang di atas canvas agar terasa seperti produk native premium.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PremiumBottomNavBar(
    items: List<NavItem>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    onItemSelect: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(26.dp),
                spotColor = AppColors.SoftShadow,
            ),
        shape = RoundedCornerShape(26.dp),
        color = AppColors.Ivory2.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.32f)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            val tabWidth = maxWidth / items.size

            // Indikator dibaca dari snapshot pager di dalam lambda offset sehingga
            // mengikuti jari tanpa recomposition tiap frame.
            Box(
                modifier = Modifier
                    .offset {
                        val currentPos =
                            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                .coerceIn(0f, (items.size - 1).toFloat())
                        IntOffset((tabWidth.value * density * currentPos).roundToInt(), 0)
                    }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(21.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                AppColors.Emerald100,
                                AppColors.Emerald50,
                            ),
                        ),
                    )
                    .border(
                        BorderStroke(1.dp, AppColors.Gold.copy(alpha = 0.38f)),
                        RoundedCornerShape(21.dp),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = pagerState.currentPage == index
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.12f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "navIconScale",
                    )
                    val press = rememberPressSource()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(21.dp))
                            .pressScale(press)
                            .clickable(
                                interactionSource = press,
                                indication = null,
                            ) { onItemSelect(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (isSelected) AppColors.Emerald800 else AppColors.Muted,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) AppColors.Emerald900 else AppColors.Muted,
                            letterSpacing = 0.2.sp,
                        )
                    }
                }
            }
        }
    }
}
