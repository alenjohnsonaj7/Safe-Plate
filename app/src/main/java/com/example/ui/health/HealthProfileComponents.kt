package com.example.ui.health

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Allergen
import com.example.data.model.Condition
import com.example.data.model.Diet
import com.example.ui.components.SafePlateCard
import com.example.ui.theme.LocalSafePlateColors
import com.google.firebase.Timestamp
import java.text.DateFormat
import java.util.Date

@Composable
internal fun HealthConsentCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    existingConsentAt: Timestamp?,
    showRequiredError: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSafePlateColors.current

    if (existingConsentAt != null) {
        val dateText = remember(existingConsentAt) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(existingConsentAt.seconds * 1000L))
        }
        SafePlateCard(
            modifier = modifier,
            containerColor = palette.safeContainer.copy(alpha = 0.55f),
            borderColor = palette.safeContent.copy(alpha = 0.25f),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = palette.safeContent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.health_consent_recorded_on, dateText),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.safeContent,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.health_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val borderColor = when {
        showRequiredError -> MaterialTheme.colorScheme.error
        checked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    SafePlateCard(
        modifier = modifier,
        containerColor = if (showRequiredError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        borderColor = borderColor,
    ) {
        SectionHeaderRow(
            icon = Icons.Rounded.Lock,
            iconTint = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.health_consent_title),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.health_consent_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (showRequiredError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onValueChange = onCheckedChange,
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("health_consent_checkbox"),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = stringResource(R.string.health_consent_checkbox),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (showRequiredError) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.health_consent_required_error),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConditionsSelectorCard(
    selected: Set<Condition>,
    onToggle: (Condition) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    SafePlateCard(modifier = modifier) {
        SectionHeaderRow(
            icon = Icons.Rounded.MedicalInformation,
            iconTint = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.health_conditions_title),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.health_conditions_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Condition.entries.forEach { condition ->
                val isSelected = condition in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(condition) },
                    enabled = enabled,
                    label = { Text(condition.label) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.testTag("condition_chip_${condition.key}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllergiesSelectorCard(
    selected: Set<Allergen>,
    onToggle: (Allergen) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSafePlateColors.current
    SafePlateCard(modifier = modifier) {
        SectionHeaderRow(
            icon = Icons.Rounded.WarningAmber,
            iconTint = palette.unsafeContent,
            title = stringResource(R.string.health_allergies_title),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.health_allergies_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Allergen.entries.forEach { allergen ->
                val isSelected = allergen in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(allergen) },
                    enabled = enabled,
                    label = { Text(allergen.label) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.unsafeContainer,
                        selectedLabelColor = palette.unsafeContent,
                        selectedLeadingIconColor = palette.unsafeContent,
                    ),
                    modifier = Modifier.testTag("allergy_chip_${allergen.key}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DietsSelectorCard(
    selected: Set<Diet>,
    onToggle: (Diet) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    SafePlateCard(modifier = modifier) {
        SectionHeaderRow(
            icon = Icons.Rounded.Restaurant,
            iconTint = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.health_diets_title),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.health_diets_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Diet.entries.forEach { diet ->
                val isSelected = diet in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(diet) },
                    enabled = enabled,
                    label = { Text(diet.label) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.testTag("diet_chip_${diet.key}"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AvoidIngredientsCard(
    items: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    fun submitDraft() {
        val trimmed = draft.trim()
        errorRes = when {
            trimmed.isEmpty() || trimmed.length > 80 -> R.string.health_avoid_error_length
            items.size >= 50 -> R.string.health_avoid_error_limit
            items.any { it.equals(trimmed, ignoreCase = true) } -> R.string.health_avoid_error_duplicate
            else -> null
        }
        if (errorRes == null) {
            onAdd(trimmed)
            draft = ""
        }
    }

    SafePlateCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionHeaderRow(
                icon = Icons.Rounded.Block,
                iconTint = MaterialTheme.colorScheme.primary,
                title = stringResource(R.string.health_avoid_title),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.health_avoid_count, items.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.health_avoid_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    if (errorRes != null) errorRes = null
                },
                enabled = enabled && items.size < 50,
                label = { Text(stringResource(R.string.health_avoid_input_label)) },
                placeholder = { Text(stringResource(R.string.health_avoid_input_hint)) },
                singleLine = true,
                isError = errorRes != null,
                supportingText = errorRes?.let { res -> { Text(stringResource(res)) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitDraft() }),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .weight(1f)
                    .testTag("avoid_ingredient_input"),
            )
            FilledTonalButton(
                onClick = ::submitDraft,
                enabled = enabled && items.size < 50 && draft.isNotBlank(),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .testTag("add_avoid_ingredient_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_add))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.health_avoid_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { term ->
                    InputChip(
                        selected = true,
                        onClick = { if (enabled) onRemove(term) },
                        enabled = enabled,
                        label = { Text(term) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.health_avoid_remove_cd, term),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("avoid_chip_${term.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
