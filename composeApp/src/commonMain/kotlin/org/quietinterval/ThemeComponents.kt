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
) {
    internal val isValid: Boolean get() =
        panelRadius in 0..36 && controlRadius in 0..28 && (chipRadius == null || chipRadius in 0..24) &&
            panelBorder in 0..3 && progressHeight in 3..14 && progressSegments in 1..12

    internal val panelShape get() = RoundedCornerShape(panelRadius.dp)
    internal val controlShape get() = RoundedCornerShape(controlRadius.dp)
    internal val chipShape get() = chipRadius?.let { RoundedCornerShape(it.dp) } ?: CircleShape
}

internal val LocalThemeComponents = staticCompositionLocalOf { ThemeComponents() }

internal fun ThemeSettings.resolveComponents(): ThemeComponents =
    imported.firstOrNull { it.id == activeId }?.definition?.components ?: ThemeComponents()
