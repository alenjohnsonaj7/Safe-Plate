package com.example.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.UiState
import com.example.data.model.AdminRecord
import com.example.data.model.OrderStatus
import com.example.data.seed.DemoCatalogSeed

private enum class AdminSection(val labelRes: Int, val icon: ImageVector, val testTag: String) {
    DASHBOARD(R.string.admin_tab_dashboard, Icons.Rounded.Dashboard, "admin_tab_dashboard"),
    ORDERS(R.string.admin_tab_orders, Icons.Rounded.ReceiptLong, "admin_tab_orders"),
    MENU(R.string.admin_tab_menu, Icons.Rounded.RestaurantMenu, "admin_tab_menu"),
    INGREDIENTS(R.string.admin_tab_ingredients, Icons.Rounded.Eco, "admin_tab_ingredients"),
    ACCESS(R.string.admin_tab_access, Icons.Rounded.AdminPanelSettings, "admin_tab_access"),
}

@Composable
fun AdminWorkspaceScreen(
    currentUserId: String,
    catalogViewModel: AdminCatalogViewModel,
    ordersViewModel: AdminOrdersViewModel,
    assistantViewModel: AdminDishAssistantViewModel,
    adminsState: UiState<List<AdminRecord>>,
    isSessionMutating: Boolean,
    onRetrySession: () -> Unit,
    onGrantAdmin: (uid: String, email: String, label: String, onDone: () -> Unit) -> Unit,
    onRevokeAdmin: (uid: String) -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ingredientsState by catalogViewModel.ingredientsState.collectAsStateWithLifecycle()
    val menuItemsState by catalogViewModel.menuItemsState.collectAsStateWithLifecycle()
    val isCatalogMutating by catalogViewModel.isMutating.collectAsStateWithLifecycle()
    val isSeeding by catalogViewModel.isSeeding.collectAsStateWithLifecycle()
    val catalogFeedback by catalogViewModel.feedback.collectAsStateWithLifecycle()
    val ordersState by ordersViewModel.ordersState.collectAsStateWithLifecycle()
    val updatingOrderId by ordersViewModel.updatingOrderId.collectAsStateWithLifecycle()
    val ordersFeedback by ordersViewModel.feedback.collectAsStateWithLifecycle()
    val assistantState by assistantViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(catalogFeedback) {
        catalogFeedback?.let { event ->
            onShowMessage(event.message, event.isError)
            catalogViewModel.clearFeedback()
        }
    }
    LaunchedEffect(ordersFeedback) {
        ordersFeedback?.let { event ->
            onShowMessage(event.message, event.isError)
            ordersViewModel.clearFeedback()
        }
    }

    var selectedSection by rememberSaveable { mutableStateOf(AdminSection.DASHBOARD) }
    var showSeedDialog by remember { mutableStateOf(false) }

    val allIngredients = (ingredientsState as? UiState.Success)?.data.orEmpty()
    val allDishes = (menuItemsState as? UiState.Success)?.data.orEmpty()
    val allOrders = (ordersState as? UiState.Success)?.data.orEmpty()
    val pendingOrderCount = allOrders.count { !it.parsedStatus().isTerminal }
    val availableCount = allDishes.count { it.available }

    val ingSavedMsg = stringResource(R.string.msg_ingredient_saved)
    val ingDeletedMsg = stringResource(R.string.msg_ingredient_deleted)
    val dishSavedMsg = stringResource(R.string.msg_menu_item_saved)
    val dishDeletedMsg = stringResource(R.string.msg_menu_item_deleted)
    val seedLoadedTemplate = stringResource(R.string.msg_seed_loaded)
    val seedAlreadyTemplate = stringResource(R.string.msg_seed_already_loaded)
    val statusUpdatedTemplate = stringResource(R.string.msg_order_status_updated)
    val aiTimeoutMsg = stringResource(R.string.admin_ai_timeout)
    val aiErrorMsg = stringResource(R.string.admin_ai_error_fallback)
    val statusLabels = mapOf(
        OrderStatus.PLACED to stringResource(R.string.order_status_placed),
        OrderStatus.CONFIRMED to stringResource(R.string.order_status_confirmed),
        OrderStatus.PREPARING to stringResource(R.string.order_status_preparing),
        OrderStatus.OUT_FOR_DELIVERY to stringResource(R.string.order_status_out_for_delivery),
        OrderStatus.DELIVERED to stringResource(R.string.order_status_delivered),
        OrderStatus.CANCELLED to stringResource(R.string.order_status_cancelled),
    )

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.admin_workspace_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.admin_catalog_summary,
                        allDishes.size,
                        availableCount,
                        allIngredients.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = { showSeedDialog = true },
                enabled = !isSeeding && !isCatalogMutating,
                modifier = Modifier.testTag("load_demo_data_button"),
            ) {
                if (isSeeding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.admin_load_demo_short),
                    maxLines = 1,
                )
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedSection.ordinal,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 12.dp,
        ) {
            AdminSection.entries.forEach { section ->
                val selected = selectedSection == section
                val label = if (section == AdminSection.ORDERS && pendingOrderCount > 0) {
                    stringResource(R.string.admin_tab_orders_count, pendingOrderCount)
                } else {
                    stringResource(section.labelRes)
                }
                Tab(
                    selected = selected,
                    onClick = { selectedSection = section },
                    text = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = section.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag(section.testTag),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (selectedSection) {
                AdminSection.DASHBOARD -> AdminDashboardTab(
                    ordersState = ordersState,
                    menuItems = allDishes,
                    ingredients = allIngredients,
                    onRetryOrders = ordersViewModel::retry,
                    onOpenOrders = { selectedSection = AdminSection.ORDERS },
                )
                AdminSection.ORDERS -> AdminOrdersTab(
                    ordersState = ordersState,
                    updatingOrderId = updatingOrderId,
                    onRetry = ordersViewModel::retry,
                    onAdvanceStatus = { orderId, nextStatus ->
                        val nextLabel = statusLabels[nextStatus] ?: nextStatus.label
                        ordersViewModel.advanceStatus(
                            orderId = orderId,
                            nextStatus = nextStatus,
                            successMessage = statusUpdatedTemplate.format(nextLabel),
                        )
                    },
                )
                AdminSection.MENU -> AdminMenuTab(
                    menuItemsState = menuItemsState,
                    allIngredients = allIngredients,
                    isMutating = isCatalogMutating,
                    isSeeding = isSeeding,
                    assistantState = assistantState,
                    onRequestAssistant = { dishName, category, description ->
                        assistantViewModel.suggest(
                            dishName = dishName,
                            category = category,
                            description = description,
                            allIngredients = allIngredients,
                            timeoutMessage = aiTimeoutMsg,
                            fallbackErrorMessage = aiErrorMsg,
                        )
                    },
                    onClearAssistant = assistantViewModel::clear,
                    onRetry = catalogViewModel::retry,
                    onRequestSeed = { showSeedDialog = true },
                    onSaveMenuItem = { input, onDone ->
                        catalogViewModel.saveMenuItem(input, dishSavedMsg, onDone)
                    },
                    onToggleAvailable = catalogViewModel::setMenuItemAvailable,
                    onDeleteMenuItem = { id -> catalogViewModel.deleteMenuItem(id, dishDeletedMsg) },
                )
                AdminSection.INGREDIENTS -> AdminIngredientsTab(
                    ingredientsState = ingredientsState,
                    isMutating = isCatalogMutating,
                    isSeeding = isSeeding,
                    onRetry = catalogViewModel::retry,
                    onRequestSeed = { showSeedDialog = true },
                    onSaveIngredient = { input, onDone ->
                        catalogViewModel.saveIngredient(input, ingSavedMsg, onDone)
                    },
                    onToggleActive = catalogViewModel::setIngredientActive,
                    onDeleteIngredient = { id -> catalogViewModel.deleteIngredient(id, ingDeletedMsg) },
                    findReferencingDishes = catalogViewModel::findDishesUsingIngredient,
                )
                AdminSection.ACCESS -> AdminAccessScreen(
                    currentUserId = currentUserId,
                    adminsState = adminsState,
                    isMutating = isSessionMutating,
                    onRetry = onRetrySession,
                    onGrantAdmin = onGrantAdmin,
                    onRevokeAdmin = onRevokeAdmin,
                )
            }
        }
    }

    if (showSeedDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSeeding) showSeedDialog = false },
            title = { Text(stringResource(R.string.admin_seed_dialog_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.admin_seed_dialog_body,
                        DemoCatalogSeed.ingredients.size,
                        DemoCatalogSeed.menuItems.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSeeding,
                    onClick = {
                        catalogViewModel.loadDemoData(
                            formatMessage = { res ->
                                if (res.ingredientsAdded + res.menuItemsAdded == 0) {
                                    seedAlreadyTemplate.format(res.ingredientsSkipped, res.menuItemsSkipped)
                                } else {
                                    seedLoadedTemplate.format(
                                        res.ingredientsAdded,
                                        res.menuItemsAdded,
                                        res.ingredientsSkipped + res.menuItemsSkipped,
                                    )
                                }
                            },
                            onDone = { showSeedDialog = false },
                        )
                    },
                    modifier = Modifier.testTag("confirm_load_demo_button"),
                ) {
                    Text(stringResource(R.string.admin_load_demo_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSeedDialog = false }, enabled = !isSeeding) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
