package com.patriziopezzilli.mypantry.ui.screens.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.NotificationSettings
import com.patriziopezzilli.mypantry.ui.components.LabelCard
import com.patriziopezzilli.mypantry.ui.theme.Haptics
import com.patriziopezzilli.mypantry.ui.theme.PantryTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderPreferencesView(
    settings: NotificationSettings,
    onSettingsChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = PantryTheme.colors

    val hour by settings.reminderHourFlow.collectAsState()
    val minute by settings.reminderMinuteFlow.collectAsState()
    val digestEnabled by settings.digestEnabledFlow.collectAsState()
    val weeklyRecapEnabled by settings.weeklyRecapEnabledFlow.collectAsState()
    val defaultDays by settings.defaultReminderDaysFlow.collectAsState()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)
    ) {
        LabelCard {
            Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, pickedH, pickedM ->
                                    settings.setReminderTime(pickedH, pickedM)
                                    onSettingsChanged()
                                },
                                hour,
                                minute,
                                true
                            ).show()
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.reminder_time),
                        style = PantryTheme.Typography.body,
                        color = colors.textPrimary
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d", hour, minute),
                        style = PantryTheme.Typography.bodySemibold,
                        color = colors.accent
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.daily_digest), style = PantryTheme.Typography.body, color = colors.textPrimary)
                        Text(stringResource(R.string.daily_digest_subtitle), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                    }
                    Switch(
                        checked = digestEnabled,
                        onCheckedChange = {
                            settings.setDigestEnabled(it)
                            onSettingsChanged()
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.accent)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.recap_setting_title), style = PantryTheme.Typography.body, color = colors.textPrimary)
                        Text(stringResource(R.string.recap_setting_subtitle), style = PantryTheme.Typography.caption, color = colors.textSecondary)
                    }
                    Switch(
                        checked = weeklyRecapEnabled,
                        onCheckedChange = {
                            settings.setWeeklyRecapEnabled(it)
                            onSettingsChanged()
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.accent)
                    )
                }
            }
        }

        LabelCard {
            Column(verticalArrangement = Arrangement.spacedBy(PantryTheme.Spacing.xs)) {
                Text(
                    text = stringResource(R.string.default_reminders),
                    style = PantryTheme.Typography.labelCaps,
                    color = colors.textMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationSettings.AVAILABLE_REMINDER_DAYS.forEach { day ->
                        val active = day in defaultDays
                        val label = when (day) {
                            0 -> stringResource(R.string.reminder_on_expiration_day)
                            1 -> stringResource(R.string.reminder_one_day_before)
                            else -> stringResource(R.string.reminder_days_before, day)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PantryTheme.Radius.chip))
                                .background(if (active) colors.accentSoft else colors.bgSurface)
                                .border(
                                    1.dp,
                                    if (active) colors.accent else colors.border,
                                    RoundedCornerShape(PantryTheme.Radius.chip)
                                )
                                .clickable {
                                    Haptics.perform(view, Haptics.SELECT)
                                    val next = if (active) defaultDays - day else defaultDays + day
                                    settings.setDefaultReminderDays(next)
                                    onSettingsChanged()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                style = PantryTheme.Typography.caption,
                                color = if (active) colors.accent else colors.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
