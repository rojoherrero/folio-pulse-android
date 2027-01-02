package com.foliopulse.android.ui.purchase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.common.SelectablePill
import com.foliopulse.android.ui.theme.FolioColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun PurchaseDateSection(
    dateIso: String,
    onDateIsoChange: (String) -> Unit,
    onOpenDatePicker: () -> Unit,
    onStepMinusOneMonth: () -> Unit,
    onSelectToday: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = dateIso,
            onValueChange = onDateIsoChange,
            modifier = Modifier.weight(1f),
            label = { Text("Purchase Date (YYYY-MM-DD)") },
            placeholder = { Text("YYYY-MM-DD") },
            singleLine = true,
            colors = folioPurchaseTextFieldColors(),
            trailingIcon = {
                IconButton(onClick = onOpenDatePicker) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = "Choose date",
                        tint = FolioColors.TextSecondary,
                    )
                }
            },
        )
        SelectablePill(
            label = "-1m",
            selected = false,
            onClick = onStepMinusOneMonth,
        )
        SelectablePill(
            label = "Today",
            selected = false,
            onClick = onSelectToday,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PurchaseDatePickerDialog(
    initialDateIso: String,
    onDismiss: () -> Unit,
    onConfirmDate: (String) -> Unit,
) {
    val initialDate = FolioFormatters.parseIsoDate(initialDateIso) ?: LocalDate.now()
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = DatePickerDefaults.colors(containerColor = FolioColors.BgPanel),
        confirmButton = {
            TextButton(
                onClick = {
                    val selectedMillis = datePickerState.selectedDateMillis
                    if (selectedMillis != null) {
                        val pickedDate = Instant.ofEpochMilli(selectedMillis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onConfirmDate(pickedDate.toString())
                    }
                    onDismiss()
                },
            ) {
                Text("Select", color = FolioColors.AccentBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = FolioColors.TextSecondary)
            }
        },
    ) {
        DatePicker(
            state = datePickerState,
            colors = DatePickerDefaults.colors(containerColor = FolioColors.BgPanel),
        )
    }
}
