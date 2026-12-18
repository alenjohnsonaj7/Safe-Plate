package com.example.ui.health

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.ALLOWED_REPORT_MIME_TYPES
import com.example.data.ai.ReportExtractionResult
import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.ui.admin.SmallTagPill
import com.example.ui.components.SafePlateCard
import com.example.ui.theme.LocalSafePlateColors

/**
 * Zero-permission SAF medical report upload and human-confirmation card.
 * Every extracted item starts UNCHECKED so nothing is ever saved without explicit user confirmation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportExtractionCard(
    state: ReportExtractionUiState,
    currentConditions: Set<Condition>,
    currentAllergies: Set<Allergen>,
    enabled: Boolean,
    onFilePicked: (Uri) -> Unit,
    onApplySelected: (Set<Condition>, Set<Allergen>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onFilePicked(uri)
    }

    val isBusy = state is ReportExtractionUiState.Reading || state is ReportExtractionUiState.Extracting
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current

    SafePlateCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.report_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.report_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            shape = MaterialTheme.shapes.small,
            color = scheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(15.dp),
                )
                Text(
                    text = stringResource(R.string.report_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (state) {
            is ReportExtractionUiState.Idle -> {
                FilledTonalButton(
                    onClick = { launcher.launch(ALLOWED_REPORT_MIME_TYPES) },
                    enabled = enabled,
                    modifier = Modifier.testTag("upload_report_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.report_upload_button))
                }
            }

            is ReportExtractionUiState.Reading, is ReportExtractionUiState.Extracting -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = stringResource(
                            if (state is ReportExtractionUiState.Reading) {
                                R.string.report_status_reading
                            } else {
                                R.string.report_status_extracting
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }

            is ReportExtractionUiState.Error -> {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = palette.unsafeContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, palette.unsafeContent.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = palette.unsafeContent,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.unsafeContent,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.report_manual_fallback),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.unsafeContent.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { launcher.launch(ALLOWED_REPORT_MIME_TYPES) },
                        enabled = enabled && !isBusy,
                        modifier = Modifier.testTag("upload_report_retry_button"),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.report_discard_button))
                    }
                }
            }

            is ReportExtractionUiState.Review -> {
                ReportReviewContent(
                    result = state.result,
                    currentConditions = currentConditions,
                    currentAllergies = currentAllergies,
                    enabled = enabled,
                    onApply = onApplySelected,
                    onDiscard = onDismiss,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportReviewContent(
    result: ReportExtractionResult,
    currentConditions: Set<Condition>,
    currentAllergies: Set<Allergen>,
    enabled: Boolean,
    onApply: (Set<Condition>, Set<Allergen>) -> Unit,
    onDiscard: () -> Unit,
) {
    // Strictly start UNCHECKED so the user explicitly confirms every single finding.
    var checkedConditions by remember(result) { mutableStateOf<Set<Condition>>(emptySet()) }
    var checkedAllergies by remember(result) { mutableStateOf<Set<Allergen>>(emptySet()) }
    val selectedTotal = checkedConditions.size + checkedAllergies.size
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = scheme.outlineVariant)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallTagPill(
                label = stringResource(R.string.report_ai_badge),
                containerColor = scheme.tertiaryContainer,
                contentColor = scheme.onTertiaryContainer,
            )
            Text(
                text = stringResource(R.string.report_review_title),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
        }
        Text(
            text = stringResource(R.string.report_review_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )

        if (!result.hasAnyMatches) {
            Text(
                text = stringResource(R.string.report_no_matches),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        } else {
            if (result.conditions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.health_conditions_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
                result.conditions.forEach { item ->
                    val checked = item.condition in checkedConditions
                    ExtractionCheckRow(
                        label = item.condition.label,
                        phrase = item.phrase,
                        alreadyInDraft = item.condition in currentConditions,
                        checked = checked,
                        enabled = enabled,
                        onToggle = { now ->
                            checkedConditions = if (now) checkedConditions + item.condition else checkedConditions - item.condition
                        },
                        testTag = "report_cond_${item.condition.key}",
                    )
                }
            }

            if (result.allergies.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.health_allergies_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
                result.allergies.forEach { item ->
                    val checked = item.allergen in checkedAllergies
                    ExtractionCheckRow(
                        label = item.allergen.label,
                        phrase = item.phrase,
                        alreadyInDraft = item.allergen in currentAllergies,
                        checked = checked,
                        enabled = enabled,
                        onToggle = { now ->
                            checkedAllergies = if (now) checkedAllergies + item.allergen else checkedAllergies - item.allergen
                        },
                        testTag = "report_allergy_${item.allergen.key}",
                    )
                }
            }
        }

        if (result.unrecognized.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.report_unrecognized_title),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                result.unrecognized.forEach { note ->
                    SmallTagPill(
                        label = note,
                        containerColor = palette.unverifiedContainer,
                        contentColor = palette.unverifiedContent,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onDiscard,
                enabled = enabled,
                modifier = Modifier.testTag("report_discard_button"),
            ) {
                Text(stringResource(R.string.report_discard_button))
            }
            if (result.hasAnyMatches) {
                Button(
                    onClick = { onApply(checkedConditions, checkedAllergies) },
                    enabled = enabled && selectedTotal > 0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("report_apply_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.report_apply_button, selectedTotal))
                }
            }
        }
    }
}

@Composable
private fun ExtractionCheckRow(
    label: String,
    phrase: String,
    alreadyInDraft: Boolean,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    testTag: String,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (checked) scheme.primaryContainer.copy(alpha = 0.45f) else scheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (checked) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onToggle,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                    )
                    if (alreadyInDraft) {
                        SmallTagPill(
                            label = stringResource(R.string.report_already_selected),
                            containerColor = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                        )
                    }
                }
                Text(
                    text = "\"$phrase\"",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
