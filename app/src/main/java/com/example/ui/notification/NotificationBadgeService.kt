package com.example.ui.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class NotificationBadgeService : NotificationListenerService() {
    
    companion object {
        var notificationCountMap = mutableMapOf<String, Int>()
            private set
            
        private var listener: NotificationChangeListener? = null
        
        fun registerListener(changeListener: NotificationChangeListener) {
            listener = changeListener
        }
    }

    interface NotificationChangeListener {
        fun onNotificationChanged()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        val currentCount = notificationCountMap[packageName] ?: 0
        notificationCountMap[packageName] = currentCount + 1
        Log.d("NotificationBadge", "Notification posted for $packageName, current count: ${notificationCountMap[packageName]}")
        listener?.onNotificationChanged()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        val currentCount = notificationCountMap[packageName] ?: 0
        if (currentCount > 0) {
            notificationCountMap[packageName] = currentCount - 1
        }
        Log.d("NotificationBadge", "Notification removed for $packageName, current count: ${notificationCountMap[packageName]}")
        listener?.onNotificationChanged()
    }
}
