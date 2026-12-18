package com.example.ui.orders

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.toUserFriendlyFirestoreMessage
import com.example.data.model.Order
import com.example.data.repository.CheckoutLineRequest
import com.example.data.repository.CheckoutOutcome
import com.example.data.repository.OrderRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "CartAndOrdersVM"
private const val STOP_TIMEOUT_MS = 5000L
const val MAX_CART_DISTINCT_ITEMS = 30
const val MAX_CART_LINE_QTY = 20

sealed class CheckoutUiState {
    data object Idle : CheckoutUiState()
    data object Placing : CheckoutUiState()
    data class NeedsReview(val message: String) : CheckoutUiState()
    data class Error(val message: String) : CheckoutUiState()
    data class Success(val orderId: String) : CheckoutUiState()
}

@OptIn(ExperimentalCoroutinesApi::class)
class CartAndOrdersViewModel(
    private val repository: OrderRepository,
    private val userId: String,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _cartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())
    val cartQuantities: StateFlow<Map<String, Int>> = _cartQuantities.asStateFlow()

    private val _checkoutState = MutableStateFlow<CheckoutUiState>(CheckoutUiState.Idle)
    val checkoutState: StateFlow<CheckoutUiState> = _checkoutState.asStateFlow()

    val myOrdersState: StateFlow<UiState<List<Order>>> = retryTrigger
        .flatMapLatest {
            repository.observeMyOrders(userId)
                .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing customer orders", root)
                    emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load your orders.")))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    /** Returns true if the item quantity was incremented, false if cart/line cap was reached. */
    fun addToCart(menuItemId: String): Boolean {
        if (menuItemId.isBlank()) return false
        var updated = false
        _cartQuantities.update { current ->
            val existing = current[menuItemId] ?: 0
            if (existing == 0 && current.size >= MAX_CART_DISTINCT_ITEMS) {
                current
            } else if (existing >= MAX_CART_LINE_QTY) {
                current
            } else {
                updated = true
                current + (menuItemId to (existing + 1))
            }
        }
        if (updated && _checkoutState.value !is CheckoutUiState.Placing) {
            _checkoutState.value = CheckoutUiState.Idle
        }
        return updated
    }

    fun decrementItem(menuItemId: String) {
        _cartQuantities.update { current ->
            val existing = current[menuItemId] ?: return@update current
            if (existing <= 1) current - menuItemId else current + (menuItemId to (existing - 1))
        }
        if (_checkoutState.value !is CheckoutUiState.Placing) {
            _checkoutState.value = CheckoutUiState.Idle
        }
    }

    fun removeItem(menuItemId: String) {
        _cartQuantities.update { it - menuItemId }
        if (_checkoutState.value !is CheckoutUiState.Placing) {
            _checkoutState.value = CheckoutUiState.Idle
        }
    }

    fun clearCart() {
        _cartQuantities.value = emptyMap()
        if (_checkoutState.value !is CheckoutUiState.Placing) {
            _checkoutState.value = CheckoutUiState.Idle
        }
    }

    fun placeOrder(
        customerName: String?,
        address: String,
        phone: String,
        lines: List<CheckoutLineRequest>,
        warningsAcknowledged: Boolean,
        seenCartWarningCount: Int,
    ) {
        if (_checkoutState.value is CheckoutUiState.Placing) return
        viewModelScope.launch {
            _checkoutState.value = CheckoutUiState.Placing
            val outcome = repository.placeOrder(
                userId = userId,
                customerName = customerName,
                rawAddress = address,
                rawPhone = phone,
                lines = lines,
                warningsAcknowledged = warningsAcknowledged,
                seenCartWarningCount = seenCartWarningCount,
            )
            when (outcome) {
                is CheckoutOutcome.Success -> {
                    _cartQuantities.value = emptyMap()
                    _checkoutState.value = CheckoutUiState.Success(outcome.orderId)
                }
                is CheckoutOutcome.NeedsReview -> {
                    _checkoutState.value = CheckoutUiState.NeedsReview(outcome.message)
                }
                is CheckoutOutcome.Error -> {
                    _checkoutState.value = CheckoutUiState.Error(outcome.message)
                }
            }
        }
    }

    fun clearCheckoutState() {
        if (_checkoutState.value !is CheckoutUiState.Placing) {
            _checkoutState.value = CheckoutUiState.Idle
        }
    }

    fun retryOrders() {
        retryTrigger.value += 1
    }
}
