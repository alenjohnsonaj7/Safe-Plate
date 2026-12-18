package com.example.ui.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.toUserFriendlyFirestoreMessage
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.repository.CatalogRepository
import com.example.data.repository.IngredientInput
import com.example.data.repository.MenuItemInput
import com.example.data.repository.SeedResult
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

private const val TAG = "AdminCatalogVM"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class AdminCatalogViewModel(
    private val repository: CatalogRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _isSeeding = MutableStateFlow(false)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    private val _feedback = MutableStateFlow<ActionFeedback?>(null)
    val feedback: StateFlow<ActionFeedback?> = _feedback.asStateFlow()

    val ingredientsState: StateFlow<UiState<List<Ingredient>>> = retryTrigger
        .flatMapLatest {
            repository.observeAllIngredients()
                .map<List<Ingredient>, UiState<List<Ingredient>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing ingredients", root)
                    emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load ingredients.")))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    val menuItemsState: StateFlow<UiState<List<MenuItem>>> = retryTrigger
        .flatMapLatest {
            repository.observeAllMenuItems()
                .map<List<MenuItem>, UiState<List<MenuItem>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing menu items", root)
                    emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load menu items.")))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    fun retry() {
        retryTrigger.value += 1
    }

    fun findDishesUsingIngredient(ingredientId: String): List<MenuItem> {
        val dishes = (menuItemsState.value as? UiState.Success)?.data ?: return emptyList()
        return dishes.filter { ingredientId in it.ingredientIds }
    }

    fun saveIngredient(input: IngredientInput, successMessage: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.saveIngredient(input)
            _isMutating.value = false
            result
                .onSuccess {
                    _feedback.value = ActionFeedback(successMessage, isError = false)
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not save ingredient."),
                        isError = true,
                    )
                }
        }
    }

    fun setIngredientActive(ingredientId: String, active: Boolean) {
        viewModelScope.launch {
            val result = repository.setIngredientActive(ingredientId, active)
            result.onFailure { err ->
                _feedback.value = ActionFeedback(
                    err.toUserFriendlyFirestoreMessage("Could not update ingredient status."),
                    isError = true,
                )
            }
        }
    }

    fun deleteIngredient(ingredientId: String, successMessage: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteIngredient(ingredientId)
            _isMutating.value = false
            result
                .onSuccess { _feedback.value = ActionFeedback(successMessage, isError = false) }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not delete ingredient."),
                        isError = true,
                    )
                }
        }
    }

    fun saveMenuItem(input: MenuItemInput, successMessage: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.saveMenuItem(input)
            _isMutating.value = false
            result
                .onSuccess {
                    _feedback.value = ActionFeedback(successMessage, isError = false)
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not save dish."),
                        isError = true,
                    )
                }
        }
    }

    fun setMenuItemAvailable(itemId: String, available: Boolean) {
        viewModelScope.launch {
            val result = repository.setMenuItemAvailable(itemId, available)
            result.onFailure { err ->
                _feedback.value = ActionFeedback(
                    err.toUserFriendlyFirestoreMessage("Could not update dish availability."),
                    isError = true,
                )
            }
        }
    }

    fun deleteMenuItem(itemId: String, successMessage: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteMenuItem(itemId)
            _isMutating.value = false
            result
                .onSuccess { _feedback.value = ActionFeedback(successMessage, isError = false) }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not delete dish."),
                        isError = true,
                    )
                }
        }
    }

    fun loadDemoData(formatMessage: (SeedResult) -> String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isSeeding.value = true
            val result = repository.seedDemoCatalog()
            _isSeeding.value = false
            result
                .onSuccess { seedResult ->
                    _feedback.value = ActionFeedback(formatMessage(seedResult), isError = false)
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not load demo data."),
                        isError = true,
                    )
                }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }
}
