package com.example.data.repository

import android.content.Context
import com.example.data.fallback.OfflineAdhanCalculator
import com.example.data.local.GeoDistance
import com.example.data.local.NamazVaktiDatabase
import com.example.data.local.TurkeyCityCatalog
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.data.local.entity.EidTimeEntity
import com.example.data.local.entity.ReligiousDayEntity
import com.example.data.remote.AlAdhanApi
import com.example.data.remote.EzanVaktiApi
import com.example.data.remote.EzanVaktiResponseMapper
import com.example.data.remote.ImsakiyemApi
import com.example.data.remote.ImsakiyemResponseMapper
import com.example.data.remote.dto.CityYearTimesDto
import com.example.data.remote.dto.PrayerDayDto
import com.example.domain.model.DataSourceType
import com.example.domain.validation.PrayerTimeValidator
import com.example.domain.validation.ValidationResult
import com.squareup.moshi.Moshi
import java.time.Instant
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

sealed interface SyncOutcome {
    data class Success(val source: DataSourceType, val message: String) : SyncOutcome
    data class NeedsAlAdhanConsent(val city: CityEntity, val year: Int) : SyncOutcome
    data class Failure(val message: String) : SyncOutcome
}

class PrayerTimesRepository(
    private val database: NamazVaktiDatabase,
    private val preferences: UserPreferencesRepository,
    private val imsakiyemApi: ImsakiyemApi,
    private val ezanVaktiApi: EzanVaktiApi,
    private val alAdhanApi: AlAdhanApi,
    private val appContext: Context? = null,
    private val moshi: Moshi? = null,
) {
    private val cityDao = database.cityDao()
    private val prayerTimeDao = database.prayerTimeDao()
    private val religiousDayDao = database.religiousDayDao()

    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow
    val selectedCityFlow: Flow<CityEntity?> = cityDao.observeSelectedCity()
    val savedCitiesFlow: Flow<List<CityEntity>> = cityDao.observeSavedCities()
    val allCitiesFlow: Flow<List<CityEntity>> = cityDao.observeAllCities()

    fun observeDay(cityId: Int, date: LocalDate): Flow<DailyPrayerTimeEntity?> =
        prayerTimeDao.observeDay(cityId, date.toString())

    fun observeMonth(cityId: Int, yearMonth: YearMonth): Flow<List<DailyPrayerTimeEntity>> =
        prayerTimeDao.observeDateRange(
            cityId = cityId,
            startDate = yearMonth.atDay(1).toString(),
            endDate = yearMonth.atEndOfMonth().toString(),
        )

    fun observeEidTimes(cityId: Int, year: Int): Flow<EidTimeEntity?> =
        prayerTimeDao.observeEidTimes(cityId, year)

    fun observeReligiousDays(year: Int): Flow<List<ReligiousDayEntity>> =
        religiousDayDao.observeByYear(year)

    suspend fun initializeIfNeeded() = withContext(Dispatchers.IO) {
        if (cityDao.countCities() == 0) {
            cityDao.upsertCities(TurkeyCityCatalog.seedEntities())
        }
        val selected = cityDao.getSelectedCitySnapshot() ?: run {
            cityDao.selectCity(TurkeyCityCatalog.DEFAULT_CITY_ID)
            cityDao.getSelectedCitySnapshot()
        }
        // Clear any legacy next-year GitHub banner
        preferences.setNextYearWarning(null)
        if (selected != null) {
            val today = LocalDate.now()
            val settings = preferences.getSnapshot()
            val monthlyDue = isMonthlySyncDue(settings.lastSyncEpochMs)
            ensureYearDataAvailable(selected, today.year, forceRemoteRefresh = monthlyDue)
        }
    }

    suspend fun selectCity(cityId: Int): SyncOutcome = withContext(Dispatchers.IO) {
        cityDao.selectCity(cityId)
        val city = cityDao.getCityById(cityId)
            ?: return@withContext SyncOutcome.Failure("Seçilen şehir bulunamadı.")
        val today = LocalDate.now()
        ensureYearDataAvailable(city, today.year, forceRemoteRefresh = false)
    }

    suspend fun removeSavedCity(cityId: Int) = withContext(Dispatchers.IO) {
        cityDao.removeSavedCity(cityId)
    }

    suspend fun selectNearestCityByCoordinates(latitude: Double, longitude: Double): CityEntity? =
        withContext(Dispatchers.IO) {
            val cities = cityDao.getAllCitiesSnapshot()
            val nearest = GeoDistance.findNearestCity(latitude, longitude, cities) ?: return@withContext null
            selectCity(nearest.cityId)
            nearest
        }

    suspend fun respondToAlAdhanConsent(granted: Boolean): SyncOutcome = withContext(Dispatchers.IO) {
        preferences.setAlAdhanConsent(granted)
        val city = cityDao.getSelectedCitySnapshot()
            ?: return@withContext SyncOutcome.Failure("Seçili şehir yok.")
        ensureYearDataAvailable(city, LocalDate.now().year, forceRemoteRefresh = true)
    }

    suspend fun refreshActiveCity(year: Int = LocalDate.now().year): SyncOutcome = withContext(Dispatchers.IO) {
        val city = cityDao.getSelectedCitySnapshot()
            ?: return@withContext SyncOutcome.Failure("Seçili şehir yok.")
        ensureYearDataAvailable(city, year, forceRemoteRefresh = true)
    }

    /**
     * Runs once every 30 days via WorkManager to sync official Diyanet prayer times
     * into the phone's local Room database for all saved cities.
     */
    suspend fun syncAllSavedCitiesInBackground(): Boolean = withContext(Dispatchers.IO) {
        val saved = cityDao.getSavedCitiesSnapshot()
        if (saved.isEmpty()) return@withContext true
        val today = LocalDate.now()
        var allOk = true
        for (city in saved) {
            val res = ensureYearDataAvailable(city, today.year, forceRemoteRefresh = true)
            if (res is SyncOutcome.Failure) allOk = false
        }
        allOk
    }

    /**
     * Phone-first Diyanet Data Resolution Policy (zero GitHub / zero manual config):
     * 1) Local Room cache: if today already has verified official Diyanet data and monthly sync isn't due,
     *    serve immediately 100% offline.
     * 2) Official Diyanet Primary API (ezanvakti.imsakiyem.com — yearly & monthly official Diyanet times).
     * 3) Official Diyanet Mirror API (ezanvakti.emushaf.net — 30-day official Diyanet times).
     * 4) Bundled on-device APK assets (assets/prayer_data/times/{year}/{cityId}.json) if packaged.
     * 5) Emergency offline fallback (AlAdhan if consented, else on-device Adhan Turkey method) ONLY when
     *    completely offline with no cached Diyanet data yet.
     */
    suspend fun ensureYearDataAvailable(
        city: CityEntity,
        year: Int,
        forceRemoteRefresh: Boolean,
    ): SyncOutcome = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val todayCached = prayerTimeDao.getDaySnapshot(city.cityId, today.toString())
        val hasVerifiedDiyanetToday = todayCached?.sourceKey == DataSourceType.DIYANET_STATIC.key

        // Fast path: phone already holds verified official Diyanet data for today & monthly sync not forced
        if (!forceRemoteRefresh && hasVerifiedDiyanetToday) {
            preferences.setNextYearWarning(null)
            return@withContext SyncOutcome.Success(
                DataSourceType.DIYANET_STATIC,
                "Diyanet vakitleri telefon önbelleğinden hazır.",
            )
        }

        // First ensure full-year calendar baseline exists locally on the phone so monthly calendar is never empty,
        // then immediately overwrite with official Diyanet times from the network.
        val expectedDays = if (Year.isLeap(year.toLong())) 366 else 365
        if (prayerTimeDao.countDaysForYear(city.cityId, year) < expectedDays &&
            city.latitude != null && city.longitude != null
        ) {
            val baseline = OfflineAdhanCalculator.calculateYearEntities(
                cityId = city.cityId,
                cityName = city.cityName,
                stateName = city.stateName,
                latitude = city.latitude,
                longitude = city.longitude,
                year = year,
            )
            // Insert baseline only for missing dates without clobbering existing Diyanet rows if any
            if (prayerTimeDao.countDaysForYear(city.cityId, year) == 0) {
                prayerTimeDao.upsertDays(baseline)
            }
        }

        // 1. Official Diyanet Primary Source: Imsakiyem (full year, official Diyanet data)
        val imsakiyemResult = tryFetchDiyanetFromImsakiyem(city, today)
        if (imsakiyemResult is SyncOutcome.Success) {
            preferences.recordSyncTimestamp(System.currentTimeMillis())
            preferences.setNextYearWarning(null)
            return@withContext imsakiyemResult
        }

        // 2. Official Diyanet Mirror Source: EzanVakti emushaf.net (30-day official Diyanet data)
        val emushafResult = tryFetchDiyanetFromEmushaf(city, today)
        if (emushafResult is SyncOutcome.Success) {
            preferences.recordSyncTimestamp(System.currentTimeMillis())
            preferences.setNextYearWarning(null)
            return@withContext emushafResult
        }

        // 3. Optional bundled on-device APK Diyanet asset pack if present
        val assetResult = tryLoadBundledAssetYear(city, year)
        if (assetResult is SyncOutcome.Success) {
            preferences.recordSyncTimestamp(System.currentTimeMillis())
            preferences.setNextYearWarning(null)
            return@withContext assetResult
        }

        // If device is offline but still has previously synced Diyanet data for today, keep using it!
        if (hasVerifiedDiyanetToday) {
            return@withContext SyncOutcome.Success(
                DataSourceType.DIYANET_STATIC,
                "Çevrimdışı: kayıtlı Diyanet vakitleri gösteriliyor.",
            )
        }

        // 4. Optional AlAdhan fallback (only if user explicitly turned it on in Settings)
        val settings = preferences.getSnapshot()
        if (settings.alAdhanConsent == true && city.latitude != null && city.longitude != null) {
            val alAdhanResult = tryFetchAlAdhanYear(city, year)
            if (alAdhanResult is SyncOutcome.Success) {
                preferences.recordSyncTimestamp(System.currentTimeMillis())
                return@withContext alAdhanResult
            }
        }

        // 5. Offline emergency fallback already seeded in Room -> never crashes in airplane mode
        if (prayerTimeDao.getDaySnapshot(city.cityId, today.toString()) != null) {
            return@withContext SyncOutcome.Success(
                DataSourceType.OFFLINE_ADHAN_FALLBACK,
                "İnternet bağlantısı yok; geçici çevrimdışı vakit gösteriliyor.",
            )
        }

        SyncOutcome.Failure("Diyanet vakitleri alınamadı. İnternet bağlantınızı kontrol edip tekrar deneyin.")
    }

    private suspend fun tryFetchDiyanetFromImsakiyem(
        city: CityEntity,
        today: LocalDate,
    ): SyncOutcome {
        val nowUtc = Instant.now().toString()
        val rawBody = runCatching { imsakiyemApi.getYearlyTimesRaw(city.cityId).string() }.getOrNull()
            ?: runCatching { imsakiyemApi.getMonthlyTimesRaw(city.cityId).string() }.getOrNull()
            ?: return SyncOutcome.Failure("Diyanet (İmsakiyem) servisine ulaşılamadı.")

        val mapped = ImsakiyemResponseMapper.parseAndValidate(city.cityId, rawBody, nowUtc)
        if (mapped.isEmpty()) {
            return SyncOutcome.Failure("Diyanet (İmsakiyem) verisi doğrulanamadı.")
        }

        prayerTimeDao.upsertDays(mapped)

        // Confirm today's date was covered by the returned Diyanet range
        val coversToday = mapped.any { it.date == today.toString() }
        return if (coversToday) {
            SyncOutcome.Success(
                DataSourceType.DIYANET_STATIC,
                "Diyanet namaz vakitleri eşitlendi (${mapped.size} gün telefona kaydedildi).",
            )
        } else {
            SyncOutcome.Failure("Diyanet yanıtı bugünün tarihini içermiyor.")
        }
    }

    private suspend fun tryFetchDiyanetFromEmushaf(
        city: CityEntity,
        today: LocalDate,
    ): SyncOutcome {
        return try {
            val rawDays = ezanVaktiApi.getMonthlyTimes(city.cityId)
            val nowUtc = Instant.now().toString()
            val mapped = EzanVaktiResponseMapper.mapAndValidate(city.cityId, rawDays, nowUtc)
            if (mapped.isEmpty()) {
                return SyncOutcome.Failure("Diyanet (EzanVakti) yanıtı boş veya geçersiz.")
            }
            prayerTimeDao.upsertDays(mapped)
            val coversToday = mapped.any { it.date == today.toString() }
            if (coversToday) {
                SyncOutcome.Success(
                    DataSourceType.DIYANET_STATIC,
                    "Diyanet aylık vakitleri eşitlendi (${mapped.size} gün telefona kaydedildi).",
                )
            } else {
                SyncOutcome.Failure("Diyanet aylık yanıtı bugünün tarihini kapsamıyor.")
            }
        } catch (e: Exception) {
            SyncOutcome.Failure("Diyanet servisine erişilemedi: ${e.localizedMessage ?: "Bağlantı hatası"}")
        }
    }

    private suspend fun tryLoadBundledAssetYear(city: CityEntity, year: Int): SyncOutcome {
        val ctx = appContext ?: return SyncOutcome.Failure("Yerel paket yok.")
        val jsonEngine = moshi ?: return SyncOutcome.Failure("Yerel paket yok.")
        return runCatching {
            val path = "prayer_data/times/$year/${city.cityId}.json"
            val raw = ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val dto = jsonEngine.adapter(CityYearTimesDto::class.java).fromJson(raw)
                ?: return SyncOutcome.Failure("Yerel Diyanet paketi okunamadı.")
            if (PrayerTimeValidator.validateCityYear(dto) is ValidationResult.Invalid) {
                return SyncOutcome.Failure("Yerel Diyanet paketi doğrulamadan geçemedi.")
            }
            val entities = dto.days.map { day ->
                DailyPrayerTimeEntity(
                    cityId = city.cityId,
                    year = year,
                    date = day.date,
                    hijriDate = day.hijriDate,
                    hijriDay = day.hijriDay,
                    hijriMonth = day.hijriMonth,
                    hijriYear = day.hijriYear,
                    imsak = day.imsak,
                    gunes = day.gunes,
                    ogle = day.ogle,
                    ikindi = day.ikindi,
                    aksam = day.aksam,
                    yatsi = day.yatsi,
                    qiblaTime = day.qiblaTime,
                    sourceKey = DataSourceType.DIYANET_STATIC.key,
                    updatedAtUtc = dto.generatedAtUtc,
                )
            }
            prayerTimeDao.upsertDays(entities)
            SyncOutcome.Success(
                DataSourceType.DIYANET_STATIC,
                "Cihaz içi Diyanet paketi yüklendi.",
            )
        }.getOrElse {
            SyncOutcome.Failure("Cihaz içi paket bulunamadı.")
        }
    }

    private suspend fun tryFetchAlAdhanYear(city: CityEntity, year: Int): SyncOutcome {
        val lat = city.latitude ?: return SyncOutcome.Failure("Koordinat eksik.")
        val lon = city.longitude ?: return SyncOutcome.Failure("Koordinat eksik.")
        return try {
            val response = alAdhanApi.getAnnualCalendar(year = year, latitude = lat, longitude = lon, method = 13)
            val nowUtc = Instant.now().toString()
            val mappedDays = response.data
                .toSortedMap(compareBy { it.toIntOrNull() ?: 99 })
                .values
                .flatten()
                .map { item ->
                    val isoDate = convertDmyToIso(item.date.gregorian.date)
                    val hDay = item.date.hijri.day.toIntOrNull()
                    val hMonth = item.date.hijri.month.number
                    val hYear = item.date.hijri.year.toIntOrNull()
                    val hijriText = if (hDay != null && hYear != null) {
                        OfflineAdhanCalculator.formatTurkishHijri(hDay, hMonth, hYear)
                    } else {
                        "${item.date.hijri.day} ${item.date.hijri.year}"
                    }
                    PrayerDayDto(
                        date = isoDate,
                        hijriDate = hijriText,
                        hijriDay = hDay,
                        hijriMonth = hMonth,
                        hijriYear = hYear,
                        imsak = stripTimezoneSuffix(item.timings.fajr),
                        gunes = stripTimezoneSuffix(item.timings.sunrise),
                        ogle = stripTimezoneSuffix(item.timings.dhuhr),
                        ikindi = stripTimezoneSuffix(item.timings.asr),
                        aksam = stripTimezoneSuffix(item.timings.maghrib),
                        yatsi = stripTimezoneSuffix(item.timings.isha),
                    )
                }
                .sortedBy { it.date }

            val candidate = CityYearTimesDto(
                schemaVersion = 1,
                source = DataSourceType.ALADHAN_FALLBACK.key,
                cityId = city.cityId,
                cityName = city.cityName,
                stateName = city.stateName,
                year = year,
                timezone = "Europe/Istanbul",
                generatedAtUtc = nowUtc,
                sha256 = "0".repeat(64),
                days = mappedDays,
            )
            if (PrayerTimeValidator.validateCityYear(candidate) is ValidationResult.Invalid) {
                return SyncOutcome.Failure("AlAdhan verisi doğrulamadan geçemedi.")
            }

            prayerTimeDao.upsertDays(
                mappedDays.map { d ->
                    DailyPrayerTimeEntity(
                        cityId = city.cityId,
                        year = year,
                        date = d.date,
                        hijriDate = d.hijriDate,
                        hijriDay = d.hijriDay,
                        hijriMonth = d.hijriMonth,
                        hijriYear = d.hijriYear,
                        imsak = d.imsak,
                        gunes = d.gunes,
                        ogle = d.ogle,
                        ikindi = d.ikindi,
                        aksam = d.aksam,
                        yatsi = d.yatsi,
                        sourceKey = DataSourceType.ALADHAN_FALLBACK.key,
                        updatedAtUtc = nowUtc,
                    )
                },
            )
            SyncOutcome.Success(
                DataSourceType.ALADHAN_FALLBACK,
                "Yedek AlAdhan verisi önbelleğe alındı.",
            )
        } catch (e: Exception) {
            SyncOutcome.Failure("AlAdhan bağlantısı başarısız: ${e.localizedMessage ?: "Ağ hatası"}")
        }
    }

    private fun isMonthlySyncDue(lastSyncEpochMillis: Long): Boolean {
        if (lastSyncEpochMillis <= 0L) return true
        val elapsedMillis = System.currentTimeMillis() - lastSyncEpochMillis
        return elapsedMillis >= TimeUnit.DAYS.toMillis(30L)
    }

    private fun stripTimezoneSuffix(raw: String): String =
        raw.trim().substringBefore(" ").take(5)

    private fun convertDmyToIso(dmy: String): String {
        val parts = dmy.trim().split("-")
        return if (parts.size == 3 && parts[0].length == 2) {
            "${parts[2]}-${parts[1]}-${parts[0]}"
        } else {
            dmy.trim()
        }
    }
}
