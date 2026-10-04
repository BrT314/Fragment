package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.Note
import com.example.ui.screens.NotesScreen
import com.example.ui.theme.FragmentsTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val sampleNotes = listOf(
      Note(
        id = 1,
        title = "What is Fragments",
        content = "A quiet personal space for thoughts and tasks.",
        updatedAt = System.currentTimeMillis(),
        isPinned = true
      )
    )

    composeTestRule.setContent {
      FragmentsTheme {
        NotesScreen(
          notes = sampleNotes,
          onNoteClick = {},
          onTogglePin = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}

