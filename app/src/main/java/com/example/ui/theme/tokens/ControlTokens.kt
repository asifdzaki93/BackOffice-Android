package com.example.ui.theme.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * TIER 3: CONTROL TOKENS (microsoft/fluentui-android best practice).
 * Setiap kontrol UI membaca token dari kelas ini saja agar konsisten
 * di Light, Dark, High Contrast Light, dan High Contrast Dark.
 */
@Immutable
data class FluentControlTokens(
    val button: ButtonTokens,
    val card: CardTokens,
    val pill: PillTokens,
    val listItem: ListItemTokens,
    val textBox: TextBoxTokens,
    val toggleSwitch: SwitchTokens,
    val snackbar: SnackbarTokens,
    val shimmer: ShimmerTokens
) {
    @Immutable
    data class ButtonTokens(
        val cornerRadius: Dp,
        val height: Dp,
        val primaryBg: Color,
        val primaryFg: Color,
        val primaryBorder: Color,
        val primaryBevel: Color,
        val secondaryBg: Color,
        val secondaryFg: Color,
        val secondaryBorder: Color,
        val borderWidth: Dp
    )

    @Immutable
    data class CardTokens(
        val cornerRadius: Dp,
        val background: Color,
        val border: Color,
        val borderWidth: Dp,
        val elevation: Dp
    )

    @Immutable
    data class PillTokens(
        val cornerRadius: Dp,
        val chipHeight: Dp,
        val selectedBg: Color,
        val selectedFg: Color,
        val selectedBorder: Color,
        val unselectedBg: Color,
        val unselectedFg: Color,
        val unselectedBorder: Color,
        val borderWidth: Dp
    )

    @Immutable
    data class ListItemTokens(
        val background: Color,
        val primaryText: Color,
        val secondaryText: Color,
        val divider: Color,
        val minHeight: Dp
    )

    @Immutable
    data class TextBoxTokens(
        val cornerRadius: Dp,
        val height: Dp,
        val background: Color,
        val focusedBackground: Color,
        val border: Color,
        val focusIndicator: Color,
        val unfocusedIndicator: Color,
        val borderWidth: Dp
    )

    @Immutable
    data class SwitchTokens(
        val checkedTrack: Color,
        val checkedThumb: Color,
        val uncheckedBorder: Color,
        val uncheckedThumb: Color
    )

    @Immutable
    data class SnackbarTokens(
        val cornerRadius: Dp,
        val background: Color,
        val foreground: Color,
        val actionColor: Color,
        val border: Color,
        val borderWidth: Dp
    )

    @Immutable
    data class ShimmerTokens(
        val baseColor: Color,
        val highlightColor: Color,
        val cornerRadius: Dp
    )

    companion object {
        fun from(alias: FluentAliasTokens): FluentControlTokens {
            return FluentControlTokens(
                button = ButtonTokens(
                    cornerRadius = GlobalTokens.CornerRadius.Large,
                    height = GlobalTokens.Spacing.MinTouchTarget,
                    primaryBg = alias.brandBackground1,
                    primaryFg = alias.brandForegroundOnBrand,
                    primaryBorder = if (alias.isHighContrast) alias.neutralStroke1 else Color.White.copy(alpha = 0.14f),
                    primaryBevel = if (alias.isHighContrast) Color.Transparent else Color.Black.copy(alpha = 0.28f),
                    secondaryBg = alias.neutralBackground1,
                    secondaryFg = alias.neutralForeground1,
                    secondaryBorder = alias.neutralStroke1,
                    borderWidth = alias.strokeWidthDefault
                ),
                card = CardTokens(
                    cornerRadius = GlobalTokens.CornerRadius.XLarge,
                    background = if (alias.isHighContrast) alias.neutralBackground1 else alias.neutralBackground1.copy(alpha = 0.96f),
                    border = alias.neutralStroke1,
                    borderWidth = alias.strokeWidthDefault,
                    elevation = if (alias.isHighContrast || alias.isDark) GlobalTokens.Elevation.Shadow02 else GlobalTokens.Elevation.Shadow04
                ),
                pill = PillTokens(
                    cornerRadius = GlobalTokens.CornerRadius.Circle,
                    chipHeight = 36.dp,
                    selectedBg = alias.brandBackground1,
                    selectedFg = alias.brandForegroundOnBrand,
                    selectedBorder = alias.brandStroke1,
                    unselectedBg = alias.neutralBackground1,
                    unselectedFg = alias.neutralForeground1,
                    unselectedBorder = alias.neutralStroke1,
                    borderWidth = alias.strokeWidthDefault
                ),
                listItem = ListItemTokens(
                    background = alias.neutralBackground1,
                    primaryText = alias.neutralForeground1,
                    secondaryText = alias.neutralForeground2,
                    divider = alias.neutralStroke2,
                    minHeight = 56.dp
                ),
                textBox = TextBoxTokens(
                    cornerRadius = GlobalTokens.CornerRadius.Large,
                    height = GlobalTokens.Spacing.MinTouchTarget,
                    background = alias.neutralBackground3,
                    focusedBackground = alias.neutralBackground1,
                    border = alias.neutralStroke1,
                    focusIndicator = alias.brandStroke1,
                    unfocusedIndicator = if (alias.isHighContrast) alias.neutralStroke1 else alias.neutralForeground2.copy(alpha = 0.45f),
                    borderWidth = alias.strokeWidthDefault
                ),
                toggleSwitch = SwitchTokens(
                    checkedTrack = alias.brandBackground1,
                    checkedThumb = alias.brandForegroundOnBrand,
                    uncheckedBorder = if (alias.isHighContrast) alias.neutralStroke1 else alias.neutralForeground2,
                    uncheckedThumb = if (alias.isHighContrast) alias.neutralForeground1 else alias.neutralForeground2
                ),
                snackbar = SnackbarTokens(
                    cornerRadius = GlobalTokens.CornerRadius.XLarge,
                    background = alias.neutralBackgroundInverted,
                    foreground = alias.neutralForegroundInverted,
                    actionColor = if (alias.isHighContrast) {
                        if (alias.isDark) Color(0xFF003A70) else Color(0xFFFFFF00)
                    } else {
                        GlobalTokens.BrandColors.Blue130
                    },
                    border = alias.neutralStroke1,
                    borderWidth = if (alias.isHighContrast) alias.strokeWidthStrong else GlobalTokens.StrokeWidth.Thin
                ),
                shimmer = ShimmerTokens(
                    baseColor = if (alias.isDark) Color(0xFF333231) else Color(0xFFE5E7EB),
                    highlightColor = if (alias.isDark) Color(0xFF4B4A49) else Color(0xFFF9FAFB),
                    cornerRadius = GlobalTokens.CornerRadius.Large
                )
            )
        }
    }
}
