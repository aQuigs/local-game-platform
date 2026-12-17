package com.sqftware.gamenight.device

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.sqftware.gamenight.platform.Updates

/** What the Play Store offers this player, so a tester is offered what is on their track. It has nothing for a build it did not install. */
class PlayUpdates(private val context: Context) : Updates {
    private val manager by lazy { AppUpdateManagerFactory.create(context) }

    override suspend fun isAvailable() =
        manager.appUpdateInfo.resultOrNull("PlayUpdates", "The Play Store cannot say whether there is an update")?.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE

    override fun open() {
        val page = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}")).setPackage("com.android.vending")

        context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
