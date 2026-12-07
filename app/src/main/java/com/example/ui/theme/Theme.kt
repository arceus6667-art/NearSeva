package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NearSevaLightColorScheme = lightColorScheme(
    primary = MintPrimary,
    onPrimary = PureWhite,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = SevaOrange,
    onSecondary = PureWhite,
    secondaryContainer = SevaOrangeContainer,
    onSecondaryContainer = OnSevaOrangeContainer,
    tertiary = MintDark,
    onTertiary = PureWhite,
    background = SoftCanvas,
    onBackground = InkPrimary,
    surface = CardSurface,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    outline = BorderHairline,
    error = StatusDanger,
    onError = PureWhite,
)

private val NearSevaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun NearSevaTheme(
    languageCode: String = "en",
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NearSevaLightColorScheme,
        typography = nearSevaTypography(languageCode),
        shapes = NearSevaShapes,
        content = content,
    )
}
