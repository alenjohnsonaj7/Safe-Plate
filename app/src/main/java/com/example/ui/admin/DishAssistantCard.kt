package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AdminDishSuggestion
import com.example.data.model.Ingredient
import com.example.domain.health.HealthRuleEngine
import com.example.ui.theme.LocalSafePlateColors

/**
 * Embedded helper card inside MenuItemEditorDialog showing an "AI estimate" suggestion.
 * Never auto-saves and never flips ingredientsComplete to true.
 */
@Composable
internal fun DishAssistantCard(
    dishName: String,
    state: DishAssistantUiState,
    allIngredients: List<Ingredient>,
    appliedEstimate: Boolean,
    enabled: Boolean,
    onRequestSuggestion: () -> Unit,
    onApplySuggestion: (AdminDishSuggestion) -> Unit,
    onDismissSuggestion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current
    val canSuggest = enabled && dishName.trim().length >= 2 && state !is DishAssistantUiState.Loading
    val ingredientNamesById = remember(allIngredients) { allIngredients.associate { it.id to it.name } }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = scheme.tertiaryContainer.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, scheme.tertiary.copy(alpha = 0.3f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = scheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.admin_ai_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
                SmallTagPill(
                    label = stringResource(R.string.admin_ai_estimate_label),
                    containerColor = palette.cautionContainer,
                    contentColor = palette.cautionContent,
                )
            }
            Text(
                text = stringResource(R.string.admin_ai_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            if (appliedEstimate) {
                SmallTagPill(
                    label = stringResource(R.string.admin_ai_applied_badge),
                    containerColor = palette.cautionContainer,
                    contentColor = palette.cautionContent,
                    showWarningIcon = true,
                )
            }

            when (state) {
                is DishAssistantUiState.Idle -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onRequestSuggestion,
                            enabled = canSuggest,
                            modifier = Modifier.testTag("admin_ai_suggest_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.admin_ai_suggest_button))
                        }
                        if (dishName.trim().length < 2) {
                            Text(
                                text = stringResource(R.string.admin_ai_enter_name_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is DishAssistantUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.admin_ai_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface,
                        )
                    }
                }

                is DishAssistantUiState.Error -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = palette.unsafeContent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.unsafeContent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onRequestSuggestion, enabled = canSuggest) {
                            Text(stringResource(R.string.action_retry))
                        }
                        OutlinedButton(onClick = onDismissSuggestion) {
                            Text(stringResource(R.string.report_discard_button))
                        }
                    }
                }

                is DishAssistantUiState.Success -> {
                    val suggestion = state.suggestion
                    val matchedNames = suggestion.matchedIngredientIds.mapNotNull { ingredientNamesById[it] }
                    val n = suggestion.nutrition
                    val nutritionParts = listOfNotNull(
                        n.calories?.let { "${HealthRuleEngine.formatNumber(it)} kcal" },
                        n.sugarG?.let { "${HealthRuleEngine.formatNumber(it)}g sugar" },
                        n.carbsG?.let { "${HealthRuleEngine.formatNumber(it)}g carbs" },
                        n.sodiumMg?.let { "${HealthRuleEngine.formatNumber(it)}mg sodium" },
                        n.satFatG?.let { "${HealthRuleEngine.formatNumber(it)}g sat. fat" },
                        n.proteinG?.let { "${HealthRuleEngine.formatNumber(it)}g protein" },
                    )

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = scheme.surface,
                        border = BorderStroke(1.dp, palette.cautionContent.copy(alpha = 0.3f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.admin_ai_matched_line,
                                    matchedNames.size,
                                    matchedNames.joinToString(", ").ifEmpty { stringResource(R.string.admin_ai_none) },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurface,
                            )
                            if (suggestion.unmatchedIngredientNames.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.admin_ai_unmatched_line,
                                        suggestion.unmatchedIngredientNames.joinToString(", "),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.cautionContent,
                                )
                            }
                            if (nutritionParts.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.admin_ai_nutrition_line,
                                        nutritionParts.joinToString(" · "),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurface,
                                )
                            }
                            if (suggestion.notes.isNotBlank()) {
                                Text(
                                    text = suggestion.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.admin_ai_safety_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.cautionContent,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismissSuggestion, enabled = enabled) {
                            Text(stringResource(R.string.report_discard_button))
                        }
                        Button(
                            onClick = { onApplySuggestion(suggestion) },
                            enabled = enabled,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_ai_apply_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.admin_ai_apply_button))
                        }
                    }
                }
            }
        }
    }
}
