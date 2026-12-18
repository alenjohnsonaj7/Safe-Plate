package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Ingredient(
    @DocumentId val id: String = "",
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    val flags: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedAllergens(): List<Allergen> = allergens.mapNotNull { Allergen.fromKey(it) }
    fun parsedFlags(): List<IngredientFlag> = flags.mapNotNull { IngredientFlag.fromKey(it) }
}
