package id.or.id.masjidabudzar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Deteksi lokasi satu kali untuk jadwal shalat. Tidak menyimpan koordinat ke
 * server; hasilnya hanya ditulis ke DataStore perangkat.
 */
object LocalPrayerLocator {
    private const val CURRENT_LOCATION_TIMEOUT_MS = 12_000L
    private const val RECENT_LOCATION_MS = 15L * 60_000L

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

    suspend fun locate(context: Context): LocalPrayerLocation? = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null

        val lastKnown = bestLastKnown(manager)
        if (
            lastKnown != null &&
            System.currentTimeMillis() - lastKnown.time <= RECENT_LOCATION_MS
        ) {
            return@withContext toLocation(context, lastKnown)
        }

        val current = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            currentLocation(context, manager)
        } else {
            null
        }
        val best = current ?: lastKnown ?: return@withContext null
        toLocation(context, best)
    }

    private suspend fun currentLocation(
        context: Context,
        manager: LocationManager,
    ): Location? {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (provider in providers) {
            if (!providerEnabled(manager, provider)) continue
            val location = requestCurrent(context, manager, provider)
            if (location != null) return location
        }
        return null
    }

    private suspend fun requestCurrent(
        context: Context,
        manager: LocationManager,
        provider: String,
    ): Location? = withTimeoutOrNull(CURRENT_LOCATION_TIMEOUT_MS) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                manager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            } catch (_: SecurityException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun bestLastKnown(manager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        return providers.mapNotNull { provider ->
            runCatching {
                if (providerEnabled(manager, provider)) {
                    manager.getLastKnownLocation(provider)
                } else {
                    null
                }
            }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private fun providerEnabled(manager: LocationManager, provider: String): Boolean =
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)

    private fun toLocation(context: Context, location: Location): LocalPrayerLocation =
        LocalPrayerLocation(
            label = reverseGeocode(context, location.latitude, location.longitude),
            latitude = location.latitude,
            longitude = location.longitude,
            timeZone = TimeZone.getDefault().id,
        )

    private fun reverseGeocode(context: Context, latitude: Double, longitude: Double): String {
        val fallback = String.format(Locale.getDefault(), "Lokasi %.4f, %.4f", latitude, longitude)
        if (!Geocoder.isPresent()) return fallback
        return runCatching {
            @Suppress("DEPRECATION")
            val address: Address? = Geocoder(context, Locale.getDefault())
                .getFromLocation(latitude, longitude, 1)
                ?.firstOrNull()
            if (address == null) return@runCatching fallback
            val city = address.locality?.takeIf { it.isNotBlank() }
                ?: address.subAdminArea?.takeIf { it.isNotBlank() }
                ?: address.adminArea?.takeIf { it.isNotBlank() }
                ?: return@runCatching fallback
            val region = address.adminArea?.takeIf { it.isNotBlank() && it != city }
                ?: address.countryName?.takeIf { it.isNotBlank() }
            listOfNotNull(city, region).joinToString(", ")
        }.getOrDefault(fallback)
    }
}
