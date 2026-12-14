package com.example.data.local

import com.example.data.local.entity.CityEntity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object TurkishTextNormalizer {
    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.trim()) {
            sb.append(
                when (ch) {
                    'Ç', 'ç' -> 'c'
                    'Ğ', 'ğ' -> 'g'
                    'İ', 'I', 'ı' -> 'i'
                    'Ö', 'ö' -> 'o'
                    'Ş', 'ş' -> 's'
                    'Ü', 'ü' -> 'u'
                    else -> ch.lowercaseChar()
                },
            )
        }
        return sb.toString().replace(Regex("\\s+"), " ")
    }
}

object GeoDistance {
    private const val EARTH_RADIUS_KM = 6371.0

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    fun findNearestCity(latitude: Double, longitude: Double, cities: List<CityEntity>): CityEntity? {
        return cities
            .filter { it.latitude != null && it.longitude != null }
            .minByOrNull { city ->
                haversineKm(latitude, longitude, city.latitude!!, city.longitude!!)
            }
    }
}

/**
 * Offline starter catalog of all 81 Turkish provincial centers with geographic coordinates.
 * When a user syncs their GitHub Pages static Diyanet places/tr.json, all 973 districts and
 * official Diyanet cityIds automatically merge/replace this starter catalog.
 */
object TurkeyCityCatalog {
    const val DEFAULT_CITY_ID = 9541 // İstanbul

    private data class SeedProvince(
        val plate: Int,
        val cityId: Int,
        val name: String,
        val lat: Double,
        val lon: Double,
    )

