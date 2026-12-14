package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun AnalogDial(face: TimerFace, accent: Color, tint: Color, showSecondHand: Boolean, onDurationChange: ((Int) -> Unit)?) {
    val components = LocalThemeComponents.current
    val finish = components.dialFinish
    val builtin = LocalBuiltinTheme.current
    val aero = builtin == BuiltinTheme.Aero
    val pride = builtin == BuiltinTheme.Pride
    val faceColor = SurfaceColor
    val ink = Ink
    val quietInk = Muted
    val rim = lerp(Line, accent, .32f)
    var preview by remember { mutableStateOf<Int?>(null) }
    val editable = onDurationChange != null
    val startMinutes by rememberUpdatedState((face.millis / MINUTE_MS).toInt())
    val saveDuration by rememberUpdatedState(onDurationChange)
    val dragHand = if (!editable) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val center = Offset(size.width / 2f, size.height / 2f)
            val start = startMinutes
            val hand = dialPoint(start / 60.0, minOf(size.width, size.height) / 2f * MINUTE_HAND_LENGTH)
            if ((down.position - center - hand).getDistance() > 24.dp.toPx()) return@awaitEachGesture

            down.consume()
            var adjusted = start.toDouble()
            var prior = down.position - center
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    change.consume()
                    if (!change.pressed) {
                        preview?.takeIf { it != start }?.let { saveDuration?.invoke(it) }
                        break
                    }
                    val current = change.position - center
                    val deadZone = 10.dp.toPx()
                    if (current.getDistance() >= deadZone && prior.getDistance() >= deadZone) {
                        adjusted = (adjusted + dialMinuteDelta(prior, current)).coerceIn(1.0, MAX_MINUTES.toDouble())
                        preview = adjusted.roundToInt()
                    }
                    prior = current
                }
            } finally {
                preview = null
            }
        }
    }
    val displayedMinutes = preview.takeIf { editable }
    val seconds = displayedMinutes?.let { it * 60.0 } ?: face.millis / 1_000.0
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier.widthIn(max = 246.dp).fillMaxWidth().aspectRatio(1f)
                .clearAndSetSemantics { testTag = "analog-dial" }.then(dragHand),
        ) {
            val numeralInset = maxWidth * .145f
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2
                fun point(turns: Double, length: Float): Offset = center + dialPoint(turns, radius * length)
                val dialColor = lerp(faceColor, tint, .43f)
                val faceBrush = when {
                    aero && finish == ThemeFinish.Glossy -> aeroGlass(dialColor)
                    finish == ThemeFinish.Standard -> Brush.linearGradient(listOf(faceColor, dialColor))
                    else -> finish.brush(dialColor)
                }
                drawCircle(faceBrush, radius * .93f)
                if (finish.hasHighlight) {
                    drawArc(Color.White, 200f, 140f, useCenter = false,
                        topLeft = Offset(radius * .10f, radius * .10f),
                        size = Size(radius * 1.80f, radius * 1.80f),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                val rimWidth = if (finish == ThemeFinish.Raised || finish == ThemeFinish.Glossy) 3.dp else 1.7.dp
                if (pride) {
                    drawCircle(Brush.sweepGradient(PrideRainbow, center), radius * .93f, style = Stroke(3.5.dp.toPx()))
                } else {
                    drawCircle(rim, radius * .93f, style = Stroke(rimWidth.toPx()))
                }
                drawCircle(rim.copy(alpha = .32f), radius * .75f, style = Stroke(.7.dp.toPx()))
                for (mark in 0 until 60) {
                    val major = mark % 5 == 0
                    if (!major && components.dialMarks != DialMarks.Ticks) continue
                    when (components.dialMarks) {
                        DialMarks.Dots -> drawCircle(quietInk, 1.8.dp.toPx(), point(mark / 60.0, .86f))
                        DialMarks.Ticks, DialMarks.Indices -> drawLine(
                            if (major) quietInk else rim,
                            point(mark / 60.0, if (major) .81f else .86f), point(mark / 60.0, .89f),
                            (if (major) 1.6.dp else .8.dp).toPx(), StrokeCap.Round,
                        )
                    }
                }
                val hour = seconds / 43_200
                val minute = seconds / 3_600
                val minuteTip = point(minute, MINUTE_HAND_LENGTH)
                drawLine(ink.copy(alpha = .88f), center, point(hour, .39f), 5.dp.toPx(), StrokeCap.Round)
                drawLine(if (editable) accent else ink, center, minuteTip, 3.4.dp.toPx(), StrokeCap.Round)
                if (showSecondHand) {
                    val second = seconds / 60
                    drawLine(accent, point(second + .5, .13f), point(second, .77f), 1.4.dp.toPx(), StrokeCap.Round)
                }
                if (editable) {
                    drawCircle(accent, 6.dp.toPx(), minuteTip)
                    drawCircle(faceColor, 2.dp.toPx(), minuteTip)
                }
                drawCircle(accent, 4.4.dp.toPx())
                drawCircle(faceColor, 1.5.dp.toPx())
            }
            if (components.showDialNumerals) {
                Text("12", Modifier.align(Alignment.TopCenter).padding(top = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("3", Modifier.align(Alignment.CenterEnd).padding(end = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("6", Modifier.align(Alignment.BottomCenter).padding(bottom = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text("9", Modifier.align(Alignment.CenterStart).padding(start = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        val readout = displayedMinutes?.let { timerText(it * MINUTE_MS) } ?: face.time
        val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            .withTheme(ThemeInterface.typography.timerReadout?.copy(size = null))
        Text(readout, color = Muted, style = style)
        if (editable) Text("Drag the minute hand", color = Muted, fontSize = 11.sp)
    }
}

private const val MINUTE_HAND_LENGTH = .69f

private fun dialPoint(turns: Double, length: Float): Offset {
    val angle = (turns - .25) * 2 * PI
    return Offset(cos(angle).toFloat(), sin(angle).toFloat()) * length
}

internal fun dialMinuteDelta(from: Offset, to: Offset): Double {
    val delta = (atan2(to.y.toDouble(), to.x.toDouble()) - atan2(from.y.toDouble(), from.x.toDouble())) * 30 / PI
    return when {
        delta > 30 -> delta - 60
        delta < -30 -> delta + 60
        else -> delta
    }
}
