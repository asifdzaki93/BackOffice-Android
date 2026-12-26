package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.ui.theme.tokens.FluentAliasTokens
import com.example.ui.theme.tokens.FluentControlTokens
import com.example.ui.theme.tokens.GlobalTokens

enum class BackdropSurface { MICA, ACRYLIC }

@Immutable
data class FluentExtendedColors(
    val isDark: Boolean,
    val isHighContrast: Boolean,
    val surfaceMode: BackdropSurface,
    val cardBackground: Color,
    val cardBorder: Color,
    val dividerColor: Color,
    val inputBackground: Color,
    val acrylicBarBackground: Color,
    val navPillActiveBg: Color,
    val accentBlue: Color,
    val emeraldText: Color,
    val emeraldBg: Color,
    val emeraldBorder: Color,
    val amberText: Color,
    val amberBg: Color,
    val roseText: Color,
    val roseBg: Color,
    val roseBorder: Color,
    val purpleText: Color,
    val purpleBg: Color,
    val indigoText: Color,
    val indigoBg: Color,
    val commandBarBg: Color,
    val commandBarContent: Color,
    val commandBarChipBg: Color,
    val commandBarSuccessFg: Color,
    val commandBarDangerFg: Color,
    val bevelStroke: Color,
    val toastBg: Color,
    val toastFg: Color,
    val toastBorder: Color,
    val toastSuccessIcon: Color,
    val emeraldOnHero: Color,
    val cameraOverlayBg: Color
) {
    companion object {
        fun from(alias: FluentAliasTokens, surfaceMode: BackdropSurface): FluentExtendedColors {
            return FluentExtendedColors(
                isDark = alias.isDark,
                isHighContrast = alias.isHighContrast,
                surfaceMode = surfaceMode,
                cardBackground = if (alias.isHighContrast) alias.neutralBackground1 else alias.neutralBackground1.copy(alpha = 0.96f),
                cardBorder = alias.neutralStroke1,
                dividerColor = alias.neutralStroke2,
                inputBackground = alias.neutralBackground3,
                acrylicBarBackground = alias.neutralBackgroundAcrylic,
                navPillActiveBg = alias.brandBackground2,
                accentBlue = alias.brandForeground1,
                emeraldText = alias.statusSuccessFg,
                emeraldBg = alias.statusSuccessBg,
                emeraldBorder = alias.statusSuccessBorder,
                amberText = alias.statusWarningFg,
                amberBg = alias.statusWarningBg,
                roseText = alias.statusDangerFg,
                roseBg = alias.statusDangerBg,
                roseBorder = alias.statusDangerBorder,
                purpleText = alias.statusPurpleFg,
                purpleBg = alias.statusPurpleBg,
                indigoText = alias.statusIndigoFg,
                indigoBg = alias.statusIndigoBg,
                commandBarBg = alias.neutralBackgroundInverted,
                commandBarContent = alias.neutralForegroundInverted,
                commandBarChipBg = if (alias.isHighContrast) {
                    if (alias.isDark) Color(0x33000000) else Color(0x33FFFFFF)
                } else {
                    if (alias.isDark) Color(0x1A000000) else Color(0x26FFFFFF)
                },
                commandBarSuccessFg = when {
                    alias.isHighContrast -> alias.neutralForegroundInverted
                    alias.isDark -> FluentEmerald
                    else -> FluentEmeraldOnCommandBar
                },
                commandBarDangerFg = when {
                    alias.isHighContrast -> alias.neutralForegroundInverted
                    alias.isDark -> FluentRoseDark
                    else -> FluentRoseOnCommandBar
                },
                bevelStroke = if (alias.isDark) FluentBevelStrokeDark else FluentBevelStrokeLight,
                toastBg = if (alias.isDark) FluentTextPrimaryDark else FluentToastSurfaceLight,
                toastFg = if (alias.isDark) FluentTextPrimaryLight else Color.White,
                toastBorder = if (alias.isDark) FluentToastBorderDark else FluentToastBorderLight,
                toastSuccessIcon = if (alias.isDark) FluentEmerald else FluentEmeraldToastLight,
                emeraldOnHero = if (alias.isHighContrast) Color.White else FluentEmeraldOnHero,
                cameraOverlayBg = FluentCameraOverlayBg
            )
        }
    }
}

