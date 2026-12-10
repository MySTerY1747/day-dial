package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class Page(val title: String) { Timer("Timer"), Journal("Journal"), Settings("Settings") }

@Composable
internal fun Wordmark(modifier: Modifier = Modifier) {
    val mark = MaterialTheme.colorScheme.onPrimary
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.size(29.dp).clip(RoundedCornerShape(9.dp)).background(Accent)) {
            drawCircle(mark, size.width * .29f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            drawLine(mark, center, Offset(center.x, size.height * .30f), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(mark, center, Offset(size.width * .65f, center.y), 1.5.dp.toPx(), StrokeCap.Round)
        }
        Text(APP_NAME, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun Navigation(page: Page, vertical: Boolean, select: (Page) -> Unit) {
    val navigation = ThemeInterface.navigation
    val tiles = navigation.layout == NavLayout.Tiles
    val custom = navigation != InterfaceStyle.Default.navigation
    val item: @Composable (Page, Modifier) -> Unit = { destination, modifier ->
        val chosen = destination == page
        val tab = navigation.control
        val source = remember { MutableInteractionSource() }
        val shape = tab.shapeOr(ControlShape)
        // Keep the touch target attached while the pressed and focused paints change.
        Box(
            modifier = modifier.heightIn(min = navigation.itemHeight.dp)
                .testTag(destination.name.lowercase())
                .minimumInteractiveComponentSize()
                .clip(shape)
                .selectable(
                    selected = chosen, role = Role.Button,
                    interactionSource = source, indication = ripple(),
                    onClick = { select(destination) },
                ),
            propagateMinConstraints = true,
        ) {
            val paint = tab.paint(selected = chosen, source = source)
            val fill = paint.fill ?: if (chosen && navigation.selection == NavSelection.Fill) AccentTint else Color.Transparent
            val outline = paint.outline ?: Accent.takeIf { chosen && navigation.selection == NavSelection.Outline }
            val label = navigation.label ?: tab?.label
            val textStyle = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
            ).withTheme(label, 18).withTheme(navigation.selectedLabel.takeIf { chosen }, 18)
            val background = if (tiles && fill != Color.Transparent) {
                Modifier.componentFill(LocalThemeComponents.current.buttonFinish, fill)
            } else Modifier.background(fill)
            val contentColor = paint.ink ?: if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else Muted
            Row(
                background
                    .then(outline?.let { Modifier.border(2.dp, it, shape) } ?: Modifier)
                    .defaultMinSize(minWidth = ButtonDefaults.MinWidth, minHeight = ButtonDefaults.MinHeight)
                    .padding(horizontal = if (vertical || !custom) 12.dp else 6.dp, vertical = if (custom) 8.dp else 0.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navigation.selection == NavSelection.Bar) {
                    Box(Modifier.width(3.dp).height(20.dp).clip(CircleShape).background(if (chosen) Accent else Color.Transparent))
                    Spacer(Modifier.width(6.dp))
                }
                if (tiles) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        PageMark(destination, navigation.iconSize, contentColor)
                        Text(destination.title, color = contentColor, style = textStyle)
                    }
                } else {
                    if (vertical) {
                        PageMark(destination, navigation.iconSize, contentColor)
                        Spacer(Modifier.width(9.dp))
                    }
                    Text(destination.title, color = contentColor, style = textStyle)
                    if (vertical && navigation.layout == NavLayout.Leading) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    if (vertical) Column(verticalArrangement = Arrangement.spacedBy(navigation.gap.dp)) {
        Page.entries.forEach { item(it, Modifier.fillMaxWidth()) }
    } else Row(horizontalArrangement = Arrangement.spacedBy(navigation.gap.dp)) {
        Page.entries.forEach { item(it, if (custom) Modifier.weight(1f) else Modifier) }
    }
}

@Composable
private fun PageMark(page: Page, iconSize: Int, tint: Color) {
    Canvas(Modifier.size(iconSize.dp)) {
        val width = 1.4.dp.toPx()
        when (page) {
            Page.Timer -> {
                drawCircle(tint, size.width * .40f, style = androidx.compose.ui.graphics.drawscope.Stroke(width))
                drawLine(tint, center, Offset(size.width * .5f, size.height * .25f), width, StrokeCap.Round)
                drawLine(tint, center, Offset(size.width * .68f, center.y), width, StrokeCap.Round)
            }
            Page.Journal -> {
                for (column in 0..2) {
                    val x = size.width * (.23f + .27f * column)
                    drawLine(tint, Offset(x, size.height * (.62f - .19f * column)), Offset(x, size.height * .84f), width * 1.2f, StrokeCap.Round)
                }
            }
            Page.Settings -> {
                for (row in 0..1) {
                    val y = size.height * (.34f + row * .32f)
                    drawLine(tint, Offset(size.width * .13f, y), Offset(size.width * .87f, y), width, StrokeCap.Round)
                    drawCircle(tint, width * 1.3f, Offset(size.width * (.38f + row * .24f), y))
                }
            }
        }
    }
}
