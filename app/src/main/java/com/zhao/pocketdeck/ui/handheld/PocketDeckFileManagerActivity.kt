package com.zhao.pocketdeck.ui.handheld

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zhao.pocketdeck.R
import com.zhao.pocketdeck.ui.UiStrings
import com.zhao.pocketdeck.ui.filemanager.FileManagerController
import com.zhao.pocketdeck.ui.filemanager.FileManagerScreen
import com.zhao.pocketdeck.ui.filemanager.FileManagerViewState
import com.zhao.pocketdeck.ui.theme.WinZTheme

/**
 * Standalone PocketDeck File Manager Activity.
 * Reuses FileManagerController + FileManagerScreen directly with zero MainActivity dependency,
 * preserving 100% of existing browse/copy/move/delete/extract/open-.exe capabilities.
 */
class PocketDeckFileManagerActivity : AppCompatActivity() {

    private lateinit var controller: FileManagerController
    private val viewState = FileManagerViewState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiStrings.install(this)
        applyFullscreen()

        controller = FileManagerController(this) { model -> viewState.model = model }
        val startPath = savedInstanceState?.getString("start_path") ?: intent?.getStringExtra("start_path")
        val driveRoot = savedInstanceState?.getString("drive_root") ?: intent?.getStringExtra("drive_root")
        if (startPath != null || driveRoot != null) {
            controller.openAt(startPath, driveRoot)
        }
        controller.setActive(true)
        controller.refresh()

        setContent {
            WinZTheme {
                val callbacks = remember(controller) { controller.createCallbacks() }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF090C12))
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .glassSurface(shape = CircleShape, fillAlpha = 0.56f)
                                .clickable { finish() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "返回",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = getString(R.string.ui_file_manager),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "PocketDeck",
                            color = Color.White.copy(alpha = 0.48f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        viewState.model?.let { model ->
                            FileManagerScreen(model, callbacks)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyFullscreen()
        controller.setActive(true)
        controller.refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::controller.isInitialized) {
            outState.putString("start_path", controller.currentPath)
            outState.putString("drive_root", controller.driveRootPath)
        }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.setActive(false)
        super.onDestroy()
    }

    private fun applyFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }
}
