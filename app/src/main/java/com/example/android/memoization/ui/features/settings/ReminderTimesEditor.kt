package com.example.android.memoization.ui.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.android.memoization.R
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.ui.composables.components.TimePickerDialog
import com.example.android.memoization.ui.composables.components.ToggleChip
import com.example.android.memoization.utils.SettingsDefaults
import java.util.Calendar

/**
 * A stack's own reminder schedule, laid out as the library's is in the settings: how many
 * times a day, at what times, on which days. Nothing is saved here - [onChange] gets every edit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderTimesEditor(
    times: ReminderTimes,
    onChange: (ReminderTimes) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        TimesADayChoice(count = times.times.size, onCountPicked = { count ->
            val default = SettingsDefaults.DEFAULT_HOUR_NOTIFICATION to SettingsDefaults.DEFAULT_MINUTE_NOTIFICATION
            val resized = if (count <= times.times.size) times.times.take(count)
            else times.times + List(count - times.times.size) { default }
            onChange(times.copy(times = resized))
        })
        FlowRow {
            times.times.forEachIndexed { index, (hour, minute) ->
                TimeButton(
                    hour = hour,
                    minute = minute,
                    onTimePicked = { h, m ->
                        onChange(times.copy(times = times.times.toMutableList().also { it[index] = h to m }))
                    },
                    modifier = Modifier.padding(4.dp)
                )
            }
        }
        FlowRow(modifier = Modifier.padding(vertical = 4.dp)) {
            WEEK.forEach { (day, label) ->
                ToggleChip(
                    label = label,
                    selected = day in times.days,
                    onClick = {
                        onChange(times.copy(days = if (day in times.days) times.days - day else times.days + day))
                    }
                )
            }
        }
    }
}

@Composable
private fun TimesADayChoice(count: Int, onCountPicked: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        var menuExpanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { menuExpanded = true }) {
                Text(count.toString())
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                (SettingsDefaults.MIN_TIMES_A_DAY..SettingsDefaults.MAX_TIMES_A_DAY).forEach {
                    Text(fontSize = 16.sp, text = it.toString(), modifier = Modifier
                        .clickable {
                            onCountPicked(it)
                            menuExpanded = false
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
        Text(text = stringResource(id = R.string.lbl_times_per_day), modifier = Modifier.padding(start = 16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(hour: Int, minute: Int, onTimePicked: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    var pickerVisible by remember { mutableStateOf(false) }
    TextButton(
        onClick = { pickerVisible = true },
        border = BorderStroke(1.dp, Color.Black),
        modifier = modifier
    ) {
        Text(text = formatTime(hour, minute))
    }
    if (pickerVisible) {
        TimePickerDialog(
            dismiss = { pickerVisible = false },
            timePickerState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true),
            onTimePicked = onTimePicked,
        )
    }
}

/** 9:05, as the settings write a reminder time. */
fun formatTime(hour: Int, minute: Int): String = "$hour:${"%02d".format(minute)}"

/** A schedule's times in a few words, for "As in settings · …". */
fun ReminderTimes.summary(): String = times.sortedWith(compareBy({ it.first }, { it.second }))
    .joinToString(", ") { (h, m) -> formatTime(h, m) }

private val WEEK = listOf(
    Calendar.MONDAY to R.string.lbl_monday,
    Calendar.TUESDAY to R.string.lbl_tuesday,
    Calendar.WEDNESDAY to R.string.lbl_wednesday,
    Calendar.THURSDAY to R.string.lbl_thursday,
    Calendar.FRIDAY to R.string.lbl_friday,
    Calendar.SATURDAY to R.string.lbl_saturday,
    Calendar.SUNDAY to R.string.lbl_sunday,
)
