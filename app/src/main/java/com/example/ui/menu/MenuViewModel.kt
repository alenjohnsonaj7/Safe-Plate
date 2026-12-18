package com.example.ui.menu

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.toUserFriendlyFirestoreMessage
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.repository.CatalogRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

private const val TAG = "MenuViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class MenuCatalogSnapshot(
    val items: List<MenuItem>,
    val ingredientsById: Map<String, Ingredient>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MenuViewModel(
    private val repository: CatalogRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)

    val catalogState: StateFlow<UiState<MenuCatalogSnapshot>> = retryTrigger
        .flatMapLatest {
            combine(
                repository.observeAvailableMenuItems(),
                repository.observeAllIngredients(),
            ) { items, ingredients ->
                UiState.Success(
                    MenuCatalogSnapshot(
                        items = items,
                        ingredientsById = ingredients.associateBy { it.id },
                    ),
                ) as UiState<MenuCatalogSnapshot>
            }.catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing customer menu catalog", root)
                emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load the menu.")))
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
}
