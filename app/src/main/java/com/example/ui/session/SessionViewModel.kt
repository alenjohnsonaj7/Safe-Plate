package com.example.ui.session

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.toUserFriendlyFirestoreMessage
import com.example.data.auth.isBootstrapAdminAccount
import com.example.data.model.AdminRecord
import com.example.data.model.UserProfile
import com.example.data.repository.HealthProfileInput
import com.example.data.repository.SessionRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SessionViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class ActionFeedback(
    val message: String,
    val isError: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(
    private val repository: SessionRepository,
    val userId: String,
    val userEmail: String?,
    val emailVerified: Boolean,
    private val currentUserProvider: () -> FirebaseUser?,
) : ViewModel() {

    val isBootstrapAdmin: Boolean = isBootstrapAdminAccount(userEmail, emailVerified)

    private val retryTrigger = MutableStateFlow(0)
    private val isBootstrapping = MutableStateFlow(true)
    private val bootstrapError = MutableStateFlow<String?>(null)

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _feedback = MutableStateFlow<ActionFeedback?>(null)
    val feedback: StateFlow<ActionFeedback?> = _feedback.asStateFlow()

    val isAdmin: StateFlow<Boolean> = retryTrigger
        .flatMapLatest { repository.observeIsAdmin(userId, userEmail, emailVerified) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = isBootstrapAdmin,
        )

    private val rawProfileFlow = retryTrigger
        .flatMapLatest {
            repository.observeUserProfile(userId)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Failed observing user profile", root)
                    emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load profile.")))
                }
        }

    val profileState: StateFlow<UiState<UserProfile?>> = combine(
        rawProfileFlow,
        isBootstrapping,
        bootstrapError,
    ) { streamState, bootstrapping, initError ->
        when {
            streamState is UiState.Success && streamState.data != null -> streamState
            initError != null -> UiState.Error(initError)
            bootstrapping -> UiState.Loading
            else -> streamState
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading,
    )

    // Attach /admins collection listener strictly when verified as admin.
    val adminsState: StateFlow<UiState<List<AdminRecord>>> = combine(isAdmin, retryTrigger) { admin, _ -> admin }
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeAdmins()
                    .map<List<AdminRecord>, UiState<List<AdminRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Failed observing admins directory", root)
                        emit(UiState.Error(root.toUserFriendlyFirestoreMessage("Failed to load administrators.")))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    init {
        syncProfile()
    }

    fun retrySync() {
        retryTrigger.value += 1
        syncProfile()
    }

    private fun syncProfile() {
        val firebaseUser = currentUserProvider()
        if (firebaseUser == null || firebaseUser.uid != userId) {
            isBootstrapping.value = false
            bootstrapError.value = "Session expired. Please sign in again."
            return
        }
        viewModelScope.launch {
            isBootstrapping.value = true
            bootstrapError.value = null
            val result = repository.ensureUserProfile(firebaseUser)
            result.onFailure { error ->
                bootstrapError.value = error.toUserFriendlyFirestoreMessage("Could not initialize profile.")
            }
            isBootstrapping.value = false
        }
    }

    fun updateDisplayName(newName: String, successMessage: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateDisplayName(userId, newName)
            _isMutating.value = false
            result
                .onSuccess { _feedback.value = ActionFeedback(successMessage, isError = false) }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not update display name."),
                        isError = true,
                    )
                }
        }
    }

    fun saveHealthProfile(
        input: HealthProfileInput,
        successMessage: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.saveHealthProfile(userId, input)
            _isMutating.value = false
            result
                .onSuccess {
                    _feedback.value = ActionFeedback(successMessage, isError = false)
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not save health profile."),
                        isError = true,
                    )
                }
        }
    }

    fun deleteHealthData(successMessage: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteHealthData(userId)
            _isMutating.value = false
            result
                .onSuccess {
                    _feedback.value = ActionFeedback(successMessage, isError = false)
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not delete health data."),
                        isError = true,
                    )
                }
        }
    }

    fun grantAdmin(targetUid: String, email: String, label: String, successMessage: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.grantAdmin(targetUid, email, label)
            _isMutating.value = false
            result
                .onSuccess {
                    _feedback.value = ActionFeedback(successMessage, isError = false)
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not grant admin access."),
                        isError = true,
                    )
                }
        }
    }

    fun revokeAdmin(targetUid: String, successMessage: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.revokeAdmin(targetUid)
            _isMutating.value = false
            result
                .onSuccess { _feedback.value = ActionFeedback(successMessage, isError = false) }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        err.toUserFriendlyFirestoreMessage("Could not revoke admin access."),
                        isError = true,
                    )
                }
        }
    }

    fun showInfo(message: String, isError: Boolean = false) {
        _feedback.value = ActionFeedback(message, isError = isError)
    }

    fun clearFeedback() {
        _feedback.value = null
    }
}
