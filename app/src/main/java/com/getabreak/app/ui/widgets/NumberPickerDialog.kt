package com.getabreak.app.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.chargemap.compose.numberpicker.NumberPicker
import com.getabreak.app.R

/**
 * A dialog that displays a number picker. It is basically just a wrapper for [AlertDialog] and
 * reduces some boilerplate. The number picker is provided by the [NumberPicker] library.
 * @param titleText The title of the dialog.
 * @param initialValue The initial value of the number picker.
 * @param range The range of the number picker.
 * @param label A function that converts the number picker value to a string.
 * @param onValueSelected A callback that is called when the user selects a value.
 * @param onDismissRequest A callback that is called when the user dismisses the dialog.
 * @see NumberPicker
 * @see AlertDialog
 */
@Composable
fun NumberPickerDialog(
    titleText: String = "Number Picker",
    initialValue: Int,
    range: Iterable<Int> = 0..100,
    label: (Int) -> String = { it.toString() },
    onValueSelected: (Int) -> Unit,
    onDismissRequest: () -> Unit = {}
) {
    val values = remember(range) { range.toList() }
    val safeInitial = remember(initialValue, values) {
        if (initialValue in values || values.isEmpty()) initialValue
        else values.minBy { kotlin.math.abs(it - initialValue) }
    }
    var pickerValue by rememberSaveable { mutableIntStateOf(safeInitial) }
    val haptics = LocalHapticFeedback.current
    val currentIndex = values.indexOf(pickerValue)

    AlertDialog(onDismissRequest = onDismissRequest, title = {
        Text(text = titleText)
    }, confirmButton = {
        TextButton(onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onValueSelected(pickerValue)
            onDismissRequest()
        }) {
            Text(text = stringResource(id = R.string.action_save))
        }
    }, dismissButton = {
        TextButton(onClick = onDismissRequest) {
            Text(text = stringResource(id = R.string.action_cancel))
        }
    }, text = {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                enabled = currentIndex > 0,
                onClick = {
                    if (currentIndex > 0) {
                        pickerValue = values[currentIndex - 1]
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease")
            }
            NumberPicker(
                value = pickerValue,
                onValueChange = {
                    if (it != pickerValue) {
                        pickerValue = it
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                range = range,
                label = label,
                dividersColor = MaterialTheme.colorScheme.onSurface,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
            )
            IconButton(
                enabled = currentIndex in 0 until values.lastIndex,
                onClick = {
                    if (currentIndex in 0 until values.lastIndex) {
                        pickerValue = values[currentIndex + 1]
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase")
            }
        }
    })
}
