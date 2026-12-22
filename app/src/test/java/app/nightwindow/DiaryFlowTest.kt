package app.nightwindow

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Uses the real app: fills in a night, looks it up, breaks it, and deletes it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-420dpi")
class DiaryFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun click(text: String) = compose.onNodeWithText(text).performClick()

    private fun scrollAndClick(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    /** Opens the first unanswered time question and accepts the time the picker starts with. */
    private fun acceptNextTime() {
        compose.onAllNodesWithText("Set time").onFirst().performScrollTo().performClick()
        click("OK")
    }

    private fun typeMinutes(index: Int, minutes: String) =
        compose.onAllNodesWithText("Minutes")[index].performScrollTo().performTextReplacement(minutes)

    @Test fun `fill in, edit and delete a night`() {
        compose.onNodeWithText("Baseline: 0 of 7 nights").assertIsDisplayed()
        click("Fill in diary")
        compose.onNodeWithText("Save").performScrollTo().assertIsNotEnabled()

        repeat(4) { acceptNextTime() } // 23:00, 23:00, 07:00, 07:00
        typeMinutes(0, "30")
        typeMinutes(1, "0")
        scrollAndClick("4")
        scrollAndClick("A little sleepy")
        compose.onNodeWithText("Save").performScrollTo().assertIsEnabled()
        scrollAndClick("Save")

        compose.onNodeWithText("Baseline: 1 of 7 nights").assertIsDisplayed()
        compose.onAllNodesWithText("7 h 30 min").onFirst().assertIsDisplayed()

        click("History")
        compose.onNodeWithText("94%").assertIsDisplayed()
        compose.onNodeWithText("7 h 30 min asleep, 23:00 to 07:00").performClick()

        typeMinutes(0, "600")
        compose.onNodeWithText("The minutes awake are longer", substring = true).assertExists()
        compose.onNodeWithText("Save").performScrollTo().assertIsNotEnabled()

        scrollAndClick("Delete this night")
        click("Delete")
        compose.onNodeWithText("94%").assertDoesNotExist()
    }
}
