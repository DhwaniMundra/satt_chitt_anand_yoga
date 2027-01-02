package com.sattchittanand.yoga.companion

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.sattchittanand.yoga.MainActivity
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.inAppLanguage

/** The notification that the companion's download is ready, which the Ask tab promises: a tap opens Ask. */
object CompanionNotice {
    private const val CHANNEL = "companion"
    private const val NOTIFICATION = 2

    /** Whether it can show: the student has allowed the app's notifications, and has not switched this one off. */
    fun canShow(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled() && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun show(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val words = context.inAppLanguage()
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.sadhana), NotificationManager.IMPORTANCE_DEFAULT))
        if (!canShow(context)) return
        val open = PendingIntent.getActivity(context, NOTIFICATION, MainActivity.openOn(context, "ask"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(words.getString(R.string.sadhana_ready))
            .setContentText(words.getString(R.string.sadhana_ready_help))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true) // said twice when the app is open as the download ends
            .build()
        manager.notify(NOTIFICATION, notice)
    }

    fun clear(context: Context) = context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION)
}

/** Hears Android say that a download of this app's has ended, also while the app is closed. */
class DownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
            GemmaOnPhone.get(context).ended(intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L))
        }
    }
}