val LocalFluentAliasTokens = staticCompositionLocalOf { FluentAliasTokens.Light }
val LocalFluentControlTokens = staticCompositionLocalOf { FluentControlTokens.from(FluentAliasTokens.Light) }
val LocalFluentColors = staticCompositionLocalOf { FluentExtendedColors.from(FluentAliasTokens.Light, BackdropSurface.MICA) }

val FluentShapes = Shapes(
    small = RoundedCornerShape(GlobalTokens.CornerRadius.Medium),
    medium = RoundedCornerShape(GlobalTokens.CornerRadius.Large),
    large = RoundedCornerShape(GlobalTokens.CornerRadius.XLarge),
    extraLarge = RoundedCornerShape(GlobalTokens.CornerRadius.XXLarge)
)

@Composable
fun BackOfficeTheme(
    darkTheme: Boolean = false,
    highContrast: Boolean = false,
    surfaceMode: BackdropSurface = BackdropSurface.MICA,
    content: @Composable () -> Unit
) {
    val aliasTokens = when {
        darkTheme && highContrast -> FluentAliasTokens.HighContrastDark
        !darkTheme && highContrast -> FluentAliasTokens.HighContrastLight
        darkTheme -> FluentAliasTokens.Dark
        else -> FluentAliasTokens.Light
    }
    val controlTokens = FluentControlTokens.from(aliasTokens)
    val extendedColors = FluentExtendedColors.from(aliasTokens, surfaceMode)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = aliasTokens.brandBackground1,
            onPrimary = aliasTokens.brandForegroundOnBrand,
            primaryContainer = aliasTokens.brandBackground2,
            onPrimaryContainer = aliasTokens.brandForeground1,
            secondary = aliasTokens.brandTeal,
            onSecondary = aliasTokens.neutralForegroundInverted,
            tertiary = aliasTokens.statusPurpleFg,
            background = aliasTokens.neutralBackground2,
            onBackground = aliasTokens.neutralForeground1,
            surface = aliasTokens.neutralBackground1,
            onSurface = aliasTokens.neutralForeground1,
            surfaceVariant = aliasTokens.neutralBackground3,
            onSurfaceVariant = aliasTokens.neutralForeground2,
            outline = aliasTokens.neutralStroke1,
            outlineVariant = aliasTokens.neutralStroke2,
            error = aliasTokens.statusDangerFg,
            onError = aliasTokens.neutralForegroundInverted
        )
    } else {
        lightColorScheme(
            primary = aliasTokens.brandBackground1,
            onPrimary = aliasTokens.brandForegroundOnBrand,
            primaryContainer = aliasTokens.brandBackground2,
            onPrimaryContainer = aliasTokens.brandForeground1,
            secondary = aliasTokens.brandTeal,
            onSecondary = aliasTokens.brandForegroundOnBrand,
            tertiary = aliasTokens.statusPurpleFg,
            background = aliasTokens.neutralBackground2,
            onBackground = aliasTokens.neutralForeground1,
            surface = aliasTokens.neutralBackground1,
            onSurface = aliasTokens.neutralForeground1,
            surfaceVariant = aliasTokens.neutralBackground3,
            onSurfaceVariant = aliasTokens.neutralForeground2,
            outline = aliasTokens.neutralStroke1,
            outlineVariant = aliasTokens.neutralStroke2,
            error = aliasTokens.statusDangerFg,
            onError = aliasTokens.brandForegroundOnBrand
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, darkTheme) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalFluentAliasTokens provides aliasTokens,
        LocalFluentControlTokens provides controlTokens,
        LocalFluentColors provides extendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FluentTypography,
            shapes = FluentShapes,
            content = content
        )
    }
}

object FluentTheme {
    val alias: FluentAliasTokens
        @Composable get() = LocalFluentAliasTokens.current
    val controls: FluentControlTokens
        @Composable get() = LocalFluentControlTokens.current
    val colors: FluentExtendedColors
        @Composable get() = LocalFluentColors.current
}
