package org.quietinterval

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val CardShape @Composable get() = MaterialTheme.shapes.large
internal val ControlShape @Composable get() = MaterialTheme.shapes.medium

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

internal val LocalBuiltinTheme = staticCompositionLocalOf { BuiltinTheme.System }

internal fun themeColors(settings: ThemeSettings, darkSystem: Boolean): ColorScheme {
    return when (val id = settings.activeId) {
        BuiltinTheme.Nord.id -> NordColors
        BuiltinTheme.Adwaita.id -> AdwaitaColors
        BuiltinTheme.LiquidGlass.id -> GlassColors
        BuiltinTheme.Aero.id -> AeroColors
        BuiltinTheme.Pride.id -> PrideColors
        else -> settings.imported.firstOrNull { it.id == id }?.definition?.colorScheme()
            ?: if (darkSystem) Dark else Light
    }
}

private fun ThemeDefinition.colorScheme(): ColorScheme {
    val base = if (base == ThemeBase.Dark) Dark else Light
    fun color(token: ThemeToken, fallback: Color): Color = colors[token.key]?.let {
        Color(0xFF000000L or it.drop(1).toLong(16))
    } ?: fallback
    return base.copy(
        primary = color(ThemeToken.Primary, base.primary),
        onPrimary = color(ThemeToken.OnPrimary, base.onPrimary),
        primaryContainer = color(ThemeToken.PrimaryContainer, base.primaryContainer),
        onPrimaryContainer = color(ThemeToken.OnPrimaryContainer, base.onPrimaryContainer),
        secondary = color(ThemeToken.Secondary, base.secondary),
        secondaryContainer = color(ThemeToken.SecondaryContainer, base.secondaryContainer),
        tertiary = color(ThemeToken.Tertiary, base.tertiary),
        tertiaryContainer = color(ThemeToken.TertiaryContainer, base.tertiaryContainer),
        background = color(ThemeToken.Background, base.background),
        surface = color(ThemeToken.Surface, base.surface),
        onSurface = color(ThemeToken.OnSurface, base.onSurface),
        onBackground = color(ThemeToken.OnSurface, base.onBackground),
        surfaceVariant = color(ThemeToken.SurfaceVariant, base.surfaceVariant),
        onSurfaceVariant = color(ThemeToken.OnSurfaceVariant, base.onSurfaceVariant),
        outline = color(ThemeToken.Outline, base.outline),
        outlineVariant = color(ThemeToken.OutlineVariant, base.outlineVariant),
        surfaceContainer = color(ThemeToken.SurfaceContainer, base.surfaceContainer),
        surfaceContainerHigh = color(ThemeToken.SurfaceContainerHigh, base.surfaceContainerHigh),
        error = color(ThemeToken.Error, base.error),
    )
}

@Composable
internal fun IntervalTheme(settings: ThemeSettings = ThemeSettings(), content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = remember(settings, dark) { themeColors(settings, dark) }
    val builtin = remember(settings) { BuiltinTheme.entries.firstOrNull { it.id == settings.activeId } ?: BuiltinTheme.System }
    val components = remember(settings) { settings.resolveComponents() }
    val shapes = remember(components) { Shapes(medium = components.controlShape, large = components.panelShape) }
    val typography = remember(components) {
        (components.interfaceStyle ?: InterfaceStyle.Default).typography.materialTypography()
    }
    CompositionLocalProvider(LocalBuiltinTheme provides builtin, LocalThemeComponents provides components) {
        MaterialTheme(colorScheme = colors, shapes = shapes, typography = typography, content = content)
    }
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

private val NordColors = Dark.copy(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF242933),
    primaryContainer = Color(0xFF324559),
    onPrimaryContainer = Color(0xFFD8F1F6),
    secondary = Color(0xFFEBCB8B),
    secondaryContainer = Color(0xFF4D4235),
    tertiary = Color(0xFFA3BE8C),
    tertiaryContainer = Color(0xFF344B43),
    background = Color(0xFF2E3440),
    surface = Color(0xFF3B4252),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF434C5E),
    onSurfaceVariant = Color(0xFFD8DEE9),
    outline = Color(0xFF9AA9BF),
    outlineVariant = Color(0xFF515D72),
    surfaceContainer = Color(0xFF383F4E),
    surfaceContainerHigh = Color(0xFF434C5E),
    error = Color(0xFFFFADBA),
    onBackground = Color(0xFFECEFF4),
)

