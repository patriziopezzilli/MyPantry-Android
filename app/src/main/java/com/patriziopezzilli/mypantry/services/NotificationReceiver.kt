package com.patriziopezzilli.mypantry.services

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.patriziopezzilli.mypantry.MainActivity
import com.patriziopezzilli.mypantry.MyPantryApplication
import com.patriziopezzilli.mypantry.R
import com.patriziopezzilli.mypantry.core.AndroidNotificationBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val deps = (context.applicationContext as? MyPantryApplication)?.dependencies
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                if (deps == null) return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        deps.notifications.resync()
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_REMINDER -> {
                val id = intent.getStringExtra(EXTRA_ID) ?: return
                val title = intent.getStringExtra(EXTRA_TITLE) ?: context.getString(R.string.app_name)
                val body = intent.getStringExtra(EXTRA_BODY) ?: return
                val deepLink = intent.getStringExtra(EXTRA_DEEPLINK)
                showReminderNotification(context, id, title, body, deepLink)
            }
            ACTION_CONSUME_PRODUCT -> {
                val productId = intent.getStringExtra(EXTRA_PRODUCT_ID) ?: return
                val origin = intent.getStringExtra(EXTRA_ORIGIN) ?: "live_activity"
                if (deps == null) return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        deps.liveActivities.consumeProduct(productId, origin)
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_TOGGLE_SHOPPING_ITEM -> {
                val listId = intent.getStringExtra(EXTRA_LIST_ID) ?: return
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID) ?: return
                if (deps == null) return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        deps.liveActivities.toggleShoppingItem(listId, itemId)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        id: String,
        title: String,
        body: String,
        deepLink: String?
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        AndroidNotificationBackend.createChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (deepLink != null) data = Uri.parse(deepLink)
        }
        val pi = PendingIntent.getActivity(
            context,
            id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, AndroidNotificationBackend.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
    }

    companion object {
        const val ACTION_REMINDER = "com.patriziopezzilli.mypantry.ACTION_REMINDER"
        const val ACTION_CONSUME_PRODUCT = "com.patriziopezzilli.mypantry.ACTION_CONSUME_PRODUCT"
        const val ACTION_TOGGLE_SHOPPING_ITEM = "com.patriziopezzilli.mypantry.ACTION_TOGGLE_SHOPPING_ITEM"
        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_THREAD = "thread"
        const val EXTRA_DEEPLINK = "deeplink"
        const val EXTRA_PRODUCT_ID = "productId"
        const val EXTRA_ORIGIN = "origin"
        const val EXTRA_LIST_ID = "listId"
        const val EXTRA_ITEM_ID = "itemId"
    }
}
