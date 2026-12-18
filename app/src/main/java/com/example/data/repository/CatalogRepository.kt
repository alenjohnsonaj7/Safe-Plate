package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.Allergen
import com.example.data.model.Ingredient
import com.example.data.model.IngredientFlag
import com.example.data.model.MenuItem
import com.example.data.model.NutritionInfo
import com.example.data.seed.DemoCatalogSeed
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_DOC_ID = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
private val VALID_HTTPS_URL = Regex("^https://.+")
private val ALLOWED_ALLERGEN_KEYS = Allergen.entries.map { it.key }.toSet()
private val ALLOWED_FLAG_KEYS = IngredientFlag.entries.map { it.key }.toSet()

data class IngredientInput(
    val id: String? = null,
    val name: String,
    val aliases: List<String>,
    val allergens: List<String>,
    val flags: List<String>,
    val active: Boolean,
)

data class MenuItemInput(
    val id: String? = null,
    val name: String,
    val description: String,
    val category: String,
    val priceINR: Double,
    val imageUrl: String?,
    val available: Boolean,
    val ingredientIds: List<String>,
    val nutrition: NutritionInfo,
    val ingredientsComplete: Boolean,
)

data class SeedResult(
    val ingredientsAdded: Int,
    val ingredientsSkipped: Int,
    val menuItemsAdded: Int,
    val menuItemsSkipped: Int,
)

class CatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    /**
     * Observes all master ingredients (including inactive ones) so safety checks remain intact
     * for dishes still referencing an inactive ingredient. Writes remain admin-only in firestore.rules.
     */
    fun observeAllIngredients(): Flow<List<Ingredient>> = flow {
        val uid = requireUserId()
        val path = "ingredients"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Ingredient::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    /**
     * Collect only inside verified admin UI (unfiltered list is admin-only in firestore.rules).
     */
    fun observeAllMenuItems(): Flow<List<MenuItem>> = flow {
        val uid = requireUserId()
        val path = "menuItems"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareBy<MenuItem> { it.category.lowercase() }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    /**
     * Customer-facing menu stream filtered to available == true to match firestore.rules.
     */
    fun observeAvailableMenuItems(): Flow<List<MenuItem>> = flow {
        val uid = requireUserId()
        val path = "menuItems"
        emitAll(
            db.collection(path)
                .whereEqualTo("available", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareBy<MenuItem> { it.category.lowercase() }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun saveIngredient(input: IngredientInput): Result<Unit> {
        var path = "ingredients"
        return try {
            requireUserId()
            val name = input.name.trim()
            require(name.length in 1..100) { "Ingredient name must be 1–100 characters." }

            val aliases = input.aliases.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            require(aliases.size <= 30) { "At most 30 aliases are allowed." }
            require(aliases.all { it.length <= 80 }) { "Each alias must be 80 characters or fewer." }

            val allergens = input.allergens.distinct()
            require(allergens.size <= 10 && allergens.all { it in ALLOWED_ALLERGEN_KEYS }) {
                "Invalid allergen selection."
            }

            val flags = input.flags.distinct()
            require(flags.size <= 4 && flags.all { it in ALLOWED_FLAG_KEYS }) {
                "Invalid dietary flag selection."
            }

            val existingId = input.id?.trim()?.takeIf { it.isNotEmpty() }
            if (existingId != null) {
                require(VALID_DOC_ID.matches(existingId)) { "Invalid ingredient ID." }
                val docRef = db.collection("ingredients").document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to name,
                        "aliases" to aliases,
                        "allergens" to allergens,
                        "flags" to flags,
                        "active" to input.active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val docRef = db.collection("ingredients").document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "name" to name,
                        "aliases" to aliases,
                        "allergens" to allergens,
                        "flags" to flags,
                        "active" to input.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (input.id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setIngredientActive(ingredientId: String, active: Boolean): Result<Unit> {
        val path = "ingredients/$ingredientId"
        return try {
            requireUserId()
            require(VALID_DOC_ID.matches(ingredientId)) { "Invalid ingredient ID." }
            db.collection("ingredients").document(ingredientId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteIngredient(ingredientId: String): Result<Unit> {
        val path = "ingredients/$ingredientId"
        return try {
            requireUserId()
            require(VALID_DOC_ID.matches(ingredientId)) { "Invalid ingredient ID." }
            val referencing = db.collection("menuItems")
                .whereArrayContains("ingredientIds", ingredientId)
                .limit(1)
                .get()
                .await()
            require(referencing.isEmpty) {
                "This ingredient is still used by one or more dishes. Remove it from those dishes first or mark it inactive."
            }
            db.collection("ingredients").document(ingredientId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMenuItem(input: MenuItemInput): Result<Unit> {
        var path = "menuItems"
        return try {
            requireUserId()
            val name = input.name.trim()
            val description = input.description.trim()
            val category = input.category.trim()
            val imageUrl = input.imageUrl?.trim()?.takeIf { it.isNotEmpty() }

            require(name.length in 1..120) { "Dish name must be 1–120 characters." }
            require(description.length <= 600) { "Description must be 600 characters or fewer." }
            require(category.length in 1..60) { "Category must be 1–60 characters." }
            require(input.priceINR.isFinite() && input.priceINR > 0.0 && input.priceINR <= 100_000.0) {
                "Price must be greater than ₹0 and at most ₹100,000."
            }
            require(imageUrl == null || (imageUrl.length <= 500 && VALID_HTTPS_URL.matches(imageUrl))) {
                "Image URL must start with https:// (max 500 chars)."
            }

            val ingredientIds = input.ingredientIds.distinct()
            require(ingredientIds.size <= 50 && ingredientIds.all { VALID_DOC_ID.matches(it) }) {
                "Select at most 50 valid ingredients."
            }
            validateNutrition(input.nutrition)

            val nutritionMap = input.nutrition.toFirestoreMap()
            val existingId = input.id?.trim()?.takeIf { it.isNotEmpty() }
            if (existingId != null) {
                require(VALID_DOC_ID.matches(existingId)) { "Invalid dish ID." }
                val docRef = db.collection("menuItems").document(existingId)
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "name" to name,
                    "description" to description,
                    "category" to category,
                    "priceINR" to input.priceINR,
                    "available" to input.available,
                    "ingredientIds" to ingredientIds,
                    "nutrition" to nutritionMap,
                    "ingredientsComplete" to input.ingredientsComplete,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                payload["imageUrl"] = imageUrl ?: FieldValue.delete()
                docRef.update(payload).await()
            } else {
                val docRef = db.collection("menuItems").document()
                path = docRef.path
                val payload: Map<String, Any> = buildMap {
                    put("name", name)
                    put("description", description)
                    put("category", category)
                    put("priceINR", input.priceINR)
                    if (imageUrl != null) put("imageUrl", imageUrl)
                    put("available", input.available)
                    put("ingredientIds", ingredientIds)
                    put("nutrition", nutritionMap)
                    put("ingredientsComplete", input.ingredientsComplete)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (input.id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMenuItemAvailable(itemId: String, available: Boolean): Result<Unit> {
        val path = "menuItems/$itemId"
        return try {
            requireUserId()
            require(VALID_DOC_ID.matches(itemId)) { "Invalid dish ID." }
            db.collection("menuItems").document(itemId)
                .update(
                    mapOf(
                        "available" to available,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMenuItem(itemId: String): Result<Unit> {
        val path = "menuItems/$itemId"
        return try {
            requireUserId()
            require(VALID_DOC_ID.matches(itemId)) { "Invalid dish ID." }
            db.collection("menuItems").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Idempotently inserts missing demo ingredients and dishes without overwriting existing admin edits.
     */
    suspend fun seedDemoCatalog(): Result<SeedResult> {
        return try {
            requireUserId()
            val existingIngIds = db.collection("ingredients").get().await().documents.map { it.id }.toSet()
            val existingMenuIds = db.collection("menuItems").get().await().documents.map { it.id }.toSet()

            var ingAdded = 0
            var ingSkipped = 0
            var menuAdded = 0
            var menuSkipped = 0

            val batch = db.batch()
            DemoCatalogSeed.ingredients.forEach { seed ->
                if (seed.id in existingIngIds) {
                    ingSkipped++
                } else {
                    val ref = db.collection("ingredients").document(seed.id)
                    batch.set(
                        ref,
                        mapOf(
                            "name" to seed.name,
                            "aliases" to seed.aliases,
                            "allergens" to seed.allergens.map { it.key },
                            "flags" to seed.flags.map { it.key },
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    ingAdded++
                }
            }

            DemoCatalogSeed.menuItems.forEach { seed ->
                if (seed.id in existingMenuIds) {
                    menuSkipped++
                } else {
                    val ref = db.collection("menuItems").document(seed.id)
                    batch.set(
                        ref,
                        mapOf(
                            "name" to seed.name,
                            "description" to seed.description,
                            "category" to seed.category,
                            "priceINR" to seed.priceINR,
                            "available" to true,
                            "ingredientIds" to seed.ingredientIds,
                            "nutrition" to seed.nutrition.toFirestoreMap(),
                            "ingredientsComplete" to seed.ingredientsComplete,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    menuAdded++
                }
            }

            if (ingAdded + menuAdded > 0) {
                batch.commit().await()
            }
            Result.success(SeedResult(ingAdded, ingSkipped, menuAdded, menuSkipped))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ingredients+menuItems")
            Result.failure(e)
        }
    }

    private fun validateNutrition(n: NutritionInfo) {
        fun checkBound(value: Double?, label: String, max: Double) {
            if (value != null) {
                require(value.isFinite() && value >= 0.0 && value <= max) {
                    "$label must be between 0 and ${max.toInt()}."
                }
            }
        }
        checkBound(n.calories, "Calories", 10_000.0)
        checkBound(n.sugarG, "Sugar", 1_000.0)
        checkBound(n.carbsG, "Carbs", 2_000.0)
        checkBound(n.sodiumMg, "Sodium", 50_000.0)
        checkBound(n.satFatG, "Saturated fat", 1_000.0)
        checkBound(n.proteinG, "Protein", 1_000.0)
    }
}
