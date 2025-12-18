package com.example.phonecleaner.core.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import android.content.Intent
import android.app.Notification

class NotificationListenerService : NotificationListenerService() {

    companion object {
        const val ACTION_NOTIFICATION = "com.yourpackage.NOTIFICATION_UPDATE"
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        const val EXTRA_ID = "id"
        const val EXTRA_REMOVED = "removed"
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.let { postNotification(it, false) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { postNotification(it, true) }
    }

    private fun postNotification(sbn: StatusBarNotification, removed: Boolean) {
        val pkg = sbn.packageName
        val extras = sbn.notification.extras

        val title = extras.getString(Notification.EXTRA_TITLE) ?: "No Title"
        val text = extras.getString(Notification.EXTRA_TEXT) ?: "No Text"
        val id = sbn.id.toString()

        val intent = Intent(ACTION_NOTIFICATION).apply {
            putExtra(EXTRA_PACKAGE, pkg)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_TEXT, text)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_REMOVED, removed)
        }

        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
        Log.d("NotifyService", "$pkg: $title - $text (${if (removed) "REMOVED" else "POSTED"})")
    }
}