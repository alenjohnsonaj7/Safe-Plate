package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.DEFAULT_MENU_CATEGORIES
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.model.NutritionInfo
import com.example.data.repository.MenuItemInput

private val HTTPS_URL_REGEX = Regex("^https://.+")

private fun Double?.toFieldString(): String {
    if (this == null) return ""
    return if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()
}

private fun parseOptionalNonNegative(raw: String, max: Double): Pair<Boolean, Double?> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return true to null
    val parsed = trimmed.toDoubleOrNull() ?: return false to null
    return (parsed.isFinite() && parsed in 0.0..max) to parsed
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuItemEditorDialog(
    initial: MenuItem?,
    allIngredients: List<Ingredient>,
    isSaving: Boolean,
    assistantState: DishAssistantUiState,
    onRequestAssistant: (name: String, category: String, description: String) -> Unit,
    onClearAssistant: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (MenuItemInput) -> Unit,
) {
    val isEditing = initial != null
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial) { mutableStateOf(initial?.category.orEmpty()) }
    var priceText by remember(initial) { mutableStateOf(initial?.priceINR?.toFieldString().orEmpty()) }
    var imageUrl by remember(initial) { mutableStateOf(initial?.imageUrl.orEmpty()) }
    var available by remember(initial) { mutableStateOf(initial?.available ?: true) }
    var ingredientsComplete by remember(initial) { mutableStateOf(initial?.ingredientsComplete ?: false) }
    var selectedIngredientIds by remember(initial) { mutableStateOf(initial?.ingredientIds?.toSet().orEmpty()) }
    var ingredientSearch by remember { mutableStateOf("") }

    var caloriesText by remember(initial) { mutableStateOf(initial?.nutrition?.calories.toFieldString()) }
    var sugarText by remember(initial) { mutableStateOf(initial?.nutrition?.sugarG.toFieldString()) }
    var carbsText by remember(initial) { mutableStateOf(initial?.nutrition?.carbsG.toFieldString()) }
    var sodiumText by remember(initial) { mutableStateOf(initial?.nutrition?.sodiumMg.toFieldString()) }
    var satFatText by remember(initial) { mutableStateOf(initial?.nutrition?.satFatG.toFieldString()) }
    var proteinText by remember(initial) { mutableStateOf(initial?.nutrition?.proteinG.toFieldString()) }
    var nutritionEstimated by remember(initial) { mutableStateOf(initial?.nutrition?.estimated ?: true) }
    var appliedEstimate by remember(initial) { mutableStateOf(false) }

    var attempted by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { onClearAssistant() }
    }

    val trimmedName = name.trim()
    val trimmedDesc = description.trim()
    val trimmedCategory = category.trim()
    val trimmedUrl = imageUrl.trim().takeIf { it.isNotEmpty() }
    val parsedPrice = priceText.trim().toDoubleOrNull()

    val (calOk, calVal) = parseOptionalNonNegative(caloriesText, 10_000.0)
    val (sugarOk, sugarVal) = parseOptionalNonNegative(sugarText, 1_000.0)
    val (carbsOk, carbsVal) = parseOptionalNonNegative(carbsText, 2_000.0)
    val (sodiumOk, sodiumVal) = parseOptionalNonNegative(sodiumText, 50_000.0)
    val (satFatOk, satFatVal) = parseOptionalNonNegative(satFatText, 1_000.0)
    val (proteinOk, proteinVal) = parseOptionalNonNegative(proteinText, 1_000.0)

    val nameValid = trimmedName.length in 1..120
    val descValid = trimmedDesc.length <= 600
    val categoryValid = trimmedCategory.length in 1..60
    val priceValid = parsedPrice != null && parsedPrice.isFinite() && parsedPrice > 0.0 && parsedPrice <= 100_000.0
    val urlValid = trimmedUrl == null || (trimmedUrl.length <= 500 && HTTPS_URL_REGEX.matches(trimmedUrl))
    val ingredientsCountValid = selectedIngredientIds.size <= 50
    val nutritionValid = calOk && sugarOk && carbsOk && sodiumOk && satFatOk && proteinOk

    val selectableIngredients = remember(allIngredients, selectedIngredientIds, ingredientSearch) {
        val q = ingredientSearch.trim().lowercase()
        allIngredients
            .filter { it.active || it.id in selectedIngredientIds }
            .filter { ing ->
                q.isEmpty() ||
                    ing.name.lowercase().contains(q) ||
                    ing.aliases.any { it.lowercase().contains(q) }
            }
            .sortedWith(
                compareByDescending<Ingredient> { it.id in selectedIngredientIds }
                    .thenBy { it.name.lowercase() },
            )
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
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
                ) {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.admin_menu_edit_title else R.string.admin_menu_add_title,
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.admin_menu_name_label)) },
                        singleLine = true,
                        isError = attempted && !nameValid,
                        supportingText = if (attempted && !nameValid) {
                            { Text(stringResource(R.string.admin_menu_name_error)) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_name_input"),
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.admin_menu_desc_label)) },
                        minLines = 2,
                        maxLines = 3,
                        isError = attempted && !descValid,
                        supportingText = if (attempted && !descValid) {
                            { Text(stringResource(R.string.admin_menu_desc_error)) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_desc_input"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text(stringResource(R.string.admin_menu_category_label)) },
                            singleLine = true,
                            isError = attempted && !categoryValid,
                            supportingText = if (attempted && !categoryValid) {
                                { Text(stringResource(R.string.admin_menu_category_error)) }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("menu_category_input"),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            DEFAULT_MENU_CATEGORIES.forEach { preset ->
                                val selected = trimmedCategory.equals(preset, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { category = preset },
                                    label = { Text(preset) },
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
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text(stringResource(R.string.admin_menu_price_label)) },
                        prefix = { Text("₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = attempted && !priceValid,
                        supportingText = if (attempted && !priceValid) {
                            { Text(stringResource(R.string.admin_menu_price_error)) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_price_input"),
                    )

                    OutlinedTextField(
                        value = imageUrl,
                        onValueChange = { imageUrl = it },
                        label = { Text(stringResource(R.string.admin_menu_image_url_label)) },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        isError = attempted && !urlValid,
                        supportingText = if (attempted && !urlValid) {
                            { Text(stringResource(R.string.admin_menu_image_url_error)) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_image_url_input"),
                    )

                    EditorSwitchRow(
                        title = stringResource(R.string.admin_menu_available_label),
                        subtitle = stringResource(R.string.admin_menu_available_helper),
                        checked = available,
                        onCheckedChange = { available = it },
                        testTag = "menu_available_switch",
                    )

                    EditorSwitchRow(
                        title = stringResource(R.string.admin_menu_complete_label),
                        subtitle = stringResource(R.string.admin_menu_complete_helper),
                        checked = ingredientsComplete,
                        onCheckedChange = { ingredientsComplete = it },
                        testTag = "menu_complete_switch",
                    )

                    DishAssistantCard(
                        dishName = name,
                        state = assistantState,
                        allIngredients = allIngredients,
                        appliedEstimate = appliedEstimate,
                        enabled = !isSaving,
                        onRequestSuggestion = {
                            onRequestAssistant(trimmedName, trimmedCategory, trimmedDesc)
                        },
                        onApplySuggestion = { suggestion ->
                            // Merge instead of replacing so existing allergen ticks are never lost.
                            selectedIngredientIds = (selectedIngredientIds + suggestion.matchedIngredientIds)
                                .take(50)
                                .toSet()
                            suggestion.nutrition.calories?.let { caloriesText = it.toFieldString() }
                            suggestion.nutrition.sugarG?.let { sugarText = it.toFieldString() }
                            suggestion.nutrition.carbsG?.let { carbsText = it.toFieldString() }
                            suggestion.nutrition.sodiumMg?.let { sodiumText = it.toFieldString() }
                            suggestion.nutrition.satFatG?.let { satFatText = it.toFieldString() }
                            suggestion.nutrition.proteinG?.let { proteinText = it.toFieldString() }
                            nutritionEstimated = true
                            // Never mark complete from an AI draft; admin must explicitly verify.
                            ingredientsComplete = false
                            appliedEstimate = true
                            onClearAssistant()
                        },
                        onDismissSuggestion = onClearAssistant,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.admin_menu_ingredients_section),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.admin_menu_ingredients_selected, selectedIngredientIds.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ingredientsCountValid) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }

                    if (allIngredients.isEmpty()) {
                        Text(
                            text = stringResource(R.string.admin_menu_no_ingredients_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        OutlinedTextField(
                            value = ingredientSearch,
                            onValueChange = { ingredientSearch = it },
                            placeholder = { Text(stringResource(R.string.admin_ing_search_hint)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                            ) {
                                if (selectableIngredients.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.admin_empty_filter_title),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                } else {
                                    selectableIngredients.forEach { ing ->
                                        val checked = ing.id in selectedIngredientIds
                                        val allergenSummary = ing.parsedAllergens().joinToString(", ") { it.label }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { nowChecked ->
                                                    selectedIngredientIds = if (nowChecked) {
                                                        selectedIngredientIds + ing.id
                                                    } else {
                                                        selectedIngredientIds - ing.id
                                                    }
                                                },
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (ing.active) ing.name else "${ing.name} (inactive)",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (allergenSummary.isNotEmpty()) {
                                                    Text(
                                                        text = allergenSummary,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.admin_menu_nutrition_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.admin_menu_nutrition_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NutritionField(
                            label = stringResource(R.string.nutrient_calories),
                            value = caloriesText,
                            onValueChange = { caloriesText = it },
                            isError = attempted && !calOk,
                            modifier = Modifier.weight(1f),
                        )
                        NutritionField(
                            label = stringResource(R.string.nutrient_protein),
                            value = proteinText,
                            onValueChange = { proteinText = it },
                            isError = attempted && !proteinOk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NutritionField(
                            label = stringResource(R.string.nutrient_sugar),
                            value = sugarText,
                            onValueChange = { sugarText = it },
                            isError = attempted && !sugarOk,
                            modifier = Modifier.weight(1f),
                        )
                        NutritionField(
                            label = stringResource(R.string.nutrient_carbs),
                            value = carbsText,
                            onValueChange = { carbsText = it },
                            isError = attempted && !carbsOk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NutritionField(
                            label = stringResource(R.string.nutrient_sodium),
                            value = sodiumText,
                            onValueChange = { sodiumText = it },
                            isError = attempted && !sodiumOk,
                            modifier = Modifier.weight(1f),
                        )
                        NutritionField(
                            label = stringResource(R.string.nutrient_sat_fat),
                            value = satFatText,
                            onValueChange = { satFatText = it },
                            isError = attempted && !satFatOk,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    EditorSwitchRow(
                        title = stringResource(R.string.admin_menu_estimated_label),
                        subtitle = stringResource(R.string.admin_menu_estimated_helper),
                        checked = nutritionEstimated,
                        onCheckedChange = { nutritionEstimated = it },
                        testTag = "menu_estimated_switch",
                    )

                    if (attempted && !nutritionValid) {
                        Text(
                            text = stringResource(R.string.admin_menu_nutrition_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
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
                            if (nameValid && descValid && categoryValid && priceValid && urlValid && ingredientsCountValid && nutritionValid) {
                                onSave(
                                    MenuItemInput(
                                        id = initial?.id?.takeIf { it.isNotBlank() },
                                        name = trimmedName,
                                        description = trimmedDesc,
                                        category = trimmedCategory,
                                        priceINR = parsedPrice!!,
                                        imageUrl = trimmedUrl,
                                        available = available,
                                        ingredientIds = selectedIngredientIds.toList(),
                                        nutrition = NutritionInfo(
                                            calories = calVal,
                                            sugarG = sugarVal,
                                            carbsG = carbsVal,
                                            sodiumMg = sodiumVal,
                                            satFatG = satFatVal,
                                            proteinG = proteinVal,
                                            estimated = nutritionEstimated,
                                        ),
                                        ingredientsComplete = ingredientsComplete,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.testTag("save_menu_item_button"),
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

@Composable
private fun EditorSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun NutritionField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
