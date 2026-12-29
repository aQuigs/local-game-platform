package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Presence
import com.sqftware.gamenight.platform.Stay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIBackgroundTaskInvalid

/** Has the app go on at its table out of sight for as long as iOS lets it, about half a minute each time. */
class PhonePresence : Presence {
    private val app = UIApplication.sharedApplication
    private var stays = 0
    private var task = UIBackgroundTaskInvalid

    init {
        whenever(UIApplicationDidEnterBackgroundNotification) { if (stays > 0 && task == UIBackgroundTaskInvalid) task = app.beginBackgroundTaskWithExpirationHandler(::rest) }
        whenever(UIApplicationWillEnterForegroundNotification, ::rest)
    }

    override suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T {
        withContext(Dispatchers.Main) { stays++ }

        return try {
            atTheTable()
        } finally {
            withContext(NonCancellable + Dispatchers.Main) { if (--stays == 0) rest() }
        }
    }

    /** Which has to be said once the time is up, or iOS ends the app. */
    private fun rest() {
        if (task != UIBackgroundTaskInvalid) app.endBackgroundTask(task)
        task = UIBackgroundTaskInvalid
    }
}
