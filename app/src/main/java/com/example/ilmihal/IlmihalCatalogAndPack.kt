package com.example.ilmihal

import com.example.data.local.entity.IlmihalEntryEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Copyright-compliant Ilmihal catalog & licensed offline JSON pack contract.
 *
 * IMPORTANT: No Diyanet or TDV Ilmihal text is copied, summarized, or fabricated.
 * Until written permission is granted and a licensed JSON pack is imported, every
 * topic opens the official Diyanet PDF or e-book directly in the browser.
 */
object IlmihalCatalog {
    const val DIYANET_ILMIHAL_PDF_URL =
        "https://webdosya.diyanet.gov.tr/DiyanetAnasayfa/UserFiles/DiniBilgiler/ilmihal_cilt_1.pdf"
    const val DIYANET_ILMIHAL_EBOOK_URL =
        "https://yayin.diyanet.gov.tr/e-kitap/fetvalar/dib/ilmihal-fikih/389"

    private const val OFFICIAL_SOURCE_LABEL = "Diyanet İşleri Başkanlığı — İslam İlmihali"

    fun starterEntries(): List<IlmihalEntryEntity> = listOf(
        IlmihalEntryEntity(
            id = "01_iman",
            topicKey = "01_iman",
            title = "İman",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_PDF_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "02_temizlik",
            topicKey = "02_temizlik",
            title = "Temizlik (Abdest, Gusül, Teyemmüm)",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_PDF_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "03_namaz",
            topicKey = "03_namaz",
            title = "Namaz",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_PDF_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "04_oruc",
            topicKey = "04_oruc",
            title = "Oruç",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_PDF_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "05_zekat",
            topicKey = "05_zekat",
            title = "Zekât ve Fitre",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_EBOOK_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "06_hac",
            topicKey = "06_hac",
            title = "Hac ve Umre",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_EBOOK_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "07_kurban",
            topicKey = "07_kurban",
            title = "Kurban",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 2 / E-Kitap",
            pageRange = "Resmî E-Kitap",
            officialUrl = DIYANET_ILMIHAL_EBOOK_URL,
            offlineContent = null,
        ),
        IlmihalEntryEntity(
            id = "08_32_farz",
            topicKey = "08_32_farz",
            title = "32 Farz",
            sourceName = OFFICIAL_SOURCE_LABEL,
            volume = "Cilt 1 / E-Kitap",
            pageRange = "Resmî PDF / E-Kitap",
            officialUrl = DIYANET_ILMIHAL_EBOOK_URL,
            offlineContent = null,
        ),
    )
}

@JsonClass(generateAdapter = true)
data class IlmihalPackDto(
    val schemaVersion: Int,
    val licenseNote: String,
    val entries: List<IlmihalPackEntryDto>,
)

@JsonClass(generateAdapter = true)
data class IlmihalPackEntryDto(
    val id: String,
    val topicKey: String,
    val title: String,
    val sourceName: String,
    val volume: String,
    val pageRange: String,
    val officialUrl: String,
    val content: String,
)

sealed interface IlmihalPackParseResult {
    data class Valid(val licenseNote: String, val entries: List<IlmihalEntryEntity>) : IlmihalPackParseResult
    data class Invalid(val reason: String) : IlmihalPackParseResult
}

object IlmihalPackParser {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(IlmihalPackDto::class.java)

    fun parseAndValidate(rawJson: String): IlmihalPackParseResult {
        val pack = runCatching { adapter.fromJson(rawJson) }.getOrNull()
            ?: return IlmihalPackParseResult.Invalid("Geçersiz JSON dosyası.")

        if (pack.schemaVersion != 1) {
            return IlmihalPackParseResult.Invalid("Desteklenmeyen ilmihal paketi sürümü: ${pack.schemaVersion}")
        }
        if (pack.licenseNote.isBlank()) {
            return IlmihalPackParseResult.Invalid("Paket izin/lisans bilgisi (licenseNote) boş olamaz.")
        }
        if (pack.entries.isEmpty()) {
            return IlmihalPackParseResult.Invalid("Pakette hiç ilmihal kaydı bulunamadı.")
        }

        val mapped = mutableListOf<IlmihalEntryEntity>()
        for (item in pack.entries) {
            if (item.id.isBlank() || item.topicKey.isBlank() || item.title.isBlank()) {
                return IlmihalPackParseResult.Invalid("Eksik başlık veya kimlik alanı bulunan kayıt var.")
            }
            if (item.sourceName.isBlank() || item.volume.isBlank() || item.pageRange.isBlank()) {
                return IlmihalPackParseResult.Invalid(
                    "'${item.title}' kaydında kaynak, cilt veya sayfa bilgisi eksik.",
                )
            }
            if (item.content.isBlank()) {
                return IlmihalPackParseResult.Invalid("'${item.title}' kaydında çevrimdışı metin boş.")
            }
            mapped += IlmihalEntryEntity(
                id = item.id.trim(),
                topicKey = item.topicKey.trim(),
                title = item.title.trim(),
                sourceName = item.sourceName.trim(),
                volume = item.volume.trim(),
                pageRange = item.pageRange.trim(),
                officialUrl = item.officialUrl.trim().ifBlank { IlmihalCatalog.DIYANET_ILMIHAL_EBOOK_URL },
                offlineContent = item.content.trim(),
                isBookmarked = false,
            )
        }
        return IlmihalPackParseResult.Valid(pack.licenseNote.trim(), mapped)
    }
}
