package id.or.id.masjidabudzar

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerAdjustments
import com.batoulapps.adhan.PrayerTimes as AdhanPrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lokasi yang dipakai untuk jadwal shalat lokal. Disimpan terpisah dari data
 * masjid supaya identitas masjid (imam, kajian, donasi) tidak ikut berubah.
 */
data class LocalPrayerLocation(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val timeZone: String,
) {
    val zone: ZoneId get() = LocalPrayerTimes.zoneOf(timeZone)

    val coordinatesLabel: String
        get() = String.format(Locale.ROOT, "%.4f, %.4f", latitude, longitude)

    companion object {
        fun fromPrefs(prefs: AppPrefs): LocalPrayerLocation? {
            if (prefs.localLocationLabel.isBlank()) return null
            if (!prefs.localLatitude.isFinite() || prefs.localLatitude !in -90.0..90.0) return null
            if (!prefs.localLongitude.isFinite() || prefs.localLongitude !in -180.0..180.0) return null
            return LocalPrayerLocation(
                label = prefs.localLocationLabel.trim(),
                latitude = prefs.localLatitude,
                longitude = prefs.localLongitude,
                timeZone = prefs.localTimeZone.ifBlank { LocalPrayerTimes.DEFAULT_ZONE },
            )
        }
    }
}

/** Waktu shalat satu hari, disimpan sebagai instant absolut. */
data class LocalDayTimes(
    val date: LocalDate,
    val fajrMillis: Long,
    val sunriseMillis: Long,
    val dhuhrMillis: Long,
    val asrMillis: Long,
    val maghribMillis: Long,
    val ishaMillis: Long,
) {
    val imsakMillis: Long get() = fajrMillis - 10L * 60_000L
}

object LocalPrayerTimes {
    const val DEFAULT_ZONE = "Asia/Jakarta"

