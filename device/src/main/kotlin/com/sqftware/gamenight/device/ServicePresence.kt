package com.sqftware.gamenight.device

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import com.sqftware.gamenight.platform.Presence
import com.sqftware.gamenight.platform.Stay

private const val TAG = "TableService"
private const val NOTICE = "notice"

// Side by side, since a notice takes the place of another with its number
private const val TABLE_NOTICE_ID = 1
internal const val TURN_NOTICE_ID = 2

/**
 * Stays at a table the way Android allows: by running [TableService] in the foreground, under the [notice] of what the app
 * is doing, for as long as anything keeps the app at one. A stay begins with a touch on the app's own screen, which is
 * also the only time Android lets such a service start.
 */
class ServicePresence(private val context: Context, private val notice: (Stay) -> Notification) : Presence {
    private val service = Intent(context, TableService::class.java)

    override suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T {
        keep(stay)

        try {
            return atTheTable()
        } finally {
            release()
        }
    }

    private fun keep(stay: Stay) = synchronized(Companion) {
        try {
            context.startService(Intent(service).putExtra(NOTICE, notice(stay)))
        } catch (hidden: IllegalStateException) {
            // Android starts no service for an app that is out of sight. The table then lasts only while the app is
            // looked at, as it would with no service at all.
            Log.w(TAG, "The table is not kept while the app is out of sight", hidden)
        }

        // Last, so that nothing is counted that is not also released
        held++
    }

    private fun release() = synchronized(Companion) {
        if (--held == 0) {
            context.stopService(service)
        }
    }

    private companion object {
        // Counted for the whole app, as the one service is. A table that is still saying goodbye, after the screen it
        // was on has gone, must not take the service from under the table its player opens next.
        var held = 0
    }
}

/** Owns no table: it only runs, in the foreground, where the device shows its user that the app is still at work. */
class TableService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val notice = checkNotNull(intent?.getParcelableExtra(NOTICE, Notification::class.java))
            startForeground(TABLE_NOTICE_ID, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (refused: RuntimeException) {
            // Android refuses an app that went out of sight in the instant since it asked, and one that no longer
            // holds what this kind of service needs. A service that is not in the foreground keeps nothing, so it
            // does not stay.
            Log.e(TAG, "The table is not kept while the app is out of sight", refused)
            stopSelf()
        }

        // Not brought back if the app is stopped: its table went with it
        return START_NOT_STICKY
    }
}
