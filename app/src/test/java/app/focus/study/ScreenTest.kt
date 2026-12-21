package app.focus.study

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h840dp-notnight")
class ScreenTest {
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()

    @Test fun setupThemesAndCustomTimer() = with(screen) {
        onNodeWithContentDescription("Use dark theme").performClick()
        onNodeWithContentDescription("Use light theme").assertExists()
        onNodeWithText("Get started").performScrollTo().performClick()
        onNodeWithText("Set up access").performScrollTo().performClick()
        onNodeWithText("Not now").performClick()
        onNodeWithText("Choose apps first").performScrollTo().performClick()
        onNodeWithText("25:00").assertExists()
        onNodeWithText("Custom").performScrollTo().performClick()
        onNodeWithText("Hours").performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("24")) }
        onNodeWithText("Set duration").assertIsNotEnabled()
        onNodeWithText("Minutes").performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("0")) }
        onNodeWithText("Set duration").performScrollTo().performClick()
        onNodeWithText("24:00:00").assertExists()
        onNodeWithText("Blocking is off").assertExists()
        onNodeWithText("Apps to lock").performScrollTo().performClick()
        onNodeWithText("Search apps").assertExists()
        onNodeWithText("Done  ·  0 selected").performClick()
        onNodeWithText("24:00:00").assertExists()
        Unit
    }
}
