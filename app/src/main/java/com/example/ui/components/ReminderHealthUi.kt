package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberAccentDark
import com.example.ui.theme.AmberAccentLight
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.DividerColor
import com.example.util.DateUtils
import com.example.util.ReminderHealth
import com.example.util.ReminderDiagnostics
import com.example.util.ReminderScheduler

/**
 * A short, dismissible-by-fixing warning shown above the task list whenever the system would delay
 * or swallow reminders. Silence was the old failure mode - this makes the reason visible.
 */
@Composable
fun ReminderHealthBanner(
    health: ReminderHealth,
    nextReminderAt: Long?,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!health.needsAttention) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reminder_health_banner"),
        shape = RoundedCornerShape(16.dp),
        color = AmberAccentLight,
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = AmberAccentDark,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Reminders may be late or silent",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberAccentDark
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!health.notificationsEnabled) {
                    Text(
                        text = "• Notifications are turned off for Fragment",
                        fontSize = 12.sp,
                        color = CharcoalSecondary,
                        lineHeight = 16.sp
                    )
                }
                if (health.channelBlocked) {
                    Text(
                        text = "• The \"Task Reminders\" notification channel is muted",
                        fontSize = 12.sp,
                        color = CharcoalSecondary,
                        lineHeight = 16.sp
                    )
                }
                if (!health.exactAlarmsAllowed) {
                    Text(
                        text = "• Exact alarms are not allowed, so the system may delay alerts by minutes",
                        fontSize = 12.sp,
                        color = CharcoalSecondary,
                        lineHeight = 16.sp
                    )
                }
                if (health.batteryRestricted) {
                    Text(
                        text = "• Battery optimisation can freeze reminders in the background",
                        fontSize = 12.sp,
                        color = CharcoalSecondary,
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val context = LocalContext.current
            val handleFixNow = {
                when {
                    health.batteryRestricted -> {
                        val requested = ReminderDiagnostics.requestBatteryOptimizationExemption(context)
                        if (!requested) ReminderDiagnostics.openAppDetails(context)
                    }
                    !health.notificationsEnabled || health.channelBlocked -> {
                        val opened = ReminderDiagnostics.openNotificationSettings(context)
                        if (!opened) ReminderDiagnostics.openAppDetails(context)
                    }
                    !health.exactAlarmsAllowed -> {
                        val opened = ReminderDiagnostics.openExactAlarmSettings(context)
                        if (!opened) ReminderDiagnostics.openAppDetails(context)
                    }
                    else -> {
                        val requested = ReminderDiagnostics.requestBatteryOptimizationExemption(context)
                        if (!requested) ReminderDiagnostics.openAppDetails(context)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = nextReminderAt?.let { "Next reminder ${DateUtils.formatRelativeToNow(it)}" }
                        ?: "No reminder is currently armed",
                    fontSize = 12.sp,
                    color = CharcoalTertiary,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onReviewClick
                        )
                )
                Text(
                    text = "Fix now",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberAccentDark,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = handleFixNow
                        )
                        .testTag("reminder_health_fix_button")
                )
            }
        }
    }
}

/**
 * Compact inline notice used inside the task editor, right under the "Alarm notification" switch.
 * Keeps the user from saving a reminder that can never fire.
 */
@Composable
fun ReminderReliabilityNotice(
    health: ReminderHealth,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!health.needsAttention) return

    val message = when {
        !health.notificationsEnabled -> "Notifications are off for Fragment - tap to enable them."
        health.channelBlocked -> "The Task Reminders channel is muted - tap to unmute it."
        !health.exactAlarmsAllowed -> "Exact alarms are blocked - the alert may be delayed by minutes."
        else -> "Battery optimisation may delay this reminder - tap to exempt Fragment."
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onReviewClick
            )
            .testTag("reminder_reliability_notice"),
        shape = RoundedCornerShape(12.dp),
        color = AmberAccentLight,
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = AmberAccentDark,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                fontSize = 12.sp,
                color = AmberAccentDark,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Full explanation of the three switches that decide whether a reminder actually arrives, each with
 * a direct shortcut into the matching system screen.
 */
