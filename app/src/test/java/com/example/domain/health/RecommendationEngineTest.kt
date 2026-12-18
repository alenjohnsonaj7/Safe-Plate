package com.example.domain.health

import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.model.NutritionInfo
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import com.example.data.seed.DemoCatalogSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun analyzed(
        id: String,
        name: String = id,
        category: String = "Curries",
        price: Double = 150.0,
        ingredients: List<String> = emptyList(),
        verdict: Verdict = Verdict.SAFE,
        available: Boolean = true,
    ): AnalyzedMenuItem = AnalyzedMenuItem(
        item = MenuItem(
            id = id,
            name = name,
            category = category,
            priceINR = price,
            ingredientIds = ingredients,
            available = available,
            ingredientsComplete = true,
        ),
        analysis = HealthAnalysis(verdict = verdict, reasons = emptyList()),
    )

    @Test
    fun filtersStrictlyToAvailableSafeItemsInSameCategoryExcludingTarget() {
        val target = MenuItem(
            id = "target",
            name = "Target Curry",
            category = "Curries",
            priceINR = 150.0,
            ingredientIds = listOf("a", "b"),
        )
        val candidates = listOf(
            analyzed("target", verdict = Verdict.SAFE, ingredients = listOf("a", "b")),
            analyzed("caution_same", verdict = Verdict.CAUTION, ingredients = listOf("a", "b")),
            analyzed("unsafe_same", verdict = Verdict.UNSAFE, ingredients = listOf("a", "b")),
            analyzed("unverified_same", verdict = Verdict.UNVERIFIED, ingredients = listOf("a", "b")),
            analyzed("disabled_safe", verdict = Verdict.SAFE, available = false, ingredients = listOf("a", "b")),
            analyzed("other_category", category = "Breakfast", verdict = Verdict.SAFE, ingredients = listOf("a", "b")),
            analyzed("safe_same", verdict = Verdict.SAFE, category = "curries", ingredients = listOf("a")),
        )

        val result = RecommendationEngine.findSaferAlternatives(target, candidates)

        assertEquals(listOf("safe_same"), result.map { it.item.id })
    }

    @Test
    fun ranksByJaccardSimilarityAndPriceClosenessAndCapsAtThree() {
        val target = MenuItem(
            id = "target",
            name = "Target",
            category = "Curries",
            priceINR = 100.0,
            ingredientIds = listOf("a", "b", "c", "d"),
        )
        val candidates = listOf(
            analyzed("low_sim_far_price", price = 400.0, ingredients = listOf("z")),
            analyzed("high_sim_close_price", price = 105.0, ingredients = listOf("a", "b", "c", "e")), // J=3/5=0.6
            analyzed("high_sim_far_price", price = 300.0, ingredients = listOf("a", "b", "c", "e")),   // J=0.6, far price
            analyzed("mid_sim_same_price", price = 100.0, ingredients = listOf("a", "b", "x", "y")),   // J=2/6=0.33
            analyzed("best_sim_same_price", price = 100.0, ingredients = listOf("a", "b", "c", "d")),  // J=1.0
        )

        val result = RecommendationEngine.findSaferAlternatives(target, candidates)

        assertEquals(3, result.size)
        assertEquals("best_sim_same_price", result[0].item.id)
        assertEquals("high_sim_close_price", result[1].item.id)
        assertEquals("mid_sim_same_price", result[2].item.id)
    }

    @Test
    fun handlesEmptyIngredientSetsAndEmptyMatchesWithoutNaN() {
        val target = MenuItem(id = "t", category = "Desserts", priceINR = 120.0, ingredientIds = emptyList())
        val emptyIngCandidate = analyzed("c1", category = "Desserts", price = 100.0, ingredients = emptyList())

        val result = RecommendationEngine.findSaferAlternatives(target, listOf(emptyIngCandidate))
        assertEquals(1, result.size)
        assertTrue(result.first().score.isFinite())
        assertEquals(0, result.first().similarityPercent)

        val noMatch = RecommendationEngine.findSaferAlternatives(
            target,
            listOf(analyzed("c2", category = "Desserts", verdict = Verdict.UNSAFE)),
        )
        assertTrue(noMatch.isEmpty())
    }

    @Test
    fun integrationWithSeedCatalog_suggestsSafeMilkFreeBreakfastForParotta() {
        val ingredients = DemoCatalogSeed.ingredients.associate { s ->
            s.id to Ingredient(
                id = s.id,
                name = s.name,
                aliases = s.aliases,
                allergens = s.allergens.map { it.key },
                flags = s.flags.map { it.key },
            )
        }
        val profile = UserProfile(
            allergies = listOf(Allergen.MILK.key, Allergen.GLUTEN.key),
        )
        val analyzedAll = DemoCatalogSeed.menuItems.map { s ->
            val item = MenuItem(
                id = s.id,
                name = s.name,
                category = s.category,
                priceINR = s.priceINR,
                available = true,
                ingredientIds = s.ingredientIds,
                nutrition = s.nutrition,
                ingredientsComplete = s.ingredientsComplete,
            )
            AnalyzedMenuItem(item, HealthRuleEngine.analyze(profile, item, ingredients))
        }
        val parotta = analyzedAll.first { it.item.id == "dish_kerala_parotta" }.item
        val alts = RecommendationEngine.findSaferAlternatives(parotta, analyzedAll)

        assertEquals(3, alts.size)
        assertTrue(alts.all { it.analysis.verdict == Verdict.SAFE })
        assertTrue(alts.all { it.item.category == "Breakfast" })
        // Appam, Puttu, and Idiyappam are the 3 milk-free & gluten-free breakfast dishes
        assertEquals(
            setOf("dish_appam", "dish_puttu", "dish_idiyappam"),
            alts.map { it.item.id }.toSet(),
        )

        // Diabetes on payasam: no other Desserts in seed -> empty safer alternatives
        val diabeticProfile = UserProfile(conditions = listOf(Condition.DIABETES.key))
        val payasam = analyzedAll.first { it.item.id == "dish_ada_pradhaman" }.item
        val diabeticCatalog = analyzedAll.map {
            AnalyzedMenuItem(it.item, HealthRuleEngine.analyze(diabeticProfile, it.item, ingredients))
        }
        assertTrue(RecommendationEngine.findSaferAlternatives(payasam, diabeticCatalog).isEmpty())

        // Verify unused import stays clean
        assertTrue(NutritionInfo().estimated)
    }
}
