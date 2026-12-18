package com.example.domain.health

import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Diet
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.model.NutritionInfo
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import com.example.data.seed.DemoCatalogSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthRuleEngineTest {

    private val seedIngredients: Map<String, Ingredient> = DemoCatalogSeed.ingredients.associate { seed ->
        seed.id to Ingredient(
            id = seed.id,
            name = seed.name,
            aliases = seed.aliases,
            allergens = seed.allergens.map { it.key },
            flags = seed.flags.map { it.key },
            active = true,
        )
    }

    private val seedMenuItems: Map<String, MenuItem> = DemoCatalogSeed.menuItems.associate { seed ->
        seed.id to MenuItem(
            id = seed.id,
            name = seed.name,
            description = seed.description,
            category = seed.category,
            priceINR = seed.priceINR,
            available = true,
            ingredientIds = seed.ingredientIds,
            nutrition = seed.nutrition,
            ingredientsComplete = seed.ingredientsComplete,
        )
    }

    // --- 8 Required Spec Tests (Section 10) ---

    @Test
    fun peanutAllergy_withPeanutDish_isUnsafeSevereWarningAndNotBlocked() {
        val profile = UserProfile(allergies = listOf(Allergen.PEANUT.key))
        val idliPeanut = seedMenuItems.getValue("dish_idli_peanut_chutney")

        val result = HealthRuleEngine.analyze(profile, idliPeanut, seedIngredients)

        assertEquals(Verdict.UNSAFE, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.hasSevereWarning)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.ALLERGY_MATCH && it.severe && it.offender.contains("Peanut") })
    }

    @Test
    fun milkAllergy_foundThroughGheeAlias_isUnsafeSevereWarningAndNotBlocked() {
        val profile = UserProfile(allergies = listOf(Allergen.MILK.key))

        // 1. Seeded ghee (explicit milk allergen + aliases)
        val masalaDosa = seedMenuItems.getValue("dish_masala_dosa")
        val seededResult = HealthRuleEngine.analyze(profile, masalaDosa, seedIngredients)
        assertEquals(Verdict.UNSAFE, seededResult.verdict)
        assertFalse(seededResult.blocked)
        assertTrue(seededResult.hasSevereWarning)
        assertTrue(seededResult.requiresAcknowledgement)
        assertTrue(seededResult.reasons.any { it.rule == RuleCode.ALLERGY_MATCH && it.severe && it.offender.contains("Ghee") })

        // 2. Untagged ingredient identified strictly via alias ("ghee")
        val untaggedGhee = Ingredient(
            id = "ing_custom_fat",
            name = "House cooking fat",
            aliases = listOf("ghee", "clarified butter"),
            allergens = emptyList(),
        )
        val customDish = MenuItem(
            id = "dish_custom",
            name = "Roasted Dosa",
            ingredientIds = listOf(untaggedGhee.id),
            ingredientsComplete = true,
        )
        val aliasResult = HealthRuleEngine.analyze(profile, customDish, listOf(untaggedGhee))
        assertEquals(Verdict.UNSAFE, aliasResult.verdict)
        assertFalse(aliasResult.blocked)
        assertTrue(aliasResult.hasSevereWarning)
        assertTrue(aliasResult.requiresAcknowledgement)
        assertTrue(aliasResult.reasons.any { it.rule == RuleCode.ALLERGY_MATCH && it.severe })
    }

    @Test
    fun diabetes_withPayasam_isUnsafeAndNotBlocked() {
        val profile = UserProfile(conditions = listOf(Condition.DIABETES.key))
        val payasam = seedMenuItems.getValue("dish_ada_pradhaman") // sugar 38g > 25, carbs 82g > 75

        val result = HealthRuleEngine.analyze(profile, payasam, seedIngredients)

        assertEquals(Verdict.UNSAFE, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.NUTRIENT_UNSAFE && it.offender.contains("Sugar") })
        assertTrue(result.reasons.any { it.rule == RuleCode.NUTRIENT_UNSAFE && it.offender.contains("Carbs") })
    }

    @Test
    fun diabetes_withUnknownSugar_isUnverified() {
        val profile = UserProfile(conditions = listOf(Condition.DIABETES.key))
        val sulaimani = seedMenuItems.getValue("dish_sulaimani") // sugarG = null, carbsG = null

        val result = HealthRuleEngine.analyze(profile, sulaimani, seedIngredients)

        assertEquals(Verdict.UNVERIFIED, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.NUTRIENT_UNKNOWN && it.offender.contains("Sugar") })

        // Even when carbs are known and safe, missing sugar alone still returns UNVERIFIED
        val partialItem = MenuItem(
            id = "dish_partial",
            name = "Light Tea",
            ingredientIds = emptyList(),
            nutrition = NutritionInfo(sugarG = null, carbsG = 12.0),
            ingredientsComplete = true,
        )
        val partialResult = HealthRuleEngine.analyze(profile, partialItem, emptyMap())
        assertEquals(Verdict.UNVERIFIED, partialResult.verdict)
    }

    @Test
    fun allergy_withIncompleteIngredientList_isUnverified() {
        val profile = UserProfile(allergies = listOf(Allergen.PEANUT.key))
        val chefSpecial = seedMenuItems.getValue("dish_chef_special_bowl") // ingredientsComplete = false

        val result = HealthRuleEngine.analyze(profile, chefSpecial, seedIngredients)

        assertEquals(Verdict.UNVERIFIED, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.INCOMPLETE_INGREDIENTS })
    }

    @Test
    fun valuesExactlyAtLimit_doNotExceedIt() {
        val profile = UserProfile(
            conditions = listOf(
                Condition.DIABETES.key,
                Condition.HYPERTENSION.key,
                Condition.HIGH_CHOLESTEROL.key,
            ),
        )

        // Exactly at caution limits -> SAFE
        val atCaution = MenuItem(
            id = "dish_caution_edge",
            name = "Caution Edge Dish",
            nutrition = NutritionInfo(
                sugarG = 10.0,
                carbsG = 45.0,
                sodiumMg = 600.0,
                satFatG = 5.0,
            ),
            ingredientsComplete = true,
        )
        val cautionEdgeResult = HealthRuleEngine.analyze(profile, atCaution, emptyMap())
        assertEquals(Verdict.SAFE, cautionEdgeResult.verdict)
        assertTrue(cautionEdgeResult.reasons.isEmpty())

        // Exactly at unsafe limits -> CAUTION (not UNSAFE)
        val atUnsafe = MenuItem(
            id = "dish_unsafe_edge",
            name = "Unsafe Edge Dish",
            nutrition = NutritionInfo(
                sugarG = 25.0,
                carbsG = 75.0,
                sodiumMg = 1000.0,
                satFatG = 10.0,
            ),
            ingredientsComplete = true,
        )
        val unsafeEdgeResult = HealthRuleEngine.analyze(profile, atUnsafe, emptyMap())
        assertEquals(Verdict.CAUTION, unsafeEdgeResult.verdict)
        assertEquals(4, unsafeEdgeResult.reasons.size)
        assertTrue(unsafeEdgeResult.reasons.all { it.rule == RuleCode.NUTRIENT_CAUTION })

        // Just above unsafe limits -> UNSAFE
        val aboveUnsafe = atUnsafe.copy(
            nutrition = NutritionInfo(sugarG = 25.1, carbsG = 75.1, sodiumMg = 1000.1, satFatG = 10.1),
        )
        val aboveUnsafeResult = HealthRuleEngine.analyze(profile, aboveUnsafe, emptyMap())
        assertEquals(Verdict.UNSAFE, aboveUnsafeResult.verdict)
        assertEquals(4, aboveUnsafeResult.reasons.size)
        assertTrue(aboveUnsafeResult.reasons.all { it.rule == RuleCode.NUTRIENT_UNSAFE })
    }

    @Test
    fun emptyProfile_returnsSafe() {
        val emptyProfile = UserProfile()
        val payasam = seedMenuItems.getValue("dish_ada_pradhaman")
        val incomplete = seedMenuItems.getValue("dish_chef_special_bowl")

        assertEquals(Verdict.SAFE, HealthRuleEngine.analyze(emptyProfile, payasam, seedIngredients).verdict)
        assertEquals(Verdict.SAFE, HealthRuleEngine.analyze(emptyProfile, incomplete, seedIngredients).verdict)
    }

    @Test
    fun multipleConditions_returnEveryReasonAndWorstVerdict() {
        val profile = UserProfile(
            conditions = listOf(
                Condition.DIABETES.key,
                Condition.HYPERTENSION.key,
                Condition.HIGH_CHOLESTEROL.key,
                Condition.LACTOSE_INTOLERANCE.key,
            ),
            allergies = listOf(Allergen.MILK.key),
        )
        val paneer = seedMenuItems.getValue("dish_paneer_butter_masala")
        // paneer: sugar 8.5 (ok), carbs 19 (ok), sodium 890 (CAUTION > 600), satFat 12.5 (UNSAFE > 10),
        // milk in paneer + butter (2 allergy + 2 lactose)

        val result = HealthRuleEngine.analyze(profile, paneer, seedIngredients)

        assertEquals(Verdict.UNSAFE, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.hasSevereWarning)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.ALLERGY_MATCH })
        assertTrue(result.reasons.any { it.rule == RuleCode.LACTOSE_MILK })
        assertTrue(result.reasons.any { it.rule == RuleCode.NUTRIENT_CAUTION && it.offender.contains("Sodium") })
        assertTrue(result.reasons.any { it.rule == RuleCode.NUTRIENT_UNSAFE && it.offender.contains("Saturated fat") })

        // Verify UNVERIFIED outranks CAUTION when no UNSAFE rule triggers
        val priorityProfile = UserProfile(
            conditions = listOf(Condition.DIABETES.key, Condition.HYPERTENSION.key),
        )
        val mixedItem = MenuItem(
            id = "dish_mixed",
            name = "Mixed",
            nutrition = NutritionInfo(sugarG = null, carbsG = 20.0, sodiumMg = 750.0),
            ingredientsComplete = true,
        )
        val mixedResult = HealthRuleEngine.analyze(priorityProfile, mixedItem, emptyMap())
        assertEquals(Verdict.UNVERIFIED, mixedResult.verdict)
        assertEquals(2, mixedResult.reasons.size)
        assertEquals(Verdict.UNVERIFIED, mixedResult.reasons.first().severity)
        assertEquals(Verdict.CAUTION, mixedResult.reasons.last().severity)
    }

    // --- Additional Safety & Edge-Case Tests ---

    @Test
    fun celiac_withGlutenDish_isUnsafeSevereWarningAndNotBlocked() {
        val profile = UserProfile(conditions = listOf(Condition.CELIAC.key))
        val parotta = seedMenuItems.getValue("dish_kerala_parotta")

        val result = HealthRuleEngine.analyze(profile, parotta, seedIngredients)

        assertEquals(Verdict.UNSAFE, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.hasSevereWarning)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.CELIAC_GLUTEN && it.severe })
    }

    @Test
    fun lactoseIntolerance_withMilk_isCautionAndNotBlocked() {
        val profile = UserProfile(conditions = listOf(Condition.LACTOSE_INTOLERANCE.key))
        val avial = seedMenuItems.getValue("dish_avial") // contains curd

        val result = HealthRuleEngine.analyze(profile, avial, seedIngredients)

        assertEquals(Verdict.CAUTION, result.verdict)
        assertFalse(result.blocked)
        assertTrue(result.requiresAcknowledgement)
        assertTrue(result.reasons.any { it.rule == RuleCode.LACTOSE_MILK })
    }

    @Test
    fun coconutMilk_isNotFlaggedAsDairyMilk() {
        val profile = UserProfile(
            allergies = listOf(Allergen.MILK.key),
            diets = listOf(Diet.VEGAN.key),
        )
        val appam = seedMenuItems.getValue("dish_appam") // rice flour, coconut milk, yeast, sugar, salt

        val result = HealthRuleEngine.analyze(profile, appam, seedIngredients)

        assertEquals(Verdict.SAFE, result.verdict)
        assertTrue(result.reasons.isEmpty())
    }

    @Test
    fun avoidIngredients_matchesNameAndAliasWithWordBoundaries() {
        val profile = UserProfile(avoidIngredients = listOf("clarified butter", "garlic", "egg"))
        val dosa = seedMenuItems.getValue("dish_masala_dosa") // has ghee (alias: clarified butter)
        val kadala = seedMenuItems.getValue("dish_kadala_curry") // has "Ginger & garlic"

        val dosaResult = HealthRuleEngine.analyze(profile, dosa, seedIngredients)
        assertEquals(Verdict.UNSAFE, dosaResult.verdict)
        assertFalse(dosaResult.blocked)
        assertTrue(dosaResult.reasons.any { it.rule == RuleCode.AVOID_INGREDIENT && it.offender.contains("clarified butter") })

        val kadalaResult = HealthRuleEngine.analyze(profile, kadala, seedIngredients)
        assertEquals(Verdict.UNSAFE, kadalaResult.verdict)
        assertTrue(kadalaResult.reasons.any { it.rule == RuleCode.AVOID_INGREDIENT && it.offender.contains("Ginger & garlic") })

        // "egg" must NOT falsely match "Eggplant"
        val eggplant = Ingredient(id = "ing_eggplant", name = "Eggplant", aliases = listOf("brinjal"))
        val eggplantDish = MenuItem(id = "d_ep", name = "Eggplant Stir Fry", ingredientIds = listOf("ing_eggplant"), ingredientsComplete = true)
        val epResult = HealthRuleEngine.analyze(profile, eggplantDish, listOf(eggplant))
        assertEquals(Verdict.SAFE, epResult.verdict)
    }

    @Test
    fun diets_detectMeatFishDairyPorkAndBeef() {
        val vegetarian = UserProfile(diets = listOf(Diet.VEGETARIAN.key))
        val vegan = UserProfile(diets = listOf(Diet.VEGAN.key))
        val noPork = UserProfile(diets = listOf(Diet.NO_PORK.key))
        val noBeef = UserProfile(diets = listOf(Diet.NO_BEEF.key))

        assertEquals(Verdict.UNSAFE, HealthRuleEngine.analyze(vegetarian, seedMenuItems.getValue("dish_fish_curry"), seedIngredients).verdict)
        assertEquals(Verdict.SAFE, HealthRuleEngine.analyze(vegetarian, seedMenuItems.getValue("dish_avial"), seedIngredients).verdict)
        assertEquals(Verdict.UNSAFE, HealthRuleEngine.analyze(vegan, seedMenuItems.getValue("dish_avial"), seedIngredients).verdict)
        assertEquals(Verdict.UNSAFE, HealthRuleEngine.analyze(noPork, seedMenuItems.getValue("dish_pork_ulathiyathu"), seedIngredients).verdict)
        assertEquals(Verdict.SAFE, HealthRuleEngine.analyze(noPork, seedMenuItems.getValue("dish_beef_fry"), seedIngredients).verdict)
        assertEquals(Verdict.UNSAFE, HealthRuleEngine.analyze(noBeef, seedMenuItems.getValue("dish_beef_fry"), seedIngredients).verdict)
        assertFalse(HealthRuleEngine.analyze(vegan, seedMenuItems.getValue("dish_beef_fry"), seedIngredients).blocked)
    }

    @Test
    fun missingIngredientRecord_yieldsUnverifiedForRestrictedUser() {
        val profile = UserProfile(allergies = listOf(Allergen.SOY.key))
        val dish = MenuItem(
            id = "d_missing",
            name = "Mystery Sauce",
            ingredientIds = listOf("ing_nonexistent"),
            ingredientsComplete = true,
        )

        val result = HealthRuleEngine.analyze(profile, dish, emptyMap())

        assertEquals(Verdict.UNVERIFIED, result.verdict)
        assertTrue(result.reasons.any { it.rule == RuleCode.MISSING_INGREDIENT_RECORD })
    }

    @Test
    fun cartTotals_warnWhenQuantityExceedsOne() {
        val profile = UserProfile(conditions = listOf(Condition.DIABETES.key))
        val mildSweet = MenuItem(
            id = "d_sweet",
            name = "Mild Snack",
            nutrition = NutritionInfo(sugarG = 8.0, carbsG = 20.0, sodiumMg = 100.0, satFatG = 1.0),
            ingredientsComplete = true,
        )
        // Qty 1 -> no multi-item cart warning
        val single = HealthRuleEngine.analyzeCartNutrition(profile, listOf(CartLineInput(mildSweet, 1)))
        assertFalse(single.isMultiItemCart)
        assertTrue(single.warnings.isEmpty())

        // Qty 2 -> sugar 16g (>10 CAUTION), carbs 40g (<=45 ok)
        val doubleQty = HealthRuleEngine.analyzeCartNutrition(profile, listOf(CartLineInput(mildSweet, 2)))
        assertTrue(doubleQty.isMultiItemCart)
        assertEquals(16.0, doubleQty.totals.sugarG, 0.001)
        assertEquals(1, doubleQty.warnings.size)
        assertEquals(Verdict.CAUTION, doubleQty.warnings.first().severity)

        // Qty 4 -> sugar 32g (>25 UNSAFE), carbs 80g (>75 UNSAFE)
        val quadQty = HealthRuleEngine.analyzeCartNutrition(profile, listOf(CartLineInput(mildSweet, 4)))
        assertEquals(2, quadQty.warnings.size)
        assertTrue(quadQty.warnings.all { it.severity == Verdict.UNSAFE })

        // Missing nutrient with known partial sum already above unsafe stays UNSAFE
        val unknownSweet = mildSweet.copy(id = "d_unk", nutrition = NutritionInfo(sugarG = null, carbsG = 10.0))
        val mixedHigh = HealthRuleEngine.analyzeCartNutrition(
            profile,
            listOf(CartLineInput(mildSweet, 4), CartLineInput(unknownSweet, 1)),
        )
        val sugarWarning = mixedHigh.warnings.first { it.nutrientKey == "sugarG" }
        assertEquals(Verdict.UNSAFE, sugarWarning.severity)
        assertEquals(1, mixedHigh.totals.missingSugarCount)
    }

    @Test
    fun demoCatalogSeed_hasUniqueIdsAndValidReferences() {
        val ingIds = DemoCatalogSeed.ingredients.map { it.id }
        val dishIds = DemoCatalogSeed.menuItems.map { it.id }
        assertEquals(ingIds.size, ingIds.toSet().size)
        assertEquals(dishIds.size, dishIds.toSet().size)
        assertTrue(DemoCatalogSeed.ingredients.size >= 40)
        assertTrue(DemoCatalogSeed.menuItems.size >= 20)

        val validIngSet = ingIds.toSet()
        for (dish in DemoCatalogSeed.menuItems) {
            assertTrue("Dish ${dish.id} nutrition must be marked estimated", dish.nutrition.estimated)
            for (refId in dish.ingredientIds) {
                assertTrue("Dish ${dish.id} references unknown ingredient $refId", refId in validIngSet)
            }
        }
        assertTrue(DemoCatalogSeed.menuItems.any { !it.ingredientsComplete })
    }
}
