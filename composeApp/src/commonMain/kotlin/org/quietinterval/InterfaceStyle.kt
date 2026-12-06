package org.quietinterval

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class InterfaceStyle(
    val typography: ThemeTypography = ThemeTypography(),
    val navigation: NavigationStyle = NavigationStyle(),
    val overview: OverviewStyle = OverviewStyle(),
    val primary: ControlStyle? = null,
    val secondary: ControlStyle? = null,
    val chip: ControlStyle? = null,
    val timerAdjust: ControlStyle? = null,
) {
    internal val isValid get() = typography.isValid && navigation.isValid && overview.isValid &&
        listOfNotNull(primary, secondary, chip, timerAdjust).all { it.isValid }

    internal companion object {
        val Default = InterfaceStyle()
    }
}

@Serializable
enum class ThemeFont {
    @SerialName("system") System,
    @SerialName("sans") Sans,
    @SerialName("serif") Serif,
    @SerialName("mono") Mono,
}

@Serializable
data class TypeStyle(
    val font: ThemeFont? = null,
    val size: Int? = null,
    val weight: Int? = null,
    val tracking: Float? = null,
) {
    internal val isValid get() = fits(10, 40)

    internal fun fits(minSize: Int, maxSize: Int) = (size == null || size in minSize..maxSize) &&
        (weight == null || weight in 100..900 && weight % 100 == 0) &&
        (tracking == null || tracking in -1f..2f)
}

@Serializable
data class ThemeTypography(
    val font: ThemeFont? = null,
    val heading: TypeStyle? = null,
    val panelTitle: TypeStyle? = null,
    val body: TypeStyle? = null,
    val caption: TypeStyle? = null,
    val button: TypeStyle? = null,
    val chip: TypeStyle? = null,
    val timerReadout: TypeStyle? = null,
) {
    internal val isValid get() = listOfNotNull(heading, panelTitle, body, caption, button, chip).all { it.isValid } && timerReadout?.fits(24, 112) != false
}

@Serializable
enum class NavLayout {
    @SerialName("leading") Leading,
    @SerialName("centered") Centered,
    @SerialName("tiles") Tiles,
}

@Serializable
enum class NavSelection {
    @SerialName("fill") Fill,
    @SerialName("bar") Bar,
    @SerialName("outline") Outline,
}

@Serializable
data class NavigationStyle(
    val railWidth: Int = 176,
    val gap: Int = 4,
    val itemHeight: Int = 43,
    val iconSize: Int = 17,
    val layout: NavLayout = NavLayout.Leading,
    val selection: NavSelection = NavSelection.Fill,
    val label: TypeStyle? = null,
    val selectedLabel: TypeStyle? = null,
    val control: ControlStyle? = null,
) {
    internal val isValid get() = railWidth in 148..248 && gap in 2..14 && itemHeight in 43..76 && iconSize in 14..28 &&
        listOfNotNull(label, selectedLabel).all { it.isValid && (it.size ?: 14) <= 18 } && control?.isValid != false
}

@Serializable
enum class TotalsLayout {
    @SerialName("columns") Columns,
    @SerialName("rows") Rows,
    @SerialName("tiles") Tiles,
}

@Serializable
enum class OverviewHeader {
    @SerialName("inline") Inline,
    @SerialName("stacked") Stacked,
}

@Serializable
enum class TimelineGuides {
    @SerialName("grid") Grid,
    @SerialName("ticks") Ticks,
    @SerialName("none") None,
}

@Serializable
data class OverviewStyle(
    val header: OverviewHeader = OverviewHeader.Inline,
    val totals: TotalsLayout = TotalsLayout.Columns,
    val gap: Int = 9,
    val title: TypeStyle? = null,
    val totalLabel: TypeStyle? = null,
    val duration: TypeStyle? = null,
    val timelineLabel: TypeStyle? = null,
    val trackWidth: Int? = null,
    val roundTrack: Boolean = true,
    val guides: TimelineGuides = TimelineGuides.Grid,
    val markerSize: Int = 7,
    val tileFinish: ThemeFinish = ThemeFinish.Standard,
    val action: ControlStyle? = null,
    val actionLabel: TypeStyle? = null,
) {
    internal val isValid get() = gap in 4..18 && (trackWidth == null || trackWidth in 5..32) && markerSize in 4..12 &&
        listOfNotNull(title, totalLabel, duration, timelineLabel, actionLabel).all { it.isValid } && action?.isValid != false

    internal companion object {
        val Default = OverviewStyle()
    }
}

@Serializable
data class ControlPaint(val fill: String? = null, val ink: String? = null, val outline: String? = null) {
    internal val isValid get() = listOfNotNull(fill, ink, outline).all { rgbHex.matches(it) }
}

@Serializable
data class ControlStyle(
    val radius: Int? = null,
    val label: TypeStyle? = null,
    val normal: ControlPaint? = null,
    val selected: ControlPaint? = null,
    val hovered: ControlPaint? = null,
    val focused: ControlPaint? = null,
    val pressed: ControlPaint? = null,
    val disabled: ControlPaint? = null,
) {
    internal val isValid get() = (radius == null || radius in 0..32) && label?.isValid != false &&
        listOfNotNull(normal, selected, hovered, focused, pressed, disabled).all { it.isValid }

    internal fun paints(enabled: Boolean, chosen: Boolean, hover: Boolean, focus: Boolean, press: Boolean): List<ControlPaint> =
        if (!enabled) listOfNotNull(disabled)
        else listOfNotNull(normal, selected.takeIf { chosen }, hovered.takeIf { hover }, focused.takeIf { focus }, pressed.takeIf { press })
}
