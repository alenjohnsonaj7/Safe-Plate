package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val PAYMENT_METHOD_COD = "CASH_ON_DELIVERY"

@Keep
@IgnoreExtraProperties
data class OrderItemSnapshot(
    val menuItemId: String = "",
    val name: String = "",
    val priceINR: Double = 0.0,
    val qty: Int = 1,
    val verdict: String = Verdict.UNVERIFIED.key,
    val reasons: List<String> = emptyList(),
) {
    fun parsedVerdict(): Verdict = Verdict.fromKey(verdict)
    fun lineTotalINR(): Double = priceINR * qty
}

@Keep
@IgnoreExtraProperties
data class OrderStatusEvent(
    val status: String = OrderStatus.PLACED.key,
    val at: Timestamp? = null,
) {
    fun parsedStatus(): OrderStatus = OrderStatus.fromKey(status)
}

/**
 * Customer order snapshot stored at /orders/{orderId}.
 * Stores per-item warnings only — never the customer's medical profile.
 */
@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String? = null,
    val address: String = "",
    val phone: String = "",
    val items: List<OrderItemSnapshot> = emptyList(),
    val totalINR: Double = 0.0,
    val status: String = OrderStatus.PLACED.key,
    val statusHistory: List<OrderStatusEvent> = emptyList(),
    val warningsAcknowledged: Boolean = false,
    val hasWarnings: Boolean = false,
    val hasBlockedConflict: Boolean = false,
    val paymentMethod: String = PAYMENT_METHOD_COD,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun parsedStatus(): OrderStatus = OrderStatus.fromKey(status)
    fun shortCode(): String = id.takeLast(6).uppercase().ifEmpty { "ORDER" }
    fun totalItemCount(): Int = items.sumOf { it.qty }
}
