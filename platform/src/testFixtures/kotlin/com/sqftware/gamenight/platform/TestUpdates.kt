package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation

/** Has an update when a test says so, answers only if it [answers], and tells it how often a player went to get one. */
class TestUpdates : Updates {
    var available = false

    var answers = true

    var opened = 0
        private set

    override suspend fun isAvailable(): Boolean {
        if (!answers) awaitCancellation()

        return available
    }

    override fun open() {
        opened++
    }
}
