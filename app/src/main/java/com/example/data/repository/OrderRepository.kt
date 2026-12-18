package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.toUserFriendlyFirestoreMessage
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PAYMENT_METHOD_COD
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import com.example.domain.health.CartLineInput
import com.example.domain.health.HealthAnalysis
import com.example.domain.health.HealthRuleEngine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs
import kotlin.math.round

private val VALID_ORDER_DOC_ID = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
private const val MAX_ORDER_LINES = 30
private const val MAX_LINE_QTY = 20
private const val MAX_ORDER_TOTAL_INR = 500_000.0

data class CheckoutLineRequest(
    val menuItemId: String,
    val quantity: Int,
    val seenPriceINR: Double?,
    val seenVerdict: Verdict?,
)

sealed class CheckoutOutcome {
    data class Success(val orderId: String, val totalINR: Double) : CheckoutOutcome()
    data class NeedsReview(val message: String) : CheckoutOutcome()
    data class Error(val message: String) : CheckoutOutcome()
}

class OrderRepository(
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
     * Owner-scoped orders stream matching firestore.rules allow list constraint.
     * Sorted client-side by createdAt descending to avoid requiring a composite index.
     */
    fun observeMyOrders(userId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        if (uid != userId || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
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
     * Admin-only stream of all orders. Collect strictly inside verified admin UI.
     */
    fun observeAllOrders(): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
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
     * Re-checks the entire cart against fresh SERVER-side Firestore records (profile, menu items,
     * and every referenced ingredient) before creating /orders/{orderId}.
     * Never trusts cached items, prices, availability, or client-computed verdicts.
     */
    suspend fun placeOrder(
        userId: String,
        customerName: String?,
        rawAddress: String,
        rawPhone: String,
        lines: List<CheckoutLineRequest>,
        warningsAcknowledged: Boolean,
        seenCartWarningCount: Int = 0,
    ): CheckoutOutcome {
        val path = "orders"
        return try {
            val uid = requireUserId()
            if (uid != userId) {
                return CheckoutOutcome.Error("Signed-in account changed. Please try again.")
            }

            val address = rawAddress.trim()
            val phone = rawPhone.trim()
            if (address.length !in 5..400) {
                return CheckoutOutcome.Error("Enter a delivery address between 5 and 400 characters.")
            }
            val digitCount = phone.count { it.isDigit() }
            if (phone.length !in 7..20 || digitCount < 7) {
                return CheckoutOutcome.Error("Enter a valid phone number (7–20 characters).")
            }
            if (lines.isEmpty() || lines.size > MAX_ORDER_LINES) {
                return CheckoutOutcome.Error("Your cart must contain between 1 and $MAX_ORDER_LINES dishes.")
            }
            if (lines.any { !VALID_ORDER_DOC_ID.matches(it.menuItemId) || it.quantity !in 1..MAX_LINE_QTY }) {
                return CheckoutOutcome.Error("One or more cart quantities are invalid.")
            }

            // 1. Force-fetch fresh profile and every referenced menu item directly from Firestore server.
            val (freshProfile, freshMenuById) = coroutineScope {
                val profileDeferred = async {
                    db.collection("users").document(uid).get(Source.SERVER).await()
                }
                val menuDeferreds = lines.map { it.menuItemId }.distinct().map { id ->
                    async {
                        val snap = try {
                            db.collection("menuItems").document(id).get(Source.SERVER).await()
                        } catch (e: FirebaseFirestoreException) {
                            // For non-admins, disabled or deleted dishes fail the /menuItems get rule.
                            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
                        }
                        id to snap
                    }
                }
                val profileSnap = profileDeferred.await()
                val profile = if (profileSnap.exists()) {
                    profileSnap.toObject(UserProfile::class.java)
                        ?: return@coroutineScope null to emptyMap<String, MenuItem>()
                } else {
                    return@coroutineScope null to emptyMap<String, MenuItem>()
                }
                val menus = menuDeferreds.awaitAll().mapNotNull { (id, snap) ->
                    if (snap != null && snap.exists()) {
                        snap.toObject(MenuItem::class.java)?.let { id to it }
                    } else {
                        null
                    }
                }.toMap()
                profile to menus
            }

            if (freshProfile == null) {
                return CheckoutOutcome.Error("Could not load your latest health profile. Please try again.")
            }

            // 2. Verify availability of every cart dish against fresh records.
            val unavailable = mutableListOf<String>()
            for (req in lines) {
                val item = freshMenuById[req.menuItemId]
                if (item == null || !item.available) {
                    unavailable.add(item?.name ?: req.menuItemId)
                }
            }
            if (unavailable.isNotEmpty()) {
                return CheckoutOutcome.NeedsReview(
                    "Some dishes are no longer available: ${unavailable.joinToString(", ")}. Please remove them and try again.",
                )
            }

            // 3. Force-fetch every distinct ingredient referenced by the cart dishes from server.
            val allIngredientIds = freshMenuById.values.flatMap { it.ingredientIds }.distinct()
            val freshIngredientsById: Map<String, Ingredient> = coroutineScope {
                allIngredientIds.map { ingId ->
                    async {
                        if (!VALID_ORDER_DOC_ID.matches(ingId)) {
                            null
                        } else {
                            val snap = db.collection("ingredients").document(ingId).get(Source.SERVER).await()
                            if (snap.exists()) snap.toObject(Ingredient::class.java)?.let { ingId to it } else null
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }

            // 4. Re-run deterministic health rule engine on fresh records.
            data class EvaluatedLine(
                val request: CheckoutLineRequest,
                val item: MenuItem,
                val analysis: HealthAnalysis,
            )

            val evaluated = lines.map { req ->
                val item = freshMenuById.getValue(req.menuItemId)
                val analysis = HealthRuleEngine.analyze(freshProfile, item, freshIngredientsById)
                EvaluatedLine(req, item, analysis)
            }

            // 5. Track severe allergen/celiac warnings without blocking checkout.
            val hasSevereConflict = evaluated.any { it.analysis.hasSevereWarning }

            // 6. Recompute totals & multi-item cart nutrient warnings.
            val rawTotal = evaluated.sumOf { it.item.priceINR * it.request.quantity }
            val totalINR = round(rawTotal * 100.0) / 100.0
            if (!totalINR.isFinite() || totalINR <= 0.0 || totalINR > MAX_ORDER_TOTAL_INR) {
                return CheckoutOutcome.Error("Order total is outside the allowed limit (₹500,000).")
            }

            val cartSummary = HealthRuleEngine.analyzeCartNutrition(
                profile = freshProfile,
                lines = evaluated.map { CartLineInput(it.item, it.request.quantity) },
            )
            val hasWarnings = evaluated.any { it.analysis.requiresAcknowledgement } ||
                hasSevereConflict ||
                cartSummary.warnings.isNotEmpty()

            // 7. Detect stale prices, newly escalated verdicts, or unacknowledged warnings.
            val changes = mutableListOf<String>()
            for (line in evaluated) {
                val seenPrice = line.request.seenPriceINR
                if (seenPrice != null && abs(line.item.priceINR - seenPrice) >= 0.01) {
                    changes.add("${line.item.name} price updated")
                }
                val seenVerdict = line.request.seenVerdict
                if (seenVerdict == null && line.analysis.verdict != Verdict.SAFE) {
                    changes.add("${line.item.name} requires safety review")
                } else if (seenVerdict != null && line.analysis.verdict.severity > seenVerdict.severity) {
                    changes.add("${line.item.name} safety verdict changed to ${line.analysis.verdict.key}")
                }
            }
            if (cartSummary.warnings.size > seenCartWarningCount) {
                changes.add("combined cart nutrition warnings updated")
            }
            if (changes.isNotEmpty()) {
                return CheckoutOutcome.NeedsReview(
                    "Menu or safety data changed during our fresh check (${changes.joinToString("; ")}). Please review and confirm before placing your order.",
                )
            }
            if (hasWarnings && !warningsAcknowledged) {
                return CheckoutOutcome.NeedsReview(
                    "Please check the acknowledgement box to confirm you reviewed all safety warnings.",
                )
            }

            // 8. Persist order with per-item warnings only (never the user's medical profile).
            val now = Timestamp.now()
            val itemMaps = evaluated.map { line ->
                mapOf(
                    "menuItemId" to line.item.id,
                    "name" to line.item.name,
                    "priceINR" to line.item.priceINR,
                    "qty" to line.request.quantity,
                    "verdict" to line.analysis.verdict.key,
                    "reasons" to line.analysis.reasons.map { it.message },
                )
            }
            val safeCustomerName = (customerName ?: freshProfile.name).trim().take(120).takeIf { it.isNotEmpty() }
            val orderRef = db.collection(path).document()
            val payload: Map<String, Any> = buildMap {
                put("userId", uid)
                if (safeCustomerName != null) put("customerName", safeCustomerName)
                put("address", address)
                put("phone", phone)
                put("items", itemMaps)
                put("totalINR", totalINR)
                put("status", OrderStatus.PLACED.key)
                put(
                    "statusHistory",
                    listOf(mapOf("status" to OrderStatus.PLACED.key, "at" to now)),
                )
                put("warningsAcknowledged", warningsAcknowledged)
                put("hasWarnings", hasWarnings)
                put("hasBlockedConflict", hasSevereConflict)
                put("paymentMethod", PAYMENT_METHOD_COD)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            orderRef.set(payload).await()
            CheckoutOutcome.Success(orderId = orderRef.id, totalINR = totalINR)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.CREATE, path)
            val msg = if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                "An active internet connection is required to verify safety against the latest menu before ordering."
            } else {
                e.toUserFriendlyFirestoreMessage("Could not place your order. Please try again.")
            }
            CheckoutOutcome.Error(msg)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            CheckoutOutcome.Error(
                e.toUserFriendlyFirestoreMessage("Could not place your order. Please try again."),
            )
        }
    }

    /**
     * Atomically advances an order to a valid forward status (admin-only in firestore.rules).
     * Cancellation is allowed strictly before OUT_FOR_DELIVERY.
     */
    suspend fun updateOrderStatus(orderId: String, nextStatus: OrderStatus): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(VALID_ORDER_DOC_ID.matches(orderId)) { "Invalid order ID." }
            val orderRef = db.collection("orders").document(orderId)

            db.runTransaction { tx ->
                val snap = tx.get(orderRef)
                require(snap.exists()) { "Order not found." }
                val current = OrderStatus.fromKey(snap.getString("status"))
                require(nextStatus in current.nextAllowedStatuses()) {
                    "Cannot change order from ${current.label} to ${nextStatus.label}."
                }
                val order = snap.toObject(Order::class.java)
                    ?: throw IllegalStateException("Could not parse order.")
                val updatedHistory = order.statusHistory.map { ev ->
                    mapOf(
                        "status" to ev.status,
                        "at" to (ev.at ?: Timestamp.now()),
                    )
                } + mapOf(
                    "status" to nextStatus.key,
                    "at" to Timestamp.now(),
                )
                tx.update(
                    orderRef,
                    mapOf(
                        "status" to nextStatus.key,
                        "statusHistory" to updatedHistory,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
