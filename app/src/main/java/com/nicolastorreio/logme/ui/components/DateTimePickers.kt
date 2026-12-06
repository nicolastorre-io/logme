package com.nicolastorreio.logme.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nicolastorreio.logme.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

fun LocalDateTime.toDisplayString(): String = format(dateTimeFormatter)

fun minutesToDisplayTime(minutesAfterMidnight: Int): String =
    LocalTime.of(minutesAfterMidnight / 60, minutesAfterMidnight % 60).format(timeFormatter)

/**
 * The date and time of a notation: a chip opening a date picker then a time picker.
 * A null [dateTime] means "now, at the moment of saving"; [allowNow] offers to go back to it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeRow(
    dateTime: LocalDateTime?,
    onChange: (LocalDateTime?) -> Unit,
    modifier: Modifier = Modifier,
    allowNow: Boolean = true,
) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        AssistChip(
            onClick = { pickingDate = true },
            label = { Text(dateTime?.toDisplayString() ?: stringResource(R.string.datetime_now)) },
            leadingIcon = {
                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
            },
        )
        if (allowNow && dateTime != null) {
            TextButton(onClick = { onChange(null) }) { Text(stringResource(R.string.datetime_back_to_now)) }
        }
    }

    val initial = dateTime ?: LocalDateTime.now()
    if (pickingDate) {
        // The date picker works in UTC midnights, whatever the phone's time zone.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            modifier = Modifier.framed(),
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickedDate = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                        pickingDate = false
                    },
                ) { Text(stringResource(R.string.action_next)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }
    pickedDate?.let { date ->
        TimePickerDialog(
            initialMinutes = initial.hour * 60 + initial.minute,
            onConfirm = { minutes ->
                onChange(date.atTime(minutes / 60, minutes % 60))
                pickedDate = null
            },
            onDismiss = { pickedDate = null },
        )
    }
}

/** Time of day as minutes after midnight. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(initialMinutes: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        modifier = Modifier.framed(),
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        text = {
            TimePicker(
                state = state,
                // An ink dial on the paper dialog: the selected hour is a paper disc on it.
                colors = TimePickerDefaults.colors(
                    clockDialColor = scheme.onSurface,
                    clockDialContentColor = scheme.surface,
                    selectorColor = scheme.surface,
                    clockDialSelectedContentColor = scheme.onSurface,
                ),
            )
        },
    )
}
