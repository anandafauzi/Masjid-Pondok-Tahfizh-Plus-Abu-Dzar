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

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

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
private fun PremiumBottomNavBar(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenTopBar(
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
private fun SectionCard(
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
private fun FlatSectionCard(title: String, content: @Composable () -> Unit) {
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
private fun GoldRule() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppColors.Gold.copy(alpha = 0.35f)),
    )
}

@Composable
private fun Avatar(initials: String, gold: Boolean = false, textSize: Int = 14) {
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

private fun initials(name: String): String = name
    .replace("Ust.", "", ignoreCase = true)
    .replace("Ustzh.", "", ignoreCase = true)
    .trim()
    .split(Regex("\\s+"))
    .take(2)
    .joinToString("") { it.firstOrNull()?.uppercase() ?: "" }
    .ifBlank { "-" }

private fun kajianScheduleLabel(startDateTime: String, now: Long): String {
    val start = ApiParser.instant(startDateTime) ?: return "Jadwal belum tersedia"
    val day = if (ApiParser.ymd(start) == ApiParser.ymd(now)) {
        "Hari ini"
    } else {
        ApiParser.shortDate(start)
    }
    return "$day · ${ApiParser.wallTime(start)}"
}

/** Format imam Tarawih, mendukung dua imam seperti tampilan web. */
private fun tarawihImamLabel(imamName: String, imamName2: String?): String {
    val first = imamName.trim()
    val second = imamName2?.trim().orEmpty()
    return if (second.isEmpty()) first else "$first & $second"
}

private data class DatedKajian(val item: Kajian, val start: Long, val end: Long)

/**
 * Ambil seluruh kajian dalam satu pekan (Senin–Minggu). Pekan berikutnya
 * dipakai setelah kajian terakhir di pekan berjalan selesai.
 */
private fun kajianWeekItems(all: List<Kajian>, now: Long): List<Kajian> {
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
private fun HomeScreen(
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
private fun UpdateAvailableCard(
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
                    Spacer(Modifier.height(3.dp))
                    Text(
                        info.notes,
                        fontSize = 11.5.sp,
                        color = AppColors.Muted,
                        maxLines = 3,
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
private fun HeroCard(bundle: AppBundle, state: CountdownState?, now: Long) {
    val hijri = state?.hijri ?: HijriUtil.format(now, bundle.hijriCorrection)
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
private fun RowScope.HeroPill(label: String, value: String) {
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
private fun RamadhanTimeChip(label: String, time: String, modifier: Modifier = Modifier) {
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
private fun RowScope.DutyCard(label: String, name: String, gold: Boolean = false) {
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
private fun PrayerStrip(data: TvData?, activeLabel: String?) {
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

/**
 * Layar Jadwal Shalat dengan Tab Geser Mulus (AnimatedContent Slide).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleScreen(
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
private fun SlidingSegmentedControl(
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
private fun ImsakScheduleRow(imsak: String) {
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
private fun ScheduleRow(label: String, adhan: String, iqamah: String, active: Boolean) {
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

@Composable
private fun DataStatus(bundle: AppBundle) {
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
private fun EmptyState(message: String) {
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

private data class KhatibView(
    val title: String,
    val name: String?,
    val topic: String?,
    val featured: Boolean = false,
)

@Composable
private fun KhatibEntry(view: KhatibView) {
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

/**
 * Layar Petugas dengan Tab Geser Ganda (Harian/Pekanan & Imam/Muadzin/Khatib).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfficersScreen(bundle: AppBundle) {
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
/**
 * Layar Kompas Kiblat Digital Mewah Berbasis Sensor HP.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QiblaScreen(bundle: AppBundle) {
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

@Composable
private fun InfoLine(label: String, value: String) {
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
private fun DonationCard(donation: DonationInfo) {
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
private fun SmallActionButton(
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

/**
 * Layar Informasi Masjid & Pengaturan Aplikasi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoScreen(
    bundle: AppBundle,
    onCorrectionChange: (Int) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    locating: Boolean,
    locationMessage: String?,
    onLocalModeChange: (Boolean) -> Unit,
    onDetectLocation: () -> Unit,
    onOpenCityPicker: () -> Unit,
    updateInfo: AppUpdateInfo?,
    updateChecking: Boolean,
    updateChecked: Boolean,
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
                            if (updateInfo != null) {
                                Spacer(Modifier.height(3.dp))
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
private fun LocalPrayerCard(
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
private fun CityPickerDialog(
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
