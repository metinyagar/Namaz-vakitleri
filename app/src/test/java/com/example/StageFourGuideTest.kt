package com.example

import com.example.domain.QiblaCalculator
import com.example.ilmihal.IlmihalCatalog
import com.example.ilmihal.IlmihalPackParseResult
import com.example.ilmihal.IlmihalPackParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StageFourGuideTest {

    @Test
    fun qiblaBearingAndDistance_forTurkishCities_areAccurate() {
        // İstanbul (41.0082, 28.9784) -> ~151.6°, ~2397 km
        val istanbulBearing = QiblaCalculator.calculateQiblaBearingDegrees(41.0082, 28.9784)
        val istanbulDist = QiblaCalculator.calculateDistanceToKaabaKm(41.0082, 28.9784)
        assertEquals(151.6, istanbulBearing, 0.5)
        assertEquals(2397.0, istanbulDist, 20.0)

        // Ankara (39.9334, 32.8597) -> ~159.8°, ~2158 km
        val ankaraBearing = QiblaCalculator.calculateQiblaBearingDegrees(39.9334, 32.8597)
        val ankaraDist = QiblaCalculator.calculateDistanceToKaabaKm(39.9334, 32.8597)
        assertEquals(159.8, ankaraBearing, 0.5)
        assertEquals(2158.0, ankaraDist, 20.0)

        // İzmir (38.4237, 27.1428) -> ~143.7°
        val izmirBearing = QiblaCalculator.calculateQiblaBearingDegrees(38.4237, 27.1428)
        assertEquals(143.7, izmirBearing, 0.5)

        // Van (38.4891, 43.4089) -> ~191.3° (south-southwest toward Mecca)
        val vanBearing = QiblaCalculator.calculateQiblaBearingDegrees(38.4891, 43.4089)
        assertEquals(191.3, vanBearing, 0.5)
    }

    @Test
    fun magneticDeclinationAndSignedDelta_handleWraparoundCorrectly() {
        assertEquals(5.5, QiblaCalculator.applyMagneticDeclination(359.5, 6.0), 0.001)
        assertEquals(357.0, QiblaCalculator.applyMagneticDeclination(2.0, -5.0), 0.001)

        // Turning from 355° to 5° is +10° clockwise (right)
        assertEquals(10.0, QiblaCalculator.shortestSignedDelta(5.0, 355.0), 0.001)
        // Turning from 5° to 355° is -10° counter-clockwise (left)
        assertEquals(-10.0, QiblaCalculator.shortestSignedDelta(355.0, 5.0), 0.001)
    }

    @Test
    fun ilmihalStarterCatalog_containsAllEightMandatoryTopicsWithoutCopiedText() {
        val starter = IlmihalCatalog.starterEntries()
        assertEquals(8, starter.size)

        val expectedKeywords = listOf("İman", "Temizlik", "Namaz", "Oruç", "Zekât", "Hac", "Kurban", "32 Farz")
        expectedKeywords.forEach { keyword ->
            assertTrue("Missing mandatory topic: $keyword", starter.any { it.title.contains(keyword) })
        }

        starter.forEach { entry ->
            assertTrue(entry.officialUrl.startsWith("https://"))
            assertTrue(entry.sourceName.isNotBlank())
            assertTrue(entry.volume.isNotBlank())
            assertTrue(entry.pageRange.isNotBlank())
            assertNull("No copyrighted text may be bundled by default", entry.offlineContent)
        }
    }

    @Test
    fun ilmihalPackParser_acceptsValidLicensedPack_andRejectsMissingCitation() {
        val validJson = """
            {
              "schemaVersion": 1,
              "licenseNote": "Yazılı izin belgesi #2026-01",
              "entries": [
                {
                  "id": "01_iman",
                  "topicKey": "01_iman",
                  "title": "İman",
                  "sourceName": "İzinli İlmihal Kaynağı",
                  "volume": "Cilt 1",
                  "pageRange": "s. 15-42",
                  "officialUrl": "https://yayin.diyanet.gov.tr/e-kitap/fetvalar/dib/ilmihal-fikih/389",
                  "content": "İzinli çevrimdışı test içeriği."
                }
              ]
            }
        """.trimIndent()

        val validResult = IlmihalPackParser.parseAndValidate(validJson)
        assertTrue(validResult is IlmihalPackParseResult.Valid)
        val parsed = validResult as IlmihalPackParseResult.Valid
        assertEquals(1, parsed.entries.size)
        assertEquals("s. 15-42", parsed.entries.first().pageRange)

        val missingCitationJson = """
            {
              "schemaVersion": 1,
              "licenseNote": "Test",
              "entries": [
                {
                  "id": "01_iman",
                  "topicKey": "01_iman",
                  "title": "İman",
                  "sourceName": "",
                  "volume": "Cilt 1",
                  "pageRange": "",
                  "officialUrl": "",
                  "content": "Metin"
                }
              ]
            }
        """.trimIndent()

        val invalidResult = IlmihalPackParser.parseAndValidate(missingCitationJson)
        assertTrue(invalidResult is IlmihalPackParseResult.Invalid)

        val missingLicenseJson = """
            {
              "schemaVersion": 1,
              "licenseNote": "   ",
              "entries": [
                {
                  "id": "01_iman",
                  "topicKey": "01_iman",
                  "title": "İman",
                  "sourceName": "Kaynak",
                  "volume": "Cilt 1",
                  "pageRange": "s. 10",
                  "officialUrl": "",
                  "content": "Metin"
                }
              ]
            }
        """.trimIndent()

        assertTrue(IlmihalPackParser.parseAndValidate(missingLicenseJson) is IlmihalPackParseResult.Invalid)
    }
}
