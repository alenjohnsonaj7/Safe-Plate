package com.example.domain.health

import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Diet
import com.example.data.model.Ingredient
import com.example.data.model.IngredientFlag
import com.example.data.model.MenuItem
import com.example.data.model.NutrientLimitSpec
import com.example.data.model.NutrientLimitsConfig
import com.example.data.model.NutritionInfo
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import java.util.Locale

/**
 * Pure deterministic health rule engine.
 *
 * Non-negotiable guarantees:
 * - Zero database, network, or AI calls. Code decides; AI only explains.
 * - Verdict priority: UNSAFE > UNVERIFIED > CAUTION > SAFE.
 * - Values strictly above a threshold exceed it; values exactly at a limit do NOT exceed it.
 * - Unknown data yields UNVERIFIED (never SAFE) when the user has a relevant restriction.
 * - Allergen and celiac conflicts set [AnalysisReason.severe] = true and trigger a prominent warning without blocking checkout.
 * - Per-serving nutrient limits live in [NutrientLimitsConfig] (demo values, NOT clinical guidance).
 */
object HealthRuleEngine {

    private val WHITESPACE_REGEX = Regex("\\s+")

    /**
     * Exact normalized phrase fallback for unambiguous ingredient names/aliases so a common
     * allergen (such as ghee -> milk or maida -> gluten) is still caught even if an admin forgot
     * to check the allergen tag. Exact phrase match only (never substring) to avoid false
     * positives like "coconut milk" -> milk or "peanut butter" -> butter.
     */
    private val KNOWN_ALLERGEN_ALIASES: Map<String, Allergen> = mapOf(
        // Milk / dairy
        "milk" to Allergen.MILK,
        "cow milk" to Allergen.MILK,
        "dairy milk" to Allergen.MILK,
        "paal" to Allergen.MILK,
        "ghee" to Allergen.MILK,
        "clarified butter" to Allergen.MILK,
        "ney" to Allergen.MILK,
        "neyyu" to Allergen.MILK,
        "butter" to Allergen.MILK,
        "salted butter" to Allergen.MILK,
        "unsalted butter" to Allergen.MILK,
        "venna" to Allergen.MILK,
        "curd" to Allergen.MILK,
        "yogurt" to Allergen.MILK,
        "yoghurt" to Allergen.MILK,
        "dahi" to Allergen.MILK,
        "thairu" to Allergen.MILK,
        "paneer" to Allergen.MILK,
        "cottage cheese" to Allergen.MILK,
        "cheese" to Allergen.MILK,
        "cream" to Allergen.MILK,
        "whey" to Allergen.MILK,
        "casein" to Allergen.MILK,
        "buttermilk" to Allergen.MILK,
        // Egg
        "egg" to Allergen.EGG,
        "eggs" to Allergen.EGG,
        "mutta" to Allergen.EGG,
        // Peanut
        "peanut" to Allergen.PEANUT,
        "peanuts" to Allergen.PEANUT,
        "groundnut" to Allergen.PEANUT,
        "kappalandi" to Allergen.PEANUT,
        "nilakkadala" to Allergen.PEANUT,
        // Tree nuts
        "cashew" to Allergen.TREE_NUT,
        "cashew nut" to Allergen.TREE_NUT,
        "kaju" to Allergen.TREE_NUT,
        "almond" to Allergen.TREE_NUT,
        "walnut" to Allergen.TREE_NUT,
        "pistachio" to Allergen.TREE_NUT,
        "hazelnut" to Allergen.TREE_NUT,
        // Soy
        "soy" to Allergen.SOY,
        "soya" to Allergen.SOY,
        "soy sauce" to Allergen.SOY,
        "soya sauce" to Allergen.SOY,
        "tofu" to Allergen.SOY,
        // Gluten
        "gluten" to Allergen.GLUTEN,
        "wheat" to Allergen.GLUTEN,
        "wheat flour" to Allergen.GLUTEN,
        "whole wheat flour" to Allergen.GLUTEN,
        "atta" to Allergen.GLUTEN,
        "maida" to Allergen.GLUTEN,
        "refined wheat flour" to Allergen.GLUTEN,
        "all-purpose flour" to Allergen.GLUTEN,
        "barley" to Allergen.GLUTEN,
        "rye" to Allergen.GLUTEN,
        "semolina" to Allergen.GLUTEN,
        "rava" to Allergen.GLUTEN,
        // Fish & shellfish
        "fish" to Allergen.FISH,
        "meen" to Allergen.FISH,
        "prawn" to Allergen.SHELLFISH,
        "prawns" to Allergen.SHELLFISH,
        "shrimp" to Allergen.SHELLFISH,
        "crab" to Allergen.SHELLFISH,
        "lobster" to Allergen.SHELLFISH,
        "chemmeen" to Allergen.SHELLFISH,
        // Sesame & mustard
        "sesame" to Allergen.SESAME,
        "sesame seeds" to Allergen.SESAME,
        "sesame oil" to Allergen.SESAME,
        "gingelly oil" to Allergen.SESAME,
        "mustard" to Allergen.MUSTARD,
        "mustard seeds" to Allergen.MUSTARD,
        "kadugu" to Allergen.MUSTARD,
        "rai" to Allergen.MUSTARD,
    )

