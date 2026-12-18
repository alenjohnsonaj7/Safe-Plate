package com.example.data.ai

import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.NutritionInfo
import com.example.data.model.Verdict
import com.example.domain.health.AnalysisReason
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private const val MAX_PHRASE_LEN = 180
private const val MAX_UNRECOGNIZED_ITEMS = 20
private const val MAX_UNRECOGNIZED_LEN = 120
private const val MAX_SENTENCE_LEN = 240
private const val MAX_MATCHED_INGREDIENTS = 50
private const val MAX_UNMATCHED_INGREDIENTS = 20
private const val MAX_INGREDIENT_NAME_LEN = 80
private const val MAX_NOTES_LEN = 240

private val CONTROL_CHARS = Regex("[\\p{Cntrl}&&[^\n\t]]")
private val WHITESPACE_RUN = Regex("\\s+")
private val ABSOLUTE_SAFE_CLAIM = Regex(
    "(?:100\\s*%\\s*safe|completely\\s+safe|guaranteed\\s+safe|totally\\s+safe)",
    RegexOption.IGNORE_CASE,
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ExtractedCondition(
    val condition: Condition,
    val phrase: String,
)

data class ExtractedAllergen(
    val allergen: Allergen,
    val phrase: String,
)

data class ReportExtractionResult(
    val conditions: List<ExtractedCondition>,
    val allergies: List<ExtractedAllergen>,
    val unrecognized: List<String>,
) {
    val hasAnyMatches: Boolean get() = conditions.isNotEmpty() || allergies.isNotEmpty()
}

/**
 * Strictly non-identifying input passed to Gemini for plain-language explanations.
 * Contains NO user name, email, UID, phone, address, or raw health profile.
 */
data class DishExplanationInput(
    val dishName: String,
    val category: String,
    val verdict: Verdict,
    val hasSevereWarning: Boolean,
    val reasons: List<AnalysisReason>,
    val ingredientsComplete: Boolean,
    val nutritionEstimated: Boolean,
)

data class DishExplanationResult(
    val sentence1: String,
    val sentence2: String,
) {
    val combined: String get() = "$sentence1 $sentence2".trim()
}

data class CatalogIngredientBrief(
    val id: String,
    val name: String,
    val aliases: List<String>,
)

data class AdminDishSuggestion(
    val matchedIngredientIds: List<String>,
    val unmatchedIngredientNames: List<String>,
    val nutrition: NutritionInfo,
    val notes: String,
)

internal fun sanitizeText(raw: String, maxLen: Int): String =
    CONTROL_CHARS.replace(raw, " ")
        .replace(WHITESPACE_RUN, " ")
        .trim()
        .take(maxLen)

internal fun isTransientServerMessage(rawMessage: String?): Boolean {
    val message = rawMessage.orEmpty().lowercase(Locale.US)
    if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
    }
    return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
}

/**
 * Validates and parses structured JSON directly (no regex or code-fence stripping)
 * against SafePlate's strict enum allowlists and numeric bounds.
 */
object AiResponseParsers {

