package com.example.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.ui.theme.LocalSafePlateColors
import com.google.firebase.Timestamp
import java.text.DateFormat
import java.util.Date

private data class OrderStatusVisual(
    val bg: Color,
    val fg: Color,
    val icon: ImageVector,
)

@Composable
internal fun orderStatusLabel(status: OrderStatus): String = when (status) {
    OrderStatus.PLACED -> stringResource(R.string.order_status_placed)
    OrderStatus.CONFIRMED -> stringResource(R.string.order_status_confirmed)
    OrderStatus.PREPARING -> stringResource(R.string.order_status_preparing)
    OrderStatus.OUT_FOR_DELIVERY -> stringResource(R.string.order_status_out_for_delivery)
    OrderStatus.DELIVERED -> stringResource(R.string.order_status_delivered)
    OrderStatus.CANCELLED -> stringResource(R.string.order_status_cancelled)
}

internal fun formatOrderTimestamp(timestamp: Timestamp?): String {
    val ts = timestamp ?: return ""
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        .format(Date(ts.seconds * 1000L))
}

internal fun formatOrderTimeShort(timestamp: Timestamp?): String {
    val ts = timestamp ?: return ""
    return DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ts.seconds * 1000L))
}

/**
 * Status pill combining icon + text + colour (never colour alone).
 */
@Composable
fun OrderStatusBadge(
    status: OrderStatus,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current
    val visual = when (status) {
        OrderStatus.PLACED -> OrderStatusVisual(
            bg = scheme.secondaryContainer,
            fg = scheme.onSecondaryContainer,
            icon = Icons.Rounded.ReceiptLong,
        )
        OrderStatus.CONFIRMED -> OrderStatusVisual(
            bg = scheme.primaryContainer,
            fg = scheme.onPrimaryContainer,
            icon = Icons.Rounded.TaskAlt,
        )
        OrderStatus.PREPARING -> OrderStatusVisual(
            bg = palette.cautionContainer,
            fg = palette.cautionContent,
            icon = Icons.Rounded.Restaurant,
        )
        OrderStatus.OUT_FOR_DELIVERY -> OrderStatusVisual(
            bg = scheme.tertiaryContainer,
            fg = scheme.onTertiaryContainer,
            icon = Icons.Rounded.DeliveryDining,
        )
        OrderStatus.DELIVERED -> OrderStatusVisual(
            bg = palette.safeContainer,
            fg = palette.safeContent,
            icon = Icons.Rounded.CheckCircle,
        )
        OrderStatus.CANCELLED -> OrderStatusVisual(
            bg = palette.unsafeContainer,
            fg = palette.unsafeContent,
            icon = Icons.Rounded.Cancel,
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = visual.bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = visual.fg,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = orderStatusLabel(status),
                style = MaterialTheme.typography.labelMedium,
                color = visual.fg,
            )
        }
    }
}

/**
 * Forward-only 5-step status timeline with timestamps from [Order.statusHistory],
 * or a dedicated cancelled branch when the order was cancelled prior to delivery.
 */
