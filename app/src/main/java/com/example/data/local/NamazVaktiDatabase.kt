package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.CityDao
import com.example.data.local.dao.IlmihalDao
import com.example.data.local.dao.PrayerTimeDao
import com.example.data.local.dao.ReligiousDayDao
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.DailyPrayerTimeEntity
import com.example.data.local.entity.EidTimeEntity
import com.example.data.local.entity.IlmihalEntryEntity
import com.example.data.local.entity.ReligiousDayEntity

@Database(
    entities = [
        CityEntity::class,
        DailyPrayerTimeEntity::class,
        EidTimeEntity::class,
        ReligiousDayEntity::class,
        IlmihalEntryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NamazVaktiDatabase : RoomDatabase() {
    abstract fun cityDao(): CityDao
    abstract fun prayerTimeDao(): PrayerTimeDao
    abstract fun religiousDayDao(): ReligiousDayDao
    abstract fun ilmihalDao(): IlmihalDao

    companion object {
        private const val DB_NAME = "namaz_vakti.db"

        @Volatile
        private var instance: NamazVaktiDatabase? = null

        fun getInstance(context: Context): NamazVaktiDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NamazVaktiDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
