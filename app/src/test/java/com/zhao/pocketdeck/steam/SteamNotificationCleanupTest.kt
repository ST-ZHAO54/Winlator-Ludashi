package com.zhao.pocketdeck.steam

import android.app.Notification
import android.app.NotificationManager
import android.app.NotificationChannel
import android.content.Context
import com.zhao.pocketdeck.MainActivity
import com.zhao.pocketdeck.services.NotificationService
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class SteamNotificationCleanupTest {
    @Test fun completedDownloadUsesStaticIconAndSurvivesForegroundRemoval() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(NotificationManager::class.java)
        val notices = com.zhao.pocketdeck.stores.DownloadNotifications
        val id = SteamService.NOTIFICATION_ID
        notices.channel(context, "steam")
        manager.notify(id, notices.build(context, "steam", "Steam", "Test game"))
        notices.completed(context, id, "steam", "Steam", "Test game")
        manager.cancel(id)

        val result = manager.activeNotifications.single { it.id == id }.notification
        assertEquals(com.zhao.pocketdeck.R.drawable.ic_download_complete, result.smallIcon.resId)
        assertEquals(0, result.flags and Notification.FLAG_ONGOING_EVENT)
        assertTrue(result.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertEquals(0, result.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
        assertFalse(result.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE))
    }
    @Test fun appNotificationExposesTheSharedExitAction() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(MainActivity.NOTIFICATION_CHANNEL_ID, "Winlator", NotificationManager.IMPORTANCE_LOW))
        val controller = Robolectric.buildService(NotificationService::class.java).create().startCommand(0, 1)
        try {
            val notification = shadowOf(manager).getNotification(MainActivity.NOTIFICATION_ID)
            assertNotNull(notification)
            assertEquals(NotificationService.exitPendingIntent(context), notification.actions.single().actionIntent)
            val intent = shadowOf(notification.actions.single().actionIntent).savedIntent
            assertEquals(NotificationService.ACTION_EXIT, intent.action)
        } finally { controller.destroy() }
    }
    @Test fun steamForegroundUsesSteamIconAndRemovesItOnDestroy() {
        val context = RuntimeEnvironment.getApplication()
        SteamSettings.setEnabled(context, true)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val controller = Robolectric.buildService(SteamService::class.java).create()
        val notification = shadowOf(manager).getNotification(SteamService.NOTIFICATION_ID)
        assertNotNull(notification)
        assertEquals(com.zhao.pocketdeck.R.drawable.ic_steam, notification.smallIcon.resId)
        controller.destroy()
        assertNull(shadowOf(manager).getNotification(SteamService.NOTIFICATION_ID))
    }
    @Test fun shutdownRemovesSteamNotificationEvenWithoutRunningService() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel("steam", "Steam", NotificationManager.IMPORTANCE_LOW))
        manager.notify(SteamService.NOTIFICATION_ID, Notification.Builder(context, "steam").setSmallIcon(com.zhao.pocketdeck.R.drawable.ic_steam).build())
        assertNotNull(shadowOf(manager).getNotification(SteamService.NOTIFICATION_ID))
        SteamService.shutdown(context)
        assertNull(shadowOf(manager).getNotification(SteamService.NOTIFICATION_ID))
    }
}
