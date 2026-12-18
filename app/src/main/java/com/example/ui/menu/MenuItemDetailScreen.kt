package com.example.ui.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.ai.DishExplanationInput
import com.example.data.model.Ingredient
import com.example.data.model.MenuItem
import com.example.data.model.NutritionInfo
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import com.example.domain.health.AnalysisReason
import com.example.domain.health.AnalyzedMenuItem
import com.example.domain.health.HealthAnalysis
import com.example.domain.health.HealthRuleEngine
import com.example.domain.health.RecommendationEngine
import com.example.domain.health.RuleCode
import com.example.domain.health.SaferAlternative
import com.example.ui.admin.SmallTagPill
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SafePlateCard
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.components.VegNonVegIndicator
import com.example.ui.components.VerdictBadge
import com.example.ui.components.resolveDishIsVeg
import com.example.ui.orders.MAX_CART_LINE_QTY
import com.example.ui.orders.QuantityStepper
import com.example.ui.theme.LocalSafePlateColors
import kotlin.math.abs

@Composable
fun MenuItemDetailScreen(
    itemId: String,
    catalogState: UiState<MenuCatalogSnapshot>,
    analyzedItems: List<AnalyzedMenuItem>,
    profile: UserProfile?,
    cartQty: Int,
    explanationStates: Map<String, DishExplanationUiState>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenDish: (String) -> Unit,
    onOpenHealthProfile: () -> Unit,
    onAddToCart: () -> Unit,
    onDecrementCart: () -> Unit,
    onOpenCart: () -> Unit,
    onRequestExplanation: (cacheKey: String, input: DishExplanationInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (catalogState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    SectionLoadingCard(message = stringResource(R.string.menu_loading))
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    SectionErrorCard(
                        title = stringResource(R.string.menu_error_title),
                        message = catalogState.message,
                        onRetry = onRetry,
                    )
                }
            }
            is UiState.Success -> {
                val entry = remember(analyzedItems, itemId) {
                    analyzedItems.firstOrNull { it.item.id == itemId }
                }
                if (entry == null) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        SectionEmptyCard(
                            icon = Icons.Rounded.RestaurantMenu,
                            title = stringResource(R.string.detail_not_found_title),
                            body = stringResource(R.string.detail_not_found_body),
                            action = {
                                Button(onClick = onBack) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.detail_back_to_menu))
                                }
                            },
                        )
                    }
                } else {
                    DishDetailContent(
                        item = entry.item,
                        analysis = entry.analysis,
                        ingredientsById = catalogState.data.ingredientsById,
                        allAnalyzed = analyzedItems,
                        hasRestrictions = profile?.hasAnyHealthData() == true,
                        cartQty = cartQty,
                        explanationStates = explanationStates,
                        onOpenDish = onOpenDish,
                        onOpenHealthProfile = onOpenHealthProfile,
                        onAddToCart = onAddToCart,
                        onDecrementCart = onDecrementCart,
                        onOpenCart = onOpenCart,
                        onRequestExplanation = onRequestExplanation,
                    )
                }
            }
        }
    }
}

