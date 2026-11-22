package org.quietinterval.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import org.quietinterval.*
import java.awt.EventQueue
import java.awt.SystemTray
import java.awt.Toolkit
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import javax.swing.JOptionPane
import javax.swing.JRootPane

internal fun interface DesktopAction {
    fun invoke(action: Int)
}

internal object MacStatus {
    val available: Boolean by lazy {
        runCatching {
            val library = checkNotNull(javaClass.getResourceAsStream("/libquietstatus.dylib"))
            val file = Files.createTempFile("quiet-status-", ".dylib")
            file.toFile().deleteOnExit()
            library.use { Files.copy(it, file, REPLACE_EXISTING) }
            System.load(file.toAbsolutePath().toString())
        }.isSuccess
    }

    external fun install(action: DesktopAction)
    external fun update(title: String, summary: String, pause: String, switchPhase: String, running: Boolean, canStart: Boolean)
    external fun configureShortcuts(enabled: Boolean)
    external fun activate()
    external fun reduceMotion(): Boolean
    external fun prepareAlerts()
    external fun alert(title: String, body: String, sound: Boolean)
}

private object IntervalIcon : Painter() {
    override val intrinsicSize = Size(32f, 32f)
    override fun DrawScope.onDraw() {
        val scale = size.minDimension
        drawCircle(Color(0xFF654AC6), scale * .48f)
        val pale = Color(0xFFF3EDFF)
        drawCircle(pale, scale * .28f, style = Stroke(scale * .045f))
        drawLine(pale, center, center.copy(y = center.y - scale * .18f), strokeWidth = scale * .047f)
        drawLine(pale, center, center.copy(x = center.x + scale * .12f), strokeWidth = scale * .047f)
    }
}

internal fun menuBarDuration(milliseconds: Long, roundUp: Boolean = false): String {
    val minutes = milliseconds / MINUTE_MS + if (roundUp && milliseconds % MINUTE_MS > 0) 1 else 0
    return if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
}

internal fun TimerFace.menuBarTime(isRunning: Boolean): String = when {
    overtime -> "+${menuBarDuration(millis)}"
    isRunning -> time
    else -> menuBarDuration(millis, roundUp = true)
}

internal fun JRootPane.configureMacTitleBar() {
    putClientProperty("apple.awt.fullWindowContent", true)
    putClientProperty("apple.awt.transparentTitleBar", true)
    putClientProperty("apple.awt.windowTitleVisible", false)
}

