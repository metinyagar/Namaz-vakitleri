package com.example

import android.app.Application
import com.example.alarm.AlarmNotificationHelper
import com.example.alarm.AlarmPreferencesRepository
import com.example.alarm.PrayerAlarmScheduler
import com.example.data.local.NamazVaktiDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.AlAdhanApi
import com.example.data.remote.EzanVaktiApi
import com.example.data.remote.ImsakiyemApi
import com.example.data.repository.PrayerTimesRepository
import com.example.data.worker.PrayerDataSyncWorker
import com.example.ibadet.IbadetTrackerRepository
import com.example.ilmihal.IlmihalRepository
import com.example.mosques.NearbyMosquesRepository
import com.example.update.AppUpdateRepository
import com.example.weather.WeatherRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class NamazVaktiApplication : Application() {

    lateinit var database: NamazVaktiDatabase
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var prayerTimesRepository: PrayerTimesRepository
        private set

    lateinit var alarmPreferencesRepository: AlarmPreferencesRepository
        private set

    lateinit var prayerAlarmScheduler: PrayerAlarmScheduler
        private set

    lateinit var ilmihalRepository: IlmihalRepository
        private set

    lateinit var ibadetTrackerRepository: IbadetTrackerRepository
        private set

    lateinit var nearbyMosquesRepository: NearbyMosquesRepository
        private set

    lateinit var weatherRepository: WeatherRepository
        private set

    lateinit var appUpdateRepository: AppUpdateRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AlarmNotificationHelper.ensureChannels(this)

        database = NamazVaktiDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        alarmPreferencesRepository = AlarmPreferencesRepository(this)
        ilmihalRepository = IlmihalRepository(database.ilmihalDao())
        ibadetTrackerRepository = IbadetTrackerRepository(this)
        prayerAlarmScheduler = PrayerAlarmScheduler(
            context = this,
            database = database,
            alarmPreferences = alarmPreferencesRepository,
        )

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

        nearbyMosquesRepository = NearbyMosquesRepository(okHttpClient = okHttp)
        weatherRepository = WeatherRepository(okHttpClient = okHttp)
        appUpdateRepository = AppUpdateRepository(okHttpClient = okHttp)

        val imsakiyemApi = Retrofit.Builder()
            .baseUrl("https://ezanvakti.imsakiyem.com/")
            .client(okHttp)
            .build()
            .create(ImsakiyemApi::class.java)

        val ezanVaktiApi = Retrofit.Builder()
            .baseUrl("https://ezanvakti.emushaf.net/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(EzanVaktiApi::class.java)

        val alAdhanApi = Retrofit.Builder()
            .baseUrl("https://api.aladhan.com/")
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AlAdhanApi::class.java)

        prayerTimesRepository = PrayerTimesRepository(
            database = database,
            preferences = preferencesRepository,
            imsakiyemApi = imsakiyemApi,
            ezanVaktiApi = ezanVaktiApi,
            alAdhanApi = alAdhanApi,
            appContext = this,
            moshi = moshi,
        )

        PrayerDataSyncWorker.schedulePeriodicSync(this)
    }
}