    fun analyze(
        profile: UserProfile,
        item: MenuItem,
        ingredients: Collection<Ingredient>,
    ): HealthAnalysis = analyze(
        profile = profile,
        item = item,
        ingredientsById = ingredients.associateBy { it.id },
    )

    fun analyze(
        profile: UserProfile,
        item: MenuItem,
        ingredientsById: Map<String, Ingredient>,
    ): HealthAnalysis {
        val conditions = profile.parsedConditions()
        val allergies = profile.parsedAllergies()
        val diets = profile.parsedDiets()
        val avoidedTerms = profile.avoidIngredients
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { normalize(it) }

        val hasIngredientRestriction = allergies.isNotEmpty() ||
            Condition.CELIAC in conditions ||
            Condition.LACTOSE_INTOLERANCE in conditions ||
            diets.isNotEmpty() ||
            avoidedTerms.isNotEmpty()

        if (!hasIngredientRestriction && conditions.isEmpty()) {
            return HealthAnalysis.Safe
        }

        val reasons = mutableListOf<AnalysisReason>()
        val resolvedIngredients = mutableListOf<Ingredient>()
        val missingIngredientIds = mutableListOf<String>()

        for (ingredientId in item.ingredientIds.distinct()) {
            val found = ingredientsById[ingredientId]
            if (found != null) {
                resolvedIngredients.add(found)
            } else {
                missingIngredientIds.add(ingredientId)
            }
        }

        // 1. Ingredient-based checks
        for (ingredient in resolvedIngredients) {
            val effectiveAllergens = effectiveAllergens(ingredient)
            val flags = ingredient.parsedFlags().toSet()

            // Allergies (high-risk warning, does not block checkout)
            for (allergen in allergies) {
                if (allergen in effectiveAllergens) {
                    val viaAliasNote = if (allergen.key !in ingredient.allergens) " (matched via alias)" else ""
                    reasons.add(
                        AnalysisReason(
                            rule = RuleCode.ALLERGY_MATCH,
                            severity = Verdict.UNSAFE,
                            blocking = false,
                            offender = "${ingredient.name} (${allergen.label})",
                            limit = "Zero ${allergen.label.lowercase(Locale.US)} allowed (allergy)",
                            message = "Allergy rule: ${ingredient.name} contains ${allergen.label.lowercase(Locale.US)}$viaAliasNote — high-risk allergy warning (review before ordering).",
                            severe = true,
                        ),
                    )
                }
            }

            // Celiac + gluten (high-risk warning, does not block checkout)
            if (Condition.CELIAC in conditions && Allergen.GLUTEN in effectiveAllergens) {
                reasons.add(
                    AnalysisReason(
                        rule = RuleCode.CELIAC_GLUTEN,
                        severity = Verdict.UNSAFE,
                        blocking = false,
                        offender = "${ingredient.name} (Gluten)",
                        limit = "Zero gluten allowed (celiac)",
                        message = "Celiac rule: ${ingredient.name} contains gluten — high-risk celiac warning (review before ordering).",
                        severe = true,
                    ),
                )
            }

            // Lactose intolerance + milk (caution, does not block checkout)
            if (Condition.LACTOSE_INTOLERANCE in conditions && Allergen.MILK in effectiveAllergens) {
                reasons.add(
                    AnalysisReason(
                        rule = RuleCode.LACTOSE_MILK,
                        severity = Verdict.CAUTION,
                        blocking = false,
                        offender = "${ingredient.name} (Milk)",
                        limit = "Avoid milk/dairy for lactose intolerance",
                        message = "Lactose intolerance rule: ${ingredient.name} contains milk/dairy — caution advised.",
                    ),
                )
            }

            // Avoided ingredients (by name or alias, word-boundary match, hard rule)
            for (avoid in avoidedTerms) {
                val matchedLabel = findAvoidMatch(ingredient, avoid)
                if (matchedLabel != null) {
                    val aliasDetail = if (!matchedLabel.equals(ingredient.name, ignoreCase = true)) {
                        " (alias: $matchedLabel)"
                    } else {
                        ""
                    }
                    reasons.add(
                        AnalysisReason(
                            rule = RuleCode.AVOID_INGREDIENT,
                            severity = Verdict.UNSAFE,
                            blocking = false,
                            offender = "${ingredient.name}$aliasDetail",
                            limit = "On your avoid list ($avoid)",
                            message = "Avoid list rule: ${ingredient.name}$aliasDetail matches your avoided ingredient \"$avoid\".",
                        ),
                    )
                }
            }

            // Dietary restrictions (hard rule)
            for (diet in diets) {
                val violationDetail = checkDietViolation(diet, flags, effectiveAllergens)
                if (violationDetail != null) {
                    reasons.add(
                        AnalysisReason(
                            rule = RuleCode.DIET_VIOLATION,
                            severity = Verdict.UNSAFE,
                            blocking = false,
                            offender = "${ingredient.name} ($violationDetail)",
                            limit = "${diet.label} diet",
                            message = "Diet rule (${diet.label}): ${ingredient.name} is flagged as $violationDetail.",
                        ),
                    )
                }
            }
        }

        // 2. Incomplete ingredient list or unresolvable ingredient IDs (UNVERIFIED)
        if (hasIngredientRestriction && !item.ingredientsComplete) {
            reasons.add(
                AnalysisReason(
                    rule = RuleCode.INCOMPLETE_INGREDIENTS,
                    severity = Verdict.UNVERIFIED,
                    blocking = false,
                    offender = "Ingredient list",
                    limit = "Complete ingredient list required",
                    message = "Data completeness rule: this dish's ingredient list is not marked complete — cannot confirm there are no conflicts.",
                ),
            )
        }

        if (hasIngredientRestriction && missingIngredientIds.isNotEmpty()) {
            val count = missingIngredientIds.size
            reasons.add(
                AnalysisReason(
                    rule = RuleCode.MISSING_INGREDIENT_RECORD,
                    severity = Verdict.UNVERIFIED,
                    blocking = false,
                    offender = "$count unverified ingredient record${if (count == 1) "" else "s"}",
                    limit = "All linked ingredients must be verifiable",
                    message = "Data completeness rule: $count linked ingredient${if (count == 1) "" else "s"} could not be loaded — cannot verify allergen or diet safety.",
                ),
            )
        }

        // 3. Per-serving nutrient limits (demo values from NutrientLimitsConfig)
        for (spec in NutrientLimitsConfig.perServingLimits) {
            if (spec.condition !in conditions) continue
            val value = item.nutrition.valueForKey(spec.nutrientKey)
            val cautionStr = "${formatNumber(spec.cautionAbove)} ${spec.unit}"
            val unsafeStr = "${formatNumber(spec.unsafeAbove)} ${spec.unit}"

            when {
                value == null || !value.isFinite() -> {
                    reasons.add(
                        AnalysisReason(
                            rule = RuleCode.NUTRIENT_UNKNOWN,
                            severity = Verdict.UNVERIFIED,
                            blocking = false,
                            offender = "${spec.nutrientLabel}: unknown",
                            limit = "Demo limit: caution > $cautionStr, unsafe > $unsafeStr (${spec.condition.label})",
                            message = "${spec.condition.label} rule: ${spec.nutrientLabel.lowercase(Locale.US)} per serving is unknown (demo limits: caution > $cautionStr, unsafe > $unsafeStr).",
                        ),
                    )
                }
                value > spec.unsafeAbove -> {
                    val valStr = "${formatNumber(value)} ${spec.unit}"
                    reasons.add(
                        AnalysisReason(
                            rule = RuleCode.NUTRIENT_UNSAFE,
                            severity = Verdict.UNSAFE,
                            blocking = false,
                            offender = "${spec.nutrientLabel}: $valStr",
                            limit = "Demo unsafe limit: > $unsafeStr per serving (${spec.condition.label})",
                            message = "${spec.condition.label} rule: ${spec.nutrientLabel.lowercase(Locale.US)} is $valStr, above the demo limit of $unsafeStr per serving.",
                        ),
                    )
                }
                value > spec.cautionAbove -> {
                    val valStr = "${formatNumber(value)} ${spec.unit}"
                    reasons.add(
                        AnalysisReason(
                            rule = RuleCode.NUTRIENT_CAUTION,
                            severity = Verdict.CAUTION,
                            blocking = false,
                            offender = "${spec.nutrientLabel}: $valStr",
                            limit = "Demo caution limit: > $cautionStr per serving (${spec.condition.label})",
                            message = "${spec.condition.label} rule: ${spec.nutrientLabel.lowercase(Locale.US)} is $valStr, above the demo caution limit of $cautionStr per serving.",
                        ),
                    )
                }
            }
        }

        val sortedReasons = reasons.sortedWith(
            compareByDescending<AnalysisReason> { it.severity.severity }
                .thenByDescending { it.severe },
        )
        val worstVerdict = sortedReasons.maxByOrNull { it.severity.severity }?.severity ?: Verdict.SAFE
        return HealthAnalysis(verdict = worstVerdict, reasons = sortedReasons)
    }

