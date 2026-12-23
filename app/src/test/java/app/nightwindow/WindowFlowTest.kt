package app.nightwindow

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.nightwindow.data.DiaryStore
import app.nightwindow.domain.Diary
import app.nightwindow.domain.Night
import app.nightwindow.domain.Program
import app.nightwindow.domain.ReminderSettings
import app.nightwindow.domain.Sleep
import app.nightwindow.domain.Sleepiness
import app.nightwindow.domain.WindowDecision
import app.nightwindow.domain.diaryDate
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Uses the real app with a prepared diary. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-420dpi")
class WindowFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private val today = diaryDate(LocalDateTime.now())
    private val store = DiaryStore(File(ApplicationProvider.getApplicationContext<Application>().filesDir, "diary.json"))

    /** Seven nights, up at 06:30. */
    private fun week(bed: LocalTime, awake: Int, sleepiness: Sleepiness = Sleepiness.NONE) = (0L..6L).map {
        val up = LocalTime.of(6, 30)
        Night(today.minusDays(it), bed, Sleep(bed, up, awake), up, 3, sleepiness)
    }

    private fun open(diary: Diary) {
        store.save(diary)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun close() = scenario.close()

    private fun scrollAndClick(text: String) {
        compose.waitForIdle()
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** For the buttons at the bottom, which don't scroll. */
    private fun click(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test fun `the introduction opens on the first start and from the settings`() {
        open(Diary())
        compose.onNodeWithText("Welcome to Nightwindow").assertIsDisplayed()
        repeat(4) { click("Next") }
        compose.onNodeWithText("Before you start").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertDoesNotExist()
        click("Start")
        assertEquals(Diary(introSeen = true), store.load())

        click("Settings")
        scrollAndClick("How Nightwindow works")
        click("Next")
        compose.onNodeWithText("Why less time in bed helps").assertIsDisplayed()
        repeat(2) {
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithText("Reminders").assertExists()
    }

    @Test fun `from the baseline to the first window`() {
        open(Diary(week(LocalTime.of(22, 30), awake = 105))) // 6 h 15 min of 8 h
        scrollAndClick("Start safety check")
        click("None of these apply")
        scrollAndClick("See my window")
        compose.onNodeWithText("00:15").assertExists()
        click("Start tonight")

        compose.onNodeWithText("Tonight").assertIsDisplayed()
        compose.onNodeWithText("00:15").assertIsDisplayed()
        compose.onNodeWithText("Weekly review on ", substring = true).assertExists()
        compose.onNodeWithText("Your sleep window starts tonight.").assertExists()
        assertEquals(
            Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today, 375))),
            store.load().program,
        )
        scrollAndClick("Undo")
        assertEquals(Program(true), store.load().program)
        compose.onNodeWithText("See my window").assertExists()
    }

    @Test fun `a condition in the safety check prevents the window`() {
        open(Diary(week(LocalTime.of(22, 30), awake = 105)))
        scrollAndClick("Start safety check")
        click("At least one applies")
        compose.onNodeWithText("Diary only").assertExists()
        compose.onNodeWithText("See my window").assertDoesNotExist()
    }

    @Test fun `weekly review makes the window longer, then it can be stopped`() {
        val program = Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today.minusDays(7), 375)))
        open(Diary(week(LocalTime.of(0, 15), awake = 45), program)) // 88 %
        scrollAndClick("Open weekly review")
        compose.onNodeWithText("15 minutes more in bed").assertExists()
        click("Go to bed at 00:00")
        compose.onNodeWithText("New bedtime 00:00, from tonight.").assertExists()
        assertEquals(WindowDecision(today, 390), store.load().program.decisions.last())
        scrollAndClick("Undo")
        assertEquals(program, store.load().program)
        compose.onNodeWithText("Undo").assertDoesNotExist()

        scrollAndClick("Open weekly review")
        click("Keep 00:15")
        compose.onNodeWithText("Your window stays the same.").assertExists()
        assertEquals(WindowDecision(today, 375), store.load().program.decisions.last())

        compose.onNodeWithText("Settings").performClick()
        scrollAndClick("Your window")
        scrollAndClick("Stop the sleep window")
        compose.onNodeWithText("Stop").performClick()
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithText("Tonight").assertDoesNotExist()
        assertEquals(WindowDecision(today, null), store.load().program.decisions.last())
    }

    @Test fun `an own bedtime must leave 6 to 9 hours`() {
        val program = Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today.minusDays(7), 375)))
        open(Diary(week(LocalTime.of(0, 15), awake = 85), program)) // 77 %
        scrollAndClick("Open weekly review")
        compose.onNodeWithText("15 minutes less in bed").assertExists()
        click("Own bedtime")
        compose.onNodeWithContentDescription("Own bedtime: 5 minutes later").performClick()
        compose.onNodeWithText("That is 5 h 55 min in bed. You can choose 6 to 9 hours.").assertExists()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        repeat(2) { compose.onNodeWithContentDescription("Own bedtime: 5 minutes earlier").performClick() }
        click("Save")
        compose.onNodeWithText("New bedtime 00:25, from tonight.").assertExists()
        assertEquals(WindowDecision(today, 365), store.load().program.decisions.last())
    }

    @Test fun `three very sleepy days bring a longer window in the review`() {
        val program = Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today.minusDays(7), 375)))
        open(Diary(week(LocalTime.of(0, 15), awake = 85, Sleepiness.STRONG), program))
        scrollAndClick("Open weekly review")
        compose.onNodeWithText("30 minutes more in bed").assertExists()
        compose.onNodeWithText("Very sleepy on 7 of 7 days").assertExists()
        compose.onNodeWithText("Your sleep efficiency").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Tonight").assertExists()
        assertEquals(program, store.load().program)
    }

    @Test fun `nodding off brings a warning and a longer window`() {
        val program = Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today.minusDays(4), 375)))
        open(Diary(week(LocalTime.of(0, 15), awake = 45, Sleepiness.DANGEROUS), program))
        scrollAndClick("Make my window 30 minutes longer")
        assertEquals(WindowDecision(today, 405), store.load().program.decisions.last())
        compose.onNodeWithText("23:45").assertExists()
        compose.onNodeWithText("Take care today").assertExists() // The warning stays for today.
        compose.onNodeWithText("Make my window 30 minutes longer").assertDoesNotExist()
    }

    @Test fun `finish and start reviews again`() {
        val decisions = listOf(WindowDecision(today.minusDays(14), 360), WindowDecision(today.minusDays(7), 375))
        open(Diary(week(LocalTime.of(0, 15), awake = 45), Program(true, LocalTime.of(6, 30), decisions)))
        scrollAndClick("Open weekly review")
        scrollAndClick("Finish with this window")
        compose.onNodeWithText("You have found your window", substring = true).assertExists()
        assertEquals(WindowDecision(today, 375, finished = true), store.load().program.decisions.last())

        compose.onNodeWithText("Settings").performClick()
        scrollAndClick("Your window")
        scrollAndClick("Start weekly reviews again")
        assertEquals(WindowDecision(today, 375), store.load().program.decisions.last())
    }

    @Test fun `restoring a backup asks first`() {
        val backup = Diary(week(LocalTime.of(22, 30), awake = 105))
        val current = Diary(backup.nights.take(2))
        open(current)
        fun read(bytes: ByteArray) = scenario.onActivity {
            ViewModelProvider(it)[DiaryViewModel::class.java].readBackup { bytes.inputStream() }
        }
        compose.onNodeWithText("Settings").performClick()

        read("something else".toByteArray())
        compose.waitUntil(5_000) { compose.onAllNodesWithText("not a readable", substring = true).fetchSemanticsNodes().isNotEmpty() }

        read(DiaryStore.encode(backup))
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Replace").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Replace your diary (2 nights) with this backup (7 nights)?", substring = true).assertExists()
        assertEquals(current, store.load())
        compose.onNodeWithText("Replace").performClick()
        compose.waitForIdle()
        assertEquals(backup, store.load())
    }

    @Test fun `switching reminders on`() {
        open(Diary(program = Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today, 375)))))
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithContentDescription("Fill in the diary").performClick()
        scrollAndClick("Time to wind down")
        assertEquals(ReminderSettings(morningTime = LocalTime.of(7, 0), bedtime = true), store.load().reminders)
        compose.onNodeWithText("At 23:45, 30 min before bed").assertExists()

        scrollAndClick("Fill in the diary")
        compose.onNodeWithContentDescription("Diary reminder: 15 minutes later").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("At 07:15, if it is still empty").assertExists()
        compose.onNodeWithContentDescription("Fill in the diary").performClick()
        assertEquals(ReminderSettings(morningTime = null, bedtime = true), store.load().reminders)
    }

    @Test fun `the wake time can be changed in steps or typed`() {
        open(Diary(program = Program(true, LocalTime.of(6, 30), listOf(WindowDecision(today, 375)))))
        compose.onNodeWithText("Settings").performClick()
        scrollAndClick("Wake time")
        compose.onNodeWithContentDescription("Wake time: 5 minutes earlier").performClick()
        compose.onNodeWithText("Your bedtime moves from 00:15 to 00:10. The length stays 6 h 15 min.").assertExists()
        assertEquals(LocalTime.of(6, 30), store.load().program.wakeTime)

        compose.onNode(hasText("06:25") and hasClickAction()).performClick()
        compose.waitForIdle()
        // The blinking cursor of the fields never comes to rest, so the clock is moved by hand.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Type the time").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("07")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("OK").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Your bedtime moves from 00:15 to 01:10.", substring = true).assertExists()
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        assertEquals(LocalTime.of(7, 25), store.load().program.wakeTime)
    }

    @Test fun `about shows the version and opens the releases in the browser`() {
        open(Diary(introSeen = true))
        val app = ApplicationProvider.getApplicationContext<Application>()
        val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        compose.onNodeWithText("Settings").performClick()
        scrollAndClick("About Nightwindow")
        compose.onNodeWithText("Version $version").assertExists()
        shadowOf(app).clearNextStartedActivities()
        scrollAndClick("See the newest version")
        assertEquals("https://github.com/afanegas/nightwindow/releases/latest", shadowOf(app).nextStartedActivity.dataString)
        scrollAndClick("Code and all versions")
        assertEquals("https://github.com/afanegas/nightwindow", shadowOf(app).nextStartedActivity.dataString)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Reminders").assertExists()
    }

    @Test fun `saving a backup remembers the date`() {
        val diary = Diary(week(LocalTime.of(22, 30), awake = 105))
        open(diary)
        compose.onNodeWithText("Settings").performClick()
        compose.onNodeWithText("Keep a copy outside this phone").assertExists()
        val file = ByteArrayOutputStream()
        scenario.onActivity { ViewModelProvider(it)[DiaryViewModel::class.java].saveBackup { file } }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Last saved today").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(diary.copy(lastBackup = today), store.load())
        assertEquals(diary.copy(lastBackup = today), DiaryStore.decodeBackup(file.toByteArray()))
    }

    @Test fun `a night from before the question about sleeping pills can be corrected`() {
        val old = week(LocalTime.of(22, 30), awake = 105)
        open(Diary(old))
        scrollAndClick("Last night")
        compose.onNodeWithText("Not answered").assertExists()
        scrollAndClick("Sleepy the day before")
        scrollAndClick("Very sleepy")
        click("Done")
        click("Save")
        assertEquals(old.first().copy(sleepiness = Sleepiness.STRONG), store.load().nights.first())
    }

    @Test fun `history goes from months to a single night`() {
        val up = LocalTime.of(6, 30)
        fun night(daysAgo: Long, awake: Int) =
            Night(today.minusDays(daysAgo), LocalTime.of(22, 30), Sleep(LocalTime.of(22, 30), up, awake), up, 3, Sleepiness.NONE)
        open(Diary((0L..6L).map { night(it, 48) } + (7L..13L).map { night(it, 96) } + night(30, 144)))
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("10 points higher than the week before").assertExists()
        compose.onNodeWithText("+48 min").assertExists()

        compose.onNodeWithText("4 months").performClick()
        compose.onNodeWithText("Your nights, average per week").assertExists()
        compose.onNodeWithText("70%").performScrollTo().performClick() // the month before
        compose.onNodeWithText("Month").assertIsSelected()
        compose.onNodeWithText("Average of 1 night").assertExists()
        compose.onAllNodesWithText("70%").onLast().performScrollTo().performClick()
        compose.onNodeWithText("Week").assertIsSelected()
        scrollAndClick("5 h 36 min asleep, 22:30 to 06:30")
        compose.onNodeWithText("Is this right?").assertExists()

        // Closing the night leads back to the same week.
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Week").assertIsSelected()
        compose.onNodeWithContentDescription("Later").assertIsEnabled()
    }
}
