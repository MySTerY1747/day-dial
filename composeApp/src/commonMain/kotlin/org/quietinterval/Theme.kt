package org.quietinterval

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val CardShape = RoundedCornerShape(22.dp)
internal val ControlShape = RoundedCornerShape(12.dp)

private val Light = lightColorScheme(
    primary = Color(0xFF5540AC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE3FC),
    onPrimaryContainer = Color(0xFF30206F),
    secondary = Color(0xFF834518),
    secondaryContainer = Color(0xFFF9E8DB),
    tertiary = Color(0xFF166252),
    tertiaryContainer = Color(0xFFDFF2EB),
    background = Color(0xFFF5F4F8),
    onBackground = Color(0xFF242231),
    surface = Color(0xFFFEFDFF),
    onSurface = Color(0xFF242231),
    surfaceVariant = Color(0xFFEBE9F1),
    onSurfaceVariant = Color(0xFF625F73),
    outline = Color(0xFF7D788E),
    outlineVariant = Color(0xFFDEDCE6),
    surfaceContainer = Color(0xFFF3F1F7),
    surfaceContainerHigh = Color(0xFFECE9F4),
    error = Color(0xFF9C2C4C),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC7B5FF),
    onPrimary = Color(0xFF23134C),
    primaryContainer = Color(0xFF33274F),
    onPrimaryContainer = Color(0xFFE9DCFF),
    secondary = Color(0xFFFFBE8D),
    secondaryContainer = Color(0xFF422D25),
    tertiary = Color(0xFF8ADBC6),
    tertiaryContainer = Color(0xFF183732),
    background = Color(0xFF14141A),
    onBackground = Color(0xFFF0EDF8),
    surface = Color(0xFF1D1D26),
    onSurface = Color(0xFFF0EDF8),
    surfaceVariant = Color(0xFF292833),
    onSurfaceVariant = Color(0xFFB5B0C4),
    outline = Color(0xFF888396),
    outlineVariant = Color(0xFF34333E),
    surfaceContainer = Color(0xFF21212B),
    surfaceContainerHigh = Color(0xFF2C2B38),
    error = Color(0xFFFFAFC2),
)

@Composable
internal fun IntervalTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) Dark else Light
    MaterialTheme(colorScheme = colors, shapes = Shapes(medium = ControlShape, large = CardShape), content = content)
}

internal val Paper: Color @Composable get() = MaterialTheme.colorScheme.background
internal val SurfaceColor: Color @Composable get() = MaterialTheme.colorScheme.surface
internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Accent: Color @Composable get() = MaterialTheme.colorScheme.primary
internal val AccentTint: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
internal val Line: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant
internal val OvertimeAccent: Color @Composable get() = MaterialTheme.colorScheme.secondary
internal val OvertimeTint: Color @Composable get() = MaterialTheme.colorScheme.secondaryContainer
