package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.Note
import com.example.ui.screens.NoteEditorSheet
import com.example.ui.screens.NotesScreen
import com.example.ui.theme.FragmentsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoteOperationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun clickingNoteCard_triggersOnNoteClick() {
        var clickedNote: Note? = null
        val testNote = Note(
            id = 42L,
            title = "Test Fragment",
            content = "Detailed thought content",
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NotesScreen(
                    notes = listOf(testNote),
                    onNoteClick = { clickedNote = it },
                    onTogglePin = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("note_card_42").performClick()
        assertEquals(42L, clickedNote?.id)
    }

    @Test
    fun noteEditorSheet_displaysTrashCan_andCallsOnDelete() {
        var deletedNote: Note? = null
        val testNote = Note(
            id = 88L,
            title = "Note to Delete",
            content = "This should be deleted",
            updatedAt = System.currentTimeMillis()
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NoteEditorSheet(
                    isOpen = true,
                    noteToEdit = testNote,
                    onDismiss = {},
                    onSave = { _, _, _ -> },
                    onDelete = { deletedNote = it }
                )
            }
        }

        // Verify trash can icon is present and clickable
        composeTestRule.onNodeWithTag("note_delete_button").performClick()
        assertEquals(88L, deletedNote?.id)
    }

    @Test
    fun clickingPinButton_togglesPin() {
        var pinnedNote: Note? = null
        val testNote = Note(
            id = 15L,
            title = "Pin Test",
            content = "Content to pin",
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NotesScreen(
                    notes = listOf(testNote),
                    onNoteClick = {},
                    onTogglePin = { pinnedNote = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("pin_note_15").performClick()
        assertEquals(15L, pinnedNote?.id)
    }

    @Test
    fun notesScreen_displaysPinnedAndOtherNotesSections() {
        val pinnedNote = Note(
            id = 1L,
            title = "Pinned Note",
            content = "Pinned Content",
            updatedAt = System.currentTimeMillis(),
            isPinned = true
        )
        val otherNote = Note(
            id = 2L,
            title = "Unpinned Note",
            content = "Other Content",
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NotesScreen(
                    notes = listOf(pinnedNote, otherNote),
                    onNoteClick = {},
                    onTogglePin = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("section_pinned_header").assertExists()
        composeTestRule.onNodeWithTag("section_other_notes_header").assertExists()
        composeTestRule.onNodeWithTag("note_card_1").assertExists()
        composeTestRule.onNodeWithTag("note_card_2").assertExists()
    }

    @Test
    fun untitledNote_displaysContentPreviewWithoutUntitledPlaceholder() {
        val untitledNote = Note(
            id = 10L,
            title = "",
            content = "First line of my thought",
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NotesScreen(
                    notes = listOf(untitledNote),
                    onNoteClick = {},
                    onTogglePin = {}
                )
            }
        }

        // Title tag should not exist for untitled note
        composeTestRule.onNodeWithTag("note_title_10", useUnmergedTree = true).assertDoesNotExist()
        // Content preview should be displayed
        composeTestRule.onNodeWithTag("note_content_10", useUnmergedTree = true).assertExists()
    }

    @Test
    fun emptyNote_displaysEmptyNotePlaceholder() {
        val emptyNote = Note(
            id = 20L,
            title = "",
            content = "",
            updatedAt = System.currentTimeMillis(),
            isPinned = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NotesScreen(
                    notes = listOf(emptyNote),
                    onNoteClick = {},
                    onTogglePin = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("note_empty_placeholder_20", useUnmergedTree = true).assertExists()
    }

    @Test
    fun noteEditorSheet_displaysTagButton_andOpensTagDialog() {
        val testNote = Note(
            id = 55L,
            title = "Tagged Note",
            content = "Testing tag button",
            updatedAt = System.currentTimeMillis()
        )

        composeTestRule.setContent {
            FragmentsTheme {
                NoteEditorSheet(
                    isOpen = true,
                    noteToEdit = testNote,
                    onDismiss = {},
                    onSave = { _, _, _ -> },
                    availableTags = listOf(
                        com.example.data.Tag(id = 1L, name = "movie"),
                        com.example.data.Tag(id = 2L, name = "study")
                    ),
                    initialSelectedTagIds = listOf(1L)
                )
            }
        }

        // Verify tag button exists
        composeTestRule.onNodeWithTag("note_tag_button").assertExists().performClick()
        // Verify tag dialog opens
        composeTestRule.onNodeWithTag("tag_selector_dialog").assertExists()
        composeTestRule.onNodeWithTag("new_tag_input").assertExists()
        composeTestRule.onNodeWithTag("tag_chip_1").assertExists()
        composeTestRule.onNodeWithTag("tag_chip_2").assertExists()
    }
}
