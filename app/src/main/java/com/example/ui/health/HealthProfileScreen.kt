package com.example.ui.health

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Diet
import com.example.data.model.UserProfile
import com.example.data.repository.HealthProfileInput
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.theme.LocalSafePlateColors

@Composable
fun HealthProfileScreen(
    profileState: UiState<UserProfile?>,
    isMutating: Boolean,
    reportState: ReportExtractionUiState,
    onRetry: () -> Unit,
    onSave: (HealthProfileInput) -> Unit,
    onDeleteHealthData: () -> Unit,
    onReportPicked: (Uri) -> Unit,
    onClearReport: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (profileState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    SectionLoadingCard(message = stringResource(R.string.health_loading))
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    SectionErrorCard(
                        title = stringResource(R.string.health_error_title),
                        message = profileState.message,
                        onRetry = onRetry,
                    )
                }
            }
            is UiState.Success -> {
                val profile = profileState.data
                if (profile == null) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        SectionEmptyCard(
                            icon = Icons.Rounded.PersonOff,
                            title = stringResource(R.string.health_empty_title),
                            body = stringResource(R.string.health_empty_body),
                            action = {
                                Button(onClick = onRetry) {
                                    Text(stringResource(R.string.action_retry))
                                }
                            },
                        )
                    }
                } else {
                    HealthProfileEditorContent(
                        profile = profile,
                        isMutating = isMutating,
                        reportState = reportState,
                        onSave = onSave,
                        onDeleteHealthData = onDeleteHealthData,
                        onReportPicked = onReportPicked,
                        onClearReport = onClearReport,
                        onShowMessage = onShowMessage,
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthProfileEditorContent(
    profile: UserProfile,
    isMutating: Boolean,
    reportState: ReportExtractionUiState,
    onSave: (HealthProfileInput) -> Unit,
    onDeleteHealthData: () -> Unit,
    onReportPicked: (Uri) -> Unit,
    onClearReport: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val palette = LocalSafePlateColors.current
    val reportAppliedTemplate = stringResource(R.string.msg_report_applied)
    val reportAlreadyPresentMsg = stringResource(R.string.msg_report_already_present)

    val savedConditions = remember(profile.conditions) { profile.parsedConditions() }
    val savedAllergies = remember(profile.allergies) { profile.parsedAllergies() }
    val savedDiets = remember(profile.diets) { profile.parsedDiets() }
    val savedAvoid = remember(profile.avoidIngredients) { profile.avoidIngredients }
    val existingConsent = profile.consentAt

    var conditions by remember { mutableStateOf<Set<Condition>>(savedConditions) }
    var allergies by remember { mutableStateOf<Set<Allergen>>(savedAllergies) }
    var diets by remember { mutableStateOf<Set<Diet>>(savedDiets) }
    var avoidIngredients by remember { mutableStateOf<List<String>>(savedAvoid) }
    var consentChecked by remember { mutableStateOf(existingConsent != null) }
    var showConsentError by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Resync local draft when saved Firestore values change (e.g., after save or delete).
    LaunchedEffect(savedConditions, savedAllergies, savedDiets, savedAvoid, existingConsent) {
        conditions = savedConditions
        allergies = savedAllergies
        diets = savedDiets
        avoidIngredients = savedAvoid
        consentChecked = existingConsent != null
        showConsentError = false
    }

    val isDirty = conditions != savedConditions ||
        allergies != savedAllergies ||
        diets != savedDiets ||
        avoidIngredients != savedAvoid ||
        (existingConsent == null && consentChecked)

    val hasAnySavedData = existingConsent != null || profile.hasAnyHealthData()

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.health_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (existingConsent != null) palette.safeContainer else palette.unverifiedContainer,
                    ) {
                        Text(
                            text = stringResource(
                                if (existingConsent != null) {
                                    R.string.account_consent_recorded
                                } else {
                                    R.string.account_consent_pending
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (existingConsent != null) palette.safeContent else palette.unverifiedContent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.health_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "disclaimer_top") {
            MedicalDisclaimerBanner()
        }

        item(key = "consent") {
            HealthConsentCard(
                checked = consentChecked,
                onCheckedChange = {
                    consentChecked = it
                    if (it) showConsentError = false
                },
                enabled = !isMutating,
                existingConsentAt = existingConsent,
                showRequiredError = showConsentError,
            )
        }

        item(key = "report_upload") {
            ReportExtractionCard(
                state = reportState,
                currentConditions = conditions,
                currentAllergies = allergies,
                enabled = !isMutating,
                onFilePicked = onReportPicked,
                onApplySelected = { pickedConditions, pickedAllergies ->
                    val addedCount = (pickedConditions - conditions).size + (pickedAllergies - allergies).size
                    conditions = conditions + pickedConditions
                    allergies = allergies + pickedAllergies
                    onClearReport()
                    onShowMessage(
                        if (addedCount > 0) {
                            reportAppliedTemplate.format(addedCount)
                        } else {
                            reportAlreadyPresentMsg
                        },
                    )
                },
                onDismiss = onClearReport,
            )
        }

        item(key = "conditions") {
            ConditionsSelectorCard(
                selected = conditions,
                onToggle = { c ->
                    conditions = if (c in conditions) conditions - c else conditions + c
                },
                enabled = !isMutating,
            )
        }

        item(key = "allergies") {
            AllergiesSelectorCard(
                selected = allergies,
                onToggle = { a ->
                    allergies = if (a in allergies) allergies - a else allergies + a
                },
                enabled = !isMutating,
            )
        }

        item(key = "diets") {
            DietsSelectorCard(
                selected = diets,
                onToggle = { d ->
                    diets = if (d in diets) diets - d else diets + d
                },
                enabled = !isMutating,
            )
        }

        item(key = "avoid") {
            AvoidIngredientsCard(
                items = avoidIngredients,
                onAdd = { avoidIngredients = avoidIngredients + it },
                onRemove = { term -> avoidIngredients = avoidIngredients.filterNot { it == term } },
                enabled = !isMutating,
            )
        }

        item(key = "save_actions") {
            SafePlateCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text(
                    text = stringResource(
                        when {
                            isDirty -> R.string.health_unsaved_hint
                            existingConsent == null -> R.string.account_consent_pending
                            else -> R.string.health_no_changes_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDirty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isDirty) {
                        OutlinedButton(
                            onClick = {
                                conditions = savedConditions
                                allergies = savedAllergies
                                diets = savedDiets
                                avoidIngredients = savedAvoid
                                consentChecked = existingConsent != null
                                showConsentError = false
                            },
                            enabled = !isMutating,
                            modifier = Modifier.testTag("reset_health_profile_button"),
                        ) {
                            Text(stringResource(R.string.health_reset_button))
                        }
                    }
                    Button(
                        onClick = {
                            if (existingConsent == null && !consentChecked) {
                                showConsentError = true
                            } else {
                                showConsentError = false
                                onSave(
                                    HealthProfileInput(
                                        conditions = conditions,
                                        allergies = allergies,
                                        diets = diets,
                                        avoidIngredients = avoidIngredients,
                                        consentGranted = consentChecked,
                                        existingConsentAt = existingConsent,
                                    ),
                                )
                            }
                        },
                        enabled = !isMutating && (isDirty || existingConsent == null),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_health_profile_button"),
                    ) {
                        if (isMutating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.health_save_button))
                    }
                }
            }
        }

        if (hasAnySavedData) {
            item(key = "delete_section") {
                SafePlateCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                ) {
                    Text(
                        text = stringResource(R.string.health_delete_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.health_delete_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        enabled = !isMutating,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.testTag("delete_health_data_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.health_delete_button))
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isMutating) showDeleteDialog = false },
            title = { Text(stringResource(R.string.health_delete_dialog_title)) },
            text = { Text(stringResource(R.string.health_delete_dialog_body)) },
            confirmButton = {
                TextButton(
                    enabled = !isMutating,
                    onClick = {
                        showDeleteDialog = false
                        onClearReport()
                        onDeleteHealthData()
                    },
                    modifier = Modifier.testTag("confirm_delete_health_data_button"),
                ) {
                    Text(
                        text = stringResource(R.string.health_delete_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }, enabled = !isMutating) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
