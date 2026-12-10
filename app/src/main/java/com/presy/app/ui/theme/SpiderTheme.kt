package com.presy.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presy.app.data.ThemeMode
import com.presy.app.data.VisualStyle

object PresyPalette {
    val Coral = Color(0xFFE62429)        // Iconic Spider-Red
    val CoralBright = Color(0xFFFF2E38)  // Luminous Spider-Red (Dark Suit)
    val ElectricCyan = Color(0xFF1D4ED8) // Iconic Spider-Blue
    val SpiderBlueBright = Color(0xFF2563EB)
    val SpiderYellow = Color(0xFFFACC15) // Comic Gold
    val DeepNavy = Color(0xFF0F172A)
    val CreamCanvas = Color(0xFFFBF7F0)  // Warm Comic Paper
    val LightCard = Color(0xFFFFFFFF)
    val InkBlack = Color(0xFF111319)
    val MutedLight = Color(0xFF5A6272)
    val DarkCanvas = Color(0xFF070911)   // Spider-Noir / Miles Suit Canvas
    val DarkCard = Color(0xFF121728)     // Dark Navy Comic Panel
    val DarkElevated = Color(0xFF1B2238)
    val DarkMuted = Color(0xFFA6B0C4)
    val MintGreen = Color(0xFF10B981)
}

@Immutable
data class PresyThemeTokens(
    val isDark: Boolean,
    val isBoldComic: Boolean,
    val canvas: Color,
    val card: Color,
    val elevatedCard: Color,
    val ink: Color,
    val borderColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val coral: Color,
    val cyan: Color,
    val yellow: Color,
    val mint: Color,
    val borderWidth: Dp,
    val shadowOffset: Dp,
    val cardRadius: Dp
)

val LocalPresyTokens = staticCompositionLocalOf {
    PresyThemeTokens(
        isDark = false,
        isBoldComic = true,
        canvas = PresyPalette.CreamCanvas,
        card = PresyPalette.LightCard,
        elevatedCard = Color(0xFFF2ECE0),
        ink = PresyPalette.InkBlack,
        borderColor = PresyPalette.InkBlack,
        textPrimary = PresyPalette.InkBlack,
        textSecondary = PresyPalette.MutedLight,
        coral = PresyPalette.Coral,
        cyan = PresyPalette.SpiderBlueBright,
        yellow = PresyPalette.SpiderYellow,
        mint = PresyPalette.MintGreen,
        borderWidth = 2.dp,
        shadowOffset = 4.dp,
        cardRadius = 16.dp
    )
}

private val PresyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun PresyTheme(
    themeMode: ThemeMode,
    visualStyle: VisualStyle,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val isBold = visualStyle == VisualStyle.BOLD_COMIC

    val tokens = if (isDark) {
        PresyThemeTokens(
            isDark = true,
            isBoldComic = isBold,
            canvas = PresyPalette.DarkCanvas,
            card = PresyPalette.DarkCard,
            elevatedCard = PresyPalette.DarkElevated,
            ink = Color(0xFF030408),
            borderColor = if (isBold) Color(0xFF3E4C73) else Color(0xFF262D42),
            textPrimary = Color(0xFFF6F8FC),
            textSecondary = PresyPalette.DarkMuted,
            coral = PresyPalette.CoralBright,
            cyan = Color(0xFF3B82F6),
            yellow = PresyPalette.SpiderYellow,
            mint = Color(0xFF22C55E),
            borderWidth = if (isBold) 2.dp else 1.dp,
            shadowOffset = if (isBold) 4.dp else 0.dp,
            cardRadius = if (isBold) 16.dp else 22.dp
        )
    } else {
        PresyThemeTokens(
            isDark = false,
            isBoldComic = isBold,
            canvas = PresyPalette.CreamCanvas,
            card = PresyPalette.LightCard,
            elevatedCard = Color(0xFFF2ECE0),
            ink = PresyPalette.InkBlack,
            borderColor = if (isBold) PresyPalette.InkBlack else Color(0xFFD9D1C3),
            textPrimary = PresyPalette.InkBlack,
            textSecondary = PresyPalette.MutedLight,
            coral = PresyPalette.Coral,
            cyan = PresyPalette.SpiderBlueBright,
            yellow = PresyPalette.SpiderYellow,
            mint = PresyPalette.MintGreen,
            borderWidth = if (isBold) 2.dp else 1.dp,
            shadowOffset = if (isBold) 4.dp else 0.dp,
            cardRadius = if (isBold) 16.dp else 22.dp
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = tokens.coral,
            onPrimary = Color.White,
            secondary = tokens.cyan,
            onSecondary = Color.White,
            tertiary = tokens.yellow,
            background = tokens.canvas,
            onBackground = tokens.textPrimary,
            surface = tokens.card,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.elevatedCard,
            onSurfaceVariant = tokens.textSecondary
        )
    } else {
        lightColorScheme(
            primary = tokens.coral,
            onPrimary = Color.White,
            secondary = tokens.cyan,
            onSecondary = Color.White,
            tertiary = tokens.yellow,
            background = tokens.canvas,
            onBackground = tokens.textPrimary,
            surface = tokens.card,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.elevatedCard,
            onSurfaceVariant = tokens.textSecondary
        )
    }

    CompositionLocalProvider(LocalPresyTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PresyTypography,
            content = content
        )
    }
}
