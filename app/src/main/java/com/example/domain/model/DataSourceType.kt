package com.example.domain.model

/**
 * Identifies where a displayed prayer timetable originated so the UI can always
 * distinguish verified Diyanet static JSON data from approximate fallback sources.
 */
enum class DataSourceType(val key: String, val isEstimatedFallback: Boolean) {
    DIYANET_STATIC("diyanet_awqat_salah", isEstimatedFallback = false),
    ALADHAN_FALLBACK("aladhan_method_13", isEstimatedFallback = true),
    OFFLINE_ADHAN_FALLBACK("offline_adhan_turkey", isEstimatedFallback = true);

    companion object {
        fun fromKey(key: String): DataSourceType =
            entries.firstOrNull { it.key == key } ?: OFFLINE_ADHAN_FALLBACK
    }
}