    private const val DEFAULT_IQAMAH_DELAY = 20
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale("id"))
    private val prayerOrder = listOf(
        "fajr" to "Shubuh",
        "dhuhr" to "Dzuhur",
        "asr" to "Ashar",
        "maghrib" to "Maghrib",
        "isha" to "Isya",
    )

    fun zoneOf(raw: String?): ZoneId = runCatching {
        if (raw.isNullOrBlank()) ZoneId.of(DEFAULT_ZONE) else ZoneId.of(raw)
    }.getOrDefault(ZoneId.of(DEFAULT_ZONE))

    fun zoneLabel(raw: String?): String = zoneLabel(zoneOf(raw))

    fun zoneLabel(zone: ZoneId): String = when (zone.id) {
        "Asia/Jakarta" -> "WIB"
        "Asia/Makassar" -> "WITA"
        "Asia/Jayapura" -> "WIT"
        else -> zone.id
    }

    /** Daftar kota Indonesia untuk mode tanpa GPS. */
    fun indonesianCities(): List<LocalPrayerLocation> = CITIES

    /**
     * Perhitungan Kemenag RI: metode Singapore (Shubuh 20°, Isya 18°) dengan
     * ihtiyat +2 menit pada shalat fardhu. Imsak = Shubuh - 10 menit.
     */
    fun calculate(location: LocalPrayerLocation, date: LocalDate): LocalDayTimes? {
        val params = CalculationMethod.SINGAPORE.getParameters().apply {
            madhab = Madhab.SHAFI
            // Urutan konstruktor Java: fajr, sunrise, dhuhr, asr, maghrib, isha.
            methodAdjustments = PrayerAdjustments(2, 0, 2, 2, 2, 2)
        }
        val times = AdhanPrayerTimes(
            Coordinates(location.latitude, location.longitude),
            DateComponents(date.year, date.monthValue, date.dayOfMonth),
            params,
        )
        val fajr = times.fajr?.time ?: return null
        val sunrise = times.sunrise?.time ?: return null
        val dhuhr = times.dhuhr?.time ?: return null
        val asr = times.asr?.time ?: return null
        val maghrib = times.maghrib?.time ?: return null
        val isha = times.isha?.time ?: return null
        return LocalDayTimes(
            date = date,
            fajrMillis = fajr,
            sunriseMillis = sunrise,
            dhuhrMillis = dhuhr,
            asrMillis = asr,
            maghribMillis = maghrib,
            ishaMillis = isha,
        )
    }

    /**
     * Overlay jadwal lokal ke snapshot server. Data masjid tetap utuh; hanya
     * waktu shalat, iqamah, tanggal, dan penanda lokasi yang diganti.
     */
    fun overlayAll(
        base: List<TvData>,
        location: LocalPrayerLocation,
        now: Long = System.currentTimeMillis(),
    ): List<TvData> {
        val zone = location.zone
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val todayTimes = calculate(location, today) ?: return base
        val tomorrow = today.plusDays(1)
        val tomorrowTimes = calculate(location, tomorrow) ?: return base
        val todayTemplate = base.getOrNull(0) ?: TvData()
        val tomorrowTemplate = base.getOrNull(1) ?: todayTemplate
        return listOf(
            overlayDay(todayTemplate, location, today, todayTimes, now),
            overlayDay(tomorrowTemplate, location, tomorrow, tomorrowTimes, now),
        )
    }

    /** Snapshot yang sudah disesuaikan dengan pengaturan lokal pengguna. */
    fun overlayForPrefs(
        base: List<TvData>,
        prefs: AppPrefs,
        now: Long = System.currentTimeMillis() + prefs.clockOffset,
    ): List<TvData> {
        if (!prefs.localMode) return base
        val location = LocalPrayerLocation.fromPrefs(prefs) ?: return base
        return overlayAll(base, location, now)
    }

    private fun overlayDay(
        base: TvData,
        location: LocalPrayerLocation,
        date: LocalDate,
        times: LocalDayTimes,
        now: Long,
    ): TvData {
        val zone = location.zone
        val delays = iqamahDelays(base)
        val events = prayerOrder.map { (key, label) ->
            val adhan = adhanMillis(times, key)
            val delay = delays[key] ?: DEFAULT_IQAMAH_DELAY
            val iqamah = adhan + delay * 60_000L
            IqamahEvent(
                key = key,
                label = label,
                adhanTime = formatTime(adhan, zone),
                iqamahTime = formatTime(iqamah, zone),
                adhanTarget = Instant.ofEpochMilli(adhan).toString(),
                iqamahTarget = Instant.ofEpochMilli(iqamah).toString(),
                mode = "DELAY_MINUTES",
                delayMinutes = delay,
                fixedIqamahTime = null,
            )
        }

        val weekPairs = (0L..6L).mapNotNull { offset ->
            calculate(location, date.plusDays(offset))?.let { day -> day to day.toPrayerDay(zone) }
        }
        val nextDay = weekPairs.getOrNull(1)?.first

        val currentEvent = events.firstOrNull { event ->
            (ApiParser.instant(event.iqamahTarget) ?: 0L) > now
        }
        val nextPrayer = if (currentEvent != null) {
            NextPrayer(
                key = currentEvent.key,
                label = currentEvent.label,
                time = currentEvent.adhanTime,
                target = currentEvent.adhanTarget,
                tomorrow = false,
            )
        } else if (nextDay != null) {
            NextPrayer(
                key = "fajr",
                label = "Shubuh",
                time = formatTime(nextDay.fajrMillis, zone),
                target = Instant.ofEpochMilli(nextDay.fajrMillis).toString(),
                tomorrow = true,
            )
        } else {
            NextPrayer()
        }

        val nextIqamah = currentEvent?.let { event ->
            val adhan = ApiParser.instant(event.adhanTarget) ?: 0L
            val iqamah = ApiParser.instant(event.iqamahTarget) ?: 0L
            NextIqamah(
                label = event.label,
                adhanTime = event.adhanTime,
                iqamahTime = event.iqamahTime,
                adhanTarget = event.adhanTarget,
                iqamahTarget = event.iqamahTarget,
                isBetweenAdhanAndIqamah = now >= adhan && now < iqamah,
            )
        }

        return base.copy(
            today = date.toString(),
            isFriday = date.dayOfWeek == DayOfWeek.FRIDAY,
            prayerTimes = times.toPrayerTimes(zone),
            prayerTimesWeek = weekPairs.map { it.second },
            iqamahEvents = events,
            nextPrayer = nextPrayer,
            nextIqamah = nextIqamah,
            localMode = true,
            locationLabel = location.label,
            timeZone = zone.id,
        )
    }

    /**
     * Jeda iqamah diambil dari aturan masjid. Waktu tetap (FIXED_TIME) tidak
     * bisa dipakai di lokasi lain, jadi jarak adzan→iqamah yang tersimpan
     * dijadikan jeda menit.
     */
    private fun iqamahDelays(base: TvData): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for (event in base.iqamahEvents) {
            val key = event.key.trim().lowercase(Locale.ROOT)
            if (key.isBlank()) continue
            val adhan = ApiParser.instant(event.adhanTarget)
            val iqamah = ApiParser.instant(event.iqamahTarget)
            val derived = if (adhan != null && iqamah != null && iqamah > adhan) {
                ((iqamah - adhan) / 60_000L).toInt()
            } else {
                DEFAULT_IQAMAH_DELAY
            }
            val delay = if (
                event.mode.equals("DELAY_MINUTES", ignoreCase = true) &&
                (event.delayMinutes ?: 0) > 0
            ) {
                event.delayMinutes ?: derived
            } else {
                derived
            }
            result[key] = delay.coerceIn(1, 180)
        }
        return result
    }

    private fun LocalDayTimes.toPrayerDay(zone: ZoneId): PrayerDay = PrayerDay(
        date = date.toString(),
        imsak = formatTime(imsakMillis, zone),
        fajr = formatTime(fajrMillis, zone),
        sunrise = formatTime(sunriseMillis, zone),
        dhuhr = formatTime(dhuhrMillis, zone),
        asr = formatTime(asrMillis, zone),
        maghrib = formatTime(maghribMillis, zone),
        isha = formatTime(ishaMillis, zone),
    )

    private fun LocalDayTimes.toPrayerTimes(zone: ZoneId): PrayerTimes = PrayerTimes(
        imsak = formatTime(imsakMillis, zone),
        fajr = formatTime(fajrMillis, zone),
        sunrise = formatTime(sunriseMillis, zone),
        dhuhr = formatTime(dhuhrMillis, zone),
        asr = formatTime(asrMillis, zone),
        maghrib = formatTime(maghribMillis, zone),
        isha = formatTime(ishaMillis, zone),
    )

    private fun adhanMillis(times: LocalDayTimes, key: String): Long = when (key) {
        "fajr" -> times.fajrMillis
        "dhuhr" -> times.dhuhrMillis
        "asr" -> times.asrMillis
        "maghrib" -> times.maghribMillis
        "isha" -> times.ishaMillis
        else -> times.fajrMillis
    }

    private fun formatTime(epochMillis: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).format(timeFormat)

    private val CITIES = listOf(
        // WIB
        LocalPrayerLocation("Banda Aceh", 5.5483, 95.3238, "Asia/Jakarta"),
        LocalPrayerLocation("Medan", 3.5952, 98.6722, "Asia/Jakarta"),
        LocalPrayerLocation("Padang", -0.9471, 100.4172, "Asia/Jakarta"),
        LocalPrayerLocation("Pekanbaru", 0.5071, 101.4478, "Asia/Jakarta"),
        LocalPrayerLocation("Jambi", -1.6101, 103.6131, "Asia/Jakarta"),
        LocalPrayerLocation("Palembang", -2.9761, 104.7754, "Asia/Jakarta"),
        LocalPrayerLocation("Bengkulu", -3.8004, 102.2655, "Asia/Jakarta"),
        LocalPrayerLocation("Bandar Lampung", -5.3971, 105.2668, "Asia/Jakarta"),
        LocalPrayerLocation("Pangkal Pinang", -2.1316, 106.1169, "Asia/Jakarta"),
        LocalPrayerLocation("Tanjung Pinang", 0.9186, 104.4666, "Asia/Jakarta"),
        LocalPrayerLocation("Batam", 1.1301, 104.0529, "Asia/Jakarta"),
        LocalPrayerLocation("Jakarta", -6.2088, 106.8456, "Asia/Jakarta"),
        LocalPrayerLocation("Bogor", -6.5971, 106.8060, "Asia/Jakarta"),
        LocalPrayerLocation("Depok", -6.4025, 106.7942, "Asia/Jakarta"),
        LocalPrayerLocation("Tangerang", -6.1783, 106.6319, "Asia/Jakarta"),
        LocalPrayerLocation("Bekasi", -6.2383, 106.9756, "Asia/Jakarta"),
        LocalPrayerLocation("Serang", -6.1104, 106.1503, "Asia/Jakarta"),
        LocalPrayerLocation("Bandung", -6.9175, 107.6191, "Asia/Jakarta"),
        LocalPrayerLocation("Tasikmalaya", -7.3274, 108.2207, "Asia/Jakarta"),
        LocalPrayerLocation("Cirebon", -6.7320, 108.5523, "Asia/Jakarta"),
        LocalPrayerLocation("Purwokerto", -7.4245, 109.2396, "Asia/Jakarta"),
        LocalPrayerLocation("Semarang", -6.9667, 110.4167, "Asia/Jakarta"),
        LocalPrayerLocation("Yogyakarta", -7.7956, 110.3695, "Asia/Jakarta"),
        LocalPrayerLocation("Surakarta", -7.5755, 110.8243, "Asia/Jakarta"),
        LocalPrayerLocation("Madiun", -7.6311, 111.5300, "Asia/Jakarta"),
        LocalPrayerLocation("Kediri", -7.8480, 112.0178, "Asia/Jakarta"),
        LocalPrayerLocation("Surabaya", -7.2575, 112.7521, "Asia/Jakarta"),
        LocalPrayerLocation("Malang", -7.9666, 112.6326, "Asia/Jakarta"),
        LocalPrayerLocation("Jember", -8.1845, 113.6681, "Asia/Jakarta"),
        LocalPrayerLocation("Banyuwangi", -8.2192, 114.3691, "Asia/Jakarta"),
        LocalPrayerLocation("Pontianak", -0.0263, 109.3425, "Asia/Jakarta"),
        // WITA
        LocalPrayerLocation("Denpasar", -8.6705, 115.2126, "Asia/Makassar"),
        LocalPrayerLocation("Mataram", -8.5833, 116.1167, "Asia/Makassar"),
        LocalPrayerLocation("Banjarmasin", -3.3186, 114.5944, "Asia/Makassar"),
        LocalPrayerLocation("Balikpapan", -1.2379, 116.8529, "Asia/Makassar"),
        LocalPrayerLocation("Samarinda", -0.5022, 117.1536, "Asia/Makassar"),
        LocalPrayerLocation("Makassar", -5.1477, 119.4327, "Asia/Makassar"),
        LocalPrayerLocation("Palu", -0.8917, 119.8707, "Asia/Makassar"),
        LocalPrayerLocation("Kendari", -3.9722, 122.5149, "Asia/Makassar"),
        LocalPrayerLocation("Manado", 1.4748, 124.8421, "Asia/Makassar"),
        LocalPrayerLocation("Gorontalo", 0.5435, 123.0568, "Asia/Makassar"),
        LocalPrayerLocation("Kupang", -10.1772, 123.6070, "Asia/Makassar"),
        // WIT
        LocalPrayerLocation("Ambon", -3.6954, 128.1814, "Asia/Jayapura"),
        LocalPrayerLocation("Ternate", 0.7900, 127.3845, "Asia/Jayapura"),
        LocalPrayerLocation("Sorong", -0.8762, 131.2558, "Asia/Jayapura"),
        LocalPrayerLocation("Manokwari", -0.8615, 134.0620, "Asia/Jayapura"),
        LocalPrayerLocation("Jayapura", -2.5916, 140.6690, "Asia/Jayapura"),
    )
}
