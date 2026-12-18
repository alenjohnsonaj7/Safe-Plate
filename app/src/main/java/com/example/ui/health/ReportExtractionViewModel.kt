package com.example.ui.health

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.toUserFriendlyAiMessage
import com.example.data.ai.ReportExtractionResult
import com.example.data.ai.ReportFileReader
import com.example.data.ai.ReportReadError
import com.example.data.ai.ReportReadResult
import com.example.data.ai.SafePlateAiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ReportExtractionVM"

data class ReportErrorStrings(
    val unreadable: String,
    val empty: String,
    val tooLarge: String,
    val unsupportedType: String,
    val timedOut: String,
    val genericFailure: String,
)

sealed class ReportExtractionUiState {
    data object Idle : ReportExtractionUiState()
    data object Reading : ReportExtractionUiState()
    data object Extracting : ReportExtractionUiState()
    data class Review(val result: ReportExtractionResult) : ReportExtractionUiState()
    data class Error(val message: String) : ReportExtractionUiState()
}

/**
 * Coordinates in-memory medical report extraction for human confirmation.
 * Raw file bytes are never stored in ViewModel state, written to disk, or logged.
 */
class ReportExtractionViewModel(
    private val aiService: SafePlateAiService = SafePlateAiService(),
) : ViewModel() {

    private val _state = MutableStateFlow<ReportExtractionUiState>(ReportExtractionUiState.Idle)
    val state: StateFlow<ReportExtractionUiState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun processReport(
        contentResolver: ContentResolver,
        uri: Uri,
        errors: ReportErrorStrings,
    ) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _state.value = ReportExtractionUiState.Reading
            val readResult = ReportFileReader.readInMemory(contentResolver, uri)
            val report = when (readResult) {
                is ReportReadResult.Success -> readResult.report
                is ReportReadResult.Failure -> {
                    val msg = when (readResult.reason) {
                        ReportReadError.UNREADABLE -> errors.unreadable
                        ReportReadError.EMPTY -> errors.empty
                        ReportReadError.TOO_LARGE -> errors.tooLarge
                        ReportReadError.UNSUPPORTED_TYPE -> errors.unsupportedType
                    }
                    _state.value = ReportExtractionUiState.Error(msg)
                    return@launch
                }
            }

            _state.value = ReportExtractionUiState.Extracting
            try {
                // extractHealthReport wipes report bytes in its finally block.
                val extracted = aiService.extractHealthReport(report)
                _state.value = ReportExtractionUiState.Review(extracted)
            } catch (_: TimeoutCancellationException) {
                Log.e(TAG, "Report extraction timed out after fallback attempt")
                _state.value = ReportExtractionUiState.Error(errors.timedOut)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Log only exception class so no document text or PII can enter logcat.
                Log.e(TAG, "Report extraction failed (${e.javaClass.simpleName})")
                _state.value = ReportExtractionUiState.Error(
                    e.toUserFriendlyAiMessage(errors.genericFailure),
                )
            } finally {
                report.wipe()
            }
        }
    }

    fun clear() {
        activeJob?.cancel()
        activeJob = null
        _state.value = ReportExtractionUiState.Idle
    }
}
