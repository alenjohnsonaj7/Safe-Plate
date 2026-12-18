package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Crisp white & vibrant royal purple food-delivery palette
val PurplePrimaryLight = Color(0xFF6D28D9)
val PurpleOnPrimaryLight = Color(0xFFFFFFFF)
val PurplePrimaryContainerLight = Color(0xFFEDE9FE)
val PurpleOnPrimaryContainerLight = Color(0xFF2E1065)

val VioletSecondaryLight = Color(0xFF7C3AED)
val VioletOnSecondaryLight = Color(0xFFFFFFFF)
val VioletSecondaryContainerLight = Color(0xFFF5F3FF)
val VioletOnSecondaryContainerLight = Color(0xFF3B0764)

val OrchidTertiaryLight = Color(0xFF9333EA)
val OrchidOnTertiaryLight = Color(0xFFFFFFFF)
val OrchidTertiaryContainerLight = Color(0xFFF3E8FF)
val OrchidOnTertiaryContainerLight = Color(0xFF3B0764)

val ErrorLight = Color(0xFFB42318)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE4E2)
val OnErrorContainerLight = Color(0xFF55160C)

val BackgroundLight = Color(0xFFF7F6FB)
val OnBackgroundLight = Color(0xFF161224)
val SurfaceLight = Color(0xFFFFFFFF)
val OnSurfaceLight = Color(0xFF161224)
val SurfaceVariantLight = Color(0xFFEFECF6)
val OnSurfaceVariantLight = Color(0xFF534B69)
val OutlineLight = Color(0xFF8A80A3)
val OutlineVariantLight = Color(0xFFE6E1F0)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFFAF9FD)
val SurfaceContainerLight = Color(0xFFF3F1F8)
val SurfaceContainerHighLight = Color(0xFFECE9F4)
val SurfaceContainerHighestLight = Color(0xFFE4E0EE)

// Dark palette — deep obsidian-plum with accessible lavender-violet accents
val PurplePrimaryDark = Color(0xFFC4B5FD)
val PurpleOnPrimaryDark = Color(0xFF2E1065)
val PurplePrimaryContainerDark = Color(0xFF4C1D95)
val PurpleOnPrimaryContainerDark = Color(0xFFEDE9FE)

val VioletSecondaryDark = Color(0xFFD8B4FE)
val VioletOnSecondaryDark = Color(0xFF3B0764)
val VioletSecondaryContainerDark = Color(0xFF3B1D6E)
val VioletOnSecondaryContainerDark = Color(0xFFF3E8FF)

val OrchidTertiaryDark = Color(0xFFE9D5FF)
val OrchidOnTertiaryDark = Color(0xFF3B0764)
val OrchidTertiaryContainerDark = Color(0xFF581C87)
val OrchidOnTertiaryContainerDark = Color(0xFFF3E8FF)

val ErrorDark = Color(0xFFFCA5A5)
val OnErrorDark = Color(0xFF55160C)
val ErrorContainerDark = Color(0xFF7A271A)
val OnErrorContainerDark = Color(0xFFFEE4E2)

val BackgroundDark = Color(0xFF0E0B16)
val OnBackgroundDark = Color(0xFFEDEAF6)
val SurfaceDark = Color(0xFF161122)
val OnSurfaceDark = Color(0xFFEDEAF6)
val SurfaceVariantDark = Color(0xFF261F38)
val OnSurfaceVariantDark = Color(0xFFC0B8D4)
val OutlineDark = Color(0xFF8A81A3)
val OutlineVariantDark = Color(0xFF342C4A)
val SurfaceContainerLowestDark = Color(0xFF0A0810)
val SurfaceContainerLowDark = Color(0xFF161122)
val SurfaceContainerDark = Color(0xFF1C162B)
val SurfaceContainerHighDark = Color(0xFF241D36)
val SurfaceContainerHighestDark = Color(0xFF2D2542)

// High-contrast semantic colours for verdicts, dietary marks, brand gradients & dish artwork
@Immutable
data class SafePlateExtendedColors(
    val safeContainer: Color,
    val safeContent: Color,
    val cautionContainer: Color,
    val cautionContent: Color,
    val unsafeContainer: Color,
    val unsafeContent: Color,
    val unverifiedContainer: Color,
    val unverifiedContent: Color,
    val brandGradientStart: Color,
    val brandGradientMid: Color,
    val brandGradientEnd: Color,
    val brandForeground: Color,
    val brandAccent: Color,
    val haloTint: Color,
    val vegColor: Color,
    val nonVegColor: Color,
    val addButtonSurface: Color,
    val addButtonBorder: Color,
    val catBreakfastStart: Color,
    val catBreakfastEnd: Color,
    val catBreakfastAccent: Color,
    val catCurryStart: Color,
    val catCurryEnd: Color,
    val catCurryAccent: Color,
    val catRiceStart: Color,
    val catRiceEnd: Color,
    val catRiceAccent: Color,
    val catSideStart: Color,
    val catSideEnd: Color,
    val catSideAccent: Color,
    val catDessertStart: Color,
    val catDessertEnd: Color,
    val catDessertAccent: Color,
    val catDrinkStart: Color,
    val catDrinkEnd: Color,
    val catDrinkAccent: Color,
)

