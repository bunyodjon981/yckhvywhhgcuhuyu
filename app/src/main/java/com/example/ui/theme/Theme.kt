package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ClaudeLightColorScheme = lightColorScheme(
    primary = ClaudeTerracotta,
    onPrimary = Color.White,
    primaryContainer = ClaudeTerracottaSoftLight,
    onPrimaryContainer = ClaudeTerracottaDeep,
    secondary = AlderSkyLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = ClaudeSuccessLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEFE6),
    onTertiaryContainer = Color(0xFF9A3412),
    background = ClaudeIvory,
    onBackground = ClaudeInk,
    surface = ClaudeIvory,
    onSurface = ClaudeInk,
    surfaceVariant = ClaudeParchment,
    onSurfaceVariant = ClaudeInkSecondary,
    surfaceContainerLowest = ClaudePureWhite,
    surfaceContainerLow = ClaudeParchment,
    surfaceContainer = ClaudeUserBubbleLight,
    surfaceContainerHigh = Color(0xFFDFE8F4),
    surfaceContainerHighest = Color(0xFFD2DEEE),
    outline = ClaudeBorderLight,
    outlineVariant = ClaudeBorderStrongLight,
    error = ClaudeErrorLight,
    onError = Color.White,
    errorContainer = ClaudeErrorBgLight,
    onErrorContainer = ClaudeErrorLight
)

private val ClaudeDarkColorScheme = darkColorScheme(
    primary = ClaudeTerracottaDark,
    onPrimary = Color(0xFF07152E),
    primaryContainer = ClaudeTerracottaSoftDark,
    onPrimaryContainer = Color(0xFFC5DCFF),
    secondary = AlderSkyDark,
    onSecondary = Color(0xFF042233),
    secondaryContainer = Color(0xFF0C3147),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = ClaudeSuccessDark,
    onTertiary = Color(0xFF2B1103),
    tertiaryContainer = Color(0xFF3E1D0C),
    onTertiaryContainer = Color(0xFFFFD4BD),
    background = ClaudeDarkBg,
    onBackground = ClaudeDarkInk,
    surface = ClaudeDarkBg,
    onSurface = ClaudeDarkInk,
    surfaceVariant = ClaudeDarkDrawer,
    onSurfaceVariant = ClaudeDarkInkSecondary,
    surfaceContainerLowest = ClaudeDarkDrawer,
    surfaceContainerLow = ClaudeDarkBg,
    surfaceContainer = ClaudeDarkSurface,
    surfaceContainerHigh = ClaudeDarkElevated,
    surfaceContainerHighest = Color(0xFF243145),
    outline = ClaudeBorderDark,
    outlineVariant = ClaudeBorderStrongDark,
    error = ClaudeErrorDark,
    onError = Color(0xFF2E0D0F),
    errorContainer = ClaudeErrorBgDark,
    onErrorContainer = Color(0xFFFFC1BC)
)

@Immutable
data class ClaudeExtendedColors(
    val drawerBackground: Color,
    val composerBackground: Color,
    val userBubble: Color,
    val inkMuted: Color,
    val terracottaBorder: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val success: Color,
    val sky: Color,
    val orange: Color,
    val blue: Color,
    val isDark: Boolean
)

val LocalClaudeColors = staticCompositionLocalOf {
    ClaudeExtendedColors(
        drawerBackground = ClaudeParchment,
        composerBackground = ClaudePureWhite,
        userBubble = ClaudeUserBubbleLight,
        inkMuted = ClaudeInkMuted,
        terracottaBorder = ClaudeTerracottaBorderLight,
        borderSubtle = ClaudeBorderLight,
        borderStrong = ClaudeBorderStrongLight,
        success = AlderGreenLight,
        sky = AlderSkyLight,
        orange = AlderOrangeLight,
        blue = AlderBlueLight,
        isDark = false
    )
}

val ClaudeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class AppThemeMode(val labelUz: String) {
    SYSTEM("Tizim"),
    LIGHT("Yorug'"),
    DARK("Tungi")
}

@Composable
fun KlaudTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) ClaudeDarkColorScheme else ClaudeLightColorScheme
    val extendedColors = if (darkTheme) {
        ClaudeExtendedColors(
            drawerBackground = ClaudeDarkDrawer,
            composerBackground = ClaudeDarkSurface,
            userBubble = ClaudeUserBubbleDark,
            inkMuted = ClaudeDarkInkMuted,
            terracottaBorder = ClaudeTerracottaBorderDark,
            borderSubtle = ClaudeBorderDark,
            borderStrong = ClaudeBorderStrongDark,
            success = AlderGreenDark,
            sky = AlderSkyDark,
            orange = AlderOrangeDark,
            blue = AlderBlueDark,
            isDark = true
        )
    } else {
        ClaudeExtendedColors(
            drawerBackground = ClaudeParchment,
            composerBackground = ClaudePureWhite,
            userBubble = ClaudeUserBubbleLight,
            inkMuted = ClaudeInkMuted,
            terracottaBorder = ClaudeTerracottaBorderLight,
            borderSubtle = ClaudeBorderLight,
            borderStrong = ClaudeBorderStrongLight,
            success = AlderGreenLight,
            sky = AlderSkyLight,
            orange = AlderOrangeLight,
            blue = AlderBlueLight,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalClaudeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClaudeTypography,
            shapes = ClaudeShapes,
            content = content
        )
    }
}

object KlaudThemeTokens {
    val colors: ClaudeExtendedColors
        @Composable get() = LocalClaudeColors.current
}
