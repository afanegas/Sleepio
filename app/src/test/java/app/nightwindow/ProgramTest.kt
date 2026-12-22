package app.nightwindow

import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.Review
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.SleepStats
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.Stage
import app.nightwindow.domain.WindowDecision
import app.nightwindow.domain.firstWindow
import app.nightwindow.domain.nextWindow
import app.nightwindow.domain.stageOn
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramTest {
    private val today = LocalDate.of(2026, 12, 29) // A Tuesday.
    private val wake = LocalTime.of(6, 30)

    /** In bed for [inBed] minutes until [up], and asleep for [asleep] of them. */
    private fun night(daysAgo: Long, asleep: Int, inBed: Int, up: LocalTime = LocalTime.of(7, 0)): Night {
        val bed = up.minusMinutes(inBed.toLong())
        return Night(today.minusDays(daysAgo), bed, Sleep(bed, up, inBed - asleep), up, 3, 0, Sleepiness.NONE)
    }

    private fun week(asleep: Int, inBed: Int) = (0L..6L).map { night(it, asleep, inBed) }

    private fun inWindow(minutes: Int, decidedDaysAgo: Long, nights: List<Night>) = Diary(
        nights,
        Program(true, wake, listOf(WindowDecision(today.minusDays(decidedDaysAgo), minutes))),
    )

    private fun review(diary: Diary) = (diary.stageOn(today) as Stage.InWindow).review

    @Test fun `baseline counts nights of the last 14 days`() {
        val nights = listOf(night(0, 300, 480), night(13, 300, 480), night(14, 300, 480))
        assertEquals(Stage.Baseline(2), Diary(nights).stageOn(today))
    }

    @Test fun `no window before the safety check`() {
        val diary = Diary(week(375, 480))
        assertEquals(Stage.SafetyCheckDue, diary.stageOn(today))
        assertEquals(Stage.DiaryOnly, diary.copy(program = Program(false)).stageOn(today))
    }

    @Test fun `a failed safety check also hides a running window`() {
        val diary = inWindow(375, 2, week(330, 375))
        assertEquals(Stage.DiaryOnly, diary.copy(program = diary.program.copy(safeToStart = false)).stageOn(today))
    }

    @Test fun `first window from the average sleep`() {
        // The example from the plan: 6 h 15 min on average, 8 h in bed.
        val nights = listOf(360, 405, 315, 390, 345, 435, 375)
            .mapIndexed { i, asleep -> night(i.toLong(), asleep, 480) }
        val stage = Diary(nights, Program(true)).stageOn(today) as Stage.FirstWindowReady
        assertEquals(375, stage.minutes)
        assertEquals(LocalTime.of(7, 0), stage.suggestedWakeTime)
    }

    @Test fun `first window stays between 6 and 9 hours and is rounded to 15 minutes`() {
        assertEquals(360, firstWindow(SleepStats(480.0, 320.0)))
        assertEquals(375, firstWindow(SleepStats(480.0, 368.0)))
        assertEquals(540, firstWindow(SleepStats(700.0, 580.0)))
    }

    @Test fun `good sleepers need no window`() {
        val stage = Diary(week(408, 480), Program(true)).stageOn(today) // Exactly 85 %.
        assertEquals(Stage.NoWindowNeeded(SleepStats(480.0, 408.0)), stage)
    }

    @Test fun `suggested wake time ignores the weekend`() {
        val nights = (0L..6L).map {
            val weekend = today.minusDays(it).dayOfWeek.value >= 6
            night(it, 330, 480, up = if (weekend) LocalTime.of(10, 0) else LocalTime.of(6, 35))
        }
        val stage = Diary(nights, Program(true)).stageOn(today) as Stage.FirstWindowReady
        assertEquals(LocalTime.of(6, 30), stage.suggestedWakeTime)
    }

    @Test fun `bedtime is counted back from the wake time`() {
        val stage = inWindow(375, 1, emptyList()).stageOn(today) as Stage.InWindow
        assertEquals(LocalTime.of(0, 15), stage.bedTime)
        assertEquals(LocalTime.of(23, 45), stage.copy(minutes = 405).bedTime)
    }

    @Test fun `efficiency limits`() {
        assertEquals(375, nextWindow(390, 79))
        assertEquals(390, nextWindow(390, 80))
        assertEquals(390, nextWindow(390, 84))
        assertEquals(405, nextWindow(390, 85))
        assertEquals(360, nextWindow(360, 50))
        assertEquals(540, nextWindow(540, 99))
    }

    @Test fun `the review comes after 7 nights in the window`() {
        assertEquals(Review.NotYet(today.plusDays(1)), review(inWindow(375, 6, week(330, 375))))
        assertEquals(
            Review.Ready(SleepStats(375.0, 330.0), 7, 390),
            review(inWindow(375, 7, week(330, 375))),
        )
    }

    @Test fun `the review needs last night and 5 nights`() {
        val nights = week(330, 375)
        assertEquals(Review.NeedsLastNight, review(inWindow(375, 7, nights.drop(1))))
        assertEquals(Review.NeedsMoreNights(4), review(inWindow(375, 7, nights.take(4))))
        assertEquals(5, (review(inWindow(375, 7, nights.take(5))) as Review.Ready).recorded)
    }

    @Test fun `nights from before the window do not count`() {
        val old = (7L..13L).map { night(it, 100, 480) }
        val ready = review(inWindow(375, 7, week(330, 375) + old)) as Review.Ready
        assertEquals(88, ready.average.efficiency)
    }

    @Test fun `after stopping, a new first window can be offered`() {
        val diary = inWindow(375, 7, week(300, 480))
        val stopped = diary.program.copy(decisions = diary.program.decisions + WindowDecision(today, null))
        assertEquals(360, (diary.copy(program = stopped).stageOn(today) as Stage.FirstWindowReady).minutes)
    }
}