    /**
     * Aggregates sugar, carbs, sodium, and saturated fat across the whole cart.
     * When total quantity > 1, generates warnings comparing cart totals against the user's
     * per-serving demo limits from [NutrientLimitsConfig] (and flags unknown values).
     */
    fun analyzeCartNutrition(
        profile: UserProfile,
        lines: List<CartLineInput>,
    ): CartNutritionSummary {
        val activeLines = lines.filter { it.quantity > 0 }
        val totalQty = activeLines.sumOf { it.quantity }

        var sugar = 0.0
        var carbs = 0.0
        var sodium = 0.0
        var satFat = 0.0
        var missingSugar = 0
        var missingCarbs = 0
        var missingSodium = 0
        var missingSatFat = 0

        for (line in activeLines) {
            val n = line.item.nutrition
            val q = line.quantity
            n.sugarG?.takeIf { it.isFinite() }?.let { sugar += it * q } ?: run { missingSugar += q }
            n.carbsG?.takeIf { it.isFinite() }?.let { carbs += it * q } ?: run { missingCarbs += q }
            n.sodiumMg?.takeIf { it.isFinite() }?.let { sodium += it * q } ?: run { missingSodium += q }
            n.satFatG?.takeIf { it.isFinite() }?.let { satFat += it * q } ?: run { missingSatFat += q }
        }

        val totals = CartNutrientTotals(
            sugarG = sugar,
            carbsG = carbs,
            sodiumMg = sodium,
            satFatG = satFat,
            missingSugarCount = missingSugar,
            missingCarbsCount = missingCarbs,
            missingSodiumCount = missingSodium,
            missingSatFatCount = missingSatFat,
        )

        if (totalQty <= 1) {
            return CartNutritionSummary(totalQuantity = totalQty, totals = totals, warnings = emptyList())
        }

        val conditions = profile.parsedConditions()
        val warnings = mutableListOf<CartNutrientWarning>()

        for (spec in NutrientLimitsConfig.perServingLimits) {
            if (spec.condition !in conditions) continue
            val (sum, missingCount) = when (spec.nutrientKey) {
                "sugarG" -> sugar to missingSugar
                "carbsG" -> carbs to missingCarbs
                "sodiumMg" -> sodium to missingSodium
                "satFatG" -> satFat to missingSatFat
                else -> continue
            }

            if (missingCount > 0) {
                val partialStr = "${formatNumber(sum)} ${spec.unit}"
                val exceedsUnsafe = sum > spec.unsafeAbove
                val limitStr = "${formatNumber(spec.unsafeAbove)} ${spec.unit}"
                warnings.add(
                    CartNutrientWarning(
                        condition = spec.condition,
                        nutrientKey = spec.nutrientKey,
                        nutrientLabel = spec.nutrientLabel,
                        severity = if (exceedsUnsafe) Verdict.UNSAFE else Verdict.UNVERIFIED,
                        totalValue = null,
                        perServingLimit = if (exceedsUnsafe) spec.unsafeAbove else spec.cautionAbove,
                        message = if (exceedsUnsafe) {
                            "Cart total ${spec.nutrientLabel.lowercase(Locale.US)} is already at least $partialStr (above the demo limit of $limitStr), with $missingCount item${if (missingCount == 1) "" else "s"} missing data (${spec.condition.label})."
                        } else {
                            "Cart total ${spec.nutrientLabel.lowercase(Locale.US)} is at least $partialStr, with $missingCount item${if (missingCount == 1) "" else "s"} missing data (${spec.condition.label})."
                        },
                    ),
                )
            } else if (sum > spec.unsafeAbove) {
                warnings.add(buildCartWarning(spec, Verdict.UNSAFE, sum, spec.unsafeAbove, "unsafe"))
            } else if (sum > spec.cautionAbove) {
                warnings.add(buildCartWarning(spec, Verdict.CAUTION, sum, spec.cautionAbove, "caution"))
            }
        }

        return CartNutritionSummary(
            totalQuantity = totalQty,
            totals = totals,
            warnings = warnings.sortedByDescending { it.severity.severity },
        )
    }

