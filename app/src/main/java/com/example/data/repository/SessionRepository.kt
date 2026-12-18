package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.auth.isBootstrapAdminAccount
import com.example.data.model.AdminRecord
import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Diet
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
private val BASIC_EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val ALLOWED_CONDITION_KEYS = Condition.entries.map { it.key }.toSet()
private val ALLOWED_ALLERGEN_KEYS = Allergen.entries.map { it.key }.toSet()
private val ALLOWED_DIET_KEYS = Diet.entries.map { it.key }.toSet()

data class HealthProfileInput(
    val conditions: Set<Condition>,
    val allergies: Set<Allergen>,
    val diets: Set<Diet>,
    val avoidIngredients: List<String>,
    val consentGranted: Boolean,
    val existingConsentAt: Timestamp?,
)

class SessionRepository(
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
     * Ensures /users/{uid} exists on first sign-in and keeps an admin's mirrored role synced.
     * Authorization always relies on firestore.rules (bootstrap verified email or /admins/{uid}).
     */
    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        if (uid.isBlank()) {
            return Result.failure(IllegalStateException("Signed-in user ID is blank."))
        }
        val profilePath = "users/$uid"
        return try {
            val isBootstrap = isBootstrapAdminAccount(user.email, user.isEmailVerified)
            val isListedAdmin = if (isBootstrap) {
                true
            } else {
                db.collection("admins").document(uid).get().await().exists()
            }
            val expectedRole = if (isBootstrap || isListedAdmin) UserRole.ADMIN.key else UserRole.USER.key

            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()

            if (!snapshot.exists()) {
                val safeName = user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore('@')?.trim()?.takeIf { it.isNotBlank() }
                    ?: "SafePlate Member"
                val clampedName = safeName.take(120)
                // Keep exact email casing from Firebase Auth to match request.auth.token.email.
                val payload = mapOf(
                    "userId" to uid,
                    "name" to clampedName,
                    "email" to user.email.orEmpty(),
                    "role" to expectedRole,
                    "conditions" to emptyList<String>(),
                    "allergies" to emptyList<String>(),
                    "diets" to emptyList<String>(),
                    "avoidIngredients" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val existingRole = snapshot.getString("role")
                if (expectedRole == UserRole.ADMIN.key && existingRole != UserRole.ADMIN.key) {
                    docRef.update(
                        mapOf(
                            "role" to UserRole.ADMIN.key,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeIsAdmin(userId: String, email: String?, emailVerified: Boolean): Flow<Boolean> {
        if (userId.isBlank()) return flowOf(false)
        if (isBootstrapAdminAccount(email, emailVerified)) return flowOf(true)
        val path = "admins/$userId"
        return db.collection("admins").document(userId)
            .snapshots()
            .map { snapshot -> snapshot.exists() }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(toLog, OperationType.GET, path)
                }
                // Fail closed: unknown admin status defaults to non-admin.
                emit(false)
            }
    }

    suspend fun updateDisplayName(userId: String, rawName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val trimmed = rawName.trim()
            require(trimmed.length in 1..120) { "Display name must be between 1 and 120 characters." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "name" to trimmed,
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

    /**
     * Saves the owner's private health profile. Enforces explicit consent before persisting.
     * Medical field values are never written to application logs.
     */
    suspend fun saveHealthProfile(userId: String, input: HealthProfileInput): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val conditions = input.conditions.map { it.key }.filter { it in ALLOWED_CONDITION_KEYS }.distinct()
            val allergies = input.allergies.map { it.key }.filter { it in ALLOWED_ALLERGEN_KEYS }.distinct()
            val diets = input.diets.map { it.key }.filter { it in ALLOWED_DIET_KEYS }.distinct()
            val avoidIngredients = input.avoidIngredients
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }

            require(conditions.size <= 5) { "At most 5 conditions are supported." }
            require(allergies.size <= 10) { "At most 10 allergies are supported." }
            require(diets.size <= 4) { "At most 4 diets are supported." }
            require(avoidIngredients.size <= 50) { "At most 50 avoided ingredients are allowed." }
            require(avoidIngredients.all { it.length <= 80 }) { "Each avoided ingredient must be 80 characters or fewer." }

            val hasExistingConsent = input.existingConsentAt != null
            require(hasExistingConsent || input.consentGranted) {
                "Please confirm consent before saving your health profile."
            }

            val payload = mutableMapOf<String, Any>(
                "conditions" to conditions,
                "allergies" to allergies,
                "diets" to diets,
                "avoidIngredients" to avoidIngredients,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!hasExistingConsent && input.consentGranted) {
                payload["consentAt"] = FieldValue.serverTimestamp()
            }

            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently clears all saved health data and revokes recorded consent on /users/{uid}.
     */
    suspend fun deleteHealthData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "conditions" to emptyList<String>(),
                        "allergies" to emptyList<String>(),
                        "diets" to emptyList<String>(),
                        "avoidIngredients" to emptyList<String>(),
                        "consentAt" to FieldValue.delete(),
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

    /**
     * Collect only when caller is verified as an admin (enforced by firestore.rules).
     */
    fun observeAdmins(): Flow<List<AdminRecord>> = flow {
        val uid = requireUserId()
        val path = "admins"
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun grantAdmin(rawTargetUid: String, rawEmail: String, rawLabel: String): Result<Unit> {
        val targetUid = rawTargetUid.trim()
        val path = "admins/$targetUid"
        var isUpdate = false
        return try {
            val actorUid = requireUserId()
            val email = rawEmail.trim()
            val label = rawLabel.trim().takeIf { it.isNotEmpty() }
            require(VALID_ID_REGEX.matches(targetUid)) {
                "User ID must contain only letters, numbers, underscores, or hyphens (1–128 chars)."
            }
            require(email.length in 3..254 && BASIC_EMAIL_REGEX.matches(email)) {
                "Enter a valid email address."
            }
            require(label == null || label.length <= 120) {
                "Note must be 120 characters or fewer."
            }

            val docRef = db.collection("admins").document(targetUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                isUpdate = true
                val updatePayload = mutableMapOf<String, Any>(
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                updatePayload["label"] = label ?: FieldValue.delete()
                docRef.update(updatePayload).await()
            } else {
                val payload: Map<String, Any> = buildMap {
                    put("userId", targetUid)
                    put("email", email)
                    if (label != null) put("label", label)
                    put("grantedBy", actorUid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAdmin(targetUid: String): Result<Unit> {
        val trimmed = targetUid.trim()
        val path = "admins/$trimmed"
        return try {
            val actorUid = requireUserId()
            require(VALID_ID_REGEX.matches(trimmed)) { "Invalid user ID." }
            require(trimmed != actorUid) { "You cannot revoke your own admin access." }
            db.collection("admins").document(trimmed).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
