package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Presence
import com.sqftware.gamenight.platform.Stay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIBackgroundTaskInvalid

/**
 * Has the app go on at its table out of sight for as long as iOS lets it: since version 26 it tells the player so in the [words] for their stay, and otherwise it
 * is about half a minute each time.
 */
class PhonePresence(private val words: (Stay) -> String) : Presence {
    private val app = UIApplication.sharedApplication
    private val stays = mutableListOf<Stay>()
    private val long = LongStay(MainScope())
    private var short = UIBackgroundTaskInvalid

    init {
        whenever(UIApplicationDidEnterBackgroundNotification) { if (stays.isNotEmpty() && short == UIBackgroundTaskInvalid) short = app.beginBackgroundTaskWithExpirationHandler(::rest) }
        whenever(UIApplicationWillEnterForegroundNotification, ::rest)
        // It may have been ended meanwhile, and is granted only once the app is all there
        whenever(UIApplicationDidBecomeActiveNotification, ::goOn)
    }

    override suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T {
        withContext(Dispatchers.Main) {
            stays += stay
            goOn()
        }

        return try {
            atTheTable()
        } finally {
            withContext(NonCancellable + Dispatchers.Main) {
                stays -= stay
                goOn()
                if (stays.isEmpty()) rest()
            }
        }
    }

    private fun goOn() = stays.lastOrNull()?.let { long.begin(words(it)) } ?: long.end()

    /** Which has to be said once the time is up, or iOS ends the app. */
    private fun rest() {
        if (short != UIBackgroundTaskInvalid) app.endBackgroundTask(short)
        short = UIBackgroundTaskInvalid
    }
}
