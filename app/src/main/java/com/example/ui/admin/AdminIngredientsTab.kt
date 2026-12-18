package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.repository.IngredientInput
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.theme.LocalSafePlateColors

private enum class IngredientFilter(val labelRes: Int) {
    ALL(R.string.admin_filter_all),
    ALLERGENS(R.string.admin_ing_filter_allergens),
    INACTIVE(R.string.admin_ing_filter_inactive),
}

@Composable
fun AdminIngredientsTab(
    ingredientsState: UiState<List<Ingredient>>,
    isMutating: Boolean,
    isSeeding: Boolean,
    onRetry: () -> Unit,
    onRequestSeed: () -> Unit,
    onSaveIngredient: (IngredientInput, onDone: () -> Unit) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteIngredient: (String) -> Unit,
    findReferencingDishes: (String) -> List<MenuItem>,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(IngredientFilter.ALL) }
    var showEditor by remember { mutableStateOf(false) }
    var editingIngredient by remember { mutableStateOf<Ingredient?>(null) }
    var pendingDelete by remember { mutableStateOf<Ingredient?>(null) }
    var blockedDeleteDishes by remember { mutableStateOf<Pair<Ingredient, List<MenuItem>>?>(null) }

    LazyColumn(
        modifier = modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.admin_ing_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = stringResource(R.string.action_clear_search),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ingredient_search_input"),
                )
                Button(
                    onClick = {
                        editingIngredient = null
                        showEditor = true
                    },
                    enabled = !isMutating && !isSeeding,
                    modifier = Modifier.testTag("add_ingredient_button"),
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
        }

        item(key = "filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(IngredientFilter.entries) { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(stringResource(option.labelRes)) },
                    )
                }
            }
        }

        when (ingredientsState) {
            is UiState.Loading -> {
                item(key = "loading") {
                    SectionLoadingCard(message = stringResource(R.string.admin_ing_loading))
                }
            }
            is UiState.Error -> {
                item(key = "error") {
                    SectionErrorCard(
                        title = stringResource(R.string.admin_ing_error_title),
                        message = ingredientsState.message,
                        onRetry = onRetry,
                    )
                }
            }
            is UiState.Success -> {
                val all = ingredientsState.data
                val q = searchQuery.trim().lowercase()
                val filtered = all.filter { ing ->
                    val matchesFilter = when (filter) {
                        IngredientFilter.ALL -> true
                        IngredientFilter.ALLERGENS -> ing.allergens.isNotEmpty()
                        IngredientFilter.INACTIVE -> !ing.active
                    }
                    val matchesQuery = q.isEmpty() ||
                        ing.name.lowercase().contains(q) ||
                        ing.aliases.any { it.lowercase().contains(q) } ||
                        ing.allergens.any { it.lowercase().contains(q) }
                    matchesFilter && matchesQuery
                }

                if (all.isEmpty()) {
                    item(key = "empty_all") {
                        SectionEmptyCard(
                            icon = Icons.Rounded.Eco,
                            title = stringResource(R.string.admin_ing_empty_title),
                            body = stringResource(R.string.admin_ing_empty_body),
                            action = {
                                Button(
                                    onClick = onRequestSeed,
                                    enabled = !isSeeding,
                                ) {
                                    Text(stringResource(R.string.admin_load_demo_button))
                                }
                            },
                        )
                    }
                } else if (filtered.isEmpty()) {
                    item(key = "empty_filtered") {
                        SectionEmptyCard(
                            icon = Icons.Rounded.Search,
                            title = stringResource(R.string.admin_empty_filter_title),
                            body = stringResource(R.string.admin_empty_filter_body),
                        )
                    }
                } else {
                    item(key = "count") {
                        Text(
                            text = stringResource(R.string.admin_ing_count, filtered.size, all.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(filtered, key = { it.id }) { ingredient ->
                        IngredientAdminCard(
                            ingredient = ingredient,
                            isMutating = isMutating,
                            onToggleActive = { onToggleActive(ingredient.id, it) },
                            onEdit = {
                                editingIngredient = ingredient
                                showEditor = true
                            },
                            onDelete = {
                                val usedBy = findReferencingDishes(ingredient.id)
                                if (usedBy.isNotEmpty()) {
                                    blockedDeleteDishes = ingredient to usedBy
                                } else {
                                    pendingDelete = ingredient
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        IngredientEditorDialog(
            initial = editingIngredient,
            isSaving = isMutating,
            onDismiss = { showEditor = false },
            onSave = { input ->
                onSaveIngredient(input) {
                    showEditor = false
                }
            },
        )
    }

    pendingDelete?.let { ingredient ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.admin_ing_delete_title)) },
            text = { Text(stringResource(R.string.admin_ing_delete_body, ingredient.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteIngredient(ingredient.id)
                    },
                    modifier = Modifier.testTag("confirm_delete_ingredient_button"),
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    blockedDeleteDishes?.let { (ingredient, dishes) ->
        val dishNames = dishes.take(4).joinToString(", ") { it.name } +
            if (dishes.size > 4) " (+${dishes.size - 4})" else ""
        AlertDialog(
            onDismissRequest = { blockedDeleteDishes = null },
            title = { Text(stringResource(R.string.admin_ing_delete_blocked_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.admin_ing_delete_blocked_body,
                        ingredient.name,
                        dishes.size,
                        dishNames,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { blockedDeleteDishes = null }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientAdminCard(
    ingredient: Ingredient,
    isMutating: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalSafePlateColors.current
    val allergens = remember(ingredient.allergens) { ingredient.parsedAllergens() }
    val flags = remember(ingredient.flags) { ingredient.parsedFlags() }

    SafePlateCard(
        containerColor = if (ingredient.active) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ingredient.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (ingredient.active) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (ingredient.aliases.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.admin_ing_aliases_display,
                            ingredient.aliases.joinToString(", "),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Switch(
                checked = ingredient.active,
                onCheckedChange = onToggleActive,
                enabled = !isMutating,
                modifier = Modifier.testTag("toggle_ingredient_${ingredient.id}"),
            )
        }

        if (allergens.isNotEmpty() || flags.isNotEmpty() || !ingredient.active) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!ingredient.active) {
                    SmallTagPill(
                        label = stringResource(R.string.admin_status_inactive),
                        containerColor = palette.unverifiedContainer,
                        contentColor = palette.unverifiedContent,
                    )
                }
                allergens.forEach { allergen ->
                    SmallTagPill(
                        label = allergen.label,
                        containerColor = palette.unsafeContainer,
                        contentColor = palette.unsafeContent,
                        showWarningIcon = true,
                    )
                }
                flags.forEach { flag ->
                    SmallTagPill(
                        label = flag.label,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onEdit,
                enabled = !isMutating,
                modifier = Modifier.testTag("edit_ingredient_${ingredient.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.admin_ing_edit_cd, ingredient.name),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = !isMutating,
                modifier = Modifier.testTag("delete_ingredient_${ingredient.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.admin_ing_delete_cd, ingredient.name),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun SmallTagPill(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    showWarningIcon: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showWarningIcon) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
            )
        }
    }
}
