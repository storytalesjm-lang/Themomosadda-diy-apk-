package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ChiliTerracotta,
    onPrimary = Color.White,
    primaryContainer = ChiliSoftContainer,
    onPrimaryContainer = ChiliOnContainer,
    secondary = WhatsAppTeal,
    onSecondary = Color.White,
    secondaryContainer = WhatsAppSoft,
    onSecondaryContainer = WhatsAppDark,
    tertiary = SaffronGold,
    onTertiary = Color.White,
    tertiaryContainer = SaffronSoft,
    onTertiaryContainer = SaffronDark,
    background = WarmCream,
    onBackground = DeepEspresso,
    surface = Color.White,
    onSurface = DeepEspresso,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = MutedCocoa,
    outline = CrispDivider
)

private val DarkColorScheme = darkColorScheme(
    primary = ChiliTerracottaLight,
    onPrimary = Color(0xFF5D1700),
    primaryContainer = ChiliTerracottaDark,
    onPrimaryContainer = ChiliSoftContainer,
    secondary = WhatsAppGreen,
    onSecondary = Color(0xFF00382E),
    secondaryContainer = WhatsAppDark,
    onSecondaryContainer = WhatsAppSoft,
    tertiary = SaffronGold,
    onTertiary = Color.Black,
    background = DarkEspressoBg,
    onBackground = WarmIvory,
    surface = DarkRoastSurface,
    onSurface = WarmIvory,
    surfaceVariant = DarkRoastCard,
    onSurfaceVariant = Color(0xFFCBB8AE),
    outline = Color(0xFF4B3A33)
)

private val CafeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun MomosAddaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CafeShapes,
        content = content
    )
}