private val AdwaitaColors = Light.copy(
    primary = Color(0xFF1C59AA),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDEEAFC),
    onPrimaryContainer = Color(0xFF163B69),
    secondary = Color(0xFF913D16),
    secondaryContainer = Color(0xFFFCE8D5),
    tertiary = Color(0xFF25652F),
    tertiaryContainer = Color(0xFFE0F0DA),
    background = Color(0xFFF6F5F4),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF242424),
    surfaceVariant = Color(0xFFEBEAE8),
    onSurfaceVariant = Color(0xFF514F4C),
    outline = Color(0xFF77706E),
    outlineVariant = Color(0xFFDEDDD9),
    surfaceContainer = Color(0xFFF5F4F2),
    surfaceContainerHigh = Color(0xFFEAE9E7),
    error = Color(0xFFA61B29),
    onBackground = Color(0xFF242424),
)

private val GlassColors = Light.copy(
    primary = Color(0xFF304DB2),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1E8FD),
    onPrimaryContainer = Color(0xFF233875),
    secondary = Color(0xFF7F3B63),
    secondaryContainer = Color(0xFFF7E3F3),
    tertiary = Color(0xFF176554),
    tertiaryContainer = Color(0xFFDDF1EE),
    background = Color(0xFFE9ECFA),
    surface = Color(0xFFF6F8FF),
    onSurface = Color(0xFF212640),
    surfaceVariant = Color(0xFFE6EAF9),
    onSurfaceVariant = Color(0xFF4D5573),
    outline = Color(0xFF737FA1),
    outlineVariant = Color(0xFFC8D2ED),
    surfaceContainer = Color(0xFFEFF2FC),
    surfaceContainerHigh = Color(0xFFE8ECFA),
    error = Color(0xFFA0264E),
    onBackground = Color(0xFF212640),
)

private val AeroColors = Light.copy(
    primary = Color(0xFF06497D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC6F1FF),
    onPrimaryContainer = Color(0xFF073852),
    secondary = Color(0xFF82400C),
    secondaryContainer = Color(0xFFFFF0D1),
    tertiary = Color(0xFF245B23),
    tertiaryContainer = Color(0xFFE3F8C8),
    background = Color(0xFFE5F8FD),
    surface = Color(0xFFF6FEFF),
    onSurface = Color(0xFF10384C),
    surfaceVariant = Color(0xFFDBF4F8),
    onSurfaceVariant = Color(0xFF355664),
    outline = Color(0xFF4F8396),
    outlineVariant = Color(0xFFA9D6DF),
    surfaceContainer = Color(0xFFEDFBFC),
    surfaceContainerHigh = Color(0xFFDCF4F8),
    error = Color(0xFF9A2946),
    onBackground = Color(0xFF10384C),
)

private val PrideColors = Light.copy(
    primary = Color(0xFF790F70),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBF1),
    onPrimaryContainer = Color(0xFF64144D),
    secondary = Color(0xFF832850),
    secondaryContainer = Color(0xFFFFDEEB),
    tertiary = Color(0xFF195C78),
    tertiaryContainer = Color(0xFFD2F4FF),
    background = Color(0xFFFDEAF8),
    surface = Color(0xFFFFF8FD),
    onSurface = Color(0xFF341A42),
    onBackground = Color(0xFF341A42),
    surfaceVariant = Color(0xFFF4E5FA),
    onSurfaceVariant = Color(0xFF60486E),
    outline = Color(0xFF886392),
    outlineVariant = Color(0xFFE5BCDF),
    surfaceContainer = Color(0xFFFFECF9),
    surfaceContainerHigh = Color(0xFFF6E2FC),
    error = Color(0xFF9B244D),
)
