package com.sqftware.gamenight.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.sqftware.gamenight.platform.Updates

private const val TAG = "PlayUpdates"

/** What the Play Store offers this player, so a tester is offered what is on their track. It has nothing for a build it did not install. */
class PlayUpdates(private val context: Context) : Updates {
    private val manager by lazy { AppUpdateManagerFactory.create(context) }

    override suspend fun isAvailable() =
        manager.appUpdateInfo.resultOrNull(TAG,"The Play Store cannot say whether there is an update")?.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE

    override fun open() {
        val page = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}")).setPackage("com.android.vending")

        try {
            context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (missing: ActivityNotFoundException) {
            // A phone turned away from a table is taken there whether or not it has the Play Store
            Log.w(TAG, "There is no Play Store to update from", missing)
        }
    }
}
