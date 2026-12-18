package com.example.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.Ingredient
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import com.example.data.repository.CheckoutLineRequest
import com.example.domain.health.AnalyzedMenuItem
import com.example.domain.health.CartLineInput
import com.example.domain.health.CartNutritionSummary
import com.example.domain.health.HealthRuleEngine
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.components.VegNonVegIndicator
import com.example.ui.components.VerdictBadge
import com.example.ui.components.resolveDishIsVeg
import com.example.ui.menu.DishVisual
import com.example.ui.menu.MenuCatalogSnapshot
import com.example.ui.menu.formatInr
import com.example.ui.theme.LocalSafePlateColors

private data class ResolvedCartLine(
    val entry: AnalyzedMenuItem,
    val qty: Int,
)

@Composable
fun CartCheckoutScreen(
    cartQuantities: Map<String, Int>,
    catalogState: UiState<MenuCatalogSnapshot>,
    analyzedItems: List<AnalyzedMenuItem>,
    profile: UserProfile?,
    checkoutState: CheckoutUiState,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearCart: () -> Unit,
    onRetryCatalog: () -> Unit,
    onBrowseMenu: () -> Unit,
    onOpenDish: (String) -> Unit,
    onPlaceOrder: (
        address: String,
        phone: String,
        lines: List<CheckoutLineRequest>,
        warningsAcknowledged: Boolean,
        seenCartWarningCount: Int,
    ) -> Unit,
    onOrderPlaced: (String) -> Unit,
    onClearCheckoutState: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var address by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var acknowledged by rememberSaveable { mutableStateOf(false) }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    LaunchedEffect(checkoutState) {
        when (checkoutState) {
            is CheckoutUiState.Success -> {
                onOrderPlaced(checkoutState.orderId)
                onClearCheckoutState()
            }
            is CheckoutUiState.NeedsReview -> {
                acknowledged = false
                listState.animateScrollToItem(0)
            }
            is CheckoutUiState.Error -> {
                listState.animateScrollToItem(0)
            }
            else -> Unit
        }
    }

    val analyzedById = remember(analyzedItems) { analyzedItems.associateBy { it.item.id } }
    val resolvedLines = remember(cartQuantities, analyzedById) {
        cartQuantities.entries.mapNotNull { (id, qty) ->
            if (qty <= 0) null else analyzedById[id]?.let { ResolvedCartLine(it, qty) }
        }
    }
    val unavailableIds = remember(cartQuantities, analyzedById, catalogState) {
        if (catalogState !is UiState.Success) {
            emptyList()
        } else {
            cartQuantities.entries.filter { it.value > 0 && !analyzedById.containsKey(it.key) }.map { it.key }
        }
    }

    val cartSummary = remember(profile, resolvedLines) {
        HealthRuleEngine.analyzeCartNutrition(
            profile = profile ?: UserProfile(),
            lines = resolvedLines.map { CartLineInput(it.entry.item, it.qty) },
        )
    }

    val ingredientsById = (catalogState as? UiState.Success)?.data?.ingredientsById.orEmpty()
    val hasSevereWarning = resolvedLines.any { it.entry.analysis.hasSevereWarning }
    val hasUnavailable = unavailableIds.isNotEmpty()
    val hasAnyWarnings = resolvedLines.any { it.entry.analysis.requiresAcknowledgement } ||
        cartSummary.warnings.isNotEmpty()
    val subtotal = resolvedLines.sumOf { it.entry.item.priceINR * it.qty }
    val totalCount = cartQuantities.values.sum()
    val isPlacing = checkoutState is CheckoutUiState.Placing

    val warningSignature = remember(resolvedLines, cartSummary.warnings) {
        resolvedLines.joinToString("|") {
            "${it.entry.item.id}:${it.qty}:${it.entry.analysis.verdict.key}:${it.entry.analysis.reasons.size}"
        } + "::" + cartSummary.warnings.joinToString("|") { "${it.nutrientKey}:${it.severity.key}" }
    }
    LaunchedEffect(warningSignature) {
        acknowledged = false
        attemptedSubmit = false
    }

    val trimmedAddress = address.trim()
    val trimmedPhone = phone.trim()
    val addressValid = trimmedAddress.length in 5..400
    val phoneValid = trimmedPhone.length in 7..20 && trimmedPhone.count { it.isDigit() } >= 7
    val ackValid = !hasAnyWarnings || acknowledged

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (cartQuantities.isEmpty()) {
                item(key = "empty") {
                    SectionEmptyCard(
                        icon = Icons.Rounded.ShoppingCart,
                        title = stringResource(R.string.cart_empty_title),
                        body = stringResource(R.string.cart_empty_body),
                        action = {
                            Button(
                                onClick = onBrowseMenu,
                                modifier = Modifier.testTag("cart_browse_menu_button"),
                            ) {
                                Text(stringResource(R.string.cart_browse_menu))
                            }
                        },
                    )
                }
                item(key = "disclaimer") { MedicalDisclaimerBanner() }
                return@LazyColumn
            }

            if (catalogState is UiState.Loading) {
                item(key = "loading") {
                    SectionLoadingCard(message = stringResource(R.string.cart_loading))
                }
                return@LazyColumn
            }

            if (catalogState is UiState.Error) {
                item(key = "error") {
                    SectionErrorCard(
                        title = stringResource(R.string.menu_error_title),
                        message = catalogState.message,
                        onRetry = onRetryCatalog,
                    )
                }
                return@LazyColumn
            }

            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.cart_heading),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.cart_item_count, totalCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = onClearCart,
                        enabled = !isPlacing,
                        modifier = Modifier.testTag("cart_clear_button"),
                    ) {
                        Text(stringResource(R.string.cart_clear))
                    }
                }
            }

            when (checkoutState) {
                is CheckoutUiState.NeedsReview -> {
                    item(key = "checkout_review") {
                        CheckoutAlertBanner(
                            isError = false,
                            title = stringResource(R.string.cart_review_banner_title),
                            messages = listOf(checkoutState.message),
                        )
                    }
                }
                is CheckoutUiState.Error -> {
                    item(key = "checkout_error") {
                        CheckoutAlertBanner(
                            isError = true,
                            title = stringResource(R.string.cart_error_banner_title),
                            messages = listOf(checkoutState.message),
                        )
                    }
                }
                else -> Unit
            }

            if (unavailableIds.isNotEmpty()) {
                items(unavailableIds, key = { "unavail_$it" }) { missingId ->
                    val palette = LocalSafePlateColors.current
                    SafePlateCard(
                        containerColor = palette.unverifiedContainer.copy(alpha = 0.7f),
                        borderColor = palette.unverifiedContent.copy(alpha = 0.35f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.cart_unavailable_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.unverifiedContent,
                                )
                                Text(
                                    text = stringResource(R.string.cart_unavailable_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.unverifiedContent,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onRemove(missingId) },
                                enabled = !isPlacing,
                                modifier = Modifier.testTag("cart_remove_$missingId"),
                            ) {
                                Text(stringResource(R.string.cart_remove))
                            }
                        }
                    }
                }
            }

            items(resolvedLines, key = { it.entry.item.id }) { line ->
                CartLineCard(
                    line = line,
                    ingredientsById = ingredientsById,
                    enabled = !isPlacing,
                    onOpenDish = { onOpenDish(line.entry.item.id) },
                    onDecrement = { onDecrement(line.entry.item.id) },
                    onIncrement = { onIncrement(line.entry.item.id) },
                    onRemove = { onRemove(line.entry.item.id) },
                )
            }

            if (cartSummary.isMultiItemCart) {
                item(key = "cart_nutrition") {
                    CartNutritionSummaryCard(summary = cartSummary)
                }
            }

            if (hasSevereWarning && !hasUnavailable) {
                item(key = "severe_warning_notice") {
                    CheckoutAlertBanner(
                        isError = true,
                        title = stringResource(R.string.cart_severe_warning_title),
                        messages = listOf(stringResource(R.string.cart_severe_warning_body)),
                    )
                }
            }

            item(key = "delivery") {
                SafePlateCard {
                    Text(
                        text = stringResource(R.string.cart_delivery_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(stringResource(R.string.cart_address_label)) },
                        placeholder = { Text(stringResource(R.string.cart_address_hint)) },
                        enabled = !isPlacing,
                        minLines = 2,
                        maxLines = 4,
                        isError = attemptedSubmit && !addressValid,
                        supportingText = if (attemptedSubmit && !addressValid) {
                            { Text(stringResource(R.string.cart_address_error)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_address_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(stringResource(R.string.cart_phone_label)) },
                        placeholder = { Text(stringResource(R.string.cart_phone_hint)) },
                        enabled = !isPlacing,
                        singleLine = true,
                        isError = attemptedSubmit && !phoneValid,
                        supportingText = if (attemptedSubmit && !phoneValid) {
                            { Text(stringResource(R.string.cart_phone_error)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_phone_input"),
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.cart_payment_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.payment_cash_on_delivery),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            if (!hasUnavailable && hasAnyWarnings) {
                item(key = "acknowledgement") {
                    val palette = LocalSafePlateColors.current
                    val showAckError = attemptedSubmit && !acknowledged
                    val ackContainer = if (hasSevereWarning) {
                        palette.unsafeContainer.copy(alpha = 0.45f)
                    } else {
                        palette.cautionContainer.copy(alpha = 0.55f)
                    }
                    val ackAccent = if (hasSevereWarning) palette.unsafeContent else palette.cautionContent
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = ackContainer,
                        border = BorderStroke(
                            1.dp,
                            if (showAckError) palette.unsafeContent else ackAccent.copy(alpha = 0.45f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = acknowledged,
                                    enabled = !isPlacing,
                                    role = Role.Checkbox,
                                    onValueChange = { acknowledged = it },
                                )
                                .padding(14.dp)
                                .testTag("checkout_ack_checkbox"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Checkbox(
                                    checked = acknowledged,
                                    onCheckedChange = null,
                                    enabled = !isPlacing,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.cart_ack_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ackAccent,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.cart_ack_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (showAckError) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.cart_ack_error),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.unsafeContent,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "summary") {
                val palette = LocalSafePlateColors.current
                val scheme = MaterialTheme.colorScheme
                SafePlateCard(shadowElevation = 1.dp) {
                    Text(
                        text = stringResource(R.string.cart_bill_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    BillDetailRow(
                        label = stringResource(R.string.cart_bill_item_total),
                        value = formatInr(subtotal),
                    )
                    Spacer(Modifier.height(6.dp))
                    BillDetailRow(
                        label = stringResource(R.string.cart_bill_delivery),
                        value = stringResource(R.string.cart_bill_free),
                        valueColor = palette.safeContent,
                        boldValue = true,
                    )
                    Spacer(Modifier.height(6.dp))
                    BillDetailRow(
                        label = stringResource(R.string.cart_bill_payment),
                        value = stringResource(R.string.payment_cash_on_delivery),
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = scheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.cart_bill_to_pay),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = formatInr(subtotal),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.cart_recheck_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            attemptedSubmit = true
                            if (addressValid && phoneValid && ackValid) {
                                val requests = resolvedLines.map { line ->
                                    CheckoutLineRequest(
                                        menuItemId = line.entry.item.id,
                                        quantity = line.qty,
                                        seenPriceINR = line.entry.item.priceINR,
                                        seenVerdict = line.entry.analysis.verdict,
                                    )
                                }
                                onPlaceOrder(
                                    trimmedAddress,
                                    trimmedPhone,
                                    requests,
                                    acknowledged && hasAnyWarnings,
                                    cartSummary.warnings.size,
                                )
                            }
                        },
                        enabled = !isPlacing && !hasUnavailable && resolvedLines.isNotEmpty() && profile != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("place_order_button"),
                    ) {
                        if (isPlacing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = scheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.cart_placing_order))
                        } else {
                            Text(
                                text = stringResource(R.string.cart_place_order_button, formatInr(subtotal)),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            item(key = "disclaimer") {
                MedicalDisclaimerBanner()
            }
        }
    }
}

@Composable
private fun BillDetailRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    boldValue: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
        )
    }
}

@Composable
private fun CartLineCard(
    line: ResolvedCartLine,
    ingredientsById: Map<String, Ingredient>,
    enabled: Boolean,
    onOpenDish: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRemove: () -> Unit,
) {
    val item = line.entry.item
    val analysis = line.entry.analysis
    val palette = LocalSafePlateColors.current
    val isVeg = remember(item, ingredientsById) { resolveDishIsVeg(item, ingredientsById) }
    val borderColor = if (analysis.hasSevereWarning) {
        palette.unsafeContent.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    SafePlateCard(borderColor = borderColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DishVisual(
                item = item,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isVeg != null) {
                        VegNonVegIndicator(isVeg = isVeg, size = 15.dp)
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${formatInr(item.priceINR)} × ${line.qty} = ${formatInr(item.priceINR * line.qty)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onRemove,
                enabled = enabled,
                modifier = Modifier.testTag("cart_remove_${item.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cart_remove_item_cd, item.name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        VerdictBadge(verdict = analysis.verdict, compact = true)

        if (analysis.reasons.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                analysis.reasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = when {
                                reason.severity == Verdict.UNVERIFIED -> Icons.Rounded.HelpOutline
                                else -> Icons.Rounded.WarningAmber
                            },
                            contentDescription = null,
                            tint = when {
                                reason.severe || reason.severity == Verdict.UNSAFE -> palette.unsafeContent
                                reason.severity == Verdict.UNVERIFIED -> palette.unverifiedContent
                                else -> palette.cautionContent
                            },
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(15.dp),
                        )
                        Text(
                            text = reason.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onOpenDish, enabled = enabled) {
                Text(stringResource(R.string.cart_view_details))
            }
            QuantityStepper(
                quantity = line.qty,
                onDecrement = onDecrement,
                onIncrement = onIncrement,
                itemLabel = item.name,
                enabled = enabled,
                canIncrement = line.qty < MAX_CART_LINE_QTY,
                testTagPrefix = "cart_qty_${item.id}",
            )
        }
    }
}

@Composable
private fun CartNutritionSummaryCard(summary: CartNutritionSummary) {
    val palette = LocalSafePlateColors.current
    val totals = summary.totals
    val cells = listOf(
        Triple(stringResource(R.string.nutrient_sugar), "${HealthRuleEngine.formatNumber(totals.sugarG)} g", totals.missingSugarCount),
        Triple(stringResource(R.string.nutrient_carbs), "${HealthRuleEngine.formatNumber(totals.carbsG)} g", totals.missingCarbsCount),
        Triple(stringResource(R.string.nutrient_sodium), "${HealthRuleEngine.formatNumber(totals.sodiumMg)} mg", totals.missingSodiumCount),
        Triple(stringResource(R.string.nutrient_sat_fat), "${HealthRuleEngine.formatNumber(totals.satFatG)} g", totals.missingSatFatCount),
    )

    SafePlateCard {
        Text(
            text = stringResource(R.string.cart_nutrition_title, summary.totalQuantity),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.cart_nutrition_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cells.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { (label, value, missing) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (missing > 0) {
                                    Text(
                                        text = stringResource(R.string.cart_nutrition_missing_suffix, missing),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.unverifiedContent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (summary.warnings.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.warnings.forEach { warning ->
                    val (bg, fg, icon) = when (warning.severity) {
                        Verdict.UNSAFE -> Triple(palette.unsafeContainer, palette.unsafeContent, Icons.Rounded.ErrorOutline)
                        Verdict.UNVERIFIED -> Triple(palette.unverifiedContainer, palette.unverifiedContent, Icons.Rounded.HelpOutline)
                        else -> Triple(palette.cautionContainer, palette.cautionContent, Icons.Rounded.WarningAmber)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = bg.copy(alpha = 0.7f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(16.dp),
                            )
                            Text(
                                text = warning.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = fg,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckoutAlertBanner(
    isError: Boolean,
    title: String,
    messages: List<String>,
) {
    val palette = LocalSafePlateColors.current
    val bg = if (isError) palette.unsafeContainer else palette.cautionContainer
    val fg = if (isError) palette.unsafeContent else palette.cautionContent
    SafePlateCard(containerColor = bg, borderColor = fg.copy(alpha = 0.35f)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = fg,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = fg)
                messages.forEach { msg ->
                    Text(text = msg, style = MaterialTheme.typography.bodySmall, color = fg)
                }
            }
        }
    }
}
