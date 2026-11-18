package org.quietinterval.desktop

import androidx.compose.runtime.*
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
    external fun update(title: String, primary: String, canFinish: Boolean, canBreak: Boolean, canToggle: Boolean)
    external fun activate()
    external fun alert(title: String, body: String, sound: Boolean)
}

private object IntervalIcon : Painter() {
    override val intrinsicSize = Size(32f, 32f)
    override fun DrawScope.onDraw() {
        val scale = size.minDimension
        drawCircle(Color(0xFF305742), scale * .48f)
        val pale = Color(0xFFE4EAD6)
        drawCircle(pale, scale * .28f, style = Stroke(scale * .045f))
        drawLine(pale, center, center.copy(y = center.y - scale * .18f), strokeWidth = scale * .047f)
        drawLine(pale, center, center.copy(x = center.x + scale * .12f), strokeWidth = scale * .047f)
    }
}

fun main() {
    val osName = System.getProperty("os.name")
    val mac = osName.startsWith("Mac") && MacStatus.available
    val traySupported = !mac && SystemTray.isSupported()
    val store = try {
        FileJournal(journalDirectory(osName))
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(
            null, "The local journal could not be locked. Close another copy of Quiet Interval or check its storage permissions.",
            "Quiet Interval", JOptionPane.ERROR_MESSAGE,
        )
        return
    }
    store.use {
        application {
            val tray = rememberTrayState()
            val alerts = remember {
                object : Alerts {
                    override fun present(deadline: Deadline) {
                        val title = if (deadline.kind == BlockKind.Focus) "Focus target reached" else "Break complete"
                        val description = if (deadline.kind == BlockKind.Focus)
                            "Keep going in overtime, or finish when you’re ready." else "Your next focus block is ready when you are."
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
            val title = if (face == null) "Quiet Interval" else "${face.label}  ${face.time}"
            val breakDone = active != null && active.kind != BlockKind.Focus && active.expired(now)
            val primary = when {
                active == null -> "Start untitled focus"
                active.runningSince == null -> "Resume"
                else -> "Pause"
            }
            var visible by remember { mutableStateOf(true) }
            var bringToFront by remember { mutableStateOf(0) }
            val show = { visible = true; bringToFront++; Unit }
            val select: (Int) -> Unit = {
                val snapshot = controller.journal.value
                val block = snapshot.active
                when (it) {
                    0 -> show()
                    1 -> if (block == null) {
                        controller.start(BlockKind.Focus, snapshot.preferences.focusMinutes)
                    } else controller.togglePause()
                    2 -> if (block != null) {
                        if (block.kind == BlockKind.Focus) controller.finish(block.id) else controller.discard(block.id)
                    }
                    3 -> if (block == null) {
                        val kind = snapshot.suggestedBreak ?: BlockKind.ShortBreak
                        controller.start(kind, snapshot.preferences.duration(kind))
                    }
                    4 -> exitApplication()
                }
            }
            val action by rememberUpdatedState(select)

            FocusHeartbeat(controller)
            if (mac) {
                DisposableEffect(Unit) {
                    MacStatus.install(DesktopAction { command -> EventQueue.invokeLater { action(command) } })
                    onDispose { }
                }
                LaunchedEffect(title, primary, active != null, breakDone, ready) {
                    MacStatus.update(title, primary, ready && active != null, ready && active == null, ready && !breakDone)
                }
            }
            if (traySupported) Tray(icon = IntervalIcon, state = tray, tooltip = title, onAction = show) {
                Item("Open Quiet Interval", onClick = show)
                Item(primary, enabled = ready && !breakDone, onClick = { select(1) })
                Item("Finish current block", enabled = active != null, onClick = { select(2) })
                Item("Start break", enabled = ready && active == null, onClick = { select(3) })
                Separator()
                Item("Quit Quiet Interval", onClick = { select(4) })
            }
            Window(
                onCloseRequest = { if (mac || traySupported) visible = false else exitApplication() },
                visible = visible,
                title = "Quiet Interval",
                icon = IntervalIcon,
                state = rememberWindowState(width = 1100.dp, height = 780.dp),
            ) {
                LaunchedEffect(bringToFront) {
                    if (bringToFront > 0) {
                        if (mac) MacStatus.activate()
                        window.toFront()
                        window.requestFocus()
                    }
                }
                QuietIntervalApp(controller)
            }
        }
    }
}
