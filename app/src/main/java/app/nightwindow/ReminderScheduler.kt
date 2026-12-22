package app.nightwindow

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import app.nightwindow.data.DiaryStore
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Reminder
import app.nightwindow.domain.hasEntryFor
import app.nightwindow.domain.nextTime
import app.nightwindow.domain.reminderText
import java.time.LocalDateTime
import java.time.ZoneId

private const val CHANNEL = "reminders"

class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    /** Sets both alarms for the current diary. Safe to call at any time. */
    fun schedule(diary: Diary) {
        val now = LocalDateTime.now()
        Reminder.entries.forEach { reminder ->
            val alarm = alarmIntent(reminder)
            val next = diary.nextTime(reminder, now)
            if (next == null) {
                alarms.cancel(alarm)
                return@forEach
            }
            val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarm)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarm)
            }
        }
        if (diary.hasEntryFor(now)) notifications.cancel(Reminder.MORNING.ordinal)
    }

    fun show(reminder: Reminder, diary: Diary) {
        val text = diary.reminderText(reminder, LocalDateTime.now()) ?: return
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApp = PendingIntent.getActivity(
            context,
            reminder.ordinal,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN_DIARY, reminder == Reminder.MORNING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_today)
            .setContentTitle(if (reminder == Reminder.MORNING) "Good morning" else "Tonight")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        notifications.notify(reminder.ordinal, notification)
    }

    private fun alarmIntent(reminder: Reminder) = PendingIntent.getBroadcast(
        context,
        reminder.ordinal,
        Intent(context, ReminderReceiver::class.java).setAction(reminder.name),
        PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Shows a due reminder, and sets the alarms again after a restart, an update or a clock change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduler = ReminderScheduler(context)
        val diary = DiaryStore.of(context).load()
        Reminder.entries.find { it.name == intent.action }?.let { scheduler.show(it, diary) }
        scheduler.schedule(diary)
    }
}
