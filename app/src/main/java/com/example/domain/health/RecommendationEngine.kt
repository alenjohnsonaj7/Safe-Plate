package com.example.domain.health

import com.example.data.model.MenuItem
import com.example.data.model.Verdict
import kotlin.math.abs
import kotlin.math.max

/**
 * A deterministically ranked safer alternative dish.
 * AI is never permitted to add items to or reorder this list.
 */
data class SaferAlternative(
    val item: MenuItem,
    val analysis: HealthAnalysis,
    val score: Double,
    val jaccardSimilarity: Double,
    val priceCloseness: Double,
) {
    val similarityPercent: Int get() = (jaccardSimilarity * 100.0).toInt().coerceIn(0, 100)
}

/**
 * Pure recommendation engine:
 * 1. Filters strictly to available items with verdict [Verdict.SAFE] in the same category.
 * 2. Ranks by ingredient Jaccard similarity and price closeness.
 * 3. Returns at most [limit] items (default 3).
 */
object RecommendationEngine {

    private const val INGREDIENT_WEIGHT = 0.65
    private const val PRICE_WEIGHT = 0.35

    fun findSaferAlternatives(
        target: MenuItem,
        candidates: Collection<AnalyzedMenuItem>,
        limit: Int = 3,
    ): List<SaferAlternative> {
        if (limit <= 0) return emptyList()
        val targetIngredients = target.ingredientIds.toSet()

        return candidates.asSequence()
            .filter { candidate ->
                candidate.item.id != target.id &&
                    candidate.item.available &&
                    candidate.item.category.equals(target.category, ignoreCase = true) &&
                    candidate.analysis.verdict == Verdict.SAFE
            }
            .map { candidate ->
                val jaccard = jaccardSimilarity(targetIngredients, candidate.item.ingredientIds.toSet())
                val priceClose = priceCloseness(target.priceINR, candidate.item.priceINR)
                val score = INGREDIENT_WEIGHT * jaccard + PRICE_WEIGHT * priceClose
                SaferAlternative(
                    item = candidate.item,
                    analysis = candidate.analysis,
                    score = score,
                    jaccardSimilarity = jaccard,
                    priceCloseness = priceClose,
                )
            }
            .sortedWith(
                compareByDescending<SaferAlternative> { it.score }
                    .thenByDescending { it.jaccardSimilarity }
                    .thenBy { abs(it.item.priceINR - target.priceINR) }
                    .thenBy { it.item.name.lowercase() },
            )
            .take(limit)
            .toList()
    }

    internal fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() && b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size
        val union = a.union(b).size
        return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
    }

    internal fun priceCloseness(targetPrice: Double, candidatePrice: Double): Double {
        val denom = max(targetPrice, candidatePrice)
        if (!denom.isFinite() || denom <= 0.0) return 1.0
        val diff = abs(targetPrice - candidatePrice)
        return (1.0 - diff / denom).coerceIn(0.0, 1.0)
    }
}
