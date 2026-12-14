package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.data.local.entity.EidTimeEntity
import com.example.data.local.entity.IlmihalEntryEntity
import com.example.data.local.entity.ReligiousDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CityDao {
    @Query("SELECT * FROM cities ORDER BY stateName ASC, cityName ASC")
    fun observeAllCities(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities ORDER BY stateName ASC, cityName ASC")
    suspend fun getAllCitiesSnapshot(): List<CityEntity>

    @Query("SELECT COUNT(*) FROM cities")
    suspend fun countCities(): Int

    @Query("SELECT * FROM cities WHERE isSaved = 1 ORDER BY isSelected DESC, cityName ASC")
    fun observeSavedCities(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities WHERE isSaved = 1 ORDER BY isSelected DESC, cityName ASC")
    suspend fun getSavedCitiesSnapshot(): List<CityEntity>

    @Query("SELECT * FROM cities WHERE isSelected = 1 LIMIT 1")
    fun observeSelectedCity(): Flow<CityEntity?>

    @Query("SELECT * FROM cities WHERE isSelected = 1 LIMIT 1")
    suspend fun getSelectedCitySnapshot(): CityEntity?

    @Query("SELECT * FROM cities WHERE cityId = :cityId LIMIT 1")
    suspend fun getCityById(cityId: Int): CityEntity?

    @Query(
        "SELECT * FROM cities WHERE normalizedName LIKE '%' || :query || '%' " +
            "OR LOWER(stateName) LIKE '%' || :query || '%' ORDER BY stateName ASC, cityName ASC"
    )
    fun searchCities(query: String): Flow<List<CityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCities(cities: List<CityEntity>)

    @Query("UPDATE cities SET isSelected = CASE WHEN cityId = :cityId THEN 1 ELSE 0 END, isSaved = CASE WHEN cityId = :cityId THEN 1 ELSE isSaved END")
    suspend fun selectCity(cityId: Int)

    @Query("UPDATE cities SET isSaved = 1 WHERE cityId = :cityId")
    suspend fun markCitySaved(cityId: Int)

    @Query("UPDATE cities SET isSaved = 0 WHERE cityId = :cityId AND isSelected = 0")
    suspend fun removeSavedCity(cityId: Int)
}

@Dao
interface PrayerTimeDao {
    @Query("SELECT * FROM daily_prayer_times WHERE cityId = :cityId AND date = :date LIMIT 1")
    fun observeDay(cityId: Int, date: String): Flow<DailyPrayerTimeEntity?>

    @Query("SELECT * FROM daily_prayer_times WHERE cityId = :cityId AND date = :date LIMIT 1")
    suspend fun getDaySnapshot(cityId: Int, date: String): DailyPrayerTimeEntity?

    @Query("SELECT * FROM daily_prayer_times WHERE cityId = :cityId AND date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeDateRange(cityId: Int, startDate: String, endDate: String): Flow<List<DailyPrayerTimeEntity>>

    @Query("SELECT * FROM daily_prayer_times WHERE cityId = :cityId AND date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getDateRangeSnapshot(cityId: Int, startDate: String, endDate: String): List<DailyPrayerTimeEntity>

    @Query("SELECT COUNT(*) FROM daily_prayer_times WHERE cityId = :cityId AND year = :year")
    suspend fun countDaysForYear(cityId: Int, year: Int): Int

    @Query("SELECT sourceKey FROM daily_prayer_times WHERE cityId = :cityId AND year = :year LIMIT 1")
    suspend fun getSourceForYear(cityId: Int, year: Int): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDays(days: List<DailyPrayerTimeEntity>)

    @Query("DELETE FROM daily_prayer_times WHERE cityId = :cityId AND year = :year")
    suspend fun deleteYear(cityId: Int, year: Int)

    @Transaction
    suspend fun replaceCityYear(cityId: Int, year: Int, days: List<DailyPrayerTimeEntity>) {
        deleteYear(cityId, year)
        upsertDays(days)
    }

    @Query("SELECT * FROM eid_times WHERE cityId = :cityId AND year = :year LIMIT 1")
    fun observeEidTimes(cityId: Int, year: Int): Flow<EidTimeEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEidTimes(eidTime: EidTimeEntity)
}

@Dao
interface ReligiousDayDao {
    @Query("SELECT * FROM religious_days WHERE year = :year ORDER BY date ASC")
    fun observeByYear(year: Int): Flow<List<ReligiousDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(days: List<ReligiousDayEntity>)
}

@Dao
interface IlmihalDao {
    @Query("SELECT * FROM ilmihal_entries ORDER BY topicKey ASC, title ASC")
    fun observeAll(): Flow<List<IlmihalEntryEntity>>

    @Query("SELECT * FROM ilmihal_entries WHERE isBookmarked = 1 ORDER BY title ASC")
    fun observeBookmarked(): Flow<List<IlmihalEntryEntity>>

    @Query("UPDATE ilmihal_entries SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<IlmihalEntryEntity>)
}
