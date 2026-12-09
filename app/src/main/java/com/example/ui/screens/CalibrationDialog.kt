package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.CalibrationProfile
import kotlin.math.min

@Composable
fun CalibrationDialog(
    activeProfile: CalibrationProfile,
    paperWidthMm: Double,
    paperHeightMm: Double,
    onPrintTestSheet: () -> Unit,
    onSaveCalibration: (CalibrationProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultRef = min(100.0, min(paperWidthMm, paperHeightMm) - 24.0).coerceAtLeast(50.0)
    var printerName by remember(activeProfile) { mutableStateOf(activeProfile.printerName) }
    var refLenText by remember(activeProfile, defaultRef) {
        mutableStateOf(
            if (activeProfile.isCalibrated) activeProfile.referenceLengthMm.toString()
            else defaultRef.toInt().toString()
        )
    }
    var measuredXText by remember(activeProfile, defaultRef) {
        mutableStateOf(
            if (activeProfile.isCalibrated) activeProfile.measuredXMm.toString()
            else defaultRef.toInt().toString()
        )
    }
    var measuredYText by remember(activeProfile, defaultRef) {
        mutableStateOf(
            if (activeProfile.isCalibrated) activeProfile.measuredYMm.toString()
            else defaultRef.toInt().toString()
        )
    }
    var offsetXText by remember(activeProfile) { mutableStateOf(activeProfile.offsetXMm.toString()) }
    var offsetYText by remember(activeProfile) { mutableStateOf(activeProfile.offsetYMm.toString()) }

    val refVal = refLenText.toDoubleOrNull()?.coerceIn(20.0, 200.0) ?: defaultRef
    val measX = measuredXText.toDoubleOrNull()?.coerceIn(15.0, 250.0) ?: refVal
    val measY = measuredYText.toDoubleOrNull()?.coerceIn(15.0, 250.0) ?: refVal
    val scaleX = refVal / measX
    val scaleY = refVal / measY

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Print Scale Calibration") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Print the reference test sheet at 100% scale, measure the printed square with a ruler in mm, and enter the measured values below. Calibration compensates hardware scaling without changing your logical photo sizes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = onPrintTestSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calibration_print_test_button")
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print Calibration Test Sheet")
                }

                OutlinedTextField(
                    value = printerName,
                    onValueChange = { printerName = it },
                    label = { Text("Printer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = refLenText,
                    onValueChange = { refLenText = it },
                    label = { Text("Expected Square Size (mm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = measuredXText,
                        onValueChange = { measuredXText = it },
                        label = { Text("Measured X (mm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = measuredYText,
                        onValueChange = { measuredYText = it },
                        label = { Text("Measured Y (mm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = offsetXText,
                        onValueChange = { offsetXText = it },
                        label = { Text("Shift X (mm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = offsetYText,
                        onValueChange = { offsetYText = it },
                        label = { Text("Shift Y (mm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Computed Correction: Scale X = ${String.format("%.4f", scaleX)}×  |  Scale Y = ${String.format("%.4f", scaleY)}×",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                TextButton(
                    onClick = {
                        measuredXText = refVal.toInt().toString()
                        measuredYText = refVal.toInt().toString()
                        offsetXText = "0.0"
                        offsetYText = "0.0"
                    }
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset to 1:1 (No Correction)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveCalibration(
                        activeProfile.copy(
                            printerName = printerName.ifBlank { "Brother DCP-T730DW" },
                            referenceLengthMm = refVal,
                            measuredXMm = measX,
                            measuredYMm = measY,
                            offsetXMm = offsetXText.toDoubleOrNull() ?: 0.0,
                            offsetYMm = offsetYText.toDoubleOrNull() ?: 0.0,
                            isActive = true
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("calibration_save_button")
            ) {
                Text("Save Calibration")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
