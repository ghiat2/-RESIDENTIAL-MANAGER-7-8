package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class AccentPreset(val key: String) {
    BLUE("blue"),
    NAVY("navy"),
    RED("red")
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun ResidentialManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentPreset: AccentPreset = AccentPreset.BLUE,
    content: @Composable () -> Unit
) {
    val primaryColor = when (accentPreset) {
        AccentPreset.BLUE -> PrimaryBlue
        AccentPreset.NAVY -> NavyDark
        AccentPreset.RED -> CrimsonRed
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = if (accentPreset == AccentPreset.NAVY) PrimaryBlue else primaryColor,
            onPrimary = PureWhite,
            secondary = CrimsonRed,
            onSecondary = PureWhite,
            tertiary = NavyDark,
            onTertiary = PureWhite,
            background = DarkBackground,
            onBackground = PureWhite,
            surface = DarkSurface,
            onSurface = PureWhite,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = MutedTextDark,
            outline = DarkOutline,
            error = CrimsonRed,
            onError = PureWhite
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = PureWhite,
            secondary = CrimsonRed,
            onSecondary = PureWhite,
            tertiary = NavyDark,
            onTertiary = PureWhite,
            background = LightBackground,
            onBackground = NavyDark,
            surface = LightSurface,
            onSurface = NavyDark,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = MutedTextLight,
            outline = LightOutline,
            error = CrimsonRed,
            onError = PureWhite
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
