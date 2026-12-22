package app.nightwindow

import app.nightwindow.domain.Night
import app.nightwindow.domain.NightError
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.SleepStats
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.averageStats
import app.nightwindow.domain.diaryDate
import app.nightwindow.domain.findError
import app.nightwindow.domain.stats
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightTest {
    private fun night(bed: String, asleep: String, awake: Int, wake: String, up: String) = Night(
        date = LocalDate.of(2026, 12, 22),
        bedTime = LocalTime.parse(bed),
        sleep = Sleep(LocalTime.parse(asleep), LocalTime.parse(wake), awake),
        upTime = LocalTime.parse(up),
        quality = 3,
        napMinutes = 0,
        sleepiness = Sleepiness.NONE,
    )

    private fun check(night: Night, inBed: Int, asleep: Int) {
        assertNull(night.findError())
        assertEquals(SleepStats(inBed.toDouble(), asleep.toDouble()), night.stats())
    }

    @Test fun `bed before midnight, asleep before midnight`() =
        check(night("22:30", "23:00", 30, "06:00", "06:30"), inBed = 480, asleep = 390)

    @Test fun `bed before midnight, asleep after midnight`() {
        val night = night("23:00", "00:00", 60, "06:45", "07:00")
        check(night, inBed = 480, asleep = 345)
        assertEquals(72, night.stats().efficiency)
    }

    @Test fun `everything after midnight`() =
        check(night("00:15", "00:30", 0, "06:15", "06:30"), inBed = 375, asleep = 345)

    @Test fun `bed exactly at midnight`() =
        check(night("00:00", "00:00", 0, "06:00", "06:00"), inBed = 360, asleep = 360)

    @Test fun `sleepless night counts as zero sleep`() {
        val night = night("23:00", "23:00", 0, "07:00", "07:00").copy(sleep = null)
        check(night, inBed = 480, asleep = 0)
        assertEquals(0, night.stats().efficiency)
    }

    @Test fun `asleep before going to bed is rejected`() =
        assertEquals(NightError.TIMES_OUT_OF_ORDER, night("23:00", "22:50", 0, "06:00", "06:30").findError())

    @Test fun `up before waking is rejected`() =
        assertEquals(NightError.TIMES_OUT_OF_ORDER, night("23:00", "23:30", 0, "07:00", "06:30").findError())

    @Test fun `up at the same minute as going to bed is rejected`() =
        assertEquals(NightError.TIMES_OUT_OF_ORDER, night("23:00", "23:00", 0, "23:00", "23:00").findError())

    @Test fun `11 00 typed instead of 23 00 is rejected`() =
        assertEquals(NightError.TOO_LONG_IN_BED, night("11:00", "23:30", 0, "06:30", "07:00").findError())

    @Test fun `awake for longer than the night is rejected`() =
        assertEquals(NightError.AWAKE_LONGER_THAN_SLEEP, night("23:00", "23:30", 420, "06:30", "07:00").findError())

    @Test fun `average efficiency is average sleep divided by average time in bed`() {
        val average = listOf(
            night("23:00", "23:00", 0, "03:00", "03:00"), // 4 h of 4 h
            night("23:00", "23:00", 240, "07:00", "07:00"), // 4 h of 8 h
        ).averageStats()!!
        assertEquals(SleepStats(360.0, 240.0), average)
        assertEquals(67, average.efficiency)
        assertNull(emptyList<Night>().averageStats())
    }

    @Test fun `the diary day changes at 3 in the morning`() {
        val day = LocalDate.of(2026, 12, 22)
        assertEquals(day.minusDays(1), diaryDate(LocalDateTime.parse("2026-12-22T02:59:00")))
        assertEquals(day, diaryDate(LocalDateTime.parse("2026-12-22T03:00:00")))
    }
}
