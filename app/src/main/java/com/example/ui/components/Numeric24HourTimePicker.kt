package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.WarmBackground
import java.util.Calendar
import java.util.Locale

enum class ActiveTimeField {
    HOUR,
    MINUTE
}

/**
 * Direct numerical 24-hour time picker.
 *
 * Provides a clean [ HH ] : [ MM ] interface where tapping hour allows direct
 * 00–23 entry and tapping minute allows direct 00–59 entry.
 * Strictly 24-hour, no AM/PM, no dragging clock hands.
 */
@Composable
fun Numeric24HourTimePicker(
    initialHour: Int,
    initialMinute: Int,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var hour by remember(initialHour) { mutableStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember(initialMinute) { mutableStateOf(initialMinute.coerceIn(0, 59)) }
    var activeField by remember { mutableStateOf(ActiveTimeField.HOUR) }

    var hourBuffer by remember { mutableStateOf<String?>(null) }
    var minuteBuffer by remember { mutableStateOf<String?>(null) }

    val notifyChange = { newHour: Int, newMinute: Int ->
        hour = newHour.coerceIn(0, 23)
        minute = newMinute.coerceIn(0, 59)
        onTimeChange(hour, minute)
    }

    LaunchedEffect(hour, minute) {
        onTimeChange(hour, minute)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("numeric_time_picker")
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // [ HH ] : [ MM ] Display Cards
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 12.dp)
        ) {
            // Hour Box
            val isHourActive = activeField == ActiveTimeField.HOUR
            val hourBorderColor by animateColorAsState(
                targetValue = if (isHourActive) AmberAccent else CardBorder,
                label = "hour_border"
            )
            val hourBgColor by animateColorAsState(
                targetValue = if (isHourActive) AmberAccent.copy(alpha = 0.08f) else WarmBackground,
                label = "hour_bg"
            )

            Box(
                modifier = Modifier
                    .size(width = 84.dp, height = 68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(hourBgColor)
                    .border(
                        width = if (isHourActive) 2.dp else 1.dp,
                        color = hourBorderColor,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            activeField = ActiveTimeField.HOUR
                            hourBuffer = null
                        }
                    )
                    .testTag("time_hour_input"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.ENGLISH, "%02d", hour),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isHourActive) AmberAccent else CharcoalPrimary,
                    letterSpacing = 0.5.sp
                )
            }

            // Colon separator
            Text(
                text = ":",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalPrimary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            // Minute Box
            val isMinuteActive = activeField == ActiveTimeField.MINUTE
            val minuteBorderColor by animateColorAsState(
                targetValue = if (isMinuteActive) AmberAccent else CardBorder,
                label = "minute_border"
            )
            val minuteBgColor by animateColorAsState(
                targetValue = if (isMinuteActive) AmberAccent.copy(alpha = 0.08f) else WarmBackground,
                label = "minute_bg"
            )

            Box(
                modifier = Modifier
                    .size(width = 84.dp, height = 68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(minuteBgColor)
                    .border(
                        width = if (isMinuteActive) 2.dp else 1.dp,
                        color = minuteBorderColor,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            activeField = ActiveTimeField.MINUTE
                            minuteBuffer = null
                        }
                    )
                    .testTag("time_minute_input"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.ENGLISH, "%02d", minute),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isMinuteActive) AmberAccent else CharcoalPrimary,
                    letterSpacing = 0.5.sp
                )
            }
        }

        // Subtitle guide
        Text(
            text = if (activeField == ActiveTimeField.HOUR) "Enter Hour (00–23)" else "Enter Minute (00–59)",
            fontSize = 12.sp,
            color = CharcoalSecondary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Quick preset chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickTimeChip(label = "Now") {
                val now = Calendar.getInstance()
                notifyChange(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
                hourBuffer = null
                minuteBuffer = null
            }
            Spacer(modifier = Modifier.width(6.dp))
            QuickTimeChip(label = "+15m") {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    add(Calendar.MINUTE, 15)
                }
                notifyChange(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            }
            Spacer(modifier = Modifier.width(6.dp))
            QuickTimeChip(label = "+30m") {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    add(Calendar.MINUTE, 30)
                }
                notifyChange(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            }
            Spacer(modifier = Modifier.width(6.dp))
            QuickTimeChip(label = "+1h") {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    add(Calendar.HOUR_OF_DAY, 1)
                }
                notifyChange(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Numeric Keypad Grid (3x4)
        val handleDigitPress = { digit: Int ->
            if (activeField == ActiveTimeField.HOUR) {
                if (hourBuffer == null) {
                    if (digit > 2) {
                        // Single digit hour like 3..9 -> set to 03..09 and advance to minute
                        notifyChange(digit, minute)
                        hourBuffer = null
                        activeField = ActiveTimeField.MINUTE
                    } else {
                        // 0, 1, or 2 -> buffer it
                        hourBuffer = digit.toString()
                        notifyChange(digit, minute)
                    }
                } else {
                    // Second digit
                    val full = (hourBuffer + digit).toIntOrNull() ?: digit
                    if (full in 0..23) {
                        notifyChange(full, minute)
                    } else {
                        notifyChange(digit, minute)
                    }
                    hourBuffer = null
                    activeField = ActiveTimeField.MINUTE
                }
            } else {
                // MINUTE entry
                if (minuteBuffer == null) {
                    if (digit > 5) {
                        // 6..9 -> set to 06..09
                        notifyChange(hour, digit)
                        minuteBuffer = null
                    } else {
                        minuteBuffer = digit.toString()
                        notifyChange(hour, digit)
                    }
                } else {
                    val full = (minuteBuffer + digit).toIntOrNull() ?: digit
                    if (full in 0..59) {
                        notifyChange(hour, full)
                    } else {
                        notifyChange(hour, digit)
                    }
                    minuteBuffer = null
                }
            }
        }

        val handleBackspace = {
            if (activeField == ActiveTimeField.MINUTE) {
                if (minuteBuffer != null) {
                    minuteBuffer = null
                    notifyChange(hour, 0)
                } else {
                    notifyChange(hour, 0)
                    activeField = ActiveTimeField.HOUR
                }
            } else {
                if (hourBuffer != null) {
                    hourBuffer = null
                    notifyChange(0, minute)
                } else {
                    notifyChange(0, minute)
                }
            }
        }

        val handleClear = {
            if (activeField == ActiveTimeField.HOUR) {
                hourBuffer = null
                notifyChange(0, minute)
            } else {
                minuteBuffer = null
                notifyChange(hour, 0)
            }
        }

        Column(
            modifier = Modifier.width(260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeypadButton(text = "1", onClick = { handleDigitPress(1) }, modifier = Modifier.weight(1f))
                KeypadButton(text = "2", onClick = { handleDigitPress(2) }, modifier = Modifier.weight(1f))
                KeypadButton(text = "3", onClick = { handleDigitPress(3) }, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeypadButton(text = "4", onClick = { handleDigitPress(4) }, modifier = Modifier.weight(1f))
                KeypadButton(text = "5", onClick = { handleDigitPress(5) }, modifier = Modifier.weight(1f))
                KeypadButton(text = "6", onClick = { handleDigitPress(6) }, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeypadButton(text = "7", onClick = { handleDigitPress(7) }, modifier = Modifier.weight(1f))
                KeypadButton(text = "8", onClick = { handleDigitPress(8) }, modifier = Modifier.weight(1f))
                KeypadButton(text = "9", onClick = { handleDigitPress(9) }, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeypadButton(
                    text = "C",
                    onClick = handleClear,
                    modifier = Modifier.weight(1f),
                    textColor = CharcoalTertiary
                )
                KeypadButton(text = "0", onClick = { handleDigitPress(0) }, modifier = Modifier.weight(1f))
                KeypadIconButton(
                    onClick = handleBackspace,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun KeypadButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = CharcoalPrimary
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
            .height(48.dp)
            .testTag("time_digit_$text")
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun KeypadIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
            .height(48.dp)
            .testTag("time_key_backspace")
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "Backspace",
                tint = CharcoalSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun QuickTimeChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = WarmBackground,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = CharcoalSecondary
            )
        }
    }
}
