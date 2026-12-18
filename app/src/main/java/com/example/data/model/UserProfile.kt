package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val uid: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = UserRole.USER.key,
    val conditions: List<String> = emptyList(),
    val allergies: List<String> = emptyList(),
    val diets: List<String> = emptyList(),
    val avoidIngredients: List<String> = emptyList(),
    val consentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun hasAnyHealthData(): Boolean =
        conditions.isNotEmpty() || allergies.isNotEmpty() || diets.isNotEmpty() || avoidIngredients.isNotEmpty()

    fun parsedConditions(): Set<Condition> = conditions.mapNotNullTo(linkedSetOf()) { Condition.fromKey(it) }
    fun parsedAllergies(): Set<Allergen> = allergies.mapNotNullTo(linkedSetOf()) { Allergen.fromKey(it) }
    fun parsedDiets(): Set<Diet> = diets.mapNotNullTo(linkedSetOf()) { Diet.fromKey(it) }
}
