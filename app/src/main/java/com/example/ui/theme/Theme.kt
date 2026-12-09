package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val KelamDarkColorScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = ObsidianBg,
    primaryContainer = DeepBronze,
    onPrimaryContainer = SoftAmber,
    secondary = MutedCrimson,
    onSecondary = IvoryText,
    secondaryContainer = DeepCrimson,
    onSecondaryContainer = IvoryText,
    tertiary = SoftAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = MidnightSurface,
    onSurface = IvoryText,
    surfaceVariant = SlateCard,
    onSurfaceVariant = SlateText,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    outline = SubtleBorder,
    outlineVariant = SubtleBorder.copy(alpha = 0.55f),
    error = MutedCrimson,
    onError = IvoryText
)

val KelamShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KelamSuaraTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = KelamDarkColorScheme,
        typography = AppTypography,
        shapes = KelamShapes,
        content = content
    )
}