    fun parseReportExtraction(rawJson: String): ReportExtractionResult {
        val root = JSONObject(rawJson.trim())
        val conditionsArray = root.optJSONArray("conditions") ?: JSONArray()
        val allergiesArray = root.optJSONArray("allergies") ?: JSONArray()
        val unrecognizedArray = root.optJSONArray("unrecognized") ?: JSONArray()

        val seenConditions = LinkedHashMap<Condition, ExtractedCondition>()
        for (i in 0 until conditionsArray.length()) {
            val obj = conditionsArray.optJSONObject(i) ?: continue
            val condition = Condition.fromKey(obj.optString("key", "").trim()) ?: continue
            val phrase = sanitizeText(obj.optString("phrase", ""), MAX_PHRASE_LEN)
            if (phrase.isBlank()) continue
            seenConditions.putIfAbsent(condition, ExtractedCondition(condition, phrase))
        }

        val seenAllergies = LinkedHashMap<Allergen, ExtractedAllergen>()
        for (i in 0 until allergiesArray.length()) {
            val obj = allergiesArray.optJSONObject(i) ?: continue
            val allergen = Allergen.fromKey(obj.optString("key", "").trim()) ?: continue
            val phrase = sanitizeText(obj.optString("phrase", ""), MAX_PHRASE_LEN)
            if (phrase.isBlank()) continue
            seenAllergies.putIfAbsent(allergen, ExtractedAllergen(allergen, phrase))
        }

        val seenUnrecognized = LinkedHashSet<String>()
        for (i in 0 until unrecognizedArray.length()) {
            if (seenUnrecognized.size >= MAX_UNRECOGNIZED_ITEMS) break
            val item = sanitizeText(unrecognizedArray.optString(i, ""), MAX_UNRECOGNIZED_LEN)
            if (item.isNotBlank()) seenUnrecognized.add(item)
        }

        return ReportExtractionResult(
            conditions = seenConditions.values.toList(),
            allergies = seenAllergies.values.toList(),
            unrecognized = seenUnrecognized.toList(),
        )
    }

    fun parseDishExplanation(rawJson: String): DishExplanationResult {
        val root = JSONObject(rawJson.trim())
        val s1 = scrubAbsoluteSafeClaims(sanitizeText(root.optString("sentence1", ""), MAX_SENTENCE_LEN))
        val s2 = scrubAbsoluteSafeClaims(sanitizeText(root.optString("sentence2", ""), MAX_SENTENCE_LEN))
        require(s1.isNotBlank() && s2.isNotBlank()) {
            "AI response did not include two plain-language sentences."
        }
        return DishExplanationResult(sentence1 = s1, sentence2 = s2)
    }

    fun parseAdminDishSuggestion(
        rawJson: String,
        validCatalogIds: Set<String>,
    ): AdminDishSuggestion {
        val root = JSONObject(rawJson.trim())
        val matchedArray = root.optJSONArray("matchedIngredientIds") ?: JSONArray()
        val unmatchedArray = root.optJSONArray("unmatchedIngredientNames") ?: JSONArray()

        val matched = LinkedHashSet<String>()
        for (i in 0 until matchedArray.length()) {
            if (matched.size >= MAX_MATCHED_INGREDIENTS) break
            val id = matchedArray.optString(i, "").trim()
            if (id in validCatalogIds) matched.add(id)
        }

        val unmatched = LinkedHashSet<String>()
        val seenLower = HashSet<String>()
        for (i in 0 until unmatchedArray.length()) {
            if (unmatched.size >= MAX_UNMATCHED_INGREDIENTS) break
            val name = sanitizeText(unmatchedArray.optString(i, ""), MAX_INGREDIENT_NAME_LEN)
            if (name.isNotBlank() && seenLower.add(name.lowercase(Locale.US))) {
                unmatched.add(name)
            }
        }

        val nutrition = NutritionInfo(
            calories = optBoundedDouble(root, "calories", 10_000.0),
            sugarG = optBoundedDouble(root, "sugarG", 1_000.0),
            carbsG = optBoundedDouble(root, "carbsG", 2_000.0),
            sodiumMg = optBoundedDouble(root, "sodiumMg", 50_000.0),
            satFatG = optBoundedDouble(root, "satFatG", 1_000.0),
            proteinG = optBoundedDouble(root, "proteinG", 1_000.0),
            estimated = true,
        )

        val notes = sanitizeText(root.optString("notes", ""), MAX_NOTES_LEN)
        return AdminDishSuggestion(
            matchedIngredientIds = matched.toList(),
            unmatchedIngredientNames = unmatched.toList(),
            nutrition = nutrition,
            notes = notes,
        )
    }

    private fun optBoundedDouble(obj: JSONObject, key: String, max: Double): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.optDouble(key, Double.NaN)
        if (!value.isFinite() || value < 0.0 || value > max) return null
        return value
    }

    private fun scrubAbsoluteSafeClaims(text: String): String =
        ABSOLUTE_SAFE_CLAIM.replace(text, "no conflicts found in the listed data")
}
