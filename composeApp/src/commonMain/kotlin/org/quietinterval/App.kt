package org.quietinterval

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun FocusHeartbeat(controller: FocusController, foregroundAlert: () -> Boolean = { false }) {
    val journal by controller.journal.collectAsState()
    val isRunning = journal.active?.runningSince != null
    val deliverInForeground by rememberUpdatedState(foregroundAlert)
    LaunchedEffect(controller, isRunning) {
        while (true) {
            controller.refresh(foregroundAlert = deliverInForeground())
            delay(if (isRunning) 225 else 3_000)
        }
    }
}

@Composable
fun QuietIntervalApp(
    controller: FocusController,
    modifier: Modifier = Modifier,
    timerRequest: Int = 0,
    keyboard: TimerKeyboard? = null,
    prefersReducedMotion: () -> Boolean = { false },
    menuBarAvailable: Boolean = false,
) {
    val journal by controller.journal.collectAsState()
    val now by controller.now.collectAsState()
    val problem by controller.problem.collectAsState()
    val ready by controller.ready.collectAsState()
    var page by remember { mutableStateOf(Page.Timer) }
    val today = remember(now / 60_000) { localDay(now) }
    LaunchedEffect(timerRequest) { if (timerRequest > 0) page = Page.Timer }

    IntervalTheme(journal.preferences.theme) {
        BoxWithConstraints(
            modifier.fillMaxSize().background(Paper).windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            ThemeBackdrop()
            val pride = LocalBuiltinTheme.current == BuiltinTheme.Pride
            val navigation = ThemeInterface.navigation
            val railWidth = navigation.railWidth.dp
            val sidebar = maxWidth >= maxOf(840.dp, railWidth + 664.dp)
            val body: @Composable (Modifier) -> Unit = { viewport ->
                key(page) {
                    BoxWithConstraints(viewport) {
                        val viewportHeight = maxHeight
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BoxWithConstraints(Modifier.widthIn(max = 1080.dp).fillMaxWidth()) {
                                val wide = maxWidth >= 750.dp
                                val margin = if (wide) 30.dp else 16.dp
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = margin)
                                        .padding(top = if (sidebar) 27.dp else 14.dp, bottom = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(if (wide) 19.dp else 13.dp),
                                ) {
                                    if (problem != null) {
                                        Row(
                                            Modifier.fillMaxWidth().clip(ControlShape).background(OvertimeTint).padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(problem.orEmpty(), Modifier.weight(1f), color = Ink, fontSize = 14.sp)
                                            if (!ready) TextButton(onClick = controller::load) { Text("Retry") }
                                        }
                                    }
                                    if (ready || page == Page.Settings) when (page) {
                                        Page.Timer -> TimerPage(controller, journal, now, today, wide, viewportHeight, prefersReducedMotion) {
                                            page = Page.Journal
                                        }
                                        Page.Journal -> JournalPage(controller, journal, today, now, wide)
                                        Page.Settings -> SettingsPage(controller, journal, wide, keyboard, menuBarAvailable, ready)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (sidebar) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(railWidth).fillMaxHeight().navigationSurface().padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(17.dp),
                    ) {
                        Wordmark(Modifier.padding(vertical = 9.dp, horizontal = 3.dp))
                        if (pride) PrideFlagStrip(Modifier.fillMaxWidth().height(13.dp))
                        Navigation(page, vertical = true) { page = it }
                        if (pride) {
                            Box(
                                Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                PrideLineup(Modifier.fillMaxWidth().wrapContentHeight(unbounded = true), rail = true)
                            }
                        }
                    }
                    VerticalDivider(color = Line)
                    body(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().navigationSurface().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Wordmark() }
                    Box(Modifier.fillMaxWidth().navigationSurface().padding(start = 12.dp, end = 12.dp, bottom = 7.dp)) {
                        Navigation(page, vertical = false) { page = it }
                    }
                    if (pride) {
                        PrideFlagStrip(Modifier.fillMaxWidth().height(9.dp))
                        if (page == Page.Timer) {
                            PrideLineup(Modifier.fillMaxWidth().padding(horizontal = 9.dp), rail = false)
                        }
                    }
                    HorizontalDivider(color = Line)
                    body(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}
