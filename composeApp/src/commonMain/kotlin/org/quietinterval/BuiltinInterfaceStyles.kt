package org.quietinterval

internal val NordInterface = InterfaceStyle(
    typography = ThemeTypography(
        heading = TypeStyle(font = ThemeFont.Sans, weight = 700, tracking = -.5f),
        caption = TypeStyle(font = ThemeFont.Mono),
        timerReadout = TypeStyle(font = ThemeFont.Mono, weight = 600),
    ),
    navigation = NavigationStyle(
        railWidth = 154, gap = 3, itemHeight = 44, iconSize = 15, selection = NavSelection.Bar,
        label = TypeStyle(font = ThemeFont.Mono, size = 12),
        selectedLabel = TypeStyle(weight = 700),
        control = ControlStyle(
            hovered = ControlPaint(fill = "#434C5E"), focused = ControlPaint(outline = "#88C0D0"),
            pressed = ControlPaint(fill = "#4C566A"),
        ),
    ),
    overview = OverviewStyle(
        totals = TotalsLayout.Rows, gap = 5, title = TypeStyle(font = ThemeFont.Mono, size = 16, weight = 700),
        duration = TypeStyle(font = ThemeFont.Mono, size = 20, weight = 600),
        timelineLabel = TypeStyle(font = ThemeFont.Mono, size = 11), trackWidth = 9, roundTrack = false,
        guides = TimelineGuides.Ticks, markerSize = 5,
        actionLabel = TypeStyle(font = ThemeFont.Mono, size = 11),
        action = ControlStyle(radius = 4, focused = ControlPaint(outline = "#88C0D0")),
    ),
    primary = ControlStyle(
        radius = 5, label = TypeStyle(font = ThemeFont.Mono, weight = 700),
        hovered = ControlPaint(fill = "#A0CDDB"), focused = ControlPaint(outline = "#ECEFF4"),
        pressed = ControlPaint(fill = "#81A1C1"),
    ),
)

internal val AdwaitaInterface = InterfaceStyle(
    typography = ThemeTypography(font = ThemeFont.Sans, heading = TypeStyle(weight = 800, tracking = -.6f)),
    navigation = NavigationStyle(
        railWidth = 190, gap = 3, itemHeight = 46, iconSize = 18, selection = NavSelection.Fill,
        label = TypeStyle(size = 14, weight = 600), selectedLabel = TypeStyle(weight = 800),
        control = ControlStyle(
            hovered = ControlPaint(fill = "#E4E7ED"), pressed = ControlPaint(fill = "#D7DFED"),
            focused = ControlPaint(outline = "#1C59AA"),
        ),
    ),
    overview = OverviewStyle(
        totals = TotalsLayout.Columns, gap = 7, duration = TypeStyle(weight = 800, size = 26),
        trackWidth = 14, markerSize = 6,
        action = ControlStyle(radius = 9, normal = ControlPaint(fill = "#DEEAFC", ink = "#163B69"),
            hovered = ControlPaint(fill = "#CBDFFB"), focused = ControlPaint(outline = "#1C59AA")),
    ),
    secondary = ControlStyle(
        radius = 8, label = TypeStyle(weight = 700),
        hovered = ControlPaint(fill = "#EDEFEF"), focused = ControlPaint(outline = "#1C59AA"),
        pressed = ControlPaint(fill = "#DEEAFC"),
    ),
)

internal val GlassInterface = InterfaceStyle(
    typography = ThemeTypography(
        font = ThemeFont.Sans, heading = TypeStyle(weight = 500, tracking = -.6f),
        timerReadout = TypeStyle(weight = 500),
    ),
    navigation = NavigationStyle(
        railWidth = 210, gap = 9, itemHeight = 49, layout = NavLayout.Centered, iconSize = 16,
        selection = NavSelection.Outline, label = TypeStyle(weight = 500, tracking = .2f),
        control = ControlStyle(
            radius = 24,
            selected = ControlPaint(fill = "#E1E8FD"), hovered = ControlPaint(fill = "#F5F7FF"),
            focused = ControlPaint(outline = "#304DB2"), pressed = ControlPaint(fill = "#D7DFFB"),
        ),
    ),
    overview = OverviewStyle(
        header = OverviewHeader.Stacked, totals = TotalsLayout.Columns, title = TypeStyle(weight = 500, size = 24),
        duration = TypeStyle(weight = 500, size = 24), trackWidth = 8, guides = TimelineGuides.None,
        tileFinish = ThemeFinish.Glass, markerSize = 5,
        action = ControlStyle(radius = 24, hovered = ControlPaint(fill = "#E1E8FD"),
            focused = ControlPaint(outline = "#304DB2")),
    ),
    primary = ControlStyle(
        radius = 24, label = TypeStyle(weight = 500, tracking = .25f),
        hovered = ControlPaint(fill = "#3A56B4"), focused = ControlPaint(outline = "#1E326B"),
        pressed = ControlPaint(fill = "#233875"),
    ),
)

