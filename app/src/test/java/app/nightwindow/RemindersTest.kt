package app.nightwindow

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.nightwindow.data.DiaryStore
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.Reminder
import app.nightwindow.domain.ReminderSettings
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.WindowDecision
import app.nightwindow.domain.diaryDate
import app.nightwindow.domain.nextTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemindersTest {
    private val day = LocalDate.of(2026, 12, 22)
    private val wake = LocalTime.of(6, 30)

    private fun night(date: LocalDate) =
        Night(date, LocalTime.of(23, 0), null, LocalTime.of(7, 0), 1, Sleepiness.NONE)

    private fun diary(windowMinutes: Int?, vararg nights: LocalDate, since: LocalDate = day) = Diary(
        nights.map(::night),
        Program(true, wake, listOf(WindowDecision(since, windowMinutes))),
        ReminderSettings(morningTime = LocalTime.of(7, 0), bedtime = true),
    )

    @Test fun `morning reminder skips days that are filled in`() {
        val before = day.atTime(6, 0)
        assertEquals(day.atTime(7, 0), diary(375).nextTime(Reminder.MORNING, before))
        assertEquals(day.plusDays(1).atTime(7, 0), diary(375, day).nextTime(Reminder.MORNING, before))
        assertEquals(day.plusDays(1).atTime(7, 0), diary(375).nextTime(Reminder.MORNING, day.atTime(7, 0)))
    }

    @Test fun `bedtime reminder comes 30 minutes before the bedtime`() {
        // 6 h 15 min: bed at 00:15. 6 h 30 min: bed at 00:00. Both reminders come before midnight.
        assertEquals(day.atTime(23, 45), diary(375).nextTime(Reminder.BEDTIME, day.atTime(20, 0)))
        assertEquals(day.atTime(23, 30), diary(390).nextTime(Reminder.BEDTIME, day.atTime(20, 0)))
        // 6 h: bed at 00:30, so the reminder is at midnight.
        assertEquals(day.plusDays(1).atTime(0, 0), diary(360).nextTime(Reminder.BEDTIME, day.atTime(20, 0)))
    }

    @Test fun `no reminders when switched off or without a window`() {
        val now = day.atTime(12, 0)
        assertNull(diary(375).copy(reminders = ReminderSettings()).nextTime(Reminder.MORNING, now))
        assertNull(diary(375).copy(reminders = ReminderSettings()).nextTime(Reminder.BEDTIME, now))
        assertNull(diary(null).nextTime(Reminder.BEDTIME, now))
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val shownNotifications get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    private fun receive(action: String) = ReminderReceiver().onReceive(app, Intent(action))

    @Test fun `a due reminder is shown and the next ones are set`() {
        val today = diaryDate(LocalDateTime.now())
        DiaryStore.of(app).save(diary(375, since = today))
        receive(Reminder.BEDTIME.name)
        assertEquals(
            listOf("Bed from 00:15, once you are sleepy. Time to wind down."),
            shownNotifications.map { it.extras.getString("android.text") },
        )
        assertEquals(2, shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }

    @Test fun `a morning reminder is not shown once the diary is filled in`() {
        val today = diaryDate(LocalDateTime.now())
        DiaryStore.of(app).save(diary(375, today, since = today))
        receive(Reminder.MORNING.name)
        assertEquals(0, shownNotifications.size)
    }

    @Test fun `after a restart the alarms are set without showing anything`() {
        DiaryStore.of(app).save(diary(375, since = diaryDate(LocalDateTime.now())))
        receive(Intent.ACTION_BOOT_COMPLETED)
        assertEquals(0, shownNotifications.size)
        assertEquals(2, shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }
}
