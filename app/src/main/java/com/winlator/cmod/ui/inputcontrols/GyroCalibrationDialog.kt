package com.winlator.cmod.ui.inputcontrols

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.winlator.cmod.core.GyroCalibrator

/** Gyroscope zero-rate calibration for the Input Controls page. Stores a per-device bias. */
@Composable
fun GyroCalibrationDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(initialStatus(context)) }
    var running by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!running) onDismiss() }) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("Gyro calibration", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Hold the device completely still while it samples the gyroscope. " +
                        "The measured drift is subtracted from gyro input.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            GyroCalibrator.clearBias(context)
                            status = initialStatus(context)
                        },
                        enabled = !running
                    ) { Text("Reset") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss, enabled = !running) { Text("Close") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            running = true
                            status = "Calibrating… hold still"
                            val run = GyroCalibrator.calibrate(context) { result ->
                                running = false
                                status = describe(result)
                            }
                            if (run == null && status == "Calibrating… hold still") {
                                running = false
                            }
                        },
                        enabled = !running
                    ) { Text(if (running) "Calibrating…" else "Calibrate") }
                }
            }
        }
    }
}

private fun initialStatus(context: android.content.Context): String =
    if (GyroCalibrator.isCalibrated(context)) "Calibrated on this device" else "Not calibrated"

private fun describe(result: GyroCalibrator.Result): String = when (result) {
    is GyroCalibrator.Result.Success ->
        if (result.negligible) "Calibrated — drift was negligible"
        else "Calibrated — bias (%.3f, %.3f) rad/s".format(result.biasX, result.biasY)
    GyroCalibrator.Result.Moved -> "Device moved — calibration not saved. Hold still and retry."
    GyroCalibrator.Result.NotEnoughSamples -> "Not enough gyro samples — retry."
    GyroCalibrator.Result.Unavailable -> "No gyroscope on this device."
}
