package com.raj.pdfflashcards.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.raj.pdfflashcards.domain.model.ColorThemePreset
import com.raj.pdfflashcards.domain.model.ThemeMode

@Composable
fun RajPdfFlashcardsTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorPreset: ColorThemePreset = ColorThemePreset.VIBRANT_PURPLE,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val (primary, secondary, tertiary) = when (colorPreset) {
        ColorThemePreset.VIBRANT_PURPLE -> Triple(BrandColors.Purple, BrandColors.Blue, BrandColors.Pink)
        ColorThemePreset.OCEAN_BLUE -> Triple(BrandColors.Blue, BrandColors.Cyan, BrandColors.Purple)
        ColorThemePreset.EMERALD_MINT -> Triple(BrandColors.Green, BrandColors.Cyan, BrandColors.Blue)
        ColorThemePreset.SUNSET_CORAL -> Triple(BrandColors.Orange, BrandColors.Pink, BrandColors.Yellow)
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.22f),
            tertiary = tertiary,
            onTertiary = Color.White,
            background = BrandColors.DarkBackground,
            onBackground = BrandColors.TextOnDark,
            surface = BrandColors.DarkSurface,
            onSurface = BrandColors.TextOnDark,
            surfaceVariant = BrandColors.DarkSurfaceVariant,
            onSurfaceVariant = BrandColors.TextMutedDark,
            error = BrandColors.Red
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = BrandColors.TextOnLight,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondary.copy(alpha = 0.14f),
            tertiary = tertiary,
            onTertiary = Color.White,
            background = BrandColors.LightBackground,
            onBackground = BrandColors.TextOnLight,
            surface = BrandColors.LightSurface,
            onSurface = BrandColors.TextOnLight,
            surfaceVariant = BrandColors.LightSurfaceVariant,
            onSurfaceVariant = BrandColors.TextMutedLight,
            error = BrandColors.Red
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildScaledTypography(fontScale),
        content = content
    )
}
