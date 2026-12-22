package app.focus.study

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h840dp-notnight")
class PickerTest {
    @get:Rule val screen = createComposeRule()

    @Test fun selectAllIgnoresSearchAndExcludesEssentialApps() = with(screen) {
        val entries = listOf(
            AppEntry("test.video", "Video", null, false),
            AppEntry("test.reader", "Reader", null, false),
            AppEntry("test.phone", "Phone", null, true)
        )
        setContent {
            var selected by remember { mutableStateOf(emptySet<String>()) }
            Column { Picker(entries, selected, { selected = it }, {}) }
        }
        onNodeWithText("Search apps").performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Video")) }
        onNodeWithText("Reader").assertDoesNotExist()
        onNodeWithText("Select all (2)").performClick()
        onNodeWithText("Done  ·  2 selected").assertExists()
        onNodeWithContentDescription("Clear search").performClick()
        onNodeWithText("Selected (2)").performClick()
        onNodeWithText("Phone").assertDoesNotExist()
        onNodeWithText("Safe (1)").performClick()
        onNodeWithText("Phone").assertHasNoClickAction()
        onNodeWithText("All (3)").performClick()
        onNodeWithText("Reader").performClick()
        onNodeWithText("Done  ·  1 selected").assertExists()
        onNodeWithText("Clear all").performClick()
        onNodeWithText("Done  ·  0 selected").assertExists()
        Unit
    }
}
