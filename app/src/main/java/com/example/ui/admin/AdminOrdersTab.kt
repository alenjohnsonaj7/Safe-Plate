package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.menu.formatInr
import com.example.ui.orders.OrderItemsSnapshotList
import com.example.ui.orders.OrderStatusBadge
import com.example.ui.orders.OrderStatusTimeline
import com.example.ui.orders.formatOrderTimestamp
import com.example.ui.theme.LocalSafePlateColors

private enum class AdminOrderFilter(val labelRes: Int, val tag: String) {
    ALL(R.string.admin_filter_all, "all"),
    ACTIVE(R.string.admin_orders_filter_active, "active"),
    PLACED(R.string.order_status_placed, "placed"),
    CONFIRMED(R.string.order_status_confirmed, "confirmed"),
    PREPARING(R.string.order_status_preparing, "preparing"),
    OUT_FOR_DELIVERY(R.string.order_status_out_for_delivery, "out_for_delivery"),
    DELIVERED(R.string.order_status_delivered, "delivered"),
    CANCELLED(R.string.order_status_cancelled, "cancelled"),
}

@Composable
fun AdminOrdersTab(
    ordersState: UiState<List<Order>>,
    updatingOrderId: String?,
    onRetry: () -> Unit,
    onAdvanceStatus: (orderId: String, nextStatus: OrderStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(AdminOrderFilter.ALL) }
    var pendingCancelOrder by remember { mutableStateOf<Order?>(null) }

    val allOrders = (ordersState as? UiState.Success)?.data.orEmpty()
    val filteredOrders = remember(allOrders, selectedFilter) {
        allOrders.filter { order ->
            val st = order.parsedStatus()
            when (selectedFilter) {
                AdminOrderFilter.ALL -> true
                AdminOrderFilter.ACTIVE -> !st.isTerminal
                AdminOrderFilter.PLACED -> st == OrderStatus.PLACED
                AdminOrderFilter.CONFIRMED -> st == OrderStatus.CONFIRMED
                AdminOrderFilter.PREPARING -> st == OrderStatus.PREPARING
                AdminOrderFilter.OUT_FOR_DELIVERY -> st == OrderStatus.OUT_FOR_DELIVERY
                AdminOrderFilter.DELIVERED -> st == OrderStatus.DELIVERED
                AdminOrderFilter.CANCELLED -> st == OrderStatus.CANCELLED
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "privacy_note") {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.admin_orders_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        item(key = "filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdminOrderFilter.entries, key = { it.name }) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(stringResource(filter.labelRes)) },
                        modifier = Modifier.testTag("admin_orders_filter_${filter.tag}"),
                    )
                }
            }
        }

        when (ordersState) {
            is UiState.Loading -> {
                item(key = "loading") {
                    SectionLoadingCard(message = stringResource(R.string.admin_orders_loading))
                }
            }
            is UiState.Error -> {
                item(key = "error") {
                    SectionErrorCard(
                        title = stringResource(R.string.admin_orders_error_title),
                        message = ordersState.message,
                        onRetry = onRetry,
                    )
                }
            }
            is UiState.Success -> {
                if (allOrders.isEmpty()) {
                    item(key = "empty_all") {
                        SectionEmptyCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = stringResource(R.string.admin_orders_empty_title),
                            body = stringResource(R.string.admin_orders_empty_body),
                        )
                    }
                } else if (filteredOrders.isEmpty()) {
                    item(key = "empty_filter") {
                        SectionEmptyCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = stringResource(R.string.admin_empty_filter_title),
                            body = stringResource(R.string.admin_empty_filter_body),
                            action = {
                                OutlinedButton(onClick = { selectedFilter = AdminOrderFilter.ALL }) {
                                    Text(stringResource(R.string.admin_filter_all))
                                }
                            },
                        )
                    }
                } else {
                    item(key = "count") {
                        Text(
                            text = stringResource(R.string.admin_orders_count, filteredOrders.size, allOrders.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(filteredOrders, key = { it.id }) { order ->
                        AdminOrderCard(
                            order = order,
                            isUpdatingThis = updatingOrderId == order.id,
                            anyUpdating = updatingOrderId != null,
                            onAdvancePrimary = { next -> onAdvanceStatus(order.id, next) },
                            onRequestCancel = { pendingCancelOrder = order },
                        )
                    }
                }
            }
        }
    }

    pendingCancelOrder?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingCancelOrder = null },
            title = { Text(stringResource(R.string.admin_orders_cancel_title, target.shortCode())) },
            text = { Text(stringResource(R.string.admin_orders_cancel_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingCancelOrder = null
                        onAdvanceStatus(target.id, OrderStatus.CANCELLED)
                    },
                    modifier = Modifier.testTag("confirm_cancel_order_button"),
                ) {
                    Text(
                        text = stringResource(R.string.admin_orders_cancel_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancelOrder = null }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun AdminOrderCard(
    order: Order,
    isUpdatingThis: Boolean,
    anyUpdating: Boolean,
    onAdvancePrimary: (OrderStatus) -> Unit,
    onRequestCancel: () -> Unit,
) {
    val status = order.parsedStatus()
    val nextStatus = status.nextPrimaryStatus()
    val palette = LocalSafePlateColors.current

    SafePlateCard(modifier = Modifier.testTag("admin_order_card_${order.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.order_code_label, order.shortCode()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val ts = formatOrderTimestamp(order.createdAt)
                if (ts.isNotEmpty()) {
                    Text(
                        text = ts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OrderStatusBadge(status = status)
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val name = order.customerName?.takeIf { it.isNotBlank() }
            if (name != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Phone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(text = order.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp),
                )
                Text(text = order.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${stringResource(R.string.payment_cash_on_delivery)} · ${
                        stringResource(R.string.cart_item_count, order.totalItemCount())
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatInr(order.totalINR),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (order.hasBlockedConflict || (order.hasWarnings && order.warningsAcknowledged)) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (order.hasBlockedConflict) {
                    SmallTagPill(
                        label = stringResource(R.string.order_high_risk_warning_tag),
                        containerColor = palette.unsafeContainer,
                        contentColor = palette.unsafeContent,
                        showWarningIcon = true,
                    )
                }
                if (order.hasWarnings && order.warningsAcknowledged) {
                    SmallTagPill(
                        label = stringResource(R.string.order_warnings_acknowledged),
                        containerColor = palette.cautionContainer,
                        contentColor = palette.cautionContent,
                        showWarningIcon = true,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        OrderItemsSnapshotList(items = order.items)

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        OrderStatusTimeline(order = order)

        if (!status.isTerminal && nextStatus != null) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onAdvancePrimary(nextStatus) },
                    enabled = !anyUpdating,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_advance_order_${order.id}"),
                ) {
                    if (isUpdatingThis) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = nextStatusActionLabel(nextStatus),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Cancellation is strictly allowed only before OUT_FOR_DELIVERY.
                if (status.canCancel) {
                    OutlinedButton(
                        onClick = onRequestCancel,
                        enabled = !anyUpdating,
                        modifier = Modifier.testTag("admin_cancel_order_${order.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun nextStatusActionLabel(next: OrderStatus): String = when (next) {
    OrderStatus.CONFIRMED -> stringResource(R.string.admin_orders_action_confirm)
    OrderStatus.PREPARING -> stringResource(R.string.admin_orders_action_prepare)
    OrderStatus.OUT_FOR_DELIVERY -> stringResource(R.string.admin_orders_action_dispatch)
    OrderStatus.DELIVERED -> stringResource(R.string.admin_orders_action_deliver)
    OrderStatus.PLACED, OrderStatus.CANCELLED -> stringResource(R.string.order_status_cancelled)
}