val LightSafePlateExtendedColors = SafePlateExtendedColors(
    safeContainer = Color(0xFFD8F3E1),
    safeContent = Color(0xFF0E4F29),
    cautionContainer = Color(0xFFFEF0C7),
    cautionContent = Color(0xFF7A4400),
    unsafeContainer = Color(0xFFFEE4E2),
    unsafeContent = Color(0xFF912018),
    unverifiedContainer = Color(0xFFE4E9EE),
    unverifiedContent = Color(0xFF334155),
    brandGradientStart = Color(0xFF7C3AED),
    brandGradientMid = Color(0xFF6D28D9),
    brandGradientEnd = Color(0xFF4C1D95),
    brandForeground = Color(0xFFFFFFFF),
    brandAccent = Color(0xFF6D28D9),
    haloTint = Color(0x227C3AED),
    vegColor = Color(0xFF15803D),
    nonVegColor = Color(0xFFB91C1C),
    addButtonSurface = Color(0xFFFFFFFF),
    addButtonBorder = Color(0xFFD8CCFA),
    catBreakfastStart = Color(0xFFFFF1D6),
    catBreakfastEnd = Color(0xFFFEE2B3),
    catBreakfastAccent = Color(0xFF9A5B00),
    catCurryStart = Color(0xFFFCE7F3),
    catCurryEnd = Color(0xFFFBCFE8),
    catCurryAccent = Color(0xFF9D174D),
    catRiceStart = Color(0xFFEDE9FE),
    catRiceEnd = Color(0xFFDDD6FE),
    catRiceAccent = Color(0xFF5B21B6),
    catSideStart = Color(0xFFE0F2FE),
    catSideEnd = Color(0xFFBAE6FD),
    catSideAccent = Color(0xFF075985),
    catDessertStart = Color(0xFFF3E8FF),
    catDessertEnd = Color(0xFFE9D5FF),
    catDessertAccent = Color(0xFF6B21A8),
    catDrinkStart = Color(0xFFD1FAE5),
    catDrinkEnd = Color(0xFFA7F3D0),
    catDrinkAccent = Color(0xFF065F46),
)

val DarkSafePlateExtendedColors = SafePlateExtendedColors(
    safeContainer = Color(0xFF103F24),
    safeContent = Color(0xFF8BE2AD),
    cautionContainer = Color(0xFF4A2E00),
    cautionContent = Color(0xFFFDD16E),
    unsafeContainer = Color(0xFF5C1915),
    unsafeContent = Color(0xFFFDA4A0),
    unverifiedContainer = Color(0xFF27323F),
    unverifiedContent = Color(0xFFCBD5E1),
    brandGradientStart = Color(0xFF8B5CF6),
    brandGradientMid = Color(0xFF6D28D9),
    brandGradientEnd = Color(0xFF3B0764),
    brandForeground = Color(0xFFFFFFFF),
    brandAccent = Color(0xFFA78BFA),
    haloTint = Color(0x2EC4B5FD),
    vegColor = Color(0xFF4ADE80),
    nonVegColor = Color(0xFFF87171),
    addButtonSurface = Color(0xFF201833),
    addButtonBorder = Color(0xFF7C3AED),
    catBreakfastStart = Color(0xFF3F2B10),
    catBreakfastEnd = Color(0xFF2A1C0A),
    catBreakfastAccent = Color(0xFFFCD38D),
    catCurryStart = Color(0xFF451A30),
    catCurryEnd = Color(0xFF2D101F),
    catCurryAccent = Color(0xFFF9A8D4),
    catRiceStart = Color(0xFF311D59),
    catRiceEnd = Color(0xFF1F123A),
    catRiceAccent = Color(0xFFC4B5FD),
    catSideStart = Color(0xFF12324A),
    catSideEnd = Color(0xFF0B2030),
    catSideAccent = Color(0xFF7DD3FC),
    catDessertStart = Color(0xFF3B1A54),
    catDessertEnd = Color(0xFF251036),
    catDessertAccent = Color(0xFFD8B4FE),
    catDrinkStart = Color(0xFF0E3B2B),
    catDrinkEnd = Color(0xFF08261B),
    catDrinkAccent = Color(0xFF6EE7B7),
)

val LocalSafePlateColors = staticCompositionLocalOf { LightSafePlateExtendedColors }
