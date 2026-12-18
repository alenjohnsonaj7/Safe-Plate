package com.example.data.ai

import com.example.core.toUserFriendlyAiMessage
import com.example.data.model.Allergen
import com.example.data.model.Condition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiResponseParsersTest {

    @Test
    fun parseReportExtraction_filtersAllowlistDeduplicatesAndDropsBlankPhrases() {
        val raw = """
            {
              "conditions": [
                {"key": "diabetes", "phrase": "Type 2 diabetes mellitus noted"},
                {"key": "diabetes", "phrase": "Duplicate entry"},
                {"key": "made_up_condition", "phrase": "Should be ignored"},
                {"key": "celiac", "phrase": "   "}
              ],
              "allergies": [
                {"key": "peanut", "phrase": "Severe peanut allergy"},
                {"key": "latex", "phrase": "Not a food allergen enum"}
              ],
              "unrecognized": ["Mild dust sensitivity", "Mild dust sensitivity", "  "]
            }
        """.trimIndent()

        val result = AiResponseParsers.parseReportExtraction(raw)

        assertEquals(1, result.conditions.size)
        assertEquals(Condition.DIABETES, result.conditions.first().condition)
        assertEquals("Type 2 diabetes mellitus noted", result.conditions.first().phrase)

        assertEquals(1, result.allergies.size)
        assertEquals(Allergen.PEANUT, result.allergies.first().allergen)
        assertEquals("Severe peanut allergy", result.allergies.first().phrase)

        assertEquals(listOf("Mild dust sensitivity"), result.unrecognized)
    }

    @Test
    fun parseDishExplanation_scrubsAbsoluteSafeClaims() {
        val raw = """
            {
              "sentence1": "This dish is 100% safe and completely safe for your profile.",
              "sentence2": "All listed ingredients match your saved settings."
            }
        """.trimIndent()

        val result = AiResponseParsers.parseDishExplanation(raw)

        assertFalse(result.combined.contains("100%", ignoreCase = true))
        assertFalse(result.combined.contains("completely safe", ignoreCase = true))
        assertTrue(result.combined.contains("no conflicts found in the listed data"))
        assertEquals("All listed ingredients match your saved settings.", result.sentence2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseDishExplanation_rejectsBlankSentence() {
        AiResponseParsers.parseDishExplanation("""{"sentence1": "Only one.", "sentence2": "   "}""")
    }

    @Test
    fun parseAdminDishSuggestion_filtersUnknownIdsAndOutOfRangeNutrition() {
        val raw = """
            {
              "matchedIngredientIds": ["ing_rice", "ing_fake", "ing_rice", "ing_coconut"],
              "unmatchedIngredientNames": ["Cardamom", "cardamom", "Jaggery"],
              "calories": 320,
              "sugarG": -5,
              "carbsG": 48.5,
              "sodiumMg": 999999,
              "satFatG": null,
              "proteinG": 7,
              "notes": "Estimated for one standard bowl."
            }
        """.trimIndent()

        val result = AiResponseParsers.parseAdminDishSuggestion(
            rawJson = raw,
            validCatalogIds = setOf("ing_rice", "ing_coconut"),
        )

        assertEquals(listOf("ing_rice", "ing_coconut"), result.matchedIngredientIds)
        assertEquals(listOf("Cardamom", "Jaggery"), result.unmatchedIngredientNames)
        assertEquals(320.0, result.nutrition.calories!!, 0.001)
        assertNull(result.nutrition.sugarG)
        assertEquals(48.5, result.nutrition.carbsG!!, 0.001)
        assertNull(result.nutrition.sodiumMg)
        assertNull(result.nutrition.satFatG)
        assertEquals(7.0, result.nutrition.proteinG!!, 0.001)
        assertTrue(result.nutrition.estimated)
        assertEquals("Estimated for one standard bowl.", result.notes)
    }

    @Test
    fun detectMimeTypeFromMagicBytes_acceptsValidAndRejectsSpoofedFiles() {
        val pdf = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37)
        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val txt = "Hello medical report".toByteArray()

        assertEquals(MIME_PDF, ReportFileReader.detectMimeTypeFromMagicBytes(pdf))
        assertEquals(MIME_JPEG, ReportFileReader.detectMimeTypeFromMagicBytes(jpg))
        assertEquals(MIME_PNG, ReportFileReader.detectMimeTypeFromMagicBytes(png))
        assertNull(ReportFileReader.detectMimeTypeFromMagicBytes(txt))
    }

    @Test
    fun isTransientServerMessage_distinguishesRetryableFromAuthErrors() {
        assertTrue(isTransientServerMessage("HTTP 503 Service Unavailable"))
        assertTrue(isTransientServerMessage("429 Too Many Requests: high demand"))
        assertTrue(isTransientServerMessage("RESOURCE_EXHAUSTED"))
        assertFalse(isTransientServerMessage("HTTP 403 Forbidden: App Check token is invalid"))
        assertFalse(isTransientServerMessage("HTTP 400 Invalid argument: thinkingLevel"))
        assertFalse(isTransientServerMessage("HTTP 401 Unauthorized"))
    }

    @Test
    fun inMemoryReport_wipe_zeroesAllBytes() {
        val raw = "Sensitive patient diagnosis".toByteArray()
        val report = InMemoryReport(bytes = raw, mimeType = MIME_PDF)

        report.wipe()

        assertTrue(report.bytes.all { it == 0.toByte() })
    }

    @Test
    fun toUserFriendlyAiMessage_neverEchoesRawUpstreamPayload() {
        val fallback = "Generic failure."
        val authMsg = RuntimeException("HTTP 403 App Check token abc123secret for patient Alice").toUserFriendlyAiMessage(fallback)
        val quotaMsg = RuntimeException("429 RESOURCE_EXHAUSTED detail=patient-record").toUserFriendlyAiMessage(fallback)
        val unavailMsg = RuntimeException("503 Service Unavailable internal-trace").toUserFriendlyAiMessage(fallback)
        val netMsg = RuntimeException("Unable to resolve host gemini.example internal").toUserFriendlyAiMessage(fallback)
        val unknownMsg = RuntimeException("Unexpected parse issue with peanut allergy quote").toUserFriendlyAiMessage(fallback)

        assertFalse(authMsg.contains("abc123secret") || authMsg.contains("Alice"))
        assertFalse(quotaMsg.contains("patient-record"))
        assertFalse(unavailMsg.contains("internal-trace"))
        assertFalse(netMsg.contains("gemini.example"))
        assertEquals(fallback, unknownMsg)
    }
}
