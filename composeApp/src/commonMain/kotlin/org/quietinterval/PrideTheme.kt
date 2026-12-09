package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.quietinterval.resources.Res
import org.quietinterval.resources.brandi_carlile
import org.quietinterval.resources.david_bowie
import org.quietinterval.resources.elton_1975
import org.quietinterval.resources.elton_1986
import org.quietinterval.resources.freddie_mercury
import org.quietinterval.resources.george_michael

internal val PrideRainbow = listOf(
    Color(0xFFD22B63), Color(0xFFFF8641), Color(0xFFFFD44C), Color(0xFF36B882),
    Color(0xFF368BDC), Color(0xFF9A4ADB), Color(0xFFD22B63),
)

private val paradeFlags = listOf(
    PrideRainbow.dropLast(1),
    listOf(0xFF5BCEFA, 0xFFF5A9B8, 0xFFFFFFFF, 0xFFF5A9B8, 0xFF5BCEFA).map { Color(it) },
    listOf(0xFFD60270, 0xFFD60270, 0xFF9B4F96, 0xFF0038A8, 0xFF0038A8).map { Color(it) },
    listOf(0xFFD52D00, 0xFFFF9A56, 0xFFFFFFFF, 0xFFD362A4, 0xFFA30262).map { Color(it) },
    listOf(0xFFFF218C, 0xFFFFD800, 0xFF21B1FF).map { Color(it) },
    listOf(0xFFFFF433, 0xFFFFFFFF, 0xFF9B59D0, 0xFF2D252F).map { Color(it) },
    listOf(0xFF078D70, 0xFF98E8C1, 0xFFFFFFFF, 0xFF7BADE2, 0xFF3D1A78).map { Color(it) },
    listOf(0xFF202020, 0xFFAAAAAA, 0xFFFFFFFF, 0xFF810081).map { Color(it) },
)

internal fun DrawScope.drawPrideBackdrop() {
    drawRect(Brush.linearGradient(listOf(
        Color(0xFFFF83DB), Color(0xFFFFCF78), Color(0xFFFCFF52), Color(0xFF8BFFAF),
        Color(0xFF73DBFF), Color(0xFFD0A7FF), Color(0xFFFF8DDD),
    ), start = Offset.Zero, end = Offset(size.width * .92f, size.height * .82f)))
    val tileWidth = if (size.width > 650.dp.toPx()) 110.dp.toPx() else 76.dp.toPx()
    val tileHeight = tileWidth * .69f
    val flagSize = Size(tileWidth * .80f, tileWidth * .48f)
    for (row in 0..(size.height / tileHeight).toInt()) {
        for (column in 0..(size.width / tileWidth).toInt()) {
            val x = column * tileWidth - if (row % 2 == 0) 0f else tileWidth * .45f
            val top = Offset(x, row * tileHeight + tileHeight * .12f)
            val colors = paradeFlags[(row * 3 + column) % paradeFlags.size]
            rotate(if ((row + column) % 2 == 0) -13f else 12f, top + Offset(flagSize.width / 2, flagSize.height / 2)) {
                drawPrideFlag(colors, top, flagSize, .72f)
            }
        }
    }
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

private fun DrawScope.drawPrideFlag(colors: List<Color>, top: Offset, dimensions: Size, opacity: Float) {
    translate(top.x, top.y) {
        val stripe = dimensions.height / colors.size
        colors.forEachIndexed { index, color ->
            drawRect(color, Offset(0f, index * stripe), Size(dimensions.width, stripe + .4f), alpha = opacity)
        }
        drawRect(Color.White.copy(alpha = opacity), size = dimensions, style = Stroke(2.dp.toPx()))
    }
}

@Composable
internal fun PrideFlagStrip(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val flagWidth = size.width / paradeFlags.size
        paradeFlags.forEachIndexed { index, colors ->
            drawPrideFlag(colors, Offset(index * flagWidth, 0f), Size(flagWidth, size.height), 1f)
        }
    }
}

@Composable
internal fun PrideEltonPhoto(modifier: Modifier) {
    PridePhoto(Res.drawable.elton_1986, "Elton John at the 1986 Prince’s Trust Rock Gala", 7f, modifier)
}

private val prideLineup = listOf(
    Res.drawable.freddie_mercury to "Freddie Mercury performing in 1977",
    Res.drawable.david_bowie to "David Bowie performing as Ziggy Stardust",
    Res.drawable.george_michael to "George Michael performing on the 25 Live tour",
    Res.drawable.brandi_carlile to "Brandi Carlile performing at Chase Center",
)

@Composable
internal fun PrideLineup(modifier: Modifier, rail: Boolean) {
    val photosPerRow = if (rail) 2 else prideLineup.size
    Column(modifier.padding(horizontal = 5.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (photos in prideLineup.chunked(photosPerRow)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                photos.forEachIndexed { index, (image, label) ->
                    PridePhoto(image, label, if (index % 2 == 0) -6f else 6f,
                        Modifier.weight(1f).aspectRatio(1.08f))
                }
            }
        }
        if (rail) {
            PridePhoto(Res.drawable.elton_1975, "Elton John performing in 1975", -7f,
                Modifier.fillMaxWidth().aspectRatio(800f / 540f))
        }
    }
}

@Composable
private fun PridePhoto(photo: DrawableResource, description: String, tilt: Float, modifier: Modifier) {
    val frame = RoundedCornerShape(5.dp)
    Image(
        painterResource(photo), contentDescription = description,
        modifier = modifier.rotate(tilt).clip(frame).border(3.dp, Color.White, frame),
        contentScale = ContentScale.Crop,
    )
}

internal val PrideInterface = InterfaceStyle(
    typography = ThemeTypography(
        font = ThemeFont.Sans, heading = TypeStyle(font = ThemeFont.Serif, weight = 900, tracking = .7f),
        panelTitle = TypeStyle(weight = 800), button = TypeStyle(weight = 700),
        timerReadout = TypeStyle(weight = 800),
    ),
    navigation = NavigationStyle(
        railWidth = 202, gap = 9, itemHeight = 66, layout = NavLayout.Tiles, iconSize = 22,
        label = TypeStyle(size = 13, weight = 700),
        control = ControlStyle(
            radius = 20,
            normal = ControlPaint(fill = "#FFFF8D", ink = "#64144D", outline = "#F326B2"),
            selected = ControlPaint(fill = "#790F70", ink = "#FFFFFF", outline = "#F326B2"),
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
