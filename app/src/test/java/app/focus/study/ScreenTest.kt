package app.focus.study

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h840dp-night")
class ScreenTest {
    @get:Rule val screen = createAndroidComposeRule<MainActivity>()

    @Test fun setupPresetsAndWheelBottomSheet() = with(screen) {
        onNodeWithContentDescription("Use dark theme").assertDoesNotExist()
        onNodeWithContentDescription("Use light theme").assertDoesNotExist()
        onNodeWithText("Get started").performClick()
        onNodeWithText("Set up access").performClick()
        onNodeWithText("Not now").performClick()
        onNodeWithText("Choose apps first").performClick()
        onNodeWithText("Choose apps").assertExists()
        onNodeWithText("Done  ·  0 selected").performClick()
        // Default & 3 clean presets
        onNodeWithText("01:00:00").assertExists()
        onNodeWithText("2 min").assertExists()
        onNodeWithText("5 min").assertExists()
        onNodeWithText("60 min").assertExists()
        onNodeWithText("25 min").assertDoesNotExist()
        onNodeWithText("5 min").performClick()
        onNodeWithText("05:00").assertExists()
        // iOS-style wheel bottom sheet with quick preset
        onNodeWithText("Custom").performClick()
        onNodeWithText("Custom duration").assertExists()
        onNodeWithText("1.5h").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("1 hr 30 min").assertExists()
        onNodeWithText("Set duration").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("01:30:00").assertExists()
        onNodeWithText("Custom (1 hr 30 min)").assertExists()
        onNodeWithText("Blocking is off — enable accessibility access").assertExists()
        Unit
    }
}
