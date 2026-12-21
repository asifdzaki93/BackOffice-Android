package com.example.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * TIER 1: GLOBAL TOKENS (microsoft/fluentui-android best practice).
 * Berisi nilai mentah bebas konteks (palet warna, ramp spasi 4dp, corner radius,
 * elevasi, dan skala tipografi). Komponen UI tidak boleh memanggil GlobalTokens langsung;
 * wajib melalui AliasTokens -> ControlTokens.
 */
object GlobalTokens {
    // Palet Netral (Skala Grey Fluent 2)
    object NeutralColors {
        val White = Color(0xFFFFFFFF)
        val Grey98 = Color(0xFFFAFAFA)
        val Grey96 = Color(0xFFF5F5F5)
        val Grey95 = Color(0xFFF3F2F1)
        val Grey94 = Color(0xFFF0F0F0)
        val Grey92 = Color(0xFFEBEAE9)
        val Grey88 = Color(0xFFE0E0E0)
        val Grey84 = Color(0xFFD6D6D6)
        val Grey78 = Color(0xFFC7C7C7)
        val Grey64 = Color(0xFFA3A3A3)
        val Grey44 = Color(0xFF6B7280)
        val Grey24 = Color(0xFF3D3D3D)
        val Grey20 = Color(0xFF323130)
        val Grey18 = Color(0xFF2B2A29)
        val Grey16 = Color(0xFF252423)
        val Grey12 = Color(0xFF1B1A19)
        val Grey10 = Color(0xFF171717)
        val Grey8 = Color(0xFF141414)
        val Black = Color(0xFF000000)

        // Mica Tint Washes
        val MicaLightStart = Color(0xFFEAF3FB)
        val MicaLightEnd = Color(0xFFF6F4F2)
        val MicaDarkStart = Color(0xFF131C26)
        val MicaDarkEnd = Color(0xFF201E1C)

        // High Contrast Accents
        val HcYellow = Color(0xFFFFFF00)
        val HcCyan = Color(0xFF1AEBFF)
        val HcDarkLink = Color(0xFF003A70)
    }

    // Palet Brand & Semantik
    object BrandColors {
        val Blue80 = Color(0xFF005A9E)
        val Blue90 = Color(0xFF106EBE)
        val Blue100 = Color(0xFF0078D4)
        val Blue130 = Color(0xFF38BDF8)
        val Blue140 = Color(0xFFDBEAFE)
        val Blue150 = Color(0xFFEFF6FC)
        val BlueDarkContainer = Color(0xFF1E3A5F)
        val Teal100 = Color(0xFF00B7C3)
        val Teal80 = Color(0xFF0F766E)
    }

    object SemanticColors {
        val EmeraldLight = Color(0xFF059669)
        val EmeraldDark = Color(0xFF34D399)
        val EmeraldBgLight = Color(0xFFECFDF5)
        val EmeraldBgDark = Color(0xFF063729)
        val EmeraldBorderLight = Color(0xFFA7F3D0)
        val EmeraldBorderDark = Color(0xFF065F46)

        val AmberLight = Color(0xFFD97706)
        val AmberDark = Color(0xFFFBBF24)
        val AmberChart = Color(0xFFF59E0B)
        val AmberBgLight = Color(0xFFFFFBEB)
        val AmberBgDark = Color(0xFF3B2608)

        val RoseLight = Color(0xFFE11D48)
        val RoseDark = Color(0xFFFB7185)
        val RoseBgLight = Color(0xFFFFF1F2)
        val RoseBgDark = Color(0xFF3F121D)
        val RoseBorderLight = Color(0xFFFECDD3)
        val RoseBorderDark = Color(0xFF881337)

        val PurpleLight = Color(0xFF8764B8)
        val PurpleDark = Color(0xFFC4B5FD)
        val PurpleBgLight = Color(0xFFF5F3FF)
        val PurpleBgDark = Color(0xFF2E1E4A)

        val IndigoLight = Color(0xFF4F46E5)
        val IndigoDark = Color(0xFF818CF8)
        val IndigoBgLight = Color(0xFFEEF2FF)
        val IndigoBgDark = Color(0xFF1E1B4B)
    }

    /**
     * Ramp Spasi 4dp resmi Fluent 2 Android (dengan pengecualian optik 2, 6, 10 dp).
     */
    object Spacing {
        val None: Dp = 0.dp
        val XXSmall: Dp = 2.dp
        val XSmall: Dp = 4.dp
        val Small: Dp = 6.dp
        val Medium: Dp = 8.dp
        val MediumLarge: Dp = 10.dp
        val Large: Dp = 12.dp
        val XLarge: Dp = 16.dp
        val XXLarge: Dp = 20.dp
        val XXXLarge: Dp = 24.dp
        val XXXXLarge: Dp = 32.dp
        val MinTouchTarget: Dp = 48.dp
    }

    object CornerRadius {
        val None: Dp = 0.dp
        val Small: Dp = 4.dp
        val Medium: Dp = 6.dp
        val Large: Dp = 8.dp
        val XLarge: Dp = 12.dp
        val XXLarge: Dp = 16.dp
        val Circle: Dp = 999.dp
    }

    object Elevation {
        val Shadow02: Dp = 0.5.dp
        val Shadow04: Dp = 1.5.dp
        val Shadow08: Dp = 4.dp
        val Shadow16: Dp = 8.dp
        val Shadow28: Dp = 12.dp
    }

    object StrokeWidth {
        val Thin: Dp = 1.dp
        val Thick: Dp = 1.5.dp
        val Thicker: Dp = 2.dp
    }

    @Immutable
    data class FontInfo(
        val fontSize: TextUnit,
        val lineHeight: TextUnit,
        val fontWeight: FontWeight,
        val letterSpacing: TextUnit = 0.sp
    )

    object Typography {
        val Display = FontInfo(26.sp, 32.sp, FontWeight.Bold, (-0.4).sp)
        val Title1 = FontInfo(22.sp, 28.sp, FontWeight.Bold, (-0.3).sp)
        val Title2 = FontInfo(18.sp, 24.sp, FontWeight.SemiBold, (-0.2).sp)
        val Title3 = FontInfo(16.sp, 22.sp, FontWeight.SemiBold, (-0.15).sp)
        val Body1Strong = FontInfo(14.sp, 20.sp, FontWeight.SemiBold)
        val Body1 = FontInfo(14.sp, 20.sp, FontWeight.Normal)
        val Body2Strong = FontInfo(13.sp, 18.sp, FontWeight.SemiBold)
        val Body2 = FontInfo(13.sp, 18.sp, FontWeight.Normal)
        val Caption1Strong = FontInfo(11.5.sp, 16.sp, FontWeight.SemiBold)
        val Caption1 = FontInfo(11.5.sp, 16.sp, FontWeight.Normal)
        val Caption2 = FontInfo(10.sp, 14.sp, FontWeight.Medium, 0.2.sp)
    }
}
