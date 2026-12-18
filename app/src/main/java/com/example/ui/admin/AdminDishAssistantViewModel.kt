package com.example.ui.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.toUserFriendlyAiMessage
import com.example.data.ai.AdminDishSuggestion
import com.example.data.ai.CatalogIngredientBrief
import com.example.data.ai.SafePlateAiService
import com.example.data.model.Ingredient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AdminDishAssistantVM"

sealed class DishAssistantUiState {
    data object Idle : DishAssistantUiState()
    data object Loading : DishAssistantUiState()
    data class Success(val suggestion: AdminDishSuggestion) : DishAssistantUiState()
    data class Error(val message: String) : DishAssistantUiState()
}

/**
 * Admin-only assistant suggesting matching catalog ingredients and estimated nutrition
 * for a dish draft. Output is always an "AI estimate" that must be edited/approved before saving.
 */
class AdminDishAssistantViewModel(
    private val aiService: SafePlateAiService = SafePlateAiService(),
) : ViewModel() {

    private val _state = MutableStateFlow<DishAssistantUiState>(DishAssistantUiState.Idle)
    val state: StateFlow<DishAssistantUiState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun suggest(
        dishName: String,
        category: String,
        description: String,
        allIngredients: List<Ingredient>,
        timeoutMessage: String,
        fallbackErrorMessage: String,
    ) {
        if (dishName.trim().length < 2) return
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _state.value = DishAssistantUiState.Loading
            val catalog = allIngredients
                .filter { it.active }
                .map { CatalogIngredientBrief(id = it.id, name = it.name, aliases = it.aliases) }
            try {
                val suggestion = aiService.suggestDishDraft(
                    dishName = dishName,
                    category = category,
                    description = description,
                    catalog = catalog,
                )
                _state.value = DishAssistantUiState.Success(suggestion)
            } catch (_: TimeoutCancellationException) {
                Log.e(TAG, "Admin dish suggestion timed out after fallback attempt")
                _state.value = DishAssistantUiState.Error(timeoutMessage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Admin dish suggestion failed (${e.javaClass.simpleName})")
                _state.value = DishAssistantUiState.Error(
                    e.toUserFriendlyAiMessage(fallbackErrorMessage),
                )
            }
        }
    }

    fun clear() {
        activeJob?.cancel()
        activeJob = null
        _state.value = DishAssistantUiState.Idle
    }
}
