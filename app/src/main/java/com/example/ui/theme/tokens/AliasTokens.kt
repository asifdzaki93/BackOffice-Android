package com.example.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * TIER 2: ALIAS TOKENS (microsoft/fluentui-android best practice).
 * Memetakan GlobalTokens menjadi makna semantik untuk 4 konteks tema:
 * Light, Dark, High Contrast Light, dan High Contrast Dark.
 */
@Immutable
data class FluentAliasTokens(
    val isDark: Boolean,
    val isHighContrast: Boolean,

    // Neutral Backgrounds
    val neutralBackground1: Color,
    val neutralBackground2: Color,
    val neutralBackground3: Color,
    val neutralBackgroundAcrylic: Color,
    val neutralBackgroundMicaStart: Color,
    val neutralBackgroundMicaMid: Color,
    val neutralBackgroundMicaEnd: Color,
    val neutralBackgroundInverted: Color,

    // Neutral Foregrounds
    val neutralForeground1: Color,
    val neutralForeground2: Color,
    val neutralForegroundInverted: Color,

    // Neutral Strokes
    val neutralStroke1: Color,
    val neutralStroke2: Color,
    val strokeWidthDefault: Dp,
    val strokeWidthStrong: Dp,

    // Brand Tokens
    val brandBackground1: Color,
    val brandBackground1Pressed: Color,
    val brandBackground2: Color,
    val brandForeground1: Color,
    val brandForegroundOnBrand: Color,
    val brandStroke1: Color,
    val brandTeal: Color,

    // Status Semantic Tokens
    val statusSuccessFg: Color,
    val statusSuccessBg: Color,
    val statusSuccessBorder: Color,
    val statusWarningFg: Color,
    val statusWarningBg: Color,
    val statusDangerFg: Color,
    val statusDangerBg: Color,
    val statusDangerBorder: Color,
    val statusPurpleFg: Color,
    val statusPurpleBg: Color,
    val statusIndigoFg: Color,
    val statusIndigoBg: Color
) {
    companion object {
        val Light = FluentAliasTokens(
            isDark = false,
            isHighContrast = false,
            neutralBackground1 = GlobalTokens.NeutralColors.White,
            neutralBackground2 = GlobalTokens.NeutralColors.Grey95,
            neutralBackground3 = GlobalTokens.NeutralColors.Grey96,
            neutralBackgroundAcrylic = GlobalTokens.NeutralColors.White.copy(alpha = 0.86f),
            neutralBackgroundMicaStart = GlobalTokens.NeutralColors.MicaLightStart,
            neutralBackgroundMicaMid = GlobalTokens.NeutralColors.Grey95,
            neutralBackgroundMicaEnd = GlobalTokens.NeutralColors.MicaLightEnd,
            neutralBackgroundInverted = GlobalTokens.NeutralColors.Grey10,
            neutralForeground1 = GlobalTokens.NeutralColors.Grey10,
            neutralForeground2 = GlobalTokens.NeutralColors.Grey44,
            neutralForegroundInverted = GlobalTokens.NeutralColors.White,
            neutralStroke1 = GlobalTokens.NeutralColors.Black.copy(alpha = 0.10f),
            neutralStroke2 = GlobalTokens.NeutralColors.Black.copy(alpha = 0.06f),
            strokeWidthDefault = GlobalTokens.StrokeWidth.Thin,
            strokeWidthStrong = GlobalTokens.StrokeWidth.Thick,
            brandBackground1 = GlobalTokens.BrandColors.Blue100,
            brandBackground1Pressed = GlobalTokens.BrandColors.Blue80,
            brandBackground2 = GlobalTokens.BrandColors.Blue140,
            brandForeground1 = GlobalTokens.BrandColors.Blue100,
            brandForegroundOnBrand = GlobalTokens.NeutralColors.White,
            brandStroke1 = GlobalTokens.BrandColors.Blue80,
            brandTeal = GlobalTokens.BrandColors.Teal100,
            statusSuccessFg = GlobalTokens.SemanticColors.EmeraldLight,
            statusSuccessBg = GlobalTokens.SemanticColors.EmeraldBgLight,
            statusSuccessBorder = GlobalTokens.SemanticColors.EmeraldBorderLight,
            statusWarningFg = GlobalTokens.SemanticColors.AmberLight,
            statusWarningBg = GlobalTokens.SemanticColors.AmberBgLight,
            statusDangerFg = GlobalTokens.SemanticColors.RoseLight,
            statusDangerBg = GlobalTokens.SemanticColors.RoseBgLight,
            statusDangerBorder = GlobalTokens.SemanticColors.RoseBorderLight,
            statusPurpleFg = GlobalTokens.SemanticColors.PurpleLight,
            statusPurpleBg = GlobalTokens.SemanticColors.PurpleBgLight,
            statusIndigoFg = GlobalTokens.SemanticColors.IndigoLight,
            statusIndigoBg = GlobalTokens.SemanticColors.IndigoBgLight
        )

        val Dark = FluentAliasTokens(
            isDark = true,
            isHighContrast = false,
            neutralBackground1 = GlobalTokens.NeutralColors.Grey18,
            neutralBackground2 = GlobalTokens.NeutralColors.Grey12,
            neutralBackground3 = GlobalTokens.NeutralColors.Grey20,
            neutralBackgroundAcrylic = GlobalTokens.NeutralColors.Grey16.copy(alpha = 0.88f),
            neutralBackgroundMicaStart = GlobalTokens.NeutralColors.MicaDarkStart,
            neutralBackgroundMicaMid = GlobalTokens.NeutralColors.Grey12,
            neutralBackgroundMicaEnd = GlobalTokens.NeutralColors.MicaDarkEnd,
            neutralBackgroundInverted = GlobalTokens.NeutralColors.Grey96,
            neutralForeground1 = GlobalTokens.NeutralColors.Grey95,
            neutralForeground2 = GlobalTokens.NeutralColors.Grey64,
            neutralForegroundInverted = GlobalTokens.NeutralColors.Grey10,
            neutralStroke1 = GlobalTokens.NeutralColors.White.copy(alpha = 0.14f),
            neutralStroke2 = GlobalTokens.NeutralColors.White.copy(alpha = 0.08f),
            strokeWidthDefault = GlobalTokens.StrokeWidth.Thin,
            strokeWidthStrong = GlobalTokens.StrokeWidth.Thick,
            brandBackground1 = GlobalTokens.BrandColors.Blue100,
            brandBackground1Pressed = GlobalTokens.BrandColors.Blue90,
            brandBackground2 = GlobalTokens.BrandColors.BlueDarkContainer,
            brandForeground1 = GlobalTokens.BrandColors.Blue130,
            brandForegroundOnBrand = GlobalTokens.NeutralColors.White,
            brandStroke1 = GlobalTokens.BrandColors.Blue130,
            brandTeal = GlobalTokens.BrandColors.Teal100,
            statusSuccessFg = GlobalTokens.SemanticColors.EmeraldDark,
            statusSuccessBg = GlobalTokens.SemanticColors.EmeraldBgDark,
            statusSuccessBorder = GlobalTokens.SemanticColors.EmeraldBorderDark,
            statusWarningFg = GlobalTokens.SemanticColors.AmberDark,
            statusWarningBg = GlobalTokens.SemanticColors.AmberBgDark,
            statusDangerFg = GlobalTokens.SemanticColors.RoseDark,
            statusDangerBg = GlobalTokens.SemanticColors.RoseBgDark,
            statusDangerBorder = GlobalTokens.SemanticColors.RoseBorderDark,
            statusPurpleFg = GlobalTokens.SemanticColors.PurpleDark,
            statusPurpleBg = GlobalTokens.SemanticColors.PurpleBgDark,
            statusIndigoFg = GlobalTokens.SemanticColors.IndigoDark,
            statusIndigoBg = GlobalTokens.SemanticColors.IndigoBgDark
        )

        /**
         * High Contrast Light: Kontras maksimum (hitam pekat di atas putih murni),
         * border tegas 1.5–2dp, tanpa efek transparansi pudar.
         */
        val HighContrastLight = FluentAliasTokens(
            isDark = false,
            isHighContrast = true,
            neutralBackground1 = GlobalTokens.NeutralColors.White,
            neutralBackground2 = GlobalTokens.NeutralColors.White,
            neutralBackground3 = GlobalTokens.NeutralColors.Grey96,
            neutralBackgroundAcrylic = GlobalTokens.NeutralColors.White,
            neutralBackgroundMicaStart = GlobalTokens.NeutralColors.White,
            neutralBackgroundMicaMid = GlobalTokens.NeutralColors.White,
            neutralBackgroundMicaEnd = GlobalTokens.NeutralColors.White,
            neutralBackgroundInverted = GlobalTokens.NeutralColors.Black,
            neutralForeground1 = GlobalTokens.NeutralColors.Black,
            neutralForeground2 = GlobalTokens.NeutralColors.Grey24,
            neutralForegroundInverted = GlobalTokens.NeutralColors.White,
            neutralStroke1 = GlobalTokens.NeutralColors.Black,
            neutralStroke2 = GlobalTokens.NeutralColors.Black.copy(alpha = 0.7f),
            strokeWidthDefault = GlobalTokens.StrokeWidth.Thick,
            strokeWidthStrong = GlobalTokens.StrokeWidth.Thicker,
            brandBackground1 = GlobalTokens.NeutralColors.HcDarkLink,
            brandBackground1Pressed = GlobalTokens.NeutralColors.Black,
            brandBackground2 = GlobalTokens.BrandColors.Blue140,
            brandForeground1 = GlobalTokens.NeutralColors.HcDarkLink,
            brandForegroundOnBrand = GlobalTokens.NeutralColors.White,
            brandStroke1 = GlobalTokens.NeutralColors.Black,
            brandTeal = GlobalTokens.BrandColors.Teal80,
            statusSuccessFg = Color(0xFF004D30),
            statusSuccessBg = GlobalTokens.NeutralColors.White,
            statusSuccessBorder = Color(0xFF004D30),
            statusWarningFg = Color(0xFF7A3E00),
            statusWarningBg = GlobalTokens.NeutralColors.White,
            statusDangerFg = Color(0xFF8B0000),
            statusDangerBg = GlobalTokens.NeutralColors.White,
            statusDangerBorder = Color(0xFF8B0000),
            statusPurpleFg = Color(0xFF4B2882),
            statusPurpleBg = GlobalTokens.NeutralColors.White,
            statusIndigoFg = Color(0xFF28208C),
            statusIndigoBg = GlobalTokens.NeutralColors.White
        )

        /**
         * High Contrast Dark: Kontras maksimum (putih murni & kuning/cyan aksen di atas hitam pekat),
         * border putih tegas 1.5–2dp untuk keterbacaan optimal.
         */
        val HighContrastDark = FluentAliasTokens(
            isDark = true,
            isHighContrast = true,
            neutralBackground1 = GlobalTokens.NeutralColors.Black,
            neutralBackground2 = GlobalTokens.NeutralColors.Black,
            neutralBackground3 = GlobalTokens.NeutralColors.Grey8,
            neutralBackgroundAcrylic = GlobalTokens.NeutralColors.Black,
            neutralBackgroundMicaStart = GlobalTokens.NeutralColors.Black,
            neutralBackgroundMicaMid = GlobalTokens.NeutralColors.Black,
            neutralBackgroundMicaEnd = GlobalTokens.NeutralColors.Black,
            neutralBackgroundInverted = GlobalTokens.NeutralColors.White,
            neutralForeground1 = GlobalTokens.NeutralColors.White,
            neutralForeground2 = GlobalTokens.NeutralColors.Grey88,
            neutralForegroundInverted = GlobalTokens.NeutralColors.Black,
            neutralStroke1 = GlobalTokens.NeutralColors.White,
            neutralStroke2 = GlobalTokens.NeutralColors.White.copy(alpha = 0.72f),
            strokeWidthDefault = GlobalTokens.StrokeWidth.Thick,
            strokeWidthStrong = GlobalTokens.StrokeWidth.Thicker,
            brandBackground1 = GlobalTokens.NeutralColors.HcYellow,
            brandBackground1Pressed = GlobalTokens.NeutralColors.HcCyan,
            brandBackground2 = GlobalTokens.NeutralColors.Grey24,
            brandForeground1 = GlobalTokens.NeutralColors.HcYellow,
            brandForegroundOnBrand = GlobalTokens.NeutralColors.Black,
            brandStroke1 = GlobalTokens.NeutralColors.HcYellow,
            brandTeal = GlobalTokens.NeutralColors.HcCyan,
            statusSuccessFg = Color(0xFF5CF2B0),
            statusSuccessBg = GlobalTokens.NeutralColors.Black,
            statusSuccessBorder = Color(0xFF5CF2B0),
            statusWarningFg = GlobalTokens.NeutralColors.HcYellow,
            statusWarningBg = GlobalTokens.NeutralColors.Black,
            statusDangerFg = Color(0xFFFF8096),
            statusDangerBg = GlobalTokens.NeutralColors.Black,
            statusDangerBorder = Color(0xFFFF8096),
            statusPurpleFg = Color(0xFFE0C3FC),
            statusPurpleBg = GlobalTokens.NeutralColors.Black,
            statusIndigoFg = GlobalTokens.NeutralColors.HcCyan,
            statusIndigoBg = GlobalTokens.NeutralColors.Black
        )
    }
}
