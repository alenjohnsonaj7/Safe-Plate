package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Allergen
import com.example.data.model.Ingredient
import com.example.data.model.IngredientFlag
import com.example.data.repository.IngredientInput

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IngredientEditorDialog(
    initial: Ingredient?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (IngredientInput) -> Unit,
) {
    val isEditing = initial != null
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var aliasesText by remember(initial) { mutableStateOf(initial?.aliases?.joinToString(", ").orEmpty()) }
    var selectedAllergens by remember(initial) { mutableStateOf(initial?.allergens?.toSet().orEmpty()) }
    var selectedFlags by remember(initial) { mutableStateOf(initial?.flags?.toSet().orEmpty()) }
    var active by remember(initial) { mutableStateOf(initial?.active ?: true) }
    var attempted by remember { mutableStateOf(false) }

    val trimmedName = name.trim()
    val parsedAliases = aliasesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val nameValid = trimmedName.length in 1..100
    val aliasesValid = parsedAliases.size <= 30 && parsedAliases.all { it.length <= 80 }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .imePadding(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.admin_ing_edit_title else R.string.admin_ing_add_title,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.admin_ing_name_label)) },
                        placeholder = { Text(stringResource(R.string.admin_ing_name_hint)) },
                        singleLine = true,
                        isError = attempted && !nameValid,
                        supportingText = if (attempted && !nameValid) {
                            { Text(stringResource(R.string.admin_ing_name_error)) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ingredient_name_input"),
                    )

                    OutlinedTextField(
                        value = aliasesText,
                        onValueChange = { aliasesText = it },
                        label = { Text(stringResource(R.string.admin_ing_aliases_label)) },
                        placeholder = { Text(stringResource(R.string.admin_ing_aliases_hint)) },
                        isError = attempted && !aliasesValid,
                        supportingText = {
                            Text(
                                stringResource(
                                    if (attempted && !aliasesValid) {
                                        R.string.admin_ing_aliases_error
                                    } else {
                                        R.string.admin_ing_aliases_helper
                                    },
                                ),
                            )
                        },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ingredient_aliases_input"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.admin_ing_allergens_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Allergen.entries.forEach { allergen ->
                                val selected = allergen.key in selectedAllergens
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedAllergens = if (selected) {
                                            selectedAllergens - allergen.key
                                        } else {
                                            selectedAllergens + allergen.key
                                        }
                                    },
                                    label = { Text(allergen.label) },
                                    leadingIcon = if (selected) {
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
                                    modifier = Modifier.testTag("allergen_chip_${allergen.key}"),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.admin_ing_flags_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IngredientFlag.entries.forEach { flag ->
                                val selected = flag.key in selectedFlags
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedFlags = if (selected) {
                                            selectedFlags - flag.key
                                        } else {
                                            selectedFlags + flag.key
                                        }
                                    },
                                    label = { Text(flag.label) },
                                    leadingIcon = if (selected) {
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
                                    modifier = Modifier.testTag("flag_chip_${flag.key}"),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.admin_ing_active_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.admin_ing_active_helper),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it },
                            modifier = Modifier.testTag("ingredient_active_switch"),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, enabled = !isSaving) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            attempted = true
                            if (nameValid && aliasesValid) {
                                onSave(
                                    IngredientInput(
                                        id = initial?.id?.takeIf { it.isNotBlank() },
                                        name = trimmedName,
                                        aliases = parsedAliases,
                                        allergens = selectedAllergens.toList(),
                                        flags = selectedFlags.toList(),
                                        active = active,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.testTag("save_ingredient_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        }
    }
}
