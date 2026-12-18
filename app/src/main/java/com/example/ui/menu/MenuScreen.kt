package com.example.ui.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.data.model.DEFAULT_MENU_CATEGORIES
import com.example.data.model.Ingredient
import com.example.data.model.UserProfile
import com.example.data.model.Verdict
import com.example.domain.health.AnalyzedMenuItem
import com.example.ui.components.MedicalDisclaimerBanner
import com.example.ui.components.SectionEmptyCard
import com.example.ui.components.SectionErrorCard
import com.example.ui.components.SectionLoadingCard
import com.example.ui.components.VegNonVegIndicator
import com.example.ui.components.VerdictBadge
import com.example.ui.components.resolveDishIsVeg
import com.example.ui.orders.MAX_CART_LINE_QTY
import com.example.ui.orders.QuantityStepper
import com.example.ui.theme.LocalSafePlateColors

private const val ALL_CATEGORIES_KEY = "__all__"

@Composable
fun MenuScreen(
    catalogState: UiState<MenuCatalogSnapshot>,
    analyzedItems: List<AnalyzedMenuItem>,
    profile: UserProfile?,
    isAdmin: Boolean,
    cartQuantities: Map<String, Int>,
    onRetry: () -> Unit,
    onOpenDish: (String) -> Unit,
    onOpenHealthProfile: () -> Unit,
    onOpenAdmin: () -> Unit,
    onAddToCart: (String) -> Unit,
    onDecrementCart: (String) -> Unit,
    onOpenCart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(ALL_CATEGORIES_KEY) }
    var safeOnly by rememberSaveable { mutableStateOf(false) }
    var vegOnly by rememberSaveable { mutableStateOf(false) }

    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current
    val hasRestrictions = profile?.hasAnyHealthData() == true
    val ingredientsById = (catalogState as? UiState.Success)?.data?.ingredientsById.orEmpty()
    val safeCount = remember(analyzedItems) { analyzedItems.count { it.analysis.verdict == Verdict.SAFE } }
    val safePicks = remember(analyzedItems) {
        analyzedItems.filter { it.analysis.verdict == Verdict.SAFE }.take(6)
    }
    val categories = remember(analyzedItems) {
        val present = analyzedItems.map { it.item.category.trim() }.filter { it.isNotEmpty() }.distinct()
        val orderedDefaults = DEFAULT_MENU_CATEGORIES.filter { def ->
            present.any { it.equals(def, ignoreCase = true) }
        }
        val extras = present.filter { p ->
            DEFAULT_MENU_CATEGORIES.none { it.equals(p, ignoreCase = true) }
        }.sortedBy { it.lowercase() }
        orderedDefaults + extras
    }

    LaunchedEffect(categories, catalogState) {
        if (catalogState is UiState.Success &&
            selectedCategory != ALL_CATEGORIES_KEY &&
            categories.none { it.equals(selectedCategory, ignoreCase = true) }
        ) {
            selectedCategory = ALL_CATEGORIES_KEY
        }
    }

    val filteredItems = remember(analyzedItems, searchQuery, selectedCategory, safeOnly, vegOnly, ingredientsById) {
        val q = searchQuery.trim().lowercase()
        analyzedItems.filter { entry ->
            val item = entry.item
            val matchesCategory = selectedCategory == ALL_CATEGORIES_KEY ||
                item.category.equals(selectedCategory, ignoreCase = true)
            val matchesSafe = !safeOnly || entry.analysis.verdict == Verdict.SAFE
            val matchesVeg = !vegOnly || resolveDishIsVeg(item, ingredientsById) == true
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.ingredientIds.any { id ->
                    val ing = ingredientsById[id]
                    ing != null && (
                        ing.name.lowercase().contains(q) ||
                            ing.aliases.any { it.lowercase().contains(q) }
                        )
                }
            matchesCategory && matchesSafe && matchesVeg && matchesQuery
        }
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedCategory != ALL_CATEGORIES_KEY ||
        safeOnly ||
        vegOnly
    val clearAllFilters = {
        searchQuery = ""
        selectedCategory = ALL_CATEGORIES_KEY
        safeOnly = false
        vegOnly = false
    }

    val cartCount = remember(cartQuantities) { cartQuantities.values.sum() }
    val cartSubtotal = remember(cartQuantities, analyzedItems) {
        val byId = analyzedItems.associateBy { it.item.id }
        cartQuantities.entries.sumOf { (id, qty) -> (byId[id]?.item?.priceINR ?: 0.0) * qty }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val columns = if (maxWidth >= 680.dp) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = if (cartCount > 0) 100.dp else 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.menu_search_swiggy_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(21.dp),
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
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = scheme.surface,
                        unfocusedContainerColor = scheme.surface,
                        unfocusedBorderColor = scheme.outlineVariant,
                        focusedBorderColor = scheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_browse_search_input"),
                )
            }

            if (profile != null && (!hasRestrictions || catalogState is UiState.Success)) {
                item(key = "shield_banner", span = { GridItemSpan(maxLineSpan) }) {
                    HealthShieldBanner(
                        hasRestrictions = hasRestrictions,
                        safeCount = safeCount,
                        totalCount = analyzedItems.size,
                        onOpenHealthProfile = onOpenHealthProfile,
                    )
                }
            }

            if (categories.isNotEmpty()) {
                item(key = "categories", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeadingRow(title = stringResource(R.string.menu_whats_on_mind))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            item(key = ALL_CATEGORIES_KEY) {
                                CategoryCircleTile(
                                    categoryKey = ALL_CATEGORIES_KEY,
                                    label = stringResource(R.string.menu_category_all),
                                    selected = selectedCategory == ALL_CATEGORIES_KEY,
                                    onClick = { selectedCategory = ALL_CATEGORIES_KEY },
                                    tag = "menu_category_all",
                                )
                            }
                            items(categories, key = { it }) { category ->
                                CategoryCircleTile(
                                    categoryKey = category,
                                    label = category,
                                    selected = selectedCategory.equals(category, ignoreCase = true),
                                    onClick = { selectedCategory = category },
                                    tag = "menu_category_${category.lowercase()}",
                                )
                            }
                        }
                    }
                }
            }

            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "safe_chip") {
                        FilterChip(
                            selected = safeOnly,
                            onClick = { safeOnly = !safeOnly },
                            label = { Text(stringResource(R.string.menu_safe_chip_label, safeCount)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = scheme.surface,
                                selectedContainerColor = palette.safeContainer,
                                selectedLabelColor = palette.safeContent,
                                selectedLeadingIconColor = palette.safeContent,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = safeOnly,
                                borderColor = scheme.outlineVariant,
                                selectedBorderColor = palette.safeContent.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.testTag("menu_safe_only_toggle"),
                        )
                    }
                    item(key = "veg_chip") {
                        FilterChip(
                            selected = vegOnly,
                            onClick = { vegOnly = !vegOnly },
                            label = { Text(stringResource(R.string.menu_veg_chip_label)) },
                            leadingIcon = { VegNonVegIndicator(isVeg = true, size = 14.dp) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = scheme.surface,
                                selectedContainerColor = palette.safeContainer.copy(alpha = 0.7f),
                                selectedLabelColor = palette.vegColor,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = vegOnly,
                                borderColor = scheme.outlineVariant,
                                selectedBorderColor = palette.vegColor.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier.testTag("menu_veg_only_toggle"),
                        )
                    }
                    if (hasActiveFilters) {
                        item(key = "clear_chip") {
                            FilterChip(
                                selected = false,
                                onClick = clearAllFilters,
                                label = { Text(stringResource(R.string.menu_clear_filters)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = scheme.surface,
                                    labelColor = scheme.primary,
                                    iconColor = scheme.primary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = scheme.primary.copy(alpha = 0.35f),
                                ),
                            )
                        }
                    }
                }
            }

            if (catalogState is UiState.Success && hasRestrictions && !hasActiveFilters && safePicks.isNotEmpty()) {
                item(key = "safe_picks", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeadingRow(title = stringResource(R.string.menu_quick_picks))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(safePicks, key = { "pick_${it.item.id}" }) { entry ->
                                SafePickMiniCard(
                                    entry = entry,
                                    ingredientsById = ingredientsById,
                                    onClick = { onOpenDish(entry.item.id) },
                                )
                            }
                        }
                    }
                }
            }

            when (catalogState) {
                is UiState.Loading -> {
                    item(key = "loading", span = { GridItemSpan(maxLineSpan) }) {
                        SectionLoadingCard(message = stringResource(R.string.menu_loading))
                    }
                }
                is UiState.Error -> {
                    item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                        SectionErrorCard(
                            title = stringResource(R.string.menu_error_title),
                            message = catalogState.message,
                            onRetry = onRetry,
                        )
                    }
                }
                is UiState.Success -> {
                    if (analyzedItems.isEmpty()) {
                        item(key = "empty_all", span = { GridItemSpan(maxLineSpan) }) {
                            SectionEmptyCard(
                                icon = Icons.Rounded.RestaurantMenu,
                                title = stringResource(R.string.menu_empty_title),
                                body = stringResource(
                                    if (isAdmin) R.string.menu_empty_body_admin else R.string.menu_empty_body_customer,
                                ),
                                action = if (isAdmin) {
                                    {
                                        Button(
                                            onClick = onOpenAdmin,
                                            modifier = Modifier.testTag("menu_empty_open_admin_button"),
                                        ) {
                                            Text(stringResource(R.string.menu_open_admin_button))
                                        }
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    } else if (filteredItems.isEmpty()) {
                        item(key = "empty_filtered", span = { GridItemSpan(maxLineSpan) }) {
                            SectionEmptyCard(
                                icon = Icons.Rounded.Search,
                                title = stringResource(R.string.menu_empty_filter_title),
                                body = stringResource(R.string.menu_empty_filter_body),
                                action = {
                                    OutlinedButton(
                                        onClick = clearAllFilters,
                                        modifier = Modifier.testTag("menu_clear_filters_button"),
                                    ) {
                                        Text(stringResource(R.string.menu_clear_filters))
                                    }
                                },
                            )
                        }
                    } else {
                        item(key = "list_heading", span = { GridItemSpan(maxLineSpan) }) {
                            val heading = if (selectedCategory == ALL_CATEGORIES_KEY) {
                                stringResource(R.string.menu_all_dishes_heading, filteredItems.size)
                            } else {
                                "$selectedCategory (${filteredItems.size})"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = heading,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = scheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.menu_count_label,
                                        filteredItems.size,
                                        analyzedItems.size,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(filteredItems, key = { it.item.id }) { entry ->
                            MenuDishCard(
                                entry = entry,
                                ingredientsById = ingredientsById,
                                cartQty = cartQuantities[entry.item.id] ?: 0,
                                onClick = { onOpenDish(entry.item.id) },
                                onAdd = { onAddToCart(entry.item.id) },
                                onDecrement = { onDecrementCart(entry.item.id) },
                            )
                        }
                    }
                }
            }

            item(key = "disclaimer", span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.height(4.dp))
                MedicalDisclaimerBanner()
            }
        }

        AnimatedVisibility(
            visible = cartCount > 0,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
        ) {
            Surface(
                onClick = onOpenCart,
                shape = RoundedCornerShape(16.dp),
                color = palette.brandGradientMid,
                contentColor = palette.brandForeground,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("menu_view_cart_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    palette.brandGradientStart,
                                    palette.brandGradientMid,
                                    palette.brandGradientEnd,
                                ),
                            ),
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.cart_view_bar_label, cartCount, formatInr(cartSubtotal)),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.brandForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.menu_view_cart_subtext),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brandForeground.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cart_view_button),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.brandForeground,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            tint = palette.brandForeground,
                            modifier = Modifier.size(18.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = palette.brandForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeadingRow(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HorizontalDivider(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun HealthShieldBanner(
    hasRestrictions: Boolean,
    safeCount: Int,
    totalCount: Int,
    onOpenHealthProfile: () -> Unit,
) {
    val palette = LocalSafePlateColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.brandGradientStart,
                        palette.brandGradientMid,
                        palette.brandGradientEnd,
                    ),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            )
            .drawBehind {
                drawCircle(
                    color = palette.brandForeground.copy(alpha = 0.09f),
                    radius = size.minDimension * 0.75f,
                    center = Offset(size.width * 0.94f, size.height * 0.15f),
                )
                drawCircle(
                    color = palette.brandForeground.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.5f,
                    center = Offset(size.width * 0.05f, size.height * 0.95f),
                )
            }
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.brandForeground.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.HealthAndSafety,
                    contentDescription = null,
                    tint = palette.brandForeground,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (hasRestrictions) R.string.menu_shield_active_title else R.string.menu_profile_prompt_title,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.brandForeground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (hasRestrictions) {
                        stringResource(R.string.menu_shield_active_body, safeCount, totalCount)
                    } else {
                        stringResource(R.string.menu_profile_prompt_body)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.brandForeground.copy(alpha = 0.88f),
                )
            }
            Button(
                onClick = onOpenHealthProfile,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.brandForeground,
                    contentColor = palette.brandGradientMid,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("menu_setup_health_button"),
            ) {
                Text(
                    text = stringResource(
                        if (hasRestrictions) R.string.menu_shield_edit else R.string.menu_profile_prompt_action,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun CategoryCircleTile(
    categoryKey: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier
                            .border(2.5.dp, scheme.primary, CircleShape)
                            .padding(3.dp)
                    } else {
                        Modifier.border(1.dp, scheme.outlineVariant, CircleShape)
                    },
                )
                .clip(CircleShape),
        ) {
            CategoryArtworkTile(
                category = categoryKey,
                isCompactCircle = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) scheme.primary else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SafePickMiniCard(
    entry: AnalyzedMenuItem,
    ingredientsById: Map<String, Ingredient>,
    onClick: () -> Unit,
) {
    val item = entry.item
    val scheme = MaterialTheme.colorScheme
    val isVeg = remember(item, ingredientsById) { resolveDishIsVeg(item, ingredientsById) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.width(156.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            ) {
                DishVisual(
                    item = item,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isVeg != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = scheme.surface.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Box(modifier = Modifier.padding(3.dp)) {
                            VegNonVegIndicator(isVeg = isVeg, size = 13.dp)
                        }
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatInr(item.priceINR),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuDishCard(
    entry: AnalyzedMenuItem,
    ingredientsById: Map<String, Ingredient>,
    cartQty: Int,
    onClick: () -> Unit,
    onAdd: () -> Unit,
    onDecrement: () -> Unit,
) {
    val item = entry.item
    val analysis = entry.analysis
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current
    val isVeg = remember(item, ingredientsById) { resolveDishIsVeg(item, ingredientsById) }
    val borderColor = if (analysis.hasSevereWarning) {
        palette.unsafeContent.copy(alpha = 0.4f)
    } else {
        scheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("menu_card_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isVeg != null) {
                        VegNonVegIndicator(isVeg = isVeg, size = 15.dp)
                    }
                    Text(
                        text = item.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatInr(item.priceINR),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                VerdictBadge(
                    verdict = analysis.verdict,
                    compact = true,
                )

                val hasMeta = analysis.hasSevereWarning ||
                    analysis.reasons.isNotEmpty() ||
                    !item.ingredientsComplete ||
                    item.nutrition.estimated
                if (hasMeta) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (analysis.hasSevereWarning) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = palette.unsafeContent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.menu_card_blocked_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.unsafeContent,
                                )
                            }
                        } else if (analysis.reasons.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.menu_card_reasons_count, analysis.reasons.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        if (!item.ingredientsComplete) {
                            Text(
                                text = stringResource(R.string.menu_card_incomplete_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.unverifiedContent,
                            )
                        } else if (item.nutrition.estimated) {
                            Text(
                                text = stringResource(R.string.menu_card_estimated_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (item.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(126.dp)
                    .height(136.dp),
            ) {
                DishVisual(
                    item = item,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(114.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                if (cartQty > 0) {
                    QuantityStepper(
                        quantity = cartQty,
                        onDecrement = onDecrement,
                        onIncrement = onAdd,
                        itemLabel = item.name,
                        canIncrement = cartQty < MAX_CART_LINE_QTY,
                        testTagPrefix = "menu_qty_${item.id}",
                        elevated = true,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onAdd)
                            .testTag("menu_add_${item.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.addButtonSurface,
                            border = BorderStroke(1.dp, palette.addButtonBorder),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .widthIn(min = 96.dp)
                                .height(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(R.string.cart_add_short),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = scheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