fun main() {
    val osName = System.getProperty("os.name")
    val onMac = osName.startsWith("Mac")
    val mac = onMac && MacStatus.available
    val traySupported = !mac && SystemTray.isSupported()
    val store = try {
        FileJournal(journalDirectory(osName))
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(
            null, "The local journal could not be locked. Close another copy of Day Dial or check its storage permissions.",
            APP_NAME, JOptionPane.ERROR_MESSAGE,
        )
        return
    }
    store.use {
        application {
            val tray = rememberTrayState()
            val alerts = remember {
                object : Alerts {
                    override fun schedule(deadline: Deadline?) {
                        if (mac && deadline != null) MacStatus.prepareAlerts()
                    }

                    override fun present(deadline: Deadline) {
                        val title = if (deadline.kind == BlockKind.Focus) "Focus target reached" else "Break target reached"
                        val description = "Keep going in overtime, or finish when you’re ready."
                        if (mac) {
                            MacStatus.alert(title, description, deadline.sound)
                        } else {
                            if (traySupported) tray.sendNotification(Notification(title, description))
                            if (deadline.sound) Toolkit.getDefaultToolkit().beep()
                        }
                    }
                }
            }
            val controller = remember { FocusController(store, alerts) }
            val journal by controller.journal.collectAsState()
            val now by controller.now.collectAsState()
            val ready by controller.ready.collectAsState()
            val active = journal.active
            val face = active?.face(now)
            val title = when {
                active == null || face == null -> APP_NAME
                face.label == active.kind.title -> "${active.kind.title}  ${face.time}"
                else -> "${active.kind.title}  ${face.time} · ${face.label}"
            }
            val pause = if (active?.runningSince == null) "Resume" else "Pause"
            val switchPhase = active?.let { journal.nextPhase(it.kind).switchLabel } ?: TimerAction.Switch.label
            var visible by remember { mutableStateOf(true) }
            var bringToFront by remember { mutableStateOf(0) }
            var registrations by remember { mutableStateOf(0) }
            val keyboard = TimerKeyboard(globalAvailable = mac, registered = registrations)
            val canStart = ready && active == null
            val running = ready && active != null
            val show = { visible = true; bringToFront++; Unit }
            val select: (TimerAction) -> Unit = {
                if (it == TimerAction.OpenTimer) show() else controller.perform(it)
            }
            val nativeAction by rememberUpdatedState<(Int) -> Unit> { code ->
                when {
                    code >= 0x1000 -> registrations = code - 0x1000
                    code == 20 -> exitApplication()
                    else -> TimerAction.entries.getOrNull(code)?.let(select)
                }
            }

            FocusHeartbeat(controller)
            if (mac) {
                val focusedToday = if (ready && active == null) {
                    val today = remember(now / MINUTE_MS) { localDay(now) }
                    remember(journal.entries, today) { menuBarDuration(journal.report(today, Period.Day).focusMillis) }
                } else null
                val status = face?.menuBarTime(isRunning = active.runningSince != null) ?: focusedToday.orEmpty()
                val summary = when {
                    focusedToday != null -> "$focusedToday focused today"
                    active != null && face != null -> "${active.kind.title} · $status" +
                        if (face.label != active.kind.title) " · ${face.label}" else ""
                    else -> APP_NAME
                }
                DisposableEffect(Unit) {
                    MacStatus.install(DesktopAction { code -> EventQueue.invokeLater { nativeAction(code) } })
                    onDispose { MacStatus.configureShortcuts(false) }
                }
                LaunchedEffect(journal.preferences.globalShortcuts, ready) {
                    MacStatus.configureShortcuts(ready && journal.preferences.globalShortcuts)
                }
                LaunchedEffect(status, summary, pause, switchPhase, canStart, running) {
                    MacStatus.update(status, summary, pause, switchPhase, running, canStart)
                }
            }
            if (traySupported) Tray(icon = IntervalIcon, state = tray, tooltip = title, onAction = show) {
                Item("Open Day Dial", onClick = show)
                Item("Start focus", enabled = canStart, onClick = { select(TimerAction.StartFocus) })
                Item("Start short break", enabled = canStart, onClick = { select(TimerAction.StartShortBreak) })
                Item("Start long break", enabled = canStart, onClick = { select(TimerAction.StartLongBreak) })
                Separator()
                Item("Subtract 5 minutes", enabled = running, onClick = { select(TimerAction.Subtract) })
                Item("Add 5 minutes", enabled = running, onClick = { select(TimerAction.Add) })
                Item(pause, enabled = running, onClick = { select(TimerAction.PauseResume) })
                Item(switchPhase, enabled = running, onClick = { select(TimerAction.Switch) })
                Item(TimerAction.Finish.label, enabled = running, onClick = { select(TimerAction.Finish) })
                Item(TimerAction.Cancel.label, enabled = running, onClick = { select(TimerAction.Cancel) })
                Separator()
                Item("Quit Day Dial", onClick = { exitApplication() })
            }
            Window(
                onCloseRequest = { if (mac || traySupported) visible = false else exitApplication() },
                visible = visible,
                title = APP_NAME,
                icon = IntervalIcon,
                state = rememberWindowState(width = 1030.dp, height = 740.dp),
                onPreviewKeyEvent = { event ->
                    val action = keyboard.localAction(event, journal.preferences.globalShortcuts)
                    if (ready && action != null) {
                        select(action)
                        true
                    } else false
                },
            ) {
                if (onMac) {
                    DisposableEffect(window) {
                        window.rootPane.configureMacTitleBar()
                        onDispose {}
                    }
                }
                LaunchedEffect(bringToFront) {
                    if (bringToFront > 0) {
                        if (mac) MacStatus.activate()
                        window.toFront()
                        window.requestFocus()
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    if (onMac) {
                        WindowDraggableArea(Modifier.fillMaxWidth().height(30.dp)) {
                            IntervalTheme { Box(Modifier.fillMaxSize().background(SurfaceColor)) }
                        }
                    }
                    QuietIntervalApp(
                        controller, modifier = Modifier.weight(1f), timerRequest = bringToFront, keyboard = keyboard,
                        prefersReducedMotion = { mac && MacStatus.reduceMotion() },
                    )
                }
            }
        }
    }
}
