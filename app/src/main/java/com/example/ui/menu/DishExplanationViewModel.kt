package com.example.ui.menu

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.toUserFriendlyAiMessage
import com.example.data.ai.DishExplanationInput
import com.example.data.ai.SafePlateAiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DishExplanationVM"
private const val MAX_CACHED_EXPLANATIONS = 40

sealed class DishExplanationUiState {
    data object Idle : DishExplanationUiState()
    data object Loading : DishExplanationUiState()
    data class Success(val text: String) : DishExplanationUiState()
    data class Error(val message: String) : DishExplanationUiState()
}

/**
 * Generates and caches plain-language 2-sentence explanations for deterministic rule-engine
 * verdicts. Never sends user identity data and never modifies the verdict itself.
 */
class DishExplanationViewModel(
    private val aiService: SafePlateAiService = SafePlateAiService(),
) : ViewModel() {

    private val _states = MutableStateFlow<Map<String, DishExplanationUiState>>(emptyMap())
    val states: StateFlow<Map<String, DishExplanationUiState>> = _states.asStateFlow()

    fun explain(
        cacheKey: String,
        input: DishExplanationInput,
        timeoutMessage: String,
        fallbackErrorMessage: String,
    ) {
        val current = _states.value[cacheKey]
        if (current is DishExplanationUiState.Loading) return

        viewModelScope.launch {
            putState(cacheKey, DishExplanationUiState.Loading)
            try {
                val result = aiService.explainDishVerdict(input)
                putState(cacheKey, DishExplanationUiState.Success(result.combined))
            } catch (_: TimeoutCancellationException) {
                Log.e(TAG, "Explanation timed out after fallback attempt")
                putState(cacheKey, DishExplanationUiState.Error(timeoutMessage))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Log only exception class so rule reasons or upstream payloads never enter logcat.
                Log.e(TAG, "Explanation generation failed (${e.javaClass.simpleName})")
                putState(
                    cacheKey,
                    DishExplanationUiState.Error(e.toUserFriendlyAiMessage(fallbackErrorMessage)),
                )
            }
        }
    }

    private fun putState(key: String, value: DishExplanationUiState) {
        _states.update { map ->
            val next = LinkedHashMap(map)
            next[key] = value
            while (next.size > MAX_CACHED_EXPLANATIONS) {
                val oldestKey = next.keys.firstOrNull() ?: break
                next.remove(oldestKey)
            }
            next
        }
    }
}
