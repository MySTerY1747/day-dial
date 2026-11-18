package org.quietinterval

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun AnalogDial(face: TimerFace, accent: Color, tint: Color, modifier: Modifier = Modifier) {
    val faceColor = SurfaceColor
    val ink = Ink
    val quietInk = Muted
    val rim = lerp(Line, accent, .32f)
    val seconds = face.millis / 1_000.0
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.widthIn(max = 246.dp).fillMaxWidth().aspectRatio(1f).clearAndSetSemantics { testTag = "analog-dial" },
        ) {
            val numeralInset = maxWidth * .145f
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2
                fun point(turns: Double, length: Float): Offset {
                    val angle = (turns - .25) * 2 * PI
                    return center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * length)
                }
                drawCircle(Brush.linearGradient(listOf(faceColor, lerp(faceColor, tint, .43f))), radius * .93f)
                drawCircle(rim, radius * .93f, style = Stroke(1.7.dp.toPx()))
                drawCircle(rim.copy(alpha = .32f), radius * .75f, style = Stroke(.7.dp.toPx()))
                for (mark in 0 until 60) {
                    val major = mark % 5 == 0
                    drawLine(
                        if (major) quietInk else rim,
                        point(mark / 60.0, if (major) .81f else .86f), point(mark / 60.0, .89f),
                        (if (major) 1.6.dp else .8.dp).toPx(), StrokeCap.Round,
                    )
                }
                val hour = seconds / 43_200
                val minute = seconds / 3_600
                val second = seconds / 60
                drawLine(ink.copy(alpha = .88f), center, point(hour, .39f), 5.dp.toPx(), StrokeCap.Round)
                drawLine(ink, center, point(minute, .69f), 3.4.dp.toPx(), StrokeCap.Round)
                drawLine(accent, point(second + .5, .13f), point(second, .77f), 1.4.dp.toPx(), StrokeCap.Round)
                drawCircle(accent, 4.4.dp.toPx())
                drawCircle(faceColor, 1.5.dp.toPx())
            }
            Text("12", Modifier.align(Alignment.TopCenter).padding(top = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text("3", Modifier.align(Alignment.CenterEnd).padding(end = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text("6", Modifier.align(Alignment.BottomCenter).padding(bottom = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text("9", Modifier.align(Alignment.CenterStart).padding(start = numeralInset), color = quietInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}
