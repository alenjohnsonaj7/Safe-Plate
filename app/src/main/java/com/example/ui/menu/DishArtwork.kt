package com.example.ui.menu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.Tapas
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.MenuItem
import com.example.ui.theme.LocalSafePlateColors
import java.util.Locale

private val SAFE_HTTPS_URL = Regex("^https://.+")

internal fun formatInr(price: Double): String =
    if (price % 1.0 == 0.0) {
        "₹${price.toLong()}"
    } else {
        "₹${String.format(Locale.US, "%.2f", price)}"
    }

@Composable
internal fun DishVisual(
    item: MenuItem,
    modifier: Modifier = Modifier,
    isHero: Boolean = false,
) {
    val validUrl = item.imageUrl?.trim()?.takeIf { SAFE_HTTPS_URL.matches(it) }
    if (validUrl != null) {
        val context = LocalContext.current
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(validUrl)
                .crossfade(true)
                .build(),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = {
                CategoryArtworkTile(
                    category = item.category,
                    isHero = isHero,
                    modifier = Modifier.fillMaxSize(),
                )
            },
            error = {
                CategoryArtworkTile(
                    category = item.category,
                    isHero = isHero,
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )
    } else {
        CategoryArtworkTile(
            category = item.category,
            isHero = isHero,
            modifier = modifier,
        )
    }
}

private data class CategoryVisualSpec(
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color,
    val accentColor: Color,
)

@Composable
private fun resolveCategoryVisual(category: String): CategoryVisualSpec {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalSafePlateColors.current
    val normalized = category.trim().lowercase(Locale.US)

    return when {
        normalized == "__all__" -> CategoryVisualSpec(
            icon = Icons.Rounded.GridView,
            startColor = scheme.primaryContainer,
            endColor = scheme.secondaryContainer,
            accentColor = scheme.primary,
        )
        "breakfast" in normalized -> CategoryVisualSpec(
            icon = Icons.Rounded.BakeryDining,
            startColor = palette.catBreakfastStart,
            endColor = palette.catBreakfastEnd,
            accentColor = palette.catBreakfastAccent,
        )
        "curr" in normalized -> CategoryVisualSpec(
            icon = Icons.Rounded.SoupKitchen,
            startColor = palette.catCurryStart,
            endColor = palette.catCurryEnd,
            accentColor = palette.catCurryAccent,
        )
        "rice" in normalized || "biryani" in normalized -> CategoryVisualSpec(
            icon = Icons.Rounded.RiceBowl,
            startColor = palette.catRiceStart,
            endColor = palette.catRiceEnd,
            accentColor = palette.catRiceAccent,
        )
        "side" in normalized || "snack" in normalized -> CategoryVisualSpec(
            icon = Icons.Rounded.Tapas,
            startColor = palette.catSideStart,
            endColor = palette.catSideEnd,
            accentColor = palette.catSideAccent,
        )
        "dessert" in normalized || "sweet" in normalized -> CategoryVisualSpec(
            icon = Icons.Rounded.Cake,
            startColor = palette.catDessertStart,
            endColor = palette.catDessertEnd,
            accentColor = palette.catDessertAccent,
        )
        "beverage" in normalized || "drink" in normalized || "tea" in normalized -> CategoryVisualSpec(
            icon = Icons.Rounded.LocalCafe,
            startColor = palette.catDrinkStart,
            endColor = palette.catDrinkEnd,
            accentColor = palette.catDrinkAccent,
        )
        else -> CategoryVisualSpec(
            icon = Icons.Rounded.Restaurant,
            startColor = scheme.primaryContainer,
            endColor = scheme.tertiaryContainer,
            accentColor = scheme.onPrimaryContainer,
        )
    }
}

@Composable
internal fun CategoryArtworkTile(
    category: String,
    modifier: Modifier = Modifier,
    isHero: Boolean = false,
    isCompactCircle: Boolean = false,
) {
    val spec = resolveCategoryVisual(category)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(spec.startColor, spec.endColor),
                start = Offset.Zero,
                end = Offset.Infinite,
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = minOf(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)

            if (!isCompactCircle) {
                // Soft ambient corner glow for lively delivery-card depth
                drawCircle(
                    color = surfaceColor.copy(alpha = 0.28f),
                    radius = minDim * 0.42f,
                    center = Offset(size.width * 0.16f, size.height * 0.18f),
                )
                drawCircle(
                    color = spec.accentColor.copy(alpha = 0.09f),
                    radius = minDim * 0.48f,
                    center = Offset(size.width * 0.88f, size.height * 0.86f),
                )
                // Inner soft plate disc
                drawCircle(
                    color = surfaceColor.copy(alpha = 0.65f),
                    radius = minDim * if (isHero) 0.30f else 0.32f,
                    center = center,
                )
                drawCircle(
                    color = spec.accentColor.copy(alpha = 0.16f),
                    radius = minDim * if (isHero) 0.38f else 0.40f,
                    center = center,
                    style = Stroke(width = minDim * 0.02f),
                )
            } else {
                drawCircle(
                    color = surfaceColor.copy(alpha = 0.55f),
                    radius = minDim * 0.36f,
                    center = center,
                )
            }
        }
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            tint = spec.accentColor,
            modifier = Modifier.size(
                when {
                    isHero -> 54.dp
                    isCompactCircle -> 26.dp
                    else -> 36.dp
                },
            ),
        )
    }
}
