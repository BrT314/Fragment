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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private enum class PickerTab {
    DATE,
    TIME
}

/**
 * Task reminder date and time selection sheet.
 *
 * Uses official AndroidX Jetpack Compose Material 3 DatePicker and a direct numerical
 * 24-hour time input component (Numeric24HourTimePicker).
 * Absolutely no clock-hand dragging, strictly 24-hour time format (00–23:00–59),
 * never displays AM/PM, styled seamlessly in Fragments design language.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskReminderTimePickerSheet(
    isOpen: Boolean,
    initialTimestamp: Long?,
    title: String = "Set Date & Time",
    onDismiss: () -> Unit,
    onConfirm: (timestamp: Long) -> Unit
) {
    if (!isOpen) return

    val initialCal = remember(isOpen, initialTimestamp) {
        Calendar.getInstance().apply {
            if (initialTimestamp != null) {
                timeInMillis = initialTimestamp
            } else {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
    }

    var activeTab by remember { mutableStateOf(PickerTab.DATE) }

    // Store selected year, month (0-11), day
    var selectedYear by remember { mutableStateOf(initialCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableStateOf(initialCal.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }

    // Store selected hour (0-23) and minute (0-59)
    var selectedHour by remember { mutableStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableStateOf(initialCal.get(Calendar.MINUTE)) }

    // Material 3 DatePickerState initialized to the UTC midnight corresponding to selected local date
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = remember(initialCal) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(initialCal.get(Calendar.YEAR), initialCal.get(Calendar.MONTH), initialCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
    )

    // Listen to DatePicker selections and mode toggles
    var previousDisplayMode by remember { mutableStateOf(datePickerState.displayMode) }
    LaunchedEffect(datePickerState) {
        snapshotFlow { Pair(datePickerState.displayMode, datePickerState.selectedDateMillis) }.collect { (currentMode, utcMillis) ->
            if (utcMillis != null) {
                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    timeInMillis = utcMillis
                }
                selectedYear = utcCal.get(Calendar.YEAR)
                selectedMonth = utcCal.get(Calendar.MONTH)
                selectedDay = utcCal.get(Calendar.DAY_OF_MONTH)

                if (currentMode == DisplayMode.Input) {
                    datePickerState.displayedMonthMillis = getMonthStartUtc(utcMillis)
                }
            }

            if (previousDisplayMode == DisplayMode.Input && currentMode == DisplayMode.Picker) {
                val targetMillis = datePickerState.selectedDateMillis ?: Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(selectedYear, selectedMonth, selectedDay)
                }.timeInMillis.also { fallback ->
                    datePickerState.selectedDateMillis = fallback
                }
                datePickerState.displayedMonthMillis = getMonthStartUtc(targetMillis)
            }
            previousDisplayMode = currentMode
        }
    }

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

            // Full-screen upward sliding sheet container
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
                        .testTag("task_reminder_picker_sheet"),
                    color = CardWhite
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 16.dp)
                    ) {
                        // Top Navigation Header: Cancel | Title | Save
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = requestAnimatedDismiss,
                                modifier = Modifier.testTag("reminder_cancel_button")
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = CharcoalSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Text(
                                text = title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CharcoalPrimary
                            )

                            Button(
                                onClick = {
                                    val resultCal = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, selectedYear)
                                        set(Calendar.MONTH, selectedMonth)
                                        set(Calendar.DAY_OF_MONTH, selectedDay)
                                        set(Calendar.HOUR_OF_DAY, selectedHour)
                                        set(Calendar.MINUTE, selectedMinute)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    onConfirm(resultCal.timeInMillis)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("reminder_save_button")
                            ) {
                                Text(
                                    text = "Save",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        HorizontalDivider(
                            color = DividerColor,
                            thickness = 0.8.dp
                        )

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            val containerHeight = maxHeight
                            val density = LocalDensity.current
                            var contentHeightPx by remember { mutableStateOf(0) }
                            val contentHeightDp = with(density) { contentHeightPx.toDp() }

                            // Target approximately one-third of the screen / container height
                            val oneThirdScreenHeight = if (containerHeight > 0.dp) containerHeight / 3 else 240.dp

                            // Ensure that even when the content fits entirely within the viewport,
                            // the user can still swipe/scroll up by ~1/3 screen of blank content.
                            val bottomBlankSpace = if (contentHeightDp > 0.dp) {
                                (containerHeight + oneThirdScreenHeight - contentHeightDp).coerceAtLeast(oneThirdScreenHeight)
                            } else {
                                oneThirdScreenHeight
                            }

                            val scrollState = rememberScrollState()

                            LaunchedEffect(activeTab) {
                                scrollState.scrollTo(0)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 20.dp)
                                    .padding(top = 16.dp)
                                    .testTag("reminder_picker_scrollable_container")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { contentHeightPx = it.height }
                                ) {
                                    // Date & Time Segmented Control
                                    val displayDateCal = Calendar.getInstance().apply {
                                        set(Calendar.YEAR, selectedYear)
                                        set(Calendar.MONTH, selectedMonth)
                                        set(Calendar.DAY_OF_MONTH, selectedDay)
                                    }
                                    val formattedDate = SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH).format(displayDateCal.time)
                                    val formattedTime = String.format(Locale.ENGLISH, "%02d:%02d", selectedHour, selectedMinute)

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = WarmBackground,
                                        border = BorderStroke(1.dp, CardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            // Date Segment
                                            val isDateActive = activeTab == PickerTab.DATE
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isDateActive) CardWhite else Color.Transparent)
                                                    .then(
                                                        if (isDateActive) Modifier.border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                                                        else Modifier
                                                    )
                                                    .clickable {
                                                        activeTab = PickerTab.DATE
                                                        val targetMillis = datePickerState.selectedDateMillis ?: Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                                            clear()
                                                            set(selectedYear, selectedMonth, selectedDay)
                                                        }.timeInMillis
                                                        datePickerState.displayedMonthMillis = getMonthStartUtc(targetMillis)
                                                    }
                                                    .padding(vertical = 12.dp, horizontal = 8.dp)
                                                    .testTag("reminder_date_pill"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.CalendarToday,
                                                        contentDescription = "Select reminder date",
                                                        tint = if (isDateActive) AmberAccent else CharcoalTertiary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = formattedDate,
                                                        fontSize = 14.sp,
                                                        fontWeight = if (isDateActive) FontWeight.SemiBold else FontWeight.Medium,
                                                        color = if (isDateActive) CharcoalPrimary else CharcoalSecondary
                                                    )
                                                }
                                            }

                                            // Time Segment (Always 24-Hour)
                                            val isTimeActive = activeTab == PickerTab.TIME
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isTimeActive) CardWhite else Color.Transparent)
                                                    .then(
                                                        if (isTimeActive) Modifier.border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                                                        else Modifier
                                                    )
                                                    .clickable { activeTab = PickerTab.TIME }
                                                    .padding(vertical = 12.dp, horizontal = 8.dp)
                                                    .testTag("reminder_time_pill"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.AccessTime,
                                                        contentDescription = "Select reminder time",
                                                        tint = if (isTimeActive) AmberAccent else CharcoalTertiary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = formattedTime,
                                                        fontSize = 14.sp,
                                                        fontWeight = if (isTimeActive) FontWeight.SemiBold else FontWeight.Medium,
                                                        color = if (isTimeActive) CharcoalPrimary else CharcoalSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Main Interactive Area
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = CardWhite,
                                        border = BorderStroke(1.dp, CardBorder)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (activeTab == PickerTab.DATE) {
                                                DatePicker(
                                                    state = datePickerState,
                                                    title = null,
                                                    headline = null,
                                                    showModeToggle = true,
                                                    colors = DatePickerDefaults.colors(
                                                        containerColor = CardWhite,
                                                        titleContentColor = CharcoalPrimary,
                                                        headlineContentColor = CharcoalPrimary,
                                                        weekdayContentColor = CharcoalTertiary,
                                                        subheadContentColor = CharcoalSecondary,
                                                        yearContentColor = CharcoalPrimary,
                                                        currentYearContentColor = AmberAccent,
                                                        selectedYearContentColor = Color.White,
                                                        selectedYearContainerColor = AmberAccent,
                                                        dayContentColor = CharcoalPrimary,
                                                        selectedDayContentColor = Color.White,
                                                        selectedDayContainerColor = AmberAccent,
                                                        todayDateBorderColor = AmberAccent,
                                                        todayContentColor = AmberAccent,
                                                        dividerColor = DividerColor
                                                    ),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                // Direct Numerical 24-Hour Time Picker (No clock hand)
                                                Numeric24HourTimePicker(
                                                    initialHour = selectedHour,
                                                    initialMinute = selectedMinute,
                                                    onTimeChange = { h, m ->
                                                        selectedHour = h
                                                        selectedMinute = m
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }

                                // Blank space of approx 1/3 screen height so the page can scroll up smoothly
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(bottomBlankSpace)
                                        .testTag("reminder_picker_bottom_blank_spacer")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getMonthStartUtc(timeInMillis: Long): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        this.timeInMillis = timeInMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}
