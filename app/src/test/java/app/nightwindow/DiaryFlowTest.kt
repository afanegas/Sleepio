package app.nightwindow

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Uses the real app to fill in, correct and delete nights. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-420dpi")
class DiaryFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun scrollAndClick(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun adjust(description: String) = compose.onNodeWithContentDescription(description).performScrollTo().performClick()

    private fun typeOwnMinutes(minutes: String) {
        scrollAndClick("Enter my own number")
        compose.onNodeWithText("My own number").performTextInput(minutes)
    }

    private fun assertShown(text: String) = compose.onNodeWithText(text).assertExists()

    @Before fun skipIntroduction() {
        click("Skip") // Leads to the warnings on the last page.
        compose.waitForIdle()
        click("Start")
        compose.waitForIdle()
    }

    @Test fun `fill in, correct and delete a night`() {
        compose.onNodeWithText("Sleep as you usually do. 0 of 7 recorded.").assertIsDisplayed()
        click("Fill in diary")
        adjust("To bed: 15 minutes later")
        adjust("To bed: 5 minutes earlier")
        click("It was 23:10")

        compose.onNodeWithText("Next").assertIsNotEnabled()
        click("20 min")
        click("Next")
        typeOwnMinutes("35")
        click("Next")
        adjust("Woke up for good: 5 minutes later") // moves getting up along
        adjust("Got out of bed: 5 minutes later")
        click("Next")
        click("Good")
        scrollAndClick("A little sleepy")
        compose.onNodeWithText("Next").assertIsNotEnabled()
        scrollAndClick("Yes")
        click("Next")
        assertShown("Sleeping pill")
        assertShown("Yes")

        // 23:30 to 07:05 without 35 minutes, in bed until 07:10
        assertShown("7 h asleep, 88% of your time in bed")
        assertShown("07:05")
        click("Save")
        compose.onNodeWithText("Sleep as you usually do. 1 of 7 recorded.").assertIsDisplayed()
        compose.onNodeWithText("7 h 00 min asleep, 23:10 to 07:10").assertExists()

        click("History")
        assertShown("Nights with sleeping pill")
        scrollAndClick("7 h 00 min asleep, 23:10 to 07:10")
        scrollAndClick("Awake in the night")
        click("Not at all")
        compose.onNodeWithContentDescription("Back").performClick() // undoes the correction
        assertShown("35 min")
        scrollAndClick("Awake in the night")
        compose.onNodeWithText("My own number").performTextClearance()
        compose.onNodeWithText("Done").assertIsNotEnabled()
        compose.onNodeWithText("My own number").performTextInput("600")
        click("Done")
        compose.onNodeWithText("The minutes awake are longer", substring = true).assertExists()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        scrollAndClick("Awake in the night")
        scrollAndClick("Not at all")
        click("Done")
        compose.onNodeWithText("Save").assertIsEnabled()

        scrollAndClick("Delete this night")
        click("Delete")
        compose.onNodeWithText("88%").assertDoesNotExist()
    }

    @Test fun `the clock dial can be used for every time`() {
        click("Fill in diary")
        click("23:00")
        click("OK")
        click("It was 23:00")
    }

    @Test fun `a sleepless night skips the questions about sleep`() {
        click("Fill in diary")
        click("It was 23:00")
        scrollAndClick("I didn't sleep at all")
        click("Next")
        compose.onNodeWithText("Woke up for good").assertDoesNotExist()
        click("Next")
        click("Very bad")
        scrollAndClick("No")
        scrollAndClick("Not sleepy")
        click("Next")
        assertShown("Didn't sleep")

        // Taking it back asks for the missing answer.
        click("Fell asleep")
        click("30 min")
        click("Done")
        assertShown("How long were you awake during the night?")
        click("Not at all")
        click("Done")
        assertShown("7 h 30 min asleep, 94% of your time in bed")
    }

    @Test fun `the morning reminder opens the first question`() {
        compose.activityRule.scenario.onActivity {
            InstrumentationRegistry.getInstrumentation()
                .callActivityOnNewIntent(it, Intent().putExtra(EXTRA_OPEN_DIARY, true))
        }
        assertShown("When did you go to bed?")
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        click("Cancel")
        assertShown("Sleep as you usually do. 0 of 7 recorded.")
    }
}
