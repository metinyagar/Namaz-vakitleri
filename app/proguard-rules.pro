# Namaz Vakti release keep rules for R8 / ProGuard (Google Play AAB / APK)

# Keep Moshi / Retrofit DTOs and JSON models
-keep class com.example.data.remote.dto.** { *; }
-keep class com.example.data.remote.EzanVaktiDayDto { *; }
-keep class com.example.ilmihal.IlmihalPackDto { *; }
-keep class com.example.ilmihal.IlmihalPackEntryDto { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# Keep Retrofit service interfaces
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class com.example.data.remote.*Api { *; }

# Keep Glance AppWidget receiver & workers
-keep class com.example.widget.NamazVaktiWidgetReceiver { *; }
-keep class com.example.data.worker.PrayerDataSyncWorker { *; }
