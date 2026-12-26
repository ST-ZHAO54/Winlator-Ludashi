package com.zhao.pocketdeck.ui.shortcut

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.fragment.app.Fragment
import com.zhao.pocketdeck.container.Shortcut
import com.zhao.pocketdeck.ui.theme.WinZTheme

object ShortcutSettingsComposeDialog {
    @JvmStatic
    fun show(fragment: Fragment, shortcut: Shortcut) {
        showInternal(fragment, fragment.requireActivity(), shortcut, null)
    }

    @JvmStatic
    fun showFromActivity(activity: ComponentActivity, shortcut: Shortcut, onClosed: Runnable? = null) {
        showInternal(null, activity, shortcut, onClosed)
    }

    internal fun showInternal(
        fragment: Fragment?,
        activity: ComponentActivity,
        shortcut: Shortcut,
        onClosed: Runnable?
    ) {
        val dialog = ComponentDialog(activity)
        dialog.show()
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
            decorView.setPadding(0, 0, 0, 0)
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            WindowCompat.setDecorFitsSystemWindows(this, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                attributes = attributes.apply {
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            decorView.systemUiVisibility = immersiveUiFlagsV2()
        }
        dialog.setContentView(ComposeView(activity).apply {
            setContent {
                WinZTheme {
                    ShortcutEditorV2(fragment, activity, shortcut) {
                        dialog.dismiss()
                        onClosed?.run()
                    }
                }
            }
        })
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
}

private fun immersiveUiFlagsV2() = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
        View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
