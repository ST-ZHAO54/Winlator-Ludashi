package com.zhao.pocketdeck.ui.controllertest

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.zhao.pocketdeck.inputcontrols.ExternalController
import kotlin.math.min

/**
 * At-rest (Input Controls) controller test. The owning Activity forks gamepad key/axis events into
 * ControllerTestBus while the dialog is open in TEST mode; the panel only draws the snapshot.
 * FLAG_NOT_FOCUSABLE keeps those events falling through to MainActivity's dispatch fork.
 */
@Composable
fun ControllerTestDialog(onDismiss: () -> Unit) {
    val snap by ControllerTestBus.snapshot.collectAsState()
    var manualArt by remember { mutableStateOf<PadArt?>(null) }
    val padName = remember { ExternalController.getControllers().firstOrNull()?.name }

    DisposableEffect(Unit) {
        ControllerTestBus.setActive(true)
        onDispose {
            ControllerTestBus.setActive(false)
            ControllerTestBus.setSnapshot(null)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        )
    ) {
        val cs = MaterialTheme.colorScheme
        val cfg = LocalConfiguration.current
        val w = min(760, cfg.screenWidthDp - 24).coerceAtLeast(300).dp
        val maxH = (cfg.screenHeightDp - 24).coerceAtLeast(220).dp
        val panelMax = (maxH.value - 76f).coerceAtLeast(180f).dp
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.apply {
                addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setDimAmount(0f)
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.padding(12.dp).width(w).heightIn(max = maxH),
                shape = RoundedCornerShape(18.dp),
                color = cs.surface,
                contentColor = cs.onSurface,
                border = BorderStroke(1.dp, cs.outline),
                shadowElevation = 24.dp,
            ) {
                Column(Modifier.padding(14.dp)) {
                    Spacer(Modifier.height(2.dp))
                    ControllerTestPanel(
                        snapshot = snap,
                        title = com.zhao.pocketdeck.ui.uiStr(com.zhao.pocketdeck.R.string.ui_test_controller),
                        subtitle = snap?.deviceName?.takeIf { it.isNotEmpty() }
                            ?: (padName ?: com.zhao.pocketdeck.ui.uiStr(com.zhao.pocketdeck.R.string.press_any_button_on_your_controller)),
                        resetKey = Unit,
                        manualArt = manualArt,
                        onArtChange = { manualArt = it },
                        identifyEnabled = snap?.hasVibrator == true,
                        onIdentify = { ControllerTestBus.onIdentify?.run() },
                        onDone = null,
                        modifier = Modifier.fillMaxWidth().heightIn(max = panelMax),
                        nameHint = padName,
                    )
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(com.zhao.pocketdeck.ui.uiStr(com.zhao.pocketdeck.R.string.ui_close)) }
                }
            }
        }
    }
}
