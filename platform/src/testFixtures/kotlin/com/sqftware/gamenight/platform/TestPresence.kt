package com.sqftware.gamenight.platform

import java.util.concurrent.CopyOnWriteArrayList

/** Keeps nothing, and tells a test what the app asked to be kept at. */
class TestPresence : Presence {
    /** What the app is being kept at now, the latest last. */
    val stays = CopyOnWriteArrayList<Stay>()

    override suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T {
        stays += stay

        try {
            return atTheTable()
        } finally {
            stays -= stay
        }
    }
}
