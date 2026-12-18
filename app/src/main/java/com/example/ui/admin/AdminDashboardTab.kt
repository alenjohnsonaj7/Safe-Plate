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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.menu.formatInr
import com.example.ui.orders.OrderStatusBadge
import com.example.ui.orders.formatOrderTimeShort
import com.example.ui.theme.LocalSafePlateColors
import java.util.Calendar

private data class DashboardMetrics(
    val todayCount: Int,
    val pendingCount: Int,
    val todayRevenue: Double,
    val totalRevenue: Double,
    val totalOrders: Int,
    val cancelledCount: Int,
    val activeOrders: List<Order>,
)

@Composable
fun AdminDashboardTab(
    ordersState: UiState<List<Order>>,
    menuItems: List<MenuItem>,
    ingredients: List<Ingredient>,
    onRetryOrders: () -> Unit,
    onOpenOrders: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSafePlateColors.current
    val scheme = MaterialTheme.colorScheme
    val loadedOrders = (ordersState as? UiState.Success)?.data
    val metrics = remember(loadedOrders) {
        val orders = loadedOrders ?: return@remember null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDayMs = cal.timeInMillis
        val today = orders.filter { (it.createdAt?.seconds ?: 0L) * 1000L >= startOfDayMs }
        val nonCancelled = orders.filter { it.parsedStatus() != OrderStatus.CANCELLED }
        val todayNonCancelled = today.filter { it.parsedStatus() != OrderStatus.CANCELLED }
        DashboardMetrics(
            todayCount = today.size,
            pendingCount = orders.count { !it.parsedStatus().isTerminal },
            todayRevenue = todayNonCancelled.sumOf { it.totalINR },
            totalRevenue = nonCancelled.sumOf { it.totalINR },
            totalOrders = orders.size,
            cancelledCount = orders.size - nonCancelled.size,
            activeOrders = orders.filter { !it.parsedStatus().isTerminal }.take(5),
        )
    }

    LazyColumn(
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
                        onRetry = onRetryOrders,
                    )
                }
            }
            is UiState.Success -> if (metrics != null) {

                item(key = "kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DashboardKpiCard(
                                label = stringResource(R.string.admin_dash_today_orders),
                                value = metrics.todayCount.toString(),
                                sublabel = stringResource(R.string.admin_dash_all_time_count, metrics.totalOrders),
                                icon = Icons.Rounded.Today,
                                accentBg = scheme.primaryContainer,
                                accentFg = scheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            DashboardKpiCard(
                                label = stringResource(R.string.admin_dash_pending_orders),
                                value = metrics.pendingCount.toString(),
                                sublabel = stringResource(R.string.admin_dash_cancelled_count, metrics.cancelledCount),
                                icon = Icons.Rounded.PendingActions,
                                accentBg = palette.cautionContainer,
                                accentFg = palette.cautionContent,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DashboardKpiCard(
                                label = stringResource(R.string.admin_dash_today_revenue),
                                value = formatInr(metrics.todayRevenue),
                                sublabel = stringResource(R.string.admin_dash_excl_cancelled),
                                icon = Icons.Rounded.ReceiptLong,
                                accentBg = palette.safeContainer,
                                accentFg = palette.safeContent,
                                modifier = Modifier.weight(1f),
                            )
                            DashboardKpiCard(
                                label = stringResource(R.string.admin_dash_total_revenue),
                                value = formatInr(metrics.totalRevenue),
                                sublabel = stringResource(R.string.admin_dash_excl_cancelled),
                                icon = Icons.Rounded.AccountBalanceWallet,
                                accentBg = scheme.tertiaryContainer,
                                accentFg = scheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                item(key = "active_orders") {
                    SafePlateCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.admin_dash_active_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onSurface,
                            )
                            FilledTonalButton(
                                onClick = onOpenOrders,
                                modifier = Modifier.testTag("admin_dash_manage_orders_button"),
                            ) {
                                Text(stringResource(R.string.admin_dash_view_all))
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (metrics.activeOrders.isEmpty()) {
                            Text(
                                text = stringResource(R.string.admin_dash_no_active),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                metrics.activeOrders.forEach { order ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = scheme.surfaceContainerLow,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${stringResource(R.string.order_code_label, order.shortCode())} · ${formatInr(order.totalINR)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val time = formatOrderTimeShort(order.createdAt)
                                                Text(
                                                    text = listOfNotNull(
                                                        stringResource(R.string.cart_item_count, order.totalItemCount()),
                                                        time.takeIf { it.isNotEmpty() },
                                                    ).joinToString(" · "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = scheme.onSurfaceVariant,
                                                )
                                            }
                                            OrderStatusBadge(status = order.parsedStatus())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "catalog_snapshot") {
            val available = menuItems.count { it.available }
            val disabled = menuItems.size - available
            val incomplete = menuItems.count { !it.ingredientsComplete }
            val inactiveIng = ingredients.count { !it.active }

            SafePlateCard {
                Text(
                    text = stringResource(R.string.admin_dash_catalog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CatalogStatTile(
                        label = stringResource(R.string.admin_dash_available),
                        value = available.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    CatalogStatTile(
                        label = stringResource(R.string.admin_dash_disabled),
                        value = disabled.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    CatalogStatTile(
                        label = stringResource(R.string.admin_dash_incomplete),
                        value = incomplete.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.admin_dash_ingredients_note, ingredients.size, inactiveIng),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    label: String,
    value: String,
    sublabel: String,
    icon: ImageVector,
    accentBg: Color,
    accentFg: Color,
    modifier: Modifier = Modifier,
) {
    SafePlateCard(modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = accentBg,
            modifier = Modifier.size(36.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentFg,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CatalogStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
