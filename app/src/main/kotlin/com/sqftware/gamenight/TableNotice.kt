package com.sqftware.gamenight

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.sqftware.gamenight.platform.Stay
import com.sqftware.gamenight.ui.Wording

private const val CHANNEL = "table"

/** What the device shows while the app is kept at a table and out of sight, in this player's [wording]. A touch on it brings the app back as it was left. */
fun Context.tableNotice(stay: Stay, wording: Wording): Notification {
    val said = when (stay) {
        is Stay.Hosting -> getString(R.string.presence_hosting, wording.of(stay.game))
        is Stay.Visiting -> getString(R.string.presence_visiting, resources.wordsFor(stay.table).table)
    }
    val back = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    // Low, so that sitting down at a table makes no sound and nothing pops up
    val channel = NotificationChannel(CHANNEL, getString(R.string.presence_channel), NotificationManager.IMPORTANCE_LOW)
    getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

    return Notification.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_table_notice)
        // The whole of it: Android heads every notice with the app's name
        .setContentTitle(said)
        .setContentIntent(PendingIntent.getActivity(this, 0, back, PendingIntent.FLAG_IMMUTABLE))
        .setOngoing(true)
        // At once: Android otherwise holds a service's notice back for its first ten seconds
        .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        .build()
}
