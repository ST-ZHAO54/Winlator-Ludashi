package com.zhao.pocketdeck.ui

import com.zhao.pocketdeck.R
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.zhao.pocketdeck.MainActivity
import com.zhao.pocketdeck.ui.theme.WinZTheme

object FileManagerLandscapeNavHost {
    @JvmStatic
    fun create(activity: MainActivity): ComposeView = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            WinZTheme {
                LandscapeMainNavigation(
                    activity = activity,
                    selected = 0,
                    title = uiStr(R.string.ui_file_manager)
                )
            }
        }
    }
}
