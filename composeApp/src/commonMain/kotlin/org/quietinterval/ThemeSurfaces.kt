package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
internal fun BoxScope.ThemeBackdrop() {
    when (LocalBuiltinTheme.current) {
        BuiltinTheme.Pride -> {
            Canvas(Modifier.matchParentSize()) { drawPrideBackdrop() }
            PridePhotoWallpaper(Modifier.matchParentSize())
        }
        BuiltinTheme.Aero -> Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(0f to Color(0xFF87DCFF), .58f to Color(0xFFE5FAFF), 1f to Color(0xFFB5EC9B)))
            drawRect(Brush.radialGradient(
                listOf(Color.White, Color.White.copy(alpha = .60f), Color.Transparent),
                center = Offset(size.width * .79f, size.height * .10f), radius = size.minDimension * .65f,
            ))
            val hills = Path().apply {
                moveTo(0f, size.height * .88f)
                cubicTo(size.width * .31f, size.height * .72f, size.width * .56f, size.height, size.width, size.height * .79f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(hills, Brush.verticalGradient(
                listOf(Color(0xFFBDFF91), Color(0xFF56B84B)), startY = size.height * .76f, endY = size.height,
            ))
            for ((x, y, diameter) in listOf(Triple(.88f, .22f, .18f), Triple(.68f, .32f, .09f), Triple(.94f, .45f, .055f))) {
                val center = Offset(size.width * x, size.height * y)
                val radius = size.minDimension * diameter / 2
                drawCircle(Brush.radialGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = .44f)),
                    center = center, radius = radius,
                ), radius, center)
                drawCircle(Color.White.copy(alpha = .75f), radius, center, style = Stroke(1.dp.toPx()))
                drawOval(
                    Color.White.copy(alpha = .72f),
                    topLeft = Offset(center.x - radius * .48f, center.y - radius * .65f),
                    size = Size(radius * .66f, radius * .24f),
                )
            }
        }
        BuiltinTheme.LiquidGlass -> Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.linearGradient(listOf(Color(0xFFD4DCFF), Color(0xFFF6ECFB), Color(0xFFC9E9F8))))
            drawRect(Brush.radialGradient(
                listOf(Color.White, Color.Transparent), center = Offset(size.width * .78f, size.height * .20f),
                radius = size.minDimension * .65f,
            ))
        }
        else -> Unit
    }
}

@Composable
internal fun Modifier.navigationSurface(): Modifier = when (LocalBuiltinTheme.current) {
    BuiltinTheme.Pride -> background(Brush.verticalGradient(listOf(
        Color(0xFFECF8FF).copy(alpha = .94f), Color(0xFFFFF7FC).copy(alpha = .92f),
        Color(0xFFFFDDF3).copy(alpha = .64f),
    )))
    BuiltinTheme.Aero, BuiltinTheme.LiquidGlass -> background(Brush.verticalGradient(listOf(
        Color.White.copy(alpha = .92f), SurfaceColor.copy(alpha = .68f),
    )))
    else -> background(SurfaceColor)
}

internal val ThemeFinish.hasHighlight: Boolean get() = this == ThemeFinish.Glass || this == ThemeFinish.Glossy

internal fun ThemeFinish.brush(base: Color): Brush = when (this) {
    ThemeFinish.Glass -> Brush.verticalGradient(listOf(lerp(base, Color.White, .18f), base, lerp(base, Color.White, .07f)))
    ThemeFinish.Glossy -> Brush.verticalGradient(
        0f to lerp(base, Color.White, .23f), .46f to lerp(base, Color.White, .12f),
        .5f to base, 1f to lerp(base, Color.Black, .13f),
    )
    else -> Brush.verticalGradient(listOf(base, base))
}

internal fun aeroGlass(base: Color): Brush = Brush.verticalGradient(
    0f to lerp(base, Color.White, .76f).copy(alpha = .82f),
    .42f to lerp(base, Color.White, .36f).copy(alpha = .60f),
    .44f to base.copy(alpha = .42f),
    1f to lerp(base, Color(0xFF45B6E2), .22f).copy(alpha = .61f),
)

@Composable
internal fun Modifier.componentFill(finish: ThemeFinish, base: Color): Modifier = when {
    finish == ThemeFinish.Glossy && LocalBuiltinTheme.current == BuiltinTheme.Aero && base.luminance() > .40f ->
        background(aeroGlass(base))
    finish.hasHighlight -> background(finish.brush(base))
    else -> background(base)
}

@Composable
internal fun Modifier.themedPanel(timerTint: Color? = null, edge: Color = Line): Modifier {
    val components = LocalThemeComponents.current
    val finish = components.panelFinish
    val shape = CardShape
    val panel = if (LocalBuiltinTheme.current != BuiltinTheme.Aero &&
        (finish == ThemeFinish.Raised || finish.hasHighlight)
    ) shadow(
        elevation = if (finish == ThemeFinish.Raised) 5.dp else 3.dp,
        shape = shape, clip = false,
    ) else this
    val clipped = panel.clip(shape)
    val filled = when {
        finish == ThemeFinish.Standard && timerTint != null ->
            clipped.background(Brush.linearGradient(listOf(timerTint, SurfaceColor, SurfaceColor)))
        finish == ThemeFinish.Standard -> clipped.background(SurfaceColor)
        finish == ThemeFinish.Glossy -> clipped.componentFill(finish, lerp(SurfaceColor, timerTint ?: AccentTint, .46f))
        else -> clipped.componentFill(finish, timerTint?.let { lerp(SurfaceColor, it, .35f) } ?: SurfaceColor)
    }
    return if (components.panelBorder == 0) filled else filled.border(components.panelBorder.dp, edge, shape)
}