@Composable
fun OrderStatusTimeline(
    order: Order,
    modifier: Modifier = Modifier,
) {
    val currentStatus = order.parsedStatus()
    val timestampByStatus = remember(order.statusHistory) {
        order.statusHistory.associate { it.parsedStatus() to it.at }
    }
    val palette = LocalSafePlateColors.current
    val scheme = MaterialTheme.colorScheme

    if (currentStatus == OrderStatus.CANCELLED) {
        val steps = remember(order.statusHistory) {
            if (order.statusHistory.isNotEmpty()) {
                order.statusHistory.map { it.parsedStatus() to it.at }
            } else {
                listOf(OrderStatus.PLACED to order.createdAt, OrderStatus.CANCELLED to order.updatedAt)
            }
        }
        Column(modifier = modifier.fillMaxWidth()) {
            steps.forEachIndexed { index, (step, ts) ->
                val isLast = index == steps.lastIndex
                val isCancelledStep = step == OrderStatus.CANCELLED
                TimelineStepRow(
                    label = orderStatusLabel(step),
                    timeText = formatOrderTimeShort(ts),
                    dotColor = if (isCancelledStep) palette.unsafeContainer else scheme.surfaceContainerHigh,
                    iconColor = if (isCancelledStep) palette.unsafeContent else scheme.onSurfaceVariant,
                    icon = if (isCancelledStep) Icons.Rounded.Cancel else Icons.Rounded.Check,
                    labelColor = if (isCancelledStep) palette.unsafeContent else scheme.onSurface,
                    isEmphasized = isCancelledStep,
                    showConnector = !isLast,
                    connectorColor = scheme.outlineVariant,
                )
            }
        }
        return
    }

    val currentIndex = OrderStatus.activePipeline.indexOf(currentStatus).coerceAtLeast(0)
    Column(modifier = modifier.fillMaxWidth()) {
        OrderStatus.activePipeline.forEachIndexed { index, step ->
            val isCompleted = index < currentIndex || (index == currentIndex && currentStatus == OrderStatus.DELIVERED)
            val isCurrent = index == currentIndex && currentStatus != OrderStatus.DELIVERED
            val isLast = index == OrderStatus.activePipeline.lastIndex
            val ts = timestampByStatus[step] ?: if (step == OrderStatus.PLACED) order.createdAt else null

            val (dotBg, iconTint, iconVec) = when {
                isCompleted -> Triple(palette.safeContainer, palette.safeContent, Icons.Rounded.Check)
                isCurrent -> Triple(scheme.primary, scheme.onPrimary, null)
                else -> Triple(scheme.surfaceContainerHigh, scheme.outline, null)
            }
            val labelColor = when {
                isCompleted || isCurrent -> scheme.onSurface
                else -> scheme.onSurfaceVariant
            }
            val connectorColor = if (index < currentIndex) palette.safeContent.copy(alpha = 0.45f) else scheme.outlineVariant

            TimelineStepRow(
                label = orderStatusLabel(step),
                timeText = if (isCompleted || isCurrent) formatOrderTimeShort(ts) else "",
                dotColor = dotBg,
                iconColor = iconTint,
                icon = iconVec,
                labelColor = labelColor,
                isEmphasized = isCurrent || (isCompleted && step == OrderStatus.DELIVERED),
                showConnector = !isLast,
                connectorColor = connectorColor,
            )
        }
    }
}

@Composable
private fun TimelineStepRow(
    label: String,
    timeText: String,
    dotColor: Color,
    iconColor: Color,
    icon: ImageVector?,
    labelColor: Color,
    isEmphasized: Boolean,
    showConnector: Boolean,
    connectorColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(22.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(color = dotColor, shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(13.dp),
                    )
                } else if (isEmphasized) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(iconColor, CircleShape),
                    )
                }
            }
            if (showConnector) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .fillMaxHeight()
                        .background(connectorColor),
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showConnector) 10.dp else 0.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = if (isEmphasized) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                color = labelColor,
            )
            if (timeText.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Accessible quantity stepper preserving full 48.dp touch targets on both IconButtons.
 */
@Composable
fun QuantityStepper(
    quantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    itemLabel: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    canIncrement: Boolean = quantity < MAX_CART_LINE_QTY,
    testTagPrefix: String = "qty",
    elevated: Boolean = false,
) {
    val palette = LocalSafePlateColors.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.addButtonSurface,
        border = BorderStroke(1.dp, if (elevated) palette.addButtonBorder else scheme.primary.copy(alpha = 0.45f)),
        shadowElevation = if (elevated) 4.dp else 0.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                enabled = enabled && quantity > 0,
                modifier = Modifier.testTag("${testTagPrefix}_dec"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.cart_decrease_qty_cd, itemLabel),
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = quantity.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 20.dp),
            )
            IconButton(
                onClick = onIncrement,
                enabled = enabled && canIncrement,
                modifier = Modifier.testTag("${testTagPrefix}_inc"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cart_increase_qty_cd, itemLabel),
                    tint = if (canIncrement) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
