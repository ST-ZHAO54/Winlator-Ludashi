package com.zhao.pocketdeck.ui.inputcontrols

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
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.core.GyroCalibrator
import com.zhao.pocketdeck.ui.uiStr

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
                Text(uiStr(R.string.gyroscope), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    uiStr(R.string.gyro_dialog_hint),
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
                    ) { Text(uiStr(R.string.reset)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss, enabled = !running) { Text(uiStr(R.string.ui_close)) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            running = true
                            status = uiStr(R.string.gyro_calibrating)
                            val run = GyroCalibrator.calibrate(context) { result ->
                                running = false
                                status = describe(context, result)
                            }
                            if (run == null && status == uiStr(R.string.gyro_calibrating)) {
                                running = false
                            }
                        },
                        enabled = !running
                    ) { Text(if (running) uiStr(R.string.gyro_calibrating) else uiStr(R.string.gyro_calibrate_button)) }
                }
            }
        }
    }
}

private fun initialStatus(context: android.content.Context): String =
    uiStr(if (GyroCalibrator.isCalibrated(context)) R.string.gyro_calibrated else R.string.gyro_not_calibrated)

private fun describe(context: android.content.Context, result: GyroCalibrator.Result): String = when (result) {
    is GyroCalibrator.Result.Success ->
        if (result.negligible) uiStr(R.string.gyro_calibrated_negligible)
        else uiStr(R.string.gyro_calibrated_bias, result.biasX, result.biasY)
    GyroCalibrator.Result.Moved -> uiStr(R.string.gyro_calibration_moved)
    GyroCalibrator.Result.NotEnoughSamples -> uiStr(R.string.gyro_calibration_failed)
    GyroCalibrator.Result.Unavailable -> uiStr(R.string.gyro_not_available)
}
