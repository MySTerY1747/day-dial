package org.quietinterval

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSLibraryDirectory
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
        ) {
            controller.refresh()
            controller.rearmFutureAlert()
        }
        onDispose { center.removeObserver(observer) }
    }
    FocusHeartbeat(controller)
    val presenter = LocalUIViewController.current
    val backupFiles = remember(presenter) { IosBackupFiles(presenter) }
    CompositionLocalProvider(LocalBackupFiles provides backupFiles) {
        QuietIntervalApp(controller, prefersReducedMotion = { UIAccessibilityIsReduceMotionEnabled() })
    }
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

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosAlerts : Alerts {
    override val schedulesWithSystem = true
    private val center = UNUserNotificationCenter.currentNotificationCenter()
    private var scheduled: Deadline? = null
    private var initialized = false
    private var scheduleRevision = 0L
    private var previewPlayer: AVAudioPlayer? = null

    override fun schedule(deadline: Deadline?) {
        if (initialized && scheduled == deadline) return
        initialized = true
        scheduled = deadline
        val revision = ++scheduleRevision
        center.removePendingNotificationRequestsWithIdentifiers(listOf("quiet-interval-deadline"))
        if (deadline == null) return
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ ->
            dispatch_async(dispatch_get_main_queue()) {
                if (revision != scheduleRevision) return@dispatch_async
                if (!granted) {
                    initialized = false
                    return@dispatch_async
                }
                val remaining = deadline.atMillis - Clock.System.now().toEpochMilliseconds()
                if (remaining > 0) {
                    add(deadline, UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
                        (remaining / 1_000.0).coerceAtLeast(1.0), false,
                    ))
                } else if (remaining >= -DEADLINE_GRACE_MS) add(deadline, null)
            }
        }
    }

    override fun present(deadline: Deadline) {
        add(deadline, null)
    }

    override fun preview(chime: Chime) {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, error = null)
        val player = AVAudioPlayer(data = chime.wave().asData(), error = null)
        previewPlayer?.stop()
        previewPlayer = player
        player.play()
    }

    private fun add(deadline: Deadline, trigger: UNNotificationTrigger?) {
        val focus = deadline.kind == BlockKind.Focus
        val content = UNMutableNotificationContent().apply {
            setTitle(if (focus) "Focus target reached" else "Break target reached")
            setBody("You’re in overtime. Finish when you’re ready.")
            deadline.chime?.let { chime -> notificationSound(chime)?.let(::setSound) }
        }
        val request = UNNotificationRequest.requestWithIdentifier("quiet-interval-deadline", content, trigger)
        center.addNotificationRequest(request, null)
    }

    private fun notificationSound(chime: Chime): UNNotificationSound? = runCatching {
        val manager = NSFileManager.defaultManager
        val library = checkNotNull(manager.URLForDirectory(NSLibraryDirectory, NSUserDomainMask, null, true, null))
        val folder = checkNotNull(library.URLByAppendingPathComponent("Sounds", isDirectory = true))
        val name = "day-dial-v1-${chime.tone.name.lowercase()}-${chime.volume}.wav"
        val path = checkNotNull(folder.URLByAppendingPathComponent(name)?.path)
        if (!manager.fileExistsAtPath(path)) {
            check(manager.createDirectoryAtURL(folder, withIntermediateDirectories = true, attributes = null, error = null))
            check(chime.wave().asData().writeToFile(path, atomically = true))
        }
        UNNotificationSound.soundNamed(name)
    }.getOrNull()

    private fun ByteArray.asData(): NSData = usePinned {
        NSData.create(bytes = it.addressOf(0), length = size.toULong())
    }
}
