package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

val DEFAULT_MENU_CATEGORIES: List<String> = listOf(
    "Breakfast",
    "Curries",
    "Rice & Biryani",
    "Sides & Snacks",
    "Desserts",
    "Beverages",
)

@Keep
@IgnoreExtraProperties
data class NutritionInfo(
    val calories: Double? = null,
    val sugarG: Double? = null,
    val carbsG: Double? = null,
    val sodiumMg: Double? = null,
    val satFatG: Double? = null,
    val proteinG: Double? = null,
    val estimated: Boolean = true,
) {
    fun hasAnyMissingCoreNutrient(): Boolean =
        calories == null || sugarG == null || carbsG == null || sodiumMg == null || satFatG == null || proteinG == null

    fun toFirestoreMap(): Map<String, Any> = buildMap {
        calories?.let { put("calories", it) }
        sugarG?.let { put("sugarG", it) }
        carbsG?.let { put("carbsG", it) }
        sodiumMg?.let { put("sodiumMg", it) }
        satFatG?.let { put("satFatG", it) }
        proteinG?.let { put("proteinG", it) }
        put("estimated", estimated)
    }
}

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val priceINR: Double = 0.0,
    val imageUrl: String? = null,
    val available: Boolean = true,
    val ingredientIds: List<String> = emptyList(),
    val nutrition: NutritionInfo = NutritionInfo(),
    val ingredientsComplete: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
