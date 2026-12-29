package com.sqftware.gamenight

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.sqftware.gamenight.platform.Stay

private const val TABLE = "table"
private const val TURN = "turn"

/** What the device shows while the app is kept at a table and out of sight. A touch on it brings the app back as it was left. */
fun Context.tableNotice(stay: Stay): Notification {
    val said = when (stay) {
        Stay.Hosting -> getString(R.string.presence_hosting)
        is Stay.Visiting -> getString(R.string.presence_visiting, resources.wordsFor(stay.table).table)
    }

    // Low, so that sitting down at a table makes no sound and nothing pops up
    return notice(NotificationChannel(TABLE, getString(R.string.presence_channel), NotificationManager.IMPORTANCE_LOW), said)
        .setOngoing(true)
        // At once: Android otherwise holds a service's notice back for its first ten seconds
        .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        .build()
}

/** What pops up over whatever else the player is doing when it is their turn. */
fun Context.turnNotice(): Notification {
    val said = getString(R.string.table_your_turn)
    // Silent, since the app makes the sound and the vibration itself, as its player's settings have them
    val channel = NotificationChannel(TURN, said, NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) }

    return notice(channel, said).build()
}

private fun Context.notice(channel: NotificationChannel, said: String): Notification.Builder {
    val back = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

    return Notification.Builder(this, channel.id)
        .setSmallIcon(R.drawable.ic_table_notice)
        // The whole of it: Android heads every notice with the app's name
        .setContentTitle(said)
        .setContentIntent(PendingIntent.getActivity(this, 0, back, PendingIntent.FLAG_IMMUTABLE))
}