@Composable
fun ReminderHealthDialog(
    health: ReminderHealth,
    nextReminderAt: Long?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Reminder reliability",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = CharcoalPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("reminder_health_dialog"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HealthRow(
                    icon = { tint -> Icon(Icons.Outlined.Notifications, null, tint = tint, modifier = Modifier.size(18.dp)) },
                    title = "Notifications",
                    subtitle = when {
                        !health.notificationsEnabled ->
                            "Turned off. No reminder can be displayed until this is on."
                        health.channelBlocked ->
                            "The \"Task Reminders\" channel is muted, so reminders stay silent."
                        else -> "Enabled - alerts can be shown."
                    },
                    isOk = health.notificationsEnabled && !health.channelBlocked,
                    actionLabel = "Enable",
                    onAction = { ReminderDiagnostics.openNotificationSettings(context) }
                )

                HealthRow(
                    icon = { tint -> Icon(Icons.Outlined.Alarm, null, tint = tint, modifier = Modifier.size(18.dp)) },
                    title = "Exact alarms",
                    subtitle = if (health.exactAlarmsAllowed) {
                        "Allowed - reminders fire at the exact minute."
                    } else {
                        "Blocked. Android then batches the alarm and it can arrive minutes late."
                    },
                    isOk = health.exactAlarmsAllowed,
                    actionLabel = "Allow",
                    onAction = { ReminderDiagnostics.openExactAlarmSettings(context) }
                )

                if (health.batteryOptimizationSupported) {
                    HealthRow(
                        icon = { tint -> Icon(Icons.Outlined.BatteryAlert, null, tint = tint, modifier = Modifier.size(18.dp)) },
                        title = "Background battery",
                        subtitle = if (health.batteryOptimizationIgnored) {
                            "Unrestricted - the system will not freeze reminders."
                        } else {
                            "Optimised. Aggressive battery savers can drop reminders entirely."
                        },
                        isOk = health.batteryOptimizationIgnored,
                        actionLabel = "Exempt",
                        onAction = { ReminderDiagnostics.requestBatteryOptimizationExemption(context) }
                    )
                }

                HealthRow(
                    icon = { tint -> Icon(Icons.Outlined.Refresh, null, tint = tint, modifier = Modifier.size(18.dp)) },
                    title = "Autostart (survives swiping the app away)",
                    subtitle = "Xiaomi, Huawei, OPPO, vivo and similar ROMs cancel every alarm and stop the app's " +
                        "receivers as soon as it is swiped out of recents. With autostart on, reminders keep firing.",
                    isOk = false,
                    actionLabel = "Open",
                    onAction = { ReminderDiagnostics.openAutostartSettings(context) }
                )

                HorizontalDivider(color = DividerColor, thickness = 0.8.dp)
                var testArmedAt by remember { mutableStateOf<Long?>(null) }
                Column {
                    Text(
                        text = "Test delivery",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = testArmedAt?.let {
                            "Test reminder armed for ${DateUtils.formatDetailedDateTime(it)}. Close the app and wait - it must arrive on its own."
                        } ?: "Fires a real reminder in 10 seconds through the same path a task reminder uses.",
                        fontSize = 13.sp,
                        color = CharcoalPrimary,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            testArmedAt = ReminderScheduler.scheduleTestReminder(context)
                        },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("reminder_health_test_button")
                    ) {
                        Text(
                            text = if (testArmedAt == null) "Send test reminder" else "Send another test",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberAccentDark
                        )
                    }
                }

                Column {
                    Text(
                        text = "Next armed reminder",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = nextReminderAt?.let {
                            "${DateUtils.formatDetailedDateTime(it)} (${DateUtils.formatRelativeToNow(it)})"
                        } ?: "Nothing scheduled. Reminders only arm for tasks with the alarm switch on and a future date & time.",
                        fontSize = 13.sp,
                        color = CharcoalPrimary,
                        lineHeight = 18.sp
                    )
                }

                // End-to-end check: the app knows the task, but is the OS actually holding an alarm?
                if (health.tracksSystemAlarms && nextReminderAt != null && health.systemAlarmArmedAt == null) {
                    Text(
                        text = "Android is not holding any alarm for Fragment. Open App settings and check that " +
                            "alarms are allowed, then reopen this screen.",
                        fontSize = 11.sp,
                        color = AmberAccentDark,
                        lineHeight = 15.sp
                    )
                }

                Text(
                    text = "After changing a system setting, come back to this screen - the status re-checks automatically.",
                    fontSize = 11.sp,
                    color = CharcoalTertiary,
                    lineHeight = 15.sp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "On Xiaomi, Huawei, OPPO, vivo and Samsung also enable Autostart / \"Unrestricted\" for Fragment.",
                        fontSize = 11.sp,
                        color = CharcoalTertiary,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = { ReminderDiagnostics.openAppDetails(context) },
                        modifier = Modifier.testTag("reminder_health_app_settings_button")
                    ) {
                        Text(
                            text = "App settings",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberAccentDark
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("reminder_health_close_button")
            ) {
                Text(
                    text = "Close",
                    color = AmberAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun HealthRow(
    icon: @Composable (Color) -> Unit,
    title: String,
    subtitle: String,
    isOk: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        val tint = if (isOk) CharcoalTertiary else AmberAccentDark
        icon(tint)

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = CharcoalPrimary
                )
                if (isOk) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "OK",
                        tint = AmberAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = CharcoalSecondary,
                lineHeight = 16.sp
            )
        }

        if (!isOk) {
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberAccentDark
                )
            }
        }
    }
}