    private fun buildCartWarning(
        spec: NutrientLimitSpec,
        severity: Verdict,
        total: Double,
        limit: Double,
        tier: String,
    ): CartNutrientWarning {
        val totalStr = "${formatNumber(total)} ${spec.unit}"
        val limitStr = "${formatNumber(limit)} ${spec.unit}"
        return CartNutrientWarning(
            condition = spec.condition,
            nutrientKey = spec.nutrientKey,
            nutrientLabel = spec.nutrientLabel,
            severity = severity,
            totalValue = total,
            perServingLimit = limit,
            message = "Combined cart ${spec.nutrientLabel.lowercase(Locale.US)} is $totalStr, above the demo per-serving $tier limit of $limitStr (${spec.condition.label}).",
        )
    }

    internal fun effectiveAllergens(ingredient: Ingredient): Set<Allergen> {
        val result = linkedSetOf<Allergen>()
        result.addAll(ingredient.parsedAllergens())
        KNOWN_ALLERGEN_ALIASES[normalize(ingredient.name)]?.let { result.add(it) }
        for (alias in ingredient.aliases) {
            KNOWN_ALLERGEN_ALIASES[normalize(alias)]?.let { result.add(it) }
        }
        return result
    }

    private fun checkDietViolation(
        diet: Diet,
        flags: Set<IngredientFlag>,
        allergens: Set<Allergen>,
    ): String? = when (diet) {
        Diet.VEGETARIAN -> when {
            IngredientFlag.MEAT in flags || IngredientFlag.PORK in flags || IngredientFlag.BEEF in flags -> "meat"
            Allergen.FISH in allergens -> "fish"
            Allergen.SHELLFISH in allergens -> "shellfish"
            else -> null
        }
        Diet.VEGAN -> when {
            IngredientFlag.MEAT in flags || IngredientFlag.PORK in flags || IngredientFlag.BEEF in flags -> "meat"
            IngredientFlag.ANIMAL_PRODUCT in flags -> "animal product"
            Allergen.MILK in allergens -> "milk/dairy"
            Allergen.EGG in allergens -> "egg"
            Allergen.FISH in allergens -> "fish"
            Allergen.SHELLFISH in allergens -> "shellfish"
            else -> null
        }
        Diet.NO_PORK -> if (IngredientFlag.PORK in flags) "pork" else null
        Diet.NO_BEEF -> if (IngredientFlag.BEEF in flags) "beef" else null
    }

    private fun findAvoidMatch(ingredient: Ingredient, rawAvoid: String): String? {
        val needle = normalize(rawAvoid)
        if (needle.isEmpty()) return null
        val candidates = listOf(ingredient.name) + ingredient.aliases
        val boundaryRegex = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(needle)}(?![\\p{L}\\p{N}])")
        for (candidate in candidates) {
            val normalizedCandidate = normalize(candidate)
            if (normalizedCandidate == needle || boundaryRegex.containsMatchIn(normalizedCandidate)) {
                return candidate
            }
        }
        return null
    }

    private fun NutritionInfo.valueForKey(key: String): Double? = when (key) {
        "calories" -> calories
        "sugarG" -> sugarG
        "carbsG" -> carbsG
        "sodiumMg" -> sodiumMg
        "satFatG" -> satFatG
        "proteinG" -> proteinG
        else -> null
    }

    private fun normalize(raw: String): String =
        raw.trim().lowercase(Locale.US).replace(WHITESPACE_REGEX, " ")

    internal fun formatNumber(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }
}
