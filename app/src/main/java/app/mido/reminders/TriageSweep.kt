package app.mido.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.mido.MainActivity
import app.mido.data.AppDatabase
import app.mido.data.Triage
import java.time.LocalTime

/** Once a day, asks about tasks that are still just a title: "Did you forget to categorize this?" */
object TriageSweep {
    private const val ID_BASE = 800_000

    fun notificationId(taskId: Long) = ID_BASE + (taskId % 100_000).toInt()

    suspend fun run(context: Context) {
        if (Triage.isQuietHour(LocalTime.now().hour)) return
        val dao = AppDatabase.get(context).taskDao()
        val now = System.currentTimeMillis()
        for (t in dao.getOpen()) {
            if (!Triage.shouldAsk(t, now)) continue
            // Ask again tomorrow unless the answer comes back as "No" (or the task gets a date or place).
            dao.update(t.copy(triageSnoozedUntil = now + Triage.ASK_AFTER_MS))
            val nid = notificationId(t.id)
            Notifications.showSuggestion(
                context, nid,
                title = "Did you forget to categorize this?",
                text = t.title,
                icon = android.R.drawable.ic_menu_agenda,
                actions = listOf(
                    "No" to action(context, NotificationActionReceiver.ACTION_TRIAGE_NO, t.id, nid),
                    "Snooze" to action(context, NotificationActionReceiver.ACTION_TRIAGE_SNOOZE, t.id, nid),
                    "Fix" to fix(context, t.id, nid),
                ),
                contentIntent = fix(context, t.id, nid),
            )
        }
    }

    private fun action(context: Context, action: String, taskId: Long, nid: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, nid + action.hashCode(),
            Intent(context, NotificationActionReceiver::class.java).setAction(action)
                .putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun fix(context: Context, taskId: Long, nid: Int): PendingIntent =
        PendingIntent.getActivity(
            context, nid,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_EDIT_TASK, taskId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
