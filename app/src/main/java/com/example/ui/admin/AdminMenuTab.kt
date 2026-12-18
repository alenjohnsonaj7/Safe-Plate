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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.Allergen
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.repository.MenuItemInput
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.menu.formatInr
import com.example.ui.theme.LocalSafePlateColors

private enum class MenuStatusFilter(val labelRes: Int) {
    ALL(R.string.admin_filter_all),
    AVAILABLE(R.string.admin_menu_filter_available),
    DISABLED(R.string.admin_menu_filter_disabled),
    INCOMPLETE(R.string.admin_menu_filter_incomplete),
}

@Composable
fun AdminMenuTab(
    menuItemsState: UiState<List<MenuItem>>,
    allIngredients: List<Ingredient>,
    isMutating: Boolean,
    isSeeding: Boolean,
    assistantState: DishAssistantUiState,
    onRequestAssistant: (name: String, category: String, description: String) -> Unit,
    onClearAssistant: () -> Unit,
    onRetry: () -> Unit,
    onRequestSeed: () -> Unit,
    onSaveMenuItem: (MenuItemInput, onDone: () -> Unit) -> Unit,
    onToggleAvailable: (String, Boolean) -> Unit,
    onDeleteMenuItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(MenuStatusFilter.ALL) }
    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MenuItem?>(null) }
    var pendingDelete by remember { mutableStateOf<MenuItem?>(null) }

    val ingredientsById = remember(allIngredients) { allIngredients.associateBy { it.id } }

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
                    placeholder = { Text(stringResource(R.string.admin_menu_search_hint)) },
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
                        .testTag("menu_search_input"),
                )
                Button(
                    onClick = {
                        onClearAssistant()
                        editingItem = null
                        showEditor = true
                    },
                    enabled = !isMutating && !isSeeding,
                    modifier = Modifier.testTag("add_menu_item_button"),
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
                items(MenuStatusFilter.entries) { option ->
                    FilterChip(
                        selected = statusFilter == option,
                        onClick = { statusFilter = option },
                        label = { Text(stringResource(option.labelRes)) },
                    )
                }
            }
        }

        when (menuItemsState) {
            is UiState.Loading -> {
                item(key = "loading") {
                    SectionLoadingCard(message = stringResource(R.string.admin_menu_loading))
                }
            }
            is UiState.Error -> {
                item(key = "error") {
                    SectionErrorCard(
                        title = stringResource(R.string.admin_menu_error_title),
                        message = menuItemsState.message,
                        onRetry = onRetry,
                    )
                }
            }
            is UiState.Success -> {
                val all = menuItemsState.data
                val q = searchQuery.trim().lowercase()
                val filtered = all.filter { item ->
                    val matchesStatus = when (statusFilter) {
                        MenuStatusFilter.ALL -> true
                        MenuStatusFilter.AVAILABLE -> item.available
                        MenuStatusFilter.DISABLED -> !item.available
                        MenuStatusFilter.INCOMPLETE -> !item.ingredientsComplete || item.nutrition.hasAnyMissingCoreNutrient()
                    }
                    val matchesQuery = q.isEmpty() ||
                        item.name.lowercase().contains(q) ||
                        item.category.lowercase().contains(q) ||
                        item.description.lowercase().contains(q)
                    matchesStatus && matchesQuery
                }

                if (all.isEmpty()) {
                    item(key = "empty_all") {
                        SectionEmptyCard(
                            icon = Icons.Rounded.RestaurantMenu,
                            title = stringResource(R.string.admin_menu_empty_title),
                            body = stringResource(R.string.admin_menu_empty_body),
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
                            text = stringResource(R.string.admin_menu_count, filtered.size, all.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(filtered, key = { it.id }) { item ->
                        val linkedAllergens = remember(item.ingredientIds, ingredientsById) {
                            item.ingredientIds
                                .mapNotNull { ingredientsById[it] }
                                .flatMap { it.parsedAllergens() }
                                .distinct()
                        }
                        MenuItemAdminCard(
                            item = item,
                            linkedAllergens = linkedAllergens,
                            isMutating = isMutating,
                            onToggleAvailable = { onToggleAvailable(item.id, it) },
                            onEdit = {
                                onClearAssistant()
                                editingItem = item
                                showEditor = true
                            },
                            onDelete = { pendingDelete = item },
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        MenuItemEditorDialog(
            initial = editingItem,
            allIngredients = allIngredients,
            isSaving = isMutating,
            assistantState = assistantState,
            onRequestAssistant = onRequestAssistant,
            onClearAssistant = onClearAssistant,
            onDismiss = { showEditor = false },
            onSave = { input ->
                onSaveMenuItem(input) {
                    showEditor = false
                }
            },
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.admin_menu_delete_title)) },
            text = { Text(stringResource(R.string.admin_menu_delete_body, item.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteMenuItem(item.id)
                    },
                    modifier = Modifier.testTag("confirm_delete_menu_item_button"),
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuItemAdminCard(
    item: MenuItem,
    linkedAllergens: List<Allergen>,
    isMutating: Boolean,
    onToggleAvailable: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalSafePlateColors.current
    SafePlateCard(
        containerColor = if (item.available) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.category} · ${formatInr(item.priceINR)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (item.available) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = item.available,
                onCheckedChange = onToggleAvailable,
                enabled = !isMutating,
                modifier = Modifier.testTag("toggle_menu_${item.id}"),
            )
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!item.available) {
                SmallTagPill(
                    label = stringResource(R.string.admin_menu_status_disabled),
                    containerColor = palette.unverifiedContainer,
                    contentColor = palette.unverifiedContent,
                )
            }
            if (!item.ingredientsComplete) {
                SmallTagPill(
                    label = stringResource(R.string.admin_menu_badge_incomplete),
                    containerColor = palette.cautionContainer,
                    contentColor = palette.cautionContent,
                    showWarningIcon = true,
                )
            } else {
                SmallTagPill(
                    label = stringResource(R.string.admin_menu_badge_ingredients_count, item.ingredientIds.size),
                    containerColor = palette.safeContainer,
                    contentColor = palette.safeContent,
                )
            }
            if (item.nutrition.hasAnyMissingCoreNutrient()) {
                SmallTagPill(
                    label = stringResource(R.string.admin_menu_badge_missing_nutrition),
                    containerColor = palette.unverifiedContainer,
                    contentColor = palette.unverifiedContent,
                )
            }
            if (item.nutrition.estimated) {
                SmallTagPill(
                    label = stringResource(R.string.admin_menu_badge_estimated),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            linkedAllergens.forEach { allergen ->
                SmallTagPill(
                    label = allergen.label,
                    containerColor = palette.unsafeContainer,
                    contentColor = palette.unsafeContent,
                    showWarningIcon = true,
                )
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
                modifier = Modifier.testTag("edit_menu_${item.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.admin_menu_edit_cd, item.name),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = !isMutating,
                modifier = Modifier.testTag("delete_menu_${item.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.admin_menu_delete_cd, item.name),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
