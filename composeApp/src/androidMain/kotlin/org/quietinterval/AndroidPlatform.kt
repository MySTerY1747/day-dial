package org.quietinterval

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.AtomicFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

private var sharedController: FocusController? = null
private const val ANDROID_CHIME_PLAYBACK_MS = CHIME_DURATION_MS + 350L
private val audioHandler by lazy { Handler(Looper.getMainLooper()) }

fun androidFocusController(context: Context): FocusController =
    sharedController ?: FocusController(AndroidJournal(context.applicationContext), AndroidAlerts(context.applicationContext))
        .also { sharedController = it }

@Composable
fun AndroidFocusScreen(activity: Activity) {
    val controller = remember(activity) { androidFocusController(activity) }
    LaunchedEffect(controller) {
        if (Build.VERSION.SDK_INT >= 33 &&
            activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            val preferences = activity.getSharedPreferences("notification_prompt", Context.MODE_PRIVATE)
            if (!preferences.getBoolean("shown", false)) {
                controller.journal.first { it.active != null }
                preferences.edit().putBoolean("shown", true).apply()
                activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
    }
    FocusHeartbeat(controller) { activity.hasWindowFocus() }
    val backupFiles = rememberAndroidBackupFiles(activity.contentResolver)
    CompositionLocalProvider(LocalBackupFiles provides backupFiles) {
        QuietIntervalApp(controller, prefersReducedMotion = {
            Settings.Global.getFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        })
    }
}

private class AndroidJournal(context: Context) : SnapshotStore {
    private val file = AtomicFile(File(context.filesDir, "journal.json"))

    override fun read(): String? = try {
        file.readFully().decodeToString()
    } catch (error: FileNotFoundException) {
        if (file.baseFile.exists()) throw error
        null
    }

    override fun write(snapshot: String) = file.baseFile.writeAtomically(snapshot.encodeToByteArray())
}

private fun File.writeAtomically(bytes: ByteArray) {
    val destination = toPath()
    val temporary = Files.createTempFile(destination.parent, ".day-dial-", ".tmp")
    try {
        temporary.toFile().outputStream().use { output ->
            output.write(bytes)
            output.fd.sync()
        }
        Files.move(temporary, destination, ATOMIC_MOVE, REPLACE_EXISTING)
    } finally {
        Files.deleteIfExists(temporary)
    }
}

class DeadlineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            androidFocusController(context).rearmFutureAlert()
            return
        }
        val id = intent.getStringExtra("id") ?: return
        val at = intent.getLongExtra("deadline", -1)
        androidFocusController(context).systemDeadline(id, at)
    }
}

private class AndroidAlerts(private val context: Context) : Alerts {
    override val schedulesWithSystem = true

    override fun schedule(deadline: Deadline?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, DeadlineReceiver::class.java)
        PendingIntent.getBroadcast(context, 1, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
            alarms.cancel(it)
            it.cancel()
        }
        if (deadline != null) {
            intent.putExtra("id", deadline.blockId).putExtra("deadline", deadline.atMillis)
            val callback = PendingIntent.getBroadcast(context, 1, intent, PendingIntent.FLAG_IMMUTABLE)
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline.atMillis, callback)
        }
    }

    override fun present(deadline: Deadline) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!notifications.areNotificationsEnabled()) return
        val focus = deadline.kind == BlockKind.Focus
        val sound = deadline.chime?.let { runCatching { AndroidChimes.notificationUri(context, focus, it) }.getOrNull() }
        val channelId = when {
            sound == null -> "intervals_silent"
            focus -> "intervals_focus_chime"
            else -> "intervals_break_chime"
        }
        val channelName = when {
            sound == null -> "Silent focus and break alerts"
            focus -> "Focus chimes"
            else -> "Break chimes"
        }
        val importance = if (sound == null) NotificationManager.IMPORTANCE_LOW
            else notifications.getNotificationChannel("intervals")?.importance ?: NotificationManager.IMPORTANCE_DEFAULT
        notifications.createNotificationChannel(NotificationChannel(channelId, channelName, importance).apply {
            setSound(sound, AndroidChimes.attributes)
        })
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val icon = context.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_dialog_info
        val builder = Notification.Builder(context, channelId)
            .setSmallIcon(icon)
            .setContentTitle(if (focus) "Focus target reached" else "Break target reached")
            .setContentText("You’re in overtime. Finish when you’re ready.")
            .setContentIntent(launch)
            .setAutoCancel(true)
        if (sound == null) {
            builder.setGroup("day-dial-silent").setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
        }
        notifications.notify(1, builder.build())
    }

    override fun preview(chime: Chime) = AndroidChimes.play(chime)
}

private object AndroidChimes {
    val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private var playing: AudioTrack? = null

    fun notificationUri(context: Context, focus: Boolean, chime: Chime): Uri {
        // Stable channel URLs let Android play the chosen chime even when the app is in the background.
        val file = timerChimeFile(context, focus)
        val folder = checkNotNull(file.parentFile)
        check(folder.isDirectory || folder.mkdirs())
        file.writeAtomically(chime.wave())
        return Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority("${context.packageName}.timer-chimes")
            .appendPath(file.name).build()
    }

    fun play(chime: Chime) {
        val samples = chime.samples()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(CHIME_SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()
        try {
            check(track.write(samples, 0, samples.size) == samples.size)
            playing?.release()
            playing = track
            track.play()
        } catch (error: Exception) {
            if (playing === track) playing = null
            track.release()
            throw error
        }
        audioHandler.postDelayed({
            if (playing === track) {
                playing = null
                track.release()
            }
        }, ANDROID_CHIME_PLAYBACK_MS)
    }
}
