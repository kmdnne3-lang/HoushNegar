package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = LuminousTeal,
    onPrimary = OnLuminousTeal,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = AmberGold,
    onSecondary = OnAmberGold,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = ElectricCyan,
    onTertiary = OnElectricCyan,
    tertiaryContainer = CyanContainerDark,
    onTertiaryContainer = OnCyanContainerDark,
    background = SapphireAbyss,
    onBackground = TextPrimaryDark,
    surface = SapphireSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SapphireCard,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = SapphireAbyss,
    surfaceContainerLow = SapphireSurface,
    surfaceContainer = SapphireCard,
    surfaceContainerHigh = SapphireCardElevated,
    outline = SapphireOutline,
    outlineVariant = SapphireOutline.copy(alpha = 0.5f),
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = OnDeepTeal,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = WarmAmber,
    onSecondary = OnWarmAmber,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = OnGoldContainerLight,
    tertiary = OceanBlue,
    onTertiary = OnOceanBlue,
    tertiaryContainer = CyanContainerLight,
    onTertiaryContainer = OnCyanContainerLight,
    background = PearlBackground,
    onBackground = TextPrimaryLight,
    surface = PearlSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PearlCard,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PearlSurface,
    surfaceContainerLow = PearlBackground,
    surfaceContainer = PearlCard,
    surfaceContainerHigh = PearlCardElevated,
    outline = PearlOutline,
    outlineVariant = PearlOutline.copy(alpha = 0.6f),
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

@Composable
fun HoushNegarTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
