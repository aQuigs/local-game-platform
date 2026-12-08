package com.sqftware.gamenight.platform

/** Has an update when a test says so, and tells it how often a player went to get one. */
class TestUpdates : Updates {
    var available = false

    var opened = 0
        private set

    override suspend fun isAvailable() = available

    override fun open() {
        opened++
    }
}
