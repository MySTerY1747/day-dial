package org.quietinterval

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIViewController
import platform.UserNotifications.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.time.Clock

fun mainViewController(): UIViewController = ComposeUIViewController {
    val controller = remember { IosRuntime.controller }
    DisposableEffect(controller) {
        val center = NSNotificationCenter.defaultCenter
        val observer = center.addObserverForName(
            UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue,
        ) { controller.refresh() }
        onDispose { center.removeObserver(observer) }
    }
    FocusHeartbeat(controller)
    QuietIntervalApp(controller, prefersReducedMotion = { UIAccessibilityIsReduceMotionEnabled() })
}

private object IosRuntime {
    val controller by lazy { FocusController(IosJournal(), IosAlerts()) }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosJournal : SnapshotStore {
    private fun journalPath(): String {
        val parent = checkNotNull(NSFileManager.defaultManager.URLForDirectory(
            NSApplicationSupportDirectory, NSUserDomainMask, null, true, null,
        ))
        return checkNotNull(parent.URLByAppendingPathComponent("journal.json")?.path)
    }

    override fun read(): String? {
        val path = journalPath()
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        return checkNotNull(NSString.create(contentsOfFile = path, encoding = NSUTF8StringEncoding, error = null)).toString()
    }

    override fun write(snapshot: String) {
        val text = NSString.create(string = snapshot)
        check(text.writeToFile(journalPath(), atomically = true, encoding = NSUTF8StringEncoding, error = null))
    }
}

private class IosAlerts : Alerts {
    override val schedulesWithSystem = true
    private val center = UNUserNotificationCenter.currentNotificationCenter()
    private var scheduled: Deadline? = null
    private var initialized = false

    override fun schedule(deadline: Deadline?) {
        if (initialized && scheduled == deadline) return
        initialized = true
        scheduled = deadline
        center.removePendingNotificationRequestsWithIdentifiers(listOf("quiet-interval-deadline"))
        if (deadline == null) return
        withPermission {
            if (scheduled != deadline) return@withPermission
            val seconds = (deadline.atMillis - Clock.System.now().toEpochMilliseconds()) / 1_000.0
            if (seconds > 0) add(deadline, UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(seconds.coerceAtLeast(1.0), false))
        }
    }

    override fun present(deadline: Deadline) {
        add(deadline, null)
    }

    private fun withPermission(action: () -> Unit) {
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ ->
            if (granted) dispatch_async(dispatch_get_main_queue()) { action() }
        }
    }

    private fun add(deadline: Deadline, trigger: UNNotificationTrigger?) {
        val focus = deadline.kind == BlockKind.Focus
        val content = UNMutableNotificationContent().apply {
            setTitle(if (focus) "Focus target reached" else "Break target reached")
            setBody("You’re in overtime. Finish when you’re ready.")
            if (deadline.sound) setSound(UNNotificationSound.defaultSound)
        }
        val request = UNNotificationRequest.requestWithIdentifier("quiet-interval-deadline", content, trigger)
        center.addNotificationRequest(request, null)
    }
}
