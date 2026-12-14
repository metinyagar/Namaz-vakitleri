package com.example.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

enum class OemFamily(
    val displayName: String,
    val steps: List<String>,
) {
    XIAOMI(
        displayName = "Xiaomi / Redmi / POCO (MIUI & HyperOS)",
        steps = listOf(
            "Ayarlar → Uygulamalar → Uygulamaları Yönet → Namaz Vakti ekranını açın.",
            "\"Otomatik Başlatma\" (Autostart) seçeneğini etkinleştirin.",
            "\"Pil Tasarrufu\" bölümünden \"Kısıtlama Yok\" seçeneğini işaretleyin.",
            "\"Diğer İzinler\" altından \"Kilit ekranında göster\" ve \"Arka planda çalışırken açılır pencereleri göster\" izinlerini açın.",
        ),
    ),
    SAMSUNG(
        displayName = "Samsung (One UI)",
        steps = listOf(
            "Ayarlar → Uygulamalar → Namaz Vakti → Pil menüsüne girin.",
            "Pil kullanımını \"Kısıtlanmamış\" olarak ayarlayın.",
            "Ayarlar → Pil ve Cihaz Bakımı → Pil → Arka Plan Kullanım Sınırları → \"Asla uyutulmayan uygulamalar\" listesine Namaz Vakti'ni ekleyin.",
        ),
    ),
    HUAWEI(
        displayName = "Huawei / Honor (EMUI & MagicOS)",
        steps = listOf(
            "Ayarlar → Pil → Uygulama Başlatma menüsüne girin.",
            "Namaz Vakti için \"Otomatik yönet\" anahtarını kapatın.",
            "Açılan pencerede \"Otomatik başlat\", \"İkincil başlatma\" ve \"Arka planda çalıştır\" seçeneklerinin üçünü de açık bırakın.",
        ),
    ),
    GENERIC(
        displayName = "Genel Android Cihazlar",
        steps = listOf(
            "Ayarlar → Uygulamalar → Namaz Vakti → Pil menüsünden \"Kısıtlanmamış\" (Pil optimizasyonu kapalı) seçeneğini belirleyin.",
            "Android 14+ cihazlarda \"Alarmlar ve hatırlatıcılar\" ile \"Tam ekran bildirimler\" izinlerinin açık olduğundan emin olun.",
        ),
    ),
}

data class AlarmHealthSnapshot(
    val canScheduleExactAlarms: Boolean,
    val hasNotificationPermission: Boolean,
    val canUseFullScreenIntent: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val manufacturerName: String,
    val detectedOem: OemFamily,
) {
    val allCriticalReady: Boolean
        get() = canScheduleExactAlarms && hasNotificationPermission

    val scoreCount: Int
        get() = listOf(
            canScheduleExactAlarms,
            hasNotificationPermission,
            canUseFullScreenIntent,
            isIgnoringBatteryOptimizations,
        ).count { it }
}

object AlarmHealthChecker {
    fun inspect(context: Context): AlarmHealthSnapshot {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager

        val exactOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            notificationManager.areNotificationsEnabled()
        }

        val fullScreenOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager.canUseFullScreenIntent()
        } else {
            true
        }

        val batteryOk = powerManager.isIgnoringBatteryOptimizations(context.packageName)
        val manufacturer = Build.MANUFACTURER.orEmpty()

        return AlarmHealthSnapshot(
            canScheduleExactAlarms = exactOk,
            hasNotificationPermission = notifOk,
            canUseFullScreenIntent = fullScreenOk,
            isIgnoringBatteryOptimizations = batteryOk,
            manufacturerName = manufacturer.ifBlank { "Android" },
            detectedOem = detectOemGuide(manufacturer),
        )
    }

    fun detectOemGuide(manufacturer: String): OemFamily {
        val normalized = manufacturer.lowercase()
        return when {
            normalized.contains("xiaomi") || normalized.contains("redmi") || normalized.contains("poco") -> OemFamily.XIAOMI
            normalized.contains("samsung") -> OemFamily.SAMSUNG
            normalized.contains("huawei") || normalized.contains("honor") -> OemFamily.HUAWEI
            else -> OemFamily.GENERIC
        }
    }
}
