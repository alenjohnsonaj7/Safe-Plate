package com.example.ui.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.toUserFriendlyFirestoreMessage
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.repository.OrderRepository
import com.example.ui.session.ActionFeedback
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
import kotlinx.coroutines.launch

private const val TAG = "AdminOrdersVM"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class AdminOrdersViewModel(
    private val repository: OrderRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _updatingOrderId = MutableStateFlow<String?>(null)
    val updatingOrderId: StateFlow<String?> = _updatingOrderId.asStateFlow()

    private val _feedback = MutableStateFlow<ActionFeedback?>(null)
    val feedback: StateFlow<ActionFeedback?> = _feedback.asStateFlow()

    val ordersState: StateFlow<UiState<List<Order>>> = retryTrigger
        .flatMapLatest {
            repository.observeAllOrders()
                .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing all orders", root)
                    emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load orders.")))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    fun advanceStatus(orderId: String, nextStatus: OrderStatus, successMessage: String) {
        if (_updatingOrderId.value != null) return
        viewModelScope.launch {
            _updatingOrderId.value = orderId
            val result = repository.updateOrderStatus(orderId, nextStatus)
            _updatingOrderId.value = null
            result
                .onSuccess {
                    _feedback.value = ActionFeedback(successMessage, isError = false)
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not update order status."),
                        isError = true,
                    )
                }
        }
    }

    fun retry() {
        retryTrigger.value += 1
    }

    fun clearFeedback() {
        _feedback.value = null
    }
}
