package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Allergen
import com.example.data.model.Ingredient
import com.example.data.model.IngredientFlag
import com.example.data.model.MenuItem
import com.example.data.model.Verdict
import com.example.domain.health.HealthRuleEngine
import com.example.ui.theme.LocalSafePlateColors

/**
 * Geometric shield-plate-check emblem echoing the SafePlate adaptive launcher icon.
 */
@Composable
fun SafePlateBrandMark(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSafePlateColors.current
    val desc = stringResource(R.string.brand_mark_content_description)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = desc },
    ) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h)

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.brandGradientStart,
                    palette.brandGradientMid,
                    palette.brandGradientEnd,
                ),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            cornerRadius = CornerRadius(s * 0.28f, s * 0.28f),
        )

        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.19f)
            lineTo(w * 0.77f, h * 0.29f)
            lineTo(w * 0.77f, h * 0.49f)
            cubicTo(w * 0.77f, h * 0.66f, w * 0.65f, h * 0.77f, w * 0.50f, h * 0.82f)
            cubicTo(w * 0.35f, h * 0.77f, w * 0.23f, h * 0.66f, w * 0.23f, h * 0.49f)
            lineTo(w * 0.23f, h * 0.29f)
            close()
        }
        drawPath(path = shield, color = palette.brandForeground)

        val center = Offset(w * 0.50f, h * 0.48f)
        drawCircle(color = palette.brandGradientMid, radius = s * 0.165f, center = center)
        drawCircle(color = palette.brandForeground, radius = s * 0.12f, center = center)

        val check = Path().apply {
            moveTo(w * 0.43f, h * 0.485f)
            lineTo(w * 0.48f, h * 0.535f)
            lineTo(w * 0.575f, h * 0.435f)
        }
        drawPath(
            path = check,
            color = palette.brandAccent,
            style = Stroke(width = s * 0.048f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun SafePlateCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    shadowElevation: Dp = 0.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = shadowElevation,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Classic Indian FSSAI-style veg (green circle) / non-veg (red triangle) square indicator.
 */
@Composable
fun VegNonVegIndicator(
    isVeg: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
) {
    val palette = LocalSafePlateColors.current
    val tint = if (isVeg) palette.vegColor else palette.nonVegColor
    val desc = stringResource(if (isVeg) R.string.veg_indicator_cd else R.string.non_veg_indicator_cd)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = desc },
    ) {
        val s = minOf(this.size.width, this.size.height)
        val stroke = (s * 0.10f).coerceAtLeast(1.2.dp.toPx())
        val inset = stroke / 2f
        val radius = s * 0.18f
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(s - stroke, s - stroke),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = stroke),
        )
        if (isVeg) {
            drawCircle(
                color = tint,
                radius = s * 0.23f,
                center = Offset(s / 2f, s / 2f),
            )
        } else {
            val triangle = Path().apply {
                moveTo(s * 0.50f, s * 0.25f)
                lineTo(s * 0.75f, s * 0.71f)
                lineTo(s * 0.25f, s * 0.71f)
                close()
            }
            drawPath(path = triangle, color = tint)
        }
    }
}

/**
 * Deterministically determines whether a dish is vegetarian (Indian FSSAI convention:
 * egg, fish, shellfish, meat, pork, beef are non-veg). Returns null when ingredient data
 * is incomplete or missing so SafePlate never guesses.
 */
fun resolveDishIsVeg(
    item: MenuItem,
    ingredientsById: Map<String, Ingredient>,
): Boolean? {
    if (item.ingredientIds.isEmpty()) return null
    var anyMissing = false
    for (id in item.ingredientIds) {
        val ing = ingredientsById[id]
        if (ing == null) {
            anyMissing = true
            continue
        }
        val flags = ing.parsedFlags()
        val allergens = HealthRuleEngine.effectiveAllergens(ing)
        if (IngredientFlag.MEAT in flags ||
            IngredientFlag.PORK in flags ||
            IngredientFlag.BEEF in flags ||
            Allergen.FISH in allergens ||
            Allergen.SHELLFISH in allergens ||
            Allergen.EGG in allergens
        ) {
            return false
        }
    }
    return if (!item.ingredientsComplete || anyMissing) null else true
}

/**
 * Verdict pill combining icon + text + colour (never colour alone).
 */
@Composable
fun VerdictBadge(
    verdict: Verdict,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val palette = LocalSafePlateColors.current
    val (bg, fg, icon, label) = when (verdict) {
        Verdict.SAFE -> VerdictVisual(
            bg = palette.safeContainer,
            fg = palette.safeContent,
            icon = Icons.Rounded.VerifiedUser,
            label = stringResource(R.string.verdict_safe_label),
        )
        Verdict.CAUTION -> VerdictVisual(
            bg = palette.cautionContainer,
            fg = palette.cautionContent,
            icon = Icons.Rounded.WarningAmber,
            label = stringResource(R.string.verdict_caution_label),
        )
        Verdict.UNSAFE -> VerdictVisual(
            bg = palette.unsafeContainer,
            fg = palette.unsafeContent,
            icon = Icons.Rounded.Dangerous,
            label = stringResource(R.string.verdict_unsafe_label),
        )
        Verdict.UNVERIFIED -> VerdictVisual(
            bg = palette.unverifiedContainer,
            fg = palette.unverifiedContent,
            icon = Icons.Rounded.HelpOutline,
            label = stringResource(R.string.verdict_unverified_label),
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 5.dp else 6.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(if (compact) 15.dp else 16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
            )
        }
    }
}

private data class VerdictVisual(
    val bg: Color,
    val fg: Color,
    val icon: ImageVector,
    val label: String,
)

@Composable
fun RoleBadge(
    isAdmin: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (isAdmin) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = if (isAdmin) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val icon = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Person
    val label = stringResource(if (isAdmin) R.string.role_admin else R.string.role_customer)

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
            )
        }
    }
}

@Composable
fun MedicalDisclaimerBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = stringResource(R.string.medical_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SectionLoadingCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    SafePlateCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SectionErrorCard(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SafePlateCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.25f),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("section_retry_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}

@Composable
fun SectionEmptyCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    SafePlateCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {}
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(16.dp))
                action()
            }
        }
    }
}
