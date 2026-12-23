package app.nightwindow

import app.nightwindow.domain.Days
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.PastWindow
import app.nightwindow.domain.Period
import app.nightwindow.domain.Program
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.WindowDecision
import app.nightwindow.domain.averagesIn
import app.nightwindow.domain.daysUntil
import app.nightwindow.domain.historyPoints
import app.nightwindow.domain.windowFor
import app.nightwindow.domain.withWakeTime
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryTest {
    private val day = LocalDate.of(2026, 12, 22)
    private val six = LocalTime.of(6, 0)

    private fun night(date: LocalDate, bed: LocalTime, up: LocalTime = six, slept: Boolean = true) = Night(
        date, bed, if (slept) Sleep(bed.plusMinutes(20), up.minusMinutes(10), 30) else null, up, 4,
        if (slept) Sleepiness.NONE else Sleepiness.STRONG,
    )

    @Test fun `periods are whole weeks that end on the same day`() {
        assertEquals(Days(day.minusDays(6), day), daysUntil(day, Period.WEEK.days))
        assertEquals(Days(day.minusDays(13), day.minusDays(7)), daysUntil(day, Period.WEEK.days, back = 1))
        val months = daysUntil(day, Period.FOUR_MONTHS.days).split(Period.FOUR_MONTHS.daysPerRow)
        assertEquals(4, months.size)
        assertEquals(daysUntil(day, Period.MONTH.days), months.last())
        Period.entries.forEach { assertEquals(0L, it.days % it.daysPerRow) }
    }

    @Test fun `bedtimes around midnight are averaged correctly`() {
        val nights = listOf(night(day, LocalTime.of(0, 30)), night(day.minusDays(1), LocalTime.of(23, 30)))
        val averages = checkNotNull(nights.averagesIn(daysUntil(day, 7)))
        assertEquals(12 * 60.0, averages.bed, 0.0) // midnight
        assertEquals(18 * 60.0, averages.up, 0.0) // 06:00
        assertEquals(20.0, checkNotNull(averages.toFallAsleep), 0.0)
        assertNull(nights.averagesIn(daysUntil(day, 7, back = 1)))
    }

    @Test fun `a sleepless night does not count as falling asleep at once`() {
        val nights = listOf(night(day, LocalTime.MIDNIGHT), night(day.minusDays(1), LocalTime.MIDNIGHT, slept = false))
        val averages = checkNotNull(nights.averagesIn(daysUntil(day, 7)))
        assertEquals(20.0, checkNotNull(averages.toFallAsleep), 0.0)
        assertEquals(10.0, averages.untilAsleep, 0.0)
        assertEquals(1, averages.verySleepyDays)
        assertNull(checkNotNull(nights.averagesIn(Days(day.minusDays(1), day.minusDays(1)))).toFallAsleep)
    }

    @Test fun `nights without an answer about sleeping pills are left out`() {
        val old = night(day, LocalTime.MIDNIGHT)
        val yes = old.copy(date = day.minusDays(1), sleepingPill = true)
        val no = old.copy(date = day.minusDays(2), sleepingPill = false)
        fun count(vararg nights: Night) = nights.toList().averagesIn(daysUntil(day, 7))?.nightsWithPill
        assertNull(count(old))
        assertEquals(0, count(old, no))
        assertEquals(1, count(old, no, yes))
    }

    @Test fun `every night shows the window that applied to it`() {
        val start = day.minusDays(10)
        val program = Program(true, six, listOf(WindowDecision(start, 360), WindowDecision(day.minusDays(3), 375)))
            .withWakeTime(LocalTime.of(7, 0), day.minusDays(1))
        assertNull(program.windowFor(start))
        assertEquals(PastWindow(12 * 60, 18 * 60), program.windowFor(start.plusDays(1)))
        assertEquals(PastWindow(12 * 60 - 15, 18 * 60), program.windowFor(day.minusDays(1)))
        assertEquals(PastWindow(12 * 60 + 45, 19 * 60), program.windowFor(day))
        val stopped = program.copy(decisions = program.decisions + WindowDecision(day.minusDays(1), null))
        assertNull(stopped.windowFor(day))
    }

    @Test fun `the long view has one point per week`() {
        val diary = Diary(listOf(night(day, LocalTime.MIDNIGHT)))
        val points = diary.historyPoints(daysUntil(day, Period.FOUR_MONTHS.days), Period.FOUR_MONTHS)
        assertEquals(16, points.size)
        assertEquals(1, points.last().averages?.nights)
        assertNull(points.first().averages)
    }
}