@Composable
private fun DishDetailContent(
    item: MenuItem,
    analysis: HealthAnalysis,
    ingredientsById: Map<String, Ingredient>,
    allAnalyzed: List<AnalyzedMenuItem>,
    hasRestrictions: Boolean,
    cartQty: Int,
    explanationStates: Map<String, DishExplanationUiState>,
    onOpenDish: (String) -> Unit,
    onOpenHealthProfile: () -> Unit,
    onAddToCart: () -> Unit,
    onDecrementCart: () -> Unit,
    onOpenCart: () -> Unit,
    onRequestExplanation: (cacheKey: String, input: DishExplanationInput) -> Unit,
) {
    val alternatives = remember(item, analysis.verdict, allAnalyzed) {
        if (analysis.verdict == Verdict.SAFE) {
            emptyList()
        } else {
            RecommendationEngine.findSaferAlternatives(item, allAnalyzed, limit = 3)
        }
    }
    val palette = LocalSafePlateColors.current
    val explanationCacheKey = remember(
        item.id,
        item.name,
        item.category,
        item.ingredientsComplete,
        item.nutrition.estimated,
        analysis.verdict,
        analysis.hasSevereWarning,
        analysis.reasons,
    ) {
        buildString {
            append(item.id)
            append('|').append(item.name)
            append('|').append(item.category)
            append('|').append(item.ingredientsComplete)
            append('|').append(item.nutrition.estimated)
            append('|').append(analysis.verdict.key)
            append('|').append(analysis.hasSevereWarning)
            analysis.reasons.forEach { reason ->
                append('|').append(reason.rule.name)
                append(':').append(reason.offender)
                append(':').append(reason.limit)
            }
        }
    }
    val explanationState = explanationStates[explanationCacheKey] ?: DishExplanationUiState.Idle

    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        item(key = "hero") {
            SafePlateCard {
                DishVisual(
                    item = item,
                    isHero = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.height(16.dp))
                val isVeg = remember(item, ingredientsById) { resolveDishIsVeg(item, ingredientsById) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isVeg != null) {
                            VegNonVegIndicator(isVeg = isVeg, size = 16.dp)
                        }
                        Text(
                            text = item.category.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatInr(item.priceINR),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (item.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "safety") {
            SafetyVerdictCard(
                analysis = analysis,
                hasRestrictions = hasRestrictions,
                explanationState = explanationState,
                onOpenHealthProfile = onOpenHealthProfile,
                onRequestExplanation = {
                    onRequestExplanation(
                        explanationCacheKey,
                        DishExplanationInput(
                            dishName = item.name,
                            category = item.category,
                            verdict = analysis.verdict,
                            hasSevereWarning = analysis.hasSevereWarning,
                            reasons = analysis.reasons,
                            ingredientsComplete = item.ingredientsComplete,
                            nutritionEstimated = item.nutrition.estimated,
                        ),
                    )
                },
            )
        }

        item(key = "ingredients") {
            IngredientsDetailCard(
                item = item,
                ingredientsById = ingredientsById,
                reasons = analysis.reasons,
            )
        }

        item(key = "nutrition") {
            NutritionDetailCard(
                nutrition = item.nutrition,
                reasons = analysis.reasons,
            )
        }

        if (analysis.verdict != Verdict.SAFE) {
            item(key = "alternatives") {
                SaferAlternativesCard(
                    category = item.category,
                    targetPrice = item.priceINR,
                    alternatives = alternatives,
                    onOpenDish = onOpenDish,
                )
            }
        }

            item(key = "disclaimer") {
                MedicalDisclaimerBanner()
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (cartQty > 0) {
                    QuantityStepper(
                        quantity = cartQty,
                        onDecrement = onDecrementCart,
                        onIncrement = onAddToCart,
                        itemLabel = item.name,
                        canIncrement = cartQty < MAX_CART_LINE_QTY,
                        testTagPrefix = "detail_qty",
                    )
                    Button(
                        onClick = onOpenCart,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("detail_view_cart_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.cart_view_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Button(
                        onClick = onAddToCart,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("detail_add_to_cart_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.detail_add_to_cart, formatInr(item.priceINR)))
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyVerdictCard(
    analysis: HealthAnalysis,
    hasRestrictions: Boolean,
    explanationState: DishExplanationUiState,
    onOpenHealthProfile: () -> Unit,
    onRequestExplanation: () -> Unit,
) {
    val palette = LocalSafePlateColors.current
    val borderColor = when {
        analysis.hasSevereWarning -> palette.unsafeContent.copy(alpha = 0.4f)
        analysis.verdict == Verdict.UNSAFE -> palette.unsafeContent.copy(alpha = 0.25f)
        analysis.verdict == Verdict.CAUTION -> palette.cautionContent.copy(alpha = 0.3f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    SafePlateCard(borderColor = borderColor) {
        Text(
            text = stringResource(R.string.detail_safety_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        VerdictBadge(
            verdict = analysis.verdict,
            modifier = Modifier.testTag("detail_verdict_badge"),
        )
        Spacer(Modifier.height(12.dp))

        val (statusIcon, statusTint, statusText) = when {
            analysis.hasSevereWarning -> Triple(
                Icons.Rounded.WarningAmber,
                palette.unsafeContent,
                stringResource(R.string.detail_status_blocked),
            )
            analysis.requiresAcknowledgement -> Triple(
                Icons.Rounded.Info,
                if (analysis.verdict == Verdict.CAUTION) palette.cautionContent else MaterialTheme.colorScheme.onSurfaceVariant,
                stringResource(R.string.detail_status_ack),
            )
            hasRestrictions -> Triple(
                Icons.Rounded.VerifiedUser,
                palette.safeContent,
                stringResource(R.string.detail_status_safe_active),
            )
            else -> Triple(
                Icons.Rounded.HealthAndSafety,
                MaterialTheme.colorScheme.primary,
                stringResource(R.string.detail_status_safe_no_profile),
            )
        }

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusTint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (analysis.hasSevereWarning) palette.unsafeContent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }

        if (!hasRestrictions && analysis.verdict == Verdict.SAFE) {
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onOpenHealthProfile,
                modifier = Modifier.testTag("detail_setup_health_button"),
            ) {
                Text(stringResource(R.string.account_health_setup_button))
            }
        }

        if (analysis.reasons.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.detail_reasons_title, analysis.reasons.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                analysis.reasons.forEach { reason ->
                    ReasonRow(reason = reason)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        PlainLanguageExplanationSection(
            state = explanationState,
            onRequestExplanation = onRequestExplanation,
        )
    }
}

@Composable
private fun PlainLanguageExplanationSection(
    state: DishExplanationUiState,
    onRequestExplanation: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current

    when (state) {
        is DishExplanationUiState.Idle -> {
            FilledTonalButton(
                onClick = onRequestExplanation,
                modifier = Modifier.testTag("explain_dish_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.detail_explain_button))
            }
        }

        is DishExplanationUiState.Loading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.detail_explain_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        is DishExplanationUiState.Success -> {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = scheme.tertiaryContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, scheme.tertiary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dish_explanation_card"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallTagPill(
                            label = stringResource(R.string.detail_explain_badge),
                            containerColor = scheme.tertiaryContainer,
                            contentColor = scheme.onTertiaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.detail_explain_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }
            }
        }

        is DishExplanationUiState.Error -> {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = palette.unsafeContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, palette.unsafeContent.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = palette.unsafeContent,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.unsafeContent,
                            )
                            Text(
                                text = stringResource(R.string.detail_explain_unaffected),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = onRequestExplanation,
                        modifier = Modifier.testTag("explain_dish_retry_button"),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasonRow(reason: AnalysisReason) {
    val palette = LocalSafePlateColors.current
    val (bg, fg, icon) = when (reason.severity) {
        Verdict.UNSAFE -> Triple(palette.unsafeContainer, palette.unsafeContent, Icons.Rounded.Dangerous)
        Verdict.UNVERIFIED -> Triple(palette.unverifiedContainer, palette.unverifiedContent, Icons.Rounded.HelpOutline)
        Verdict.CAUTION -> Triple(palette.cautionContainer, palette.cautionContent, Icons.Rounded.WarningAmber)
        Verdict.SAFE -> Triple(palette.safeContainer, palette.safeContent, Icons.Rounded.CheckCircle)
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = bg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                if (reason.severe) {
                    SmallTagPill(
                        label = stringResource(R.string.detail_severe_pill),
                        containerColor = palette.unsafeContainer,
                        contentColor = palette.unsafeContent,
                        showWarningIcon = true,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = reason.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.detail_reason_limit, reason.limit),
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientsDetailCard(
    item: MenuItem,
    ingredientsById: Map<String, Ingredient>,
    reasons: List<AnalysisReason>,
) {
    val palette = LocalSafePlateColors.current
    val flaggedNames = remember(reasons) {
        reasons.filter {
            it.rule in setOf(
                RuleCode.ALLERGY_MATCH,
                RuleCode.CELIAC_GLUTEN,
                RuleCode.AVOID_INGREDIENT,
                RuleCode.DIET_VIOLATION,
                RuleCode.LACTOSE_MILK,
            )
        }.map { it.offender.substringBefore(" (").trim().lowercase() }.toSet()
    }

    SafePlateCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.detail_ingredients_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SmallTagPill(
                label = stringResource(
                    if (item.ingredientsComplete) {
                        R.string.detail_ingredients_complete
                    } else {
                        R.string.detail_ingredients_incomplete
                    },
                ),
                containerColor = if (item.ingredientsComplete) palette.safeContainer else palette.unverifiedContainer,
                contentColor = if (item.ingredientsComplete) palette.safeContent else palette.unverifiedContent,
                showWarningIcon = !item.ingredientsComplete,
            )
        }

        if (!item.ingredientsComplete) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.detail_ingredients_incomplete_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.unverifiedContent,
            )
        }

        Spacer(Modifier.height(12.dp))
        val uniqueIds = item.ingredientIds.distinct()
        if (uniqueIds.isEmpty()) {
            Text(
                text = stringResource(R.string.detail_ingredients_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                uniqueIds.forEach { id ->
                    val ing = ingredientsById[id]
                    if (ing == null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = palette.unverifiedContainer.copy(alpha = 0.6f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HelpOutline,
                                    contentDescription = null,
                                    tint = palette.unverifiedContent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.detail_ingredient_missing),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.unverifiedContent,
                                )
                            }
                        }
                    } else {
                        val isFlagged = ing.name.trim().lowercase() in flaggedNames
                        val allergens = remember(ing.allergens) { ing.parsedAllergens() }
                        val flags = remember(ing.flags) { ing.parsedFlags() }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isFlagged) {
                                palette.unsafeContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = if (isFlagged) {
                                BorderStroke(1.dp, palette.unsafeContent.copy(alpha = 0.3f))
                            } else {
                                null
                            },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = ing.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (ing.aliases.isNotEmpty()) {
                                    Text(
                                        text = ing.aliases.joinToString(", "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (allergens.isNotEmpty() || flags.isNotEmpty() || !ing.active) {
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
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
                                        if (!ing.active) {
                                            SmallTagPill(
                                                label = stringResource(R.string.detail_ingredient_inactive),
                                                containerColor = palette.unverifiedContainer,
                                                contentColor = palette.unverifiedContent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NutrientMetricDisplay(
    val labelRes: Int,
    val unit: String,
    val value: Double?,
    val prefix: String,
)

@Composable
private fun NutritionDetailCard(
    nutrition: NutritionInfo,
    reasons: List<AnalysisReason>,
) {
    val palette = LocalSafePlateColors.current
    val severityByPrefix = remember(reasons) {
        buildMap<String, Verdict> {
            reasons.forEach { r ->
                if (r.rule in setOf(RuleCode.NUTRIENT_UNSAFE, RuleCode.NUTRIENT_CAUTION, RuleCode.NUTRIENT_UNKNOWN)) {
                    val key = r.offender.substringBefore(":").trim().lowercase()
                    val existing = this[key]
                    if (existing == null || r.severity.severity > existing.severity) {
                        this[key] = r.severity
                    }
                }
            }
        }
    }

    val metrics = listOf(
        NutrientMetricDisplay(R.string.nutrient_calories, "kcal", nutrition.calories, "calories"),
        NutrientMetricDisplay(R.string.nutrient_sugar, "g", nutrition.sugarG, "sugar"),
        NutrientMetricDisplay(R.string.nutrient_carbs, "g", nutrition.carbsG, "carbs"),
        NutrientMetricDisplay(R.string.nutrient_sodium, "mg", nutrition.sodiumMg, "sodium"),
        NutrientMetricDisplay(R.string.nutrient_sat_fat, "g", nutrition.satFatG, "saturated fat"),
        NutrientMetricDisplay(R.string.nutrient_protein, "g", nutrition.proteinG, "protein"),
    )

    SafePlateCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.detail_nutrition_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (nutrition.estimated) {
                SmallTagPill(
                    label = stringResource(R.string.detail_nutrition_estimated),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { metric ->
                        val severity = severityByPrefix[metric.prefix]
                        val (bg, fg) = when (severity) {
                            Verdict.UNSAFE -> palette.unsafeContainer.copy(alpha = 0.65f) to palette.unsafeContent
                            Verdict.CAUTION -> palette.cautionContainer.copy(alpha = 0.7f) to palette.cautionContent
                            Verdict.UNVERIFIED -> palette.unverifiedContainer to palette.unverifiedContent
                            else -> MaterialTheme.colorScheme.surfaceContainerLow to MaterialTheme.colorScheme.onSurface
                        }
                        NutrientTile(
                            label = stringResource(metric.labelRes),
                            valueText = metric.value?.takeIf { it.isFinite() }?.let {
                                "${HealthRuleEngine.formatNumber(it)} ${metric.unit}"
                            } ?: stringResource(R.string.detail_nutrition_unknown),
                            isUnknown = metric.value == null,
                            containerColor = bg,
                            valueColor = fg,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.detail_nutrition_demo_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NutrientTile(
    label: String,
    valueText: String,
    isUnknown: Boolean,
    containerColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = valueText,
                style = if (isUnknown) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                color = valueColor,
            )
        }
    }
}

@Composable
private fun SaferAlternativesCard(
    category: String,
    targetPrice: Double,
    alternatives: List<SaferAlternative>,
    onOpenDish: (String) -> Unit,
) {
    SafePlateCard {
        Text(
            text = stringResource(R.string.detail_alternatives_title, category),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.detail_alternatives_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        if (alternatives.isEmpty()) {
            Text(
                text = stringResource(R.string.detail_alternatives_empty, category),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                alternatives.forEach { alt ->
                    val diff = alt.item.priceINR - targetPrice
                    val priceDelta = when {
                        abs(diff) < 0.01 -> stringResource(R.string.detail_alt_price_same)
                        diff < 0 -> stringResource(R.string.detail_alt_price_less, formatInr(abs(diff)))
                        else -> stringResource(R.string.detail_alt_price_more, formatInr(diff))
                    }
                    Surface(
                        onClick = { onOpenDish(alt.item.id) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safer_alt_${alt.item.id}"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                DishVisual(
                                    item = alt.item,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = alt.item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatInr(alt.item.priceINR)} · $priceDelta",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (alt.similarityPercent > 0) {
                                        Text(
                                            text = stringResource(R.string.detail_alt_similarity, alt.similarityPercent),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            VerdictBadge(verdict = Verdict.SAFE, compact = true)
                        }
                    }
                }
            }
        }
    }
}
