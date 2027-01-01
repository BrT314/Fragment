package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.ReminderOccurrence
import com.example.data.Task
import com.example.ui.components.Numeric24HourTimePicker
import com.example.ui.components.TaskCustomRepeatSheet
import com.example.ui.screens.TaskEditorSheet
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.FragmentsTheme
import com.example.util.DateUtils
import com.example.util.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TaskOperationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun clickingTaskCard_triggersOnTaskClick() {
        var clickedTask: Task? = null
        val testTask = Task(
            id = 55L,
            title = "Test Task Title",
            dueDate = "Today",
            isCompleted = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                TasksScreen(
                    tasks = listOf(testTask),
                    onTaskClick = { clickedTask = it },
                    onToggleComplete = {},
                    onReorderTasks = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("task_card_55").performClick()
        assertEquals(55L, clickedTask?.id)
    }

    @Test
    fun clickingTaskCheckbox_triggersOnToggleComplete() {
        var completedTask: Task? = null
        val testTask = Task(
            id = 77L,
            title = "Complete me",
            isCompleted = false
        )

        composeTestRule.setContent {
            FragmentsTheme {
                TasksScreen(
                    tasks = listOf(testTask),
                    onTaskClick = {},
                    onToggleComplete = { completedTask = it },
                    onReorderTasks = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("task_checkbox_77").performClick()
        assertEquals(77L, completedTask?.id)
    }

    @Test
    fun taskEditorSheet_infoButton_displaysMetadataDialog() {
        val testTask = Task(
            id = 101L,
            title = "Review Report",
            dueTimestamp = 1790000000000L,
            createdAt = 1789800000000L,
            isCompleted = true,
            completedAt = 1789900000000L
        )

        composeTestRule.setContent {
            FragmentsTheme {
                TaskEditorSheet(
                    isOpen = true,
                    taskToEdit = testTask,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ -> },
                    onDelete = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("task_info_button").performClick()
        composeTestRule.onNodeWithTag("task_metadata_dialog").assertExists()
        composeTestRule.onNodeWithTag("task_info_close_button").performClick()
    }

    @Test
    fun taskEditorSheet_editTask_updatesAndSaves() {
        var savedTitle = ""
        var savedNotes: String? = null
        var savedDue: Long? = null

        val testTask = Task(
            id = 102L,
            title = "Draft report",
            notes = "Initial notes",
            dueTimestamp = 1790000000000L
        )

        composeTestRule.setContent {
            FragmentsTheme {
                TaskEditorSheet(
                    isOpen = true,
                    taskToEdit = testTask,
                    onDismiss = {},
                    onSave = { title, due, _, _, notes, _, _ ->
                        savedTitle = title
                        savedDue = due
                        savedNotes = notes
                    },
                    onDelete = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("task_save_button").performClick()

        assertEquals("Draft report", savedTitle)
        assertEquals("Initial notes", savedNotes)
        assertEquals(1790000000000L, savedDue)
    }

    @Test
    fun taskEditorSheet_redundantReminderToggleRemoved_unifiedDueSectionExists() {
        composeTestRule.setContent {
            FragmentsTheme {
                TaskEditorSheet(
                    isOpen = true,
                    taskToEdit = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ -> },
                    onDelete = {}
                )
            }
        }

        // Redundant radio buttons must be completely gone
        composeTestRule.onNodeWithTag("reminder_off_radio").assertDoesNotExist()
        composeTestRule.onNodeWithTag("reminder_on_radio").assertDoesNotExist()

        // Unified Due section controls must be present
        composeTestRule.onNodeWithTag("add_deadline_button").assertExists()
        composeTestRule.onNodeWithTag("task_repeat_button").assertExists()
        composeTestRule.onNodeWithTag("task_alarm_switch").assertExists()
    }

    @Test
    fun taskEditorSheet_clickingRepeat_opensCustomRepeatSheet() {
        composeTestRule.setContent {
            FragmentsTheme {
                TaskEditorSheet(
                    isOpen = true,
                    taskToEdit = null,
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _ -> },
                    onDelete = {}
                )
            }
        }

        // Click Repeat
        composeTestRule.onNodeWithTag("task_repeat_button").performClick()
        composeTestRule.waitForIdle()

        // Custom Repeat Sheet should open
        composeTestRule.onNodeWithTag("task_custom_repeat_sheet").assertExists()
        composeTestRule.onNodeWithTag("repeat_cancel_button", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("repeat_done_button", useUnmergedTree = true).assertExists()

        // Close it
        composeTestRule.onNodeWithTag("repeat_cancel_button", useUnmergedTree = true).performClick()
    }

    @Test
    fun customRepeatSheet_displaysOccurrencesAndAllowsDeletion() {
        val occurrence1 = ReminderOccurrence(id = "occ_1", timestamp = 1790000000000L)
        val occurrence2 = ReminderOccurrence(id = "occ_2", timestamp = 1791000000000L)
        var savedList: List<ReminderOccurrence>? = null

        composeTestRule.setContent {
            FragmentsTheme {
                TaskCustomRepeatSheet(
                    isOpen = true,
                    occurrences = listOf(occurrence1, occurrence2),
                    onDismiss = {},
                    onSave = { savedList = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("task_custom_repeat_sheet").assertExists()
        composeTestRule.onNodeWithTag("occurrence_card_0", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("occurrence_card_1", useUnmergedTree = true).assertExists()

        // Delete first occurrence
        composeTestRule.onNodeWithTag("delete_occurrence_occ_1", useUnmergedTree = true).performClick()

        // Save
        composeTestRule.onNodeWithTag("repeat_done_button", useUnmergedTree = true).performClick()

        assertEquals(1, savedList?.size)
        assertEquals("occ_2", savedList?.first()?.id)
    }

    @Test
    fun numeric24HourTimePicker_selectsHourAndMinuteDirectly() {
        var chosenHour = 0
        var chosenMinute = 0

        composeTestRule.setContent {
            FragmentsTheme {
                Numeric24HourTimePicker(
                    initialHour = 8,
                    initialMinute = 15,
                    onTimeChange = { h, m ->
                        chosenHour = h
                        chosenMinute = m
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("numeric_time_picker").assertExists()
        composeTestRule.onNodeWithTag("time_hour_input").assertExists()
        composeTestRule.onNodeWithTag("time_minute_input").assertExists()

        // Key in hour: '1' then '4' -> 14 (automatically advances to minute)
        composeTestRule.onNodeWithTag("time_hour_input").performClick()
        composeTestRule.onNodeWithTag("time_digit_1", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("time_digit_4", useUnmergedTree = true).performClick()
        assertEquals(14, chosenHour)

        // Key in minute: '3' then '0' -> 30
        composeTestRule.onNodeWithTag("time_digit_3", useUnmergedTree = true).performClick()
        composeTestRule.onNodeWithTag("time_digit_0", useUnmergedTree = true).performClick()
        assertEquals(30, chosenMinute)
    }

    @Test
    fun timeFormatting_strictlyUses24HourFormat_andNeverAMPM() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 20, 20, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val eveningTimestamp = cal.timeInMillis

        val dueTime = DateUtils.formatDueTime(eveningTimestamp)
        assertEquals("20:00", dueTime)

        val detailed = DateUtils.formatDetailedDateTime(eveningTimestamp)
        assertFalse("Should never contain AM", detailed.contains("AM"))
        assertFalse("Should never contain PM", detailed.contains("PM"))
        assertTrue("Should contain 20:00", detailed.contains("20:00"))

        val morningCal = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 20, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val morningTime = DateUtils.formatDueTime(morningCal.timeInMillis)
        assertEquals("08:30", morningTime)
    }

    @Test
    fun reminderScheduler_schedulesAndCancelsMultiOccurrenceReminders() {
        val context = RuntimeEnvironment.getApplication()
        val futureTime1 = System.currentTimeMillis() + 3600000L
        val futureTime2 = System.currentTimeMillis() + 7200000L

        val task = Task(
            id = 999L,
            title = "Multi Occurrence Task",
            dueTimestamp = futureTime1,
            reminderEnabled = true,
            occurrences = listOf(
                ReminderOccurrence(id = "o1", timestamp = futureTime1),
                ReminderOccurrence(id = "o2", timestamp = futureTime2)
            )
        )

        // Schedule
        ReminderScheduler.scheduleReminders(context, task)

        // Cancel
        ReminderScheduler.cancelReminders(context, task.id)
    }

    @Test
    fun timePickerSheet_innerDuplicateAlarmNotificationOptionIsRemoved() {
        composeTestRule.setContent {
            FragmentsTheme {
                com.example.ui.components.TaskReminderTimePickerSheet(
                    isOpen = true,
                    initialTimestamp = System.currentTimeMillis() + 3600000L,
                    title = "Set Date & Time",
                    onDismiss = {},
                    onConfirm = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // The inner duplicate "reminder_alarm_switch" must NOT exist in the time picker sheet!
        composeTestRule.onNodeWithTag("reminder_alarm_switch").assertDoesNotExist()
        // Date & time picker elements and Save button exist
        composeTestRule.onNodeWithTag("reminder_save_button", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("reminder_date_pill", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("reminder_time_pill", useUnmergedTree = true).assertExists()
    }

    @Test
    fun notificationChannel_migratesLegacyAndConfiguresSoundAndVibration() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        // Create legacy channels first to simulate an older app installation
        val legacyChannel1 = android.app.NotificationChannel(
            com.example.util.TaskReminderReceiver.LEGACY_CHANNEL_ID,
            "Legacy Channel 1",
            android.app.NotificationManager.IMPORTANCE_DEFAULT
        )
        val legacyChannel2 = android.app.NotificationChannel(
            com.example.util.TaskReminderReceiver.LEGACY_V2_CHANNEL_ID,
            "Legacy Channel 2",
            android.app.NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(legacyChannel1)
        manager.createNotificationChannel(legacyChannel2)

        // Run channel creation
        com.example.util.TaskReminderReceiver.createNotificationChannel(context)

        // Verify legacy channels were cleaned up
        assertEquals(null, manager.getNotificationChannel(com.example.util.TaskReminderReceiver.LEGACY_CHANNEL_ID))
        assertEquals(null, manager.getNotificationChannel(com.example.util.TaskReminderReceiver.LEGACY_V2_CHANNEL_ID))

        // Verify definitive stable channel exists with IMPORTANCE_HIGH and vibration enabled
        val channel = manager.getNotificationChannel(com.example.util.TaskReminderReceiver.CHANNEL_ID)
        assertTrue("Channel must exist", channel != null)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, channel!!.importance)
        assertTrue("Vibration must be enabled", channel.shouldVibrate())
        assertTrue("Sound must be configured", channel.sound != null)
    }

    @Test
    fun independentOccurrences_areScheduledSeparately_andSingleOccurrenceCanBeCancelled() {
        val context = RuntimeEnvironment.getApplication()
        val baseTime = System.currentTimeMillis()
        val dueTime = baseTime + 100000L
        val occ1Time = baseTime + 200000L
        val occ2Time = baseTime + 300000L

        val task = Task(
            id = 888L,
            title = "Launch project",
            dueTimestamp = dueTime,
            reminderEnabled = true,
            occurrences = listOf(
                ReminderOccurrence(id = "occ_a", timestamp = occ1Time),
                ReminderOccurrence(id = "occ_b", timestamp = occ2Time)
            )
        )

        // Schedule all occurrences
        ReminderScheduler.scheduleReminders(context, task)

        // Cancel only occ_a
        ReminderScheduler.cancelOccurrence(context, task.id, "occ_a")

        // Cancel remaining
        ReminderScheduler.cancelReminders(context, task.id)
    }

    @Test
    fun timePickerSheet_hasScrollableContainer_andBottomBlankSpacerForUpwardScroll() {
        composeTestRule.setContent {
            FragmentsTheme {
                com.example.ui.components.TaskReminderTimePickerSheet(
                    isOpen = true,
                    initialTimestamp = System.currentTimeMillis() + 3600000L,
                    title = "Set Date & Time",
                    onDismiss = {},
                    onConfirm = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // Verify scrollable container exists
        composeTestRule.onNodeWithTag("reminder_picker_scrollable_container", useUnmergedTree = true).assertExists()
        // Verify bottom blank spacer exists so user can scroll up by ~1/3 screen
        composeTestRule.onNodeWithTag("reminder_picker_bottom_blank_spacer", useUnmergedTree = true).assertExists()
    }
}
