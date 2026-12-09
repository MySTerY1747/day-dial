package org.quietinterval

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope

internal val PrideRainbow = listOf(
    Color(0xFFD22B63), Color(0xFFFF8641), Color(0xFFFFD44C), Color(0xFF36B882),
    Color(0xFF368BDC), Color(0xFF9A4ADB), Color(0xFFD22B63),
)

internal fun DrawScope.drawPrideBackdrop() {
    drawRect(Brush.linearGradient(listOf(
        Color(0xFFFFC7DF), Color(0xFFFFD6AB), Color(0xFFFFEEAE), Color(0xFFC4F1C7),
        Color(0xFFB8E7FF), Color(0xFFDDD0FF), Color(0xFFFFBCD9),
    ), start = Offset.Zero, end = Offset(size.width * .82f, size.height * .77f)))
    drawRect(Brush.radialGradient(
        listOf(Color.White.copy(alpha = .76f), Color.Transparent),
        center = Offset(size.width * .72f, size.height * .11f),
        radius = size.minDimension * .64f,
    ))
    val gleams = listOf(
        Triple(.15f, .15f, .018f), Triple(.32f, .10f, .011f), Triple(.88f, .07f, .025f),
        Triple(.96f, .47f, .016f), Triple(.12f, .74f, .013f), Triple(.63f, .92f, .022f),
        Triple(.70f, .86f, .009f), Triple(.90f, .91f, .024f),
    )
    for ((x, y, scale) in gleams) {
        val center = Offset(size.width * x, size.height * y)
        val r = size.minDimension * scale
        val star = Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + r * .24f, center.y - r * .24f)
            lineTo(center.x + r, center.y)
            lineTo(center.x + r * .24f, center.y + r * .24f)
            lineTo(center.x, center.y + r)
            lineTo(center.x - r * .24f, center.y + r * .24f)
            lineTo(center.x - r, center.y)
            lineTo(center.x - r * .24f, center.y - r * .24f)
            close()
        }
        drawPath(star, Color.White.copy(alpha = .88f))
    }
}

internal val PrideInterface = InterfaceStyle(
    typography = ThemeTypography(
        font = ThemeFont.Sans, heading = TypeStyle(weight = 800, tracking = -.45f),
        panelTitle = TypeStyle(weight = 800), button = TypeStyle(weight = 700),
        timerReadout = TypeStyle(weight = 800),
    ),
    navigation = NavigationStyle(
        railWidth = 202, gap = 9, itemHeight = 66, layout = NavLayout.Tiles, iconSize = 22,
        label = TypeStyle(size = 13, weight = 700),
        control = ControlStyle(
            radius = 20,
            normal = ControlPaint(fill = "#FFE1F2", ink = "#64144D", outline = "#E9BCD9"),
            selected = ControlPaint(fill = "#790F70", ink = "#FFFFFF"),
            hovered = ControlPaint(fill = "#D0F3FF", ink = "#195C78"),
            focused = ControlPaint(outline = "#6E3190"),
            pressed = ControlPaint(fill = "#573071", ink = "#FFFFFF"),
        ),
    ),
    overview = OverviewStyle(
        totals = TotalsLayout.Tiles, title = TypeStyle(weight = 800),
        duration = TypeStyle(size = 29, weight = 800), trackWidth = 20, tileFinish = ThemeFinish.Glass,
        markerSize = 9, action = ControlStyle(
            radius = 20, normal = ControlPaint(fill = "#F1DFFF", ink = "#592475"),
            focused = ControlPaint(outline = "#6E3190"),
        ),
    ),
    primary = ControlStyle(
        radius = 26, hovered = ControlPaint(fill = "#66148B"), pressed = ControlPaint(fill = "#53114E"),
        focused = ControlPaint(outline = "#541565"),
    ),
    secondary = ControlStyle(
        normal = ControlPaint(fill = "#F3E3FF", ink = "#592475"),
        hovered = ControlPaint(fill = "#EAD0FF"), focused = ControlPaint(outline = "#6E3190"),
    ),
    timerAdjust = ControlStyle(
        normal = ControlPaint(fill = "#D2F4FF", ink = "#195C78"),
        hovered = ControlPaint(fill = "#FFE1F2", ink = "#64144D"),
        focused = ControlPaint(outline = "#6E3190"),
    ),
)
