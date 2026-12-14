package org.quietinterval

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val ThemeInterface @Composable get() = LocalThemeComponents.current.interfaceStyle ?: InterfaceStyle.Default

private fun ThemeFont.asFamily() = when (this) {
    ThemeFont.System -> FontFamily.Default
    ThemeFont.Sans -> FontFamily.SansSerif
    ThemeFont.Serif -> FontFamily.Serif
    ThemeFont.Mono -> FontFamily.Monospace
}

internal fun TextStyle.withTheme(override: TypeStyle?, maxSize: Int = 40): TextStyle {
    if (override == null) return this
    return copy(
        fontFamily = override.font?.asFamily() ?: fontFamily,
        fontSize = override.size?.coerceAtMost(maxSize)?.sp ?: fontSize,
        fontWeight = override.weight?.let(::FontWeight) ?: fontWeight,
        letterSpacing = override.tracking?.sp ?: letterSpacing,
    )
}

internal fun ThemeTypography.materialTypography(): Typography {
    val base = Typography()
    if (this == InterfaceStyle.Default.typography) return base
    fun TextStyle.applyRole(role: TypeStyle?) = copy(fontFamily = font?.asFamily() ?: fontFamily).withTheme(role)
    return base.copy(
        displayLarge = base.displayLarge.applyRole(heading),
        displayMedium = base.displayMedium.applyRole(heading),
        displaySmall = base.displaySmall.applyRole(heading),
        headlineLarge = base.headlineLarge.applyRole(heading),
        headlineMedium = base.headlineMedium.applyRole(heading),
        headlineSmall = base.headlineSmall.applyRole(heading),
        titleLarge = base.titleLarge.applyRole(panelTitle),
        titleMedium = base.titleMedium.applyRole(panelTitle),
        titleSmall = base.titleSmall.applyRole(panelTitle),
        bodyLarge = base.bodyLarge.applyRole(body),
        bodyMedium = base.bodyMedium.applyRole(body),
        bodySmall = base.bodySmall.applyRole(caption ?: body),
        labelLarge = base.labelLarge.applyRole(button),
        labelMedium = base.labelMedium.applyRole(caption),
        labelSmall = base.labelSmall.applyRole(caption),
    )
}

@Composable
internal fun ControlStyle?.shapeOr(fallback: Shape): Shape = this?.radius?.let { RoundedCornerShape(it.dp) } ?: fallback

internal data class PaintedControl(
    val source: MutableInteractionSource? = null,
    val fill: Color? = null,
    val ink: Color? = null,
    val outline: Color? = null,
) {
    fun border(shape: Shape): Modifier = outline?.let { Modifier.border(2.dp, it, shape) } ?: Modifier
}

@Composable
internal fun ControlStyle?.paint(
    enabled: Boolean = true, selected: Boolean = false, source: MutableInteractionSource? = null,
): PaintedControl {
    if (this == null) return PaintedControl()
    val source = source ?: remember { MutableInteractionSource() }
    val paints = paints(enabled, selected, source.collectIsHoveredAsState().value,
        source.collectIsFocusedAsState().value, source.collectIsPressedAsState().value)
    fun color(role: (ControlPaint) -> String?): Color? =
        paints.asReversed().firstNotNullOfOrNull(role)?.let { Color(0xFF000000L or it.drop(1).toLong(16)) }
    return PaintedControl(source, color { it.fill }, color { it.ink }, color { it.outline })
}

@Composable
internal fun labelStyle(override: TypeStyle?, maxSize: Int = 22): TextStyle =
    MaterialTheme.typography.labelLarge.withTheme(override, maxSize)
