package org.quietinterval

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeFinish {
    @SerialName("standard") Standard,
    @SerialName("matte") Matte,
    @SerialName("raised") Raised,
    @SerialName("glass") Glass,
    @SerialName("glossy") Glossy,
}

@Serializable
enum class DialMarks {
    @SerialName("ticks") Ticks,
    @SerialName("indices") Indices,
    @SerialName("dots") Dots,
}

@Serializable
data class ThemeComponents(
    val panelRadius: Int = 22,
    val controlRadius: Int = 12,
    val chipRadius: Int? = null,
    val panelBorder: Int = 1,
    val panelFinish: ThemeFinish = ThemeFinish.Standard,
    val buttonFinish: ThemeFinish = ThemeFinish.Standard,
    val dialFinish: ThemeFinish = ThemeFinish.Standard,
    val dialMarks: DialMarks = DialMarks.Ticks,
    val showDialNumerals: Boolean = true,
    val progressHeight: Int = 6,
    val progressSegments: Int = 1,
    val interfaceStyle: InterfaceStyle? = null,
) {
    internal val isValid: Boolean get() =
        panelRadius in 0..36 && controlRadius in 0..28 && (chipRadius == null || chipRadius in 0..24) &&
            panelBorder in 0..3 && progressHeight in 3..14 && progressSegments in 1..12 && interfaceStyle?.isValid != false

    internal val panelShape get() = RoundedCornerShape(panelRadius.dp)
    internal val controlShape get() = RoundedCornerShape(controlRadius.dp)
    internal val chipShape get() = chipRadius?.let { RoundedCornerShape(it.dp) } ?: CircleShape
}

internal val LocalThemeComponents = staticCompositionLocalOf { ThemeComponents() }

internal fun ThemeSettings.resolveComponents(): ThemeComponents {
    val id = activeId
    return when (id) {
        BuiltinTheme.Nord.id -> NordComponents
        BuiltinTheme.Adwaita.id -> AdwaitaComponents
        BuiltinTheme.LiquidGlass.id -> GlassComponents
        BuiltinTheme.Aero.id -> AeroComponents
        BuiltinTheme.Pride.id -> PrideComponents
        else -> imported.firstOrNull { it.id == id }?.definition?.components ?: ThemeComponents()
    }
}

private val NordComponents = ThemeComponents(
    interfaceStyle = NordInterface,
    panelRadius = 8, controlRadius = 5, chipRadius = 5,
    panelFinish = ThemeFinish.Matte, buttonFinish = ThemeFinish.Matte, dialFinish = ThemeFinish.Matte,
    dialMarks = DialMarks.Indices, progressHeight = 5, progressSegments = 12,
)

private val AdwaitaComponents = ThemeComponents(
    interfaceStyle = AdwaitaInterface,
    panelRadius = 15, controlRadius = 9, chipRadius = 8,
    panelFinish = ThemeFinish.Raised, buttonFinish = ThemeFinish.Raised, dialFinish = ThemeFinish.Matte,
    progressHeight = 5,
)

private val GlassComponents = ThemeComponents(
    interfaceStyle = GlassInterface,
    panelRadius = 30, controlRadius = 23,
    panelFinish = ThemeFinish.Glass, buttonFinish = ThemeFinish.Glass, dialFinish = ThemeFinish.Glass,
    dialMarks = DialMarks.Indices, showDialNumerals = false, progressHeight = 4,
)

private val AeroComponents = ThemeComponents(
    interfaceStyle = AeroInterface,
    panelRadius = 28, controlRadius = 23, panelBorder = 2,
    panelFinish = ThemeFinish.Glossy, buttonFinish = ThemeFinish.Glossy, dialFinish = ThemeFinish.Glossy,
    dialMarks = DialMarks.Dots, progressHeight = 10, progressSegments = 8,
)

private val PrideComponents = ThemeComponents(
    interfaceStyle = PrideInterface,
    panelRadius = 30, controlRadius = 24, panelBorder = 2,
    panelFinish = ThemeFinish.Glass, buttonFinish = ThemeFinish.Glossy, dialFinish = ThemeFinish.Glass,
    dialMarks = DialMarks.Dots, progressHeight = 9, progressSegments = 6,
)
