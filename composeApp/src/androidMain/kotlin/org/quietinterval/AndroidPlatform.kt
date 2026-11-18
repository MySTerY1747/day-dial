package org.quietinterval

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.AtomicFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileNotFoundException

private var sharedController: FocusController? = null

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
    QuietIntervalApp(controller, prefersReducedMotion = {
        Settings.Global.getFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    })
}

private class AndroidJournal(context: Context) : SnapshotStore {
    private val file = AtomicFile(File(context.filesDir, "journal.json"))

    override fun read(): String? = try {
        file.readFully().decodeToString()
    } catch (error: FileNotFoundException) {
        if (file.baseFile.exists()) throw error
        null
    }

    override fun write(snapshot: String) {
        val output = file.startWrite()
        try {
            output.write(snapshot.encodeToByteArray())
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
    }
}

class DeadlineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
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
        val channel = if (deadline.sound) "intervals" else "intervals_silent"
        notifications.createNotificationChannel(NotificationChannel(
            channel, if (deadline.sound) "Focus and break alerts" else "Silent focus and break alerts",
            if (deadline.sound) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW,
        ))
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val focus = deadline.kind == BlockKind.Focus
        val icon = context.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_dialog_info
        notifications.notify(1, Notification.Builder(context, channel)
            .setSmallIcon(icon)
            .setContentTitle(if (focus) "Focus target reached" else "Break target reached")
            .setContentText("You’re in overtime. Finish when you’re ready.")
            .setContentIntent(launch)
            .setAutoCancel(true)
            .build())
    }
}
