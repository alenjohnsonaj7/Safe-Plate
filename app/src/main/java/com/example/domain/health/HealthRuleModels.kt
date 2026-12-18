package com.example.domain.health

import com.example.data.model.Condition
import com.example.data.model.MenuItem
import com.example.data.model.Verdict

enum class RuleCode {
    ALLERGY_MATCH,
    CELIAC_GLUTEN,
    AVOID_INGREDIENT,
    DIET_VIOLATION,
    LACTOSE_MILK,
    NUTRIENT_UNSAFE,
    NUTRIENT_CAUTION,
    NUTRIENT_UNKNOWN,
    INCOMPLETE_INGREDIENTS,
    MISSING_INGREDIENT_RECORD,
}

/**
 * Single deterministic finding produced by [HealthRuleEngine].
 * Always names the rule, the offending ingredient or nutrient value, and the limit.
 */
data class AnalysisReason(
    val rule: RuleCode,
    val severity: Verdict,
    val blocking: Boolean = false,
    val offender: String,
    val limit: String,
    val message: String,
    val severe: Boolean = false,
)

/**
 * Complete result of analyzing one menu item against a user's health profile.
 * SafePlate surfaces warnings without blocking checkout; allergen and celiac matches
 * set [hasSevereWarning] = true. All non-SAFE verdicts require explicit user acknowledgement.
 */
data class HealthAnalysis(
    val verdict: Verdict,
    val reasons: List<AnalysisReason>,
) {
    val blocked: Boolean get() = reasons.any { it.blocking }
    val hasSevereWarning: Boolean get() = reasons.any { it.severe }
    val requiresAcknowledgement: Boolean get() = verdict != Verdict.SAFE

    companion object {
        val Safe = HealthAnalysis(verdict = Verdict.SAFE, reasons = emptyList())
    }
}

data class AnalyzedMenuItem(
    val item: MenuItem,
    val analysis: HealthAnalysis,
)

data class CartLineInput(
    val item: MenuItem,
    val quantity: Int,
)

data class CartNutrientTotals(
    val sugarG: Double,
    val carbsG: Double,
    val sodiumMg: Double,
    val satFatG: Double,
    val missingSugarCount: Int,
    val missingCarbsCount: Int,
    val missingSodiumCount: Int,
    val missingSatFatCount: Int,
)

data class CartNutrientWarning(
    val condition: Condition,
    val nutrientKey: String,
    val nutrientLabel: String,
    val severity: Verdict,
    val totalValue: Double?,
    val perServingLimit: Double,
    val message: String,
)

/**
 * Summary of aggregated nutrition across a multi-item cart (total quantity > 1).
 */
data class CartNutritionSummary(
    val totalQuantity: Int,
    val totals: CartNutrientTotals,
    val warnings: List<CartNutrientWarning>,
) {
    val isMultiItemCart: Boolean get() = totalQuantity > 1
}