internal val AeroInterface = InterfaceStyle(
    typography = ThemeTypography(
        font = ThemeFont.Sans, heading = TypeStyle(weight = 800, tracking = -.65f),
        panelTitle = TypeStyle(weight = 700, tracking = -.3f),
        button = TypeStyle(size = 15, weight = 700), chip = TypeStyle(weight = 600),
        timerReadout = TypeStyle(weight = 800, tracking = -.5f),
    ),
    navigation = NavigationStyle(
        railWidth = 204, gap = 10, itemHeight = 73, iconSize = 23,
        layout = NavLayout.Tiles, selection = NavSelection.Outline,
        label = TypeStyle(size = 13, weight = 700, tracking = .35f),
        selectedLabel = TypeStyle(weight = 800),
        control = ControlStyle(
            radius = 18,
            normal = ControlPaint(fill = "#D7F6FF", ink = "#10445E", outline = "#A1D0DE"),
            selected = ControlPaint(fill = "#06497D", ink = "#FFFFFF", outline = "#0978A7"),
            hovered = ControlPaint(fill = "#075080", ink = "#FFFFFF", outline = "#0679AC"),
            focused = ControlPaint(outline = "#046A7F"),
            pressed = ControlPaint(fill = "#063C68", ink = "#FFFFFF"),
        ),
    ),
    overview = OverviewStyle(
        header = OverviewHeader.Stacked, totals = TotalsLayout.Tiles, gap = 8,
        title = TypeStyle(size = 25, weight = 800, tracking = -.45f),
        duration = TypeStyle(size = 28, weight = 800, tracking = -.5f),
        totalLabel = TypeStyle(size = 12, weight = 700, tracking = .3f),
        tileFinish = ThemeFinish.Glossy, markerSize = 8,
        timelineLabel = TypeStyle(font = ThemeFont.Mono, size = 11),
        trackWidth = 21, guides = TimelineGuides.Ticks,
        actionLabel = TypeStyle(size = 13, weight = 700),
        action = ControlStyle(
            radius = 18, normal = ControlPaint(fill = "#D5F5FD", ink = "#075080", outline = "#A1D0DE"),
            hovered = ControlPaint(fill = "#BFEFFA"), focused = ControlPaint(outline = "#075080"),
            pressed = ControlPaint(fill = "#AFE4F4"),
        ),
    ),
    primary = ControlStyle(
        radius = 24, normal = ControlPaint(outline = "#0A568B"),
        hovered = ControlPaint(fill = "#075080", outline = "#1285A9"),
        focused = ControlPaint(outline = "#046A7F"), pressed = ControlPaint(fill = "#063C68"),
        disabled = ControlPaint(fill = "#DCE9EC", ink = "#43616C"),
    ),
    secondary = ControlStyle(
        radius = 18, normal = ControlPaint(fill = "#ECFCFF", ink = "#075080"),
        hovered = ControlPaint(fill = "#CCF5FD"), focused = ControlPaint(outline = "#046A7F"),
        pressed = ControlPaint(fill = "#B7EBF5"),
    ),
    chip = ControlStyle(
        selected = ControlPaint(fill = "#C6F1FF", outline = "#8FD0E4"),
        hovered = ControlPaint(fill = "#D7F6FF"), focused = ControlPaint(outline = "#046A7F"),
        pressed = ControlPaint(fill = "#B7EBF5"),
    ),
    timerAdjust = ControlStyle(
        radius = 21, hovered = ControlPaint(fill = "#D3F6FF"), focused = ControlPaint(outline = "#046A7F"),
        pressed = ControlPaint(fill = "#AEEAF6"), disabled = ControlPaint(fill = "#DCE9EC", ink = "#43616C"),
    ),
)