    private val provinces = listOf(
        SeedProvince(1, 9146, "Adana", 37.0000, 35.3213),
        SeedProvince(2, 9158, "Adıyaman", 37.7648, 38.2786),
        SeedProvince(3, 9167, "Afyonkarahisar", 38.7507, 30.5567),
        SeedProvince(4, 9185, "Ağrı", 39.7191, 43.0503),
        SeedProvince(5, 9198, "Amasya", 40.6499, 35.8353),
        SeedProvince(6, 9206, "Ankara", 39.9334, 32.8597),
        SeedProvince(7, 9225, "Antalya", 36.8969, 30.7133),
        SeedProvince(8, 9246, "Artvin", 41.1828, 41.8183),
        SeedProvince(9, 9252, "Aydın", 37.8560, 27.8416),
        SeedProvince(10, 9270, "Balıkesir", 39.6484, 27.8826),
        SeedProvince(11, 9297, "Bilecik", 40.1451, 29.9799),
        SeedProvince(12, 9303, "Bingöl", 38.8855, 40.4966),
        SeedProvince(13, 9311, "Bitlis", 38.4006, 42.1095),
        SeedProvince(14, 9315, "Bolu", 40.7350, 31.6061),
        SeedProvince(15, 9327, "Burdur", 37.7203, 30.2908),
        SeedProvince(16, 9335, "Bursa", 40.1885, 29.0610),
        SeedProvince(17, 9352, "Çanakkale", 40.1553, 26.4142),
        SeedProvince(18, 9362, "Çankırı", 40.6013, 33.6134),
        SeedProvince(19, 9370, "Çorum", 40.5506, 34.9556),
        SeedProvince(20, 9392, "Denizli", 37.7765, 29.0864),
        SeedProvince(21, 9402, "Diyarbakır", 37.9144, 40.2306),
        SeedProvince(22, 9419, "Edirne", 41.6771, 26.5557),
        SeedProvince(23, 9432, "Elazığ", 38.6810, 39.2264),
        SeedProvince(24, 9440, "Erzincan", 39.7500, 39.5000),
        SeedProvince(25, 9451, "Erzurum", 39.9043, 41.2679),
        SeedProvince(26, 9470, "Eskişehir", 39.7767, 30.5206),
        SeedProvince(27, 9479, "Gaziantep", 37.0662, 37.3833),
        SeedProvince(28, 9494, "Giresun", 40.9128, 38.3895),
        SeedProvince(29, 9501, "Gümüşhane", 40.4603, 39.4814),
        SeedProvince(30, 9507, "Hakkâri", 37.5833, 43.7333),
        SeedProvince(31, 9515, "Hatay", 36.2023, 36.1613),
        SeedProvince(32, 9528, "Isparta", 37.7648, 30.5566),
        SeedProvince(33, 9737, "Mersin", 36.8121, 34.6415),
        SeedProvince(34, 9541, "İstanbul", 41.0082, 28.9784),
        SeedProvince(35, 9560, "İzmir", 38.4237, 27.1428),
        SeedProvince(36, 9594, "Kars", 40.6013, 43.0975),
        SeedProvince(37, 9609, "Kastamonu", 41.3887, 33.7827),
        SeedProvince(38, 9620, "Kayseri", 38.7312, 35.4787),
        SeedProvince(39, 9638, "Kırklareli", 41.7333, 27.2167),
        SeedProvince(40, 9646, "Kırşehir", 39.1425, 34.1709),
        SeedProvince(41, 9654, "Kocaeli", 40.7654, 29.9408),
        SeedProvince(42, 9676, "Konya", 37.8746, 32.4932),
        SeedProvince(43, 9688, "Kütahya", 39.4167, 29.9833),
        SeedProvince(44, 9703, "Malatya", 38.3552, 38.3095),
        SeedProvince(45, 9716, "Manisa", 38.6191, 27.4289),
        SeedProvince(46, 9577, "Kahramanmaraş", 37.5858, 36.9371),
        SeedProvince(47, 9726, "Mardin", 37.3212, 40.7245),
        SeedProvince(48, 9747, "Muğla", 37.2153, 28.3636),
        SeedProvince(49, 9755, "Muş", 38.7432, 41.5064),
        SeedProvince(50, 9760, "Nevşehir", 38.6244, 34.7239),
        SeedProvince(51, 9766, "Niğde", 37.9667, 34.6833),
        SeedProvince(52, 9782, "Ordu", 40.9839, 37.8764),
        SeedProvince(53, 9799, "Rize", 41.0201, 40.5234),
        SeedProvince(54, 9807, "Sakarya", 40.7569, 30.3783),
        SeedProvince(55, 9819, "Samsun", 41.2867, 36.3300),
        SeedProvince(56, 9839, "Siirt", 37.9333, 41.9500),
        SeedProvince(57, 9847, "Sinop", 42.0231, 35.1531),
        SeedProvince(58, 9868, "Sivas", 39.7477, 37.0179),
        SeedProvince(59, 9879, "Tekirdağ", 40.9833, 27.5167),
        SeedProvince(60, 9887, "Tokat", 40.3167, 36.5500),
        SeedProvince(61, 9905, "Trabzon", 41.0027, 39.7168),
        SeedProvince(62, 9914, "Tunceli", 39.1079, 39.5401),
        SeedProvince(63, 9831, "Şanlıurfa", 37.1591, 38.7969),
        SeedProvince(64, 9919, "Uşak", 38.6823, 29.4082),
        SeedProvince(65, 9930, "Van", 38.4891, 43.4089),
        SeedProvince(66, 9949, "Yozgat", 39.8181, 34.8147),
        SeedProvince(67, 9955, "Zonguldak", 41.4564, 31.7987),
        SeedProvince(68, 9193, "Aksaray", 38.3687, 34.0370),
        SeedProvince(69, 9295, "Bayburt", 40.2552, 40.2249),
        SeedProvince(70, 9587, "Karaman", 37.1759, 33.2287),
        SeedProvince(71, 9635, "Kırıkkale", 39.8468, 33.5153),
        SeedProvince(72, 9288, "Batman", 37.8812, 41.1351),
        SeedProvince(73, 9854, "Şırnak", 37.5164, 42.4611),
        SeedProvince(74, 9285, "Bartın", 41.6344, 32.3375),
        SeedProvince(75, 9238, "Ardahan", 41.1105, 42.7022),
        SeedProvince(76, 9522, "Iğdır", 39.9167, 44.0333),
        SeedProvince(77, 9935, "Yalova", 40.6500, 29.2667),
        SeedProvince(78, 9581, "Karabük", 41.2061, 32.6204),
        SeedProvince(79, 9629, "Kilis", 36.7184, 37.1212),
        SeedProvince(80, 9788, "Osmaniye", 37.0742, 36.2478),
        SeedProvince(81, 9414, "Düzce", 40.8438, 31.1565),
    )

    fun seedEntities(): List<CityEntity> = provinces.map { item ->
        val isDefault = item.cityId == DEFAULT_CITY_ID
        CityEntity(
            cityId = item.cityId,
            stateId = item.plate,
            stateName = item.name,
            cityName = item.name,
            normalizedName = TurkishTextNormalizer.normalize(item.name),
            latitude = item.lat,
            longitude = item.lon,
            isSaved = isDefault,
            isSelected = isDefault,
        )
    }
}
