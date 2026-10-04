package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ReminderOccurrence
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground
import com.example.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Clean Fragments-style Custom Repeat management interface.
 *
 * Allows users to add, edit, and delete independent future reminder occurrences.
 * Automatically maintains the list in chronological order.
 */
@Composable
fun TaskCustomRepeatSheet(
    isOpen: Boolean,
    occurrences: List<ReminderOccurrence>,
    onDismiss: () -> Unit,
    onSave: (List<ReminderOccurrence>) -> Unit
) {
    if (!isOpen) return

    val currentList = remember(isOpen, occurrences) {
        mutableStateListOf<ReminderOccurrence>().apply {
            addAll(occurrences.sortedBy { it.timestamp })
        }
    }

    // State for opening the date/time picker for adding or editing
    var pickerTargetOccurrenceId by remember { mutableStateOf<String?>(null) } // null = adding new
    var isPickerOpen by remember { mutableStateOf(false) }
    var pickerInitialTimestamp by remember { mutableStateOf<Long?>(null) }

    val coroutineScope = rememberCoroutineScope()
    var isSheetVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isSheetVisible = true
    }

    val requestAnimatedDismiss: () -> Unit = {
        isSheetVisible = false
        coroutineScope.launch {
            delay(280)
            onDismiss()
        }
    }

    val smoothEasing = remember { CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f) }

    Dialog(
        onDismissRequest = requestAnimatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = true) {
            requestAnimatedDismiss()
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Smooth dim overlay
            AnimatedVisibility(
                visible = isSheetVisible,
                enter = fadeIn(animationSpec = tween(durationMillis = 300, easing = smoothEasing)),
                exit = fadeOut(animationSpec = tween(durationMillis = 240, easing = smoothEasing))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = requestAnimatedDismiss
                        )
                )
            }

            // Upward sliding sheet container
            AnimatedVisibility(
                visible = isSheetVisible,
                enter = slideInVertically(
                    initialOffsetY = { fullHeight -> fullHeight },
                    animationSpec = tween(durationMillis = 360, easing = smoothEasing)
                ) + fadeIn(animationSpec = tween(durationMillis = 200, easing = smoothEasing)),
                exit = slideOutVertically(
                    targetOffsetY = { fullHeight -> fullHeight },
                    animationSpec = tween(durationMillis = 260, easing = smoothEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 200, easing = smoothEasing))
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("task_custom_repeat_sheet"),
                    color = CardWhite
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 16.dp)
                    ) {
                        // Top Navigation Header: Cancel | Repeat | Done
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = requestAnimatedDismiss,
                                modifier = Modifier.testTag("repeat_cancel_button")
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = CharcoalSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Text(
                                text = "Repeat",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CharcoalPrimary,
                                modifier = Modifier.testTag("repeat_sheet_title")
                            )

                            Button(
                                onClick = {
                                    val sorted = currentList.sortedBy { it.timestamp }
                                    onSave(sorted)
                                    requestAnimatedDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("repeat_done_button")
                            ) {
                                Text(
                                    text = "Done",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        HorizontalDivider(
                            color = DividerColor,
                            thickness = 0.8.dp
                        )

                        val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 20.dp, vertical = 20.dp)
                        ) {
                            if (currentList.isEmpty()) {
                                // Empty state
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(24.dp),
                                            color = WarmBackground,
                                            border = BorderStroke(1.dp, CardBorder),
                                            modifier = Modifier.size(64.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Repeat,
                                                    contentDescription = null,
                                                    tint = AmberAccent,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        Text(
                                            text = "No custom occurrences",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CharcoalPrimary
                                        )

                                        Spacer(modifier = Modifier.height(6.dp))

                                        Text(
                                            text = "Add specific dates and times when you want to receive reminders for this task.",
                                            fontSize = 13.sp,
                                            color = CharcoalSecondary,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 18.sp
                                        )

                                        Spacer(modifier = Modifier.height(20.dp))

                                        Button(
                                            onClick = {
                                                pickerTargetOccurrenceId = null
                                                pickerInitialTimestamp = null
                                                isPickerOpen = true
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AmberAccent,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(20.dp),
                                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                            modifier = Modifier.testTag("add_occurrence_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Add date & time",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            } else {
                                // List of custom occurrences
                                Text(
                                    text = "Scheduled Occurrences",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CharcoalSecondary,
                                    letterSpacing = 0.2.sp
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                currentList.forEachIndexed { index, occurrence ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clickable {
                                                pickerTargetOccurrenceId = occurrence.id
                                                pickerInitialTimestamp = occurrence.timestamp
                                                isPickerOpen = true
                                            }
                                            .testTag("occurrence_card_$index"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = WarmBackground,
                                        border = BorderStroke(1.dp, CardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CalendarToday,
                                                    contentDescription = null,
                                                    tint = AmberAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Text(
                                                    text = DateUtils.formatDetailedDateTime(occurrence.timestamp),
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = CharcoalPrimary
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    currentList.removeAll { it.id == occurrence.id }
                                                },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("delete_occurrence_${occurrence.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete occurrence",
                                                    tint = CharcoalTertiary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // "+ Add date and time" button
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pickerTargetOccurrenceId = null
                                            pickerInitialTimestamp = null
                                            isPickerOpen = true
                                        }
                                        .testTag("add_occurrence_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = CardWhite,
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = AmberAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Add date and time",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = AmberAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Date & 24-hour Numerical Time Picker for adding/editing an occurrence
    if (isPickerOpen) {
        TaskReminderTimePickerSheet(
            isOpen = true,
            initialTimestamp = pickerInitialTimestamp,
            title = if (pickerTargetOccurrenceId != null) "Edit Occurrence" else "Add Occurrence",
            onDismiss = { isPickerOpen = false },
            onConfirm = { timestamp ->
                val targetId = pickerTargetOccurrenceId
                if (targetId == null) {
                    // Add new occurrence
                    currentList.add(ReminderOccurrence(id = UUID.randomUUID().toString(), timestamp = timestamp))
                } else {
                    // Edit existing occurrence
                    val index = currentList.indexOfFirst { it.id == targetId }
                    if (index != -1) {
                        currentList[index] = currentList[index].copy(timestamp = timestamp)
                    }
                }
                // Sort chronologically
                val sorted = currentList.sortedBy { it.timestamp }
                currentList.clear()
                currentList.addAll(sorted)
                isPickerOpen = false
            }
        )
    }
}
