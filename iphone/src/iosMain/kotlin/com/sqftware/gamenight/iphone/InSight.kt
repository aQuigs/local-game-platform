package com.sqftware.gamenight.iphone

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/** For what an app may do only while it is in sight, as to draw with OpenGL, for which iOS ends any other. */
object InSight {
    private val lock = SynchronizedObject()
    private val isInSight = MutableStateFlow(true)

    init {
        whenever(UIApplicationDidEnterBackgroundNotification) { synchronized(lock) { isInSight.value = false } }
        whenever(UIApplicationWillEnterForegroundNotification) { isInSight.value = true }
    }

    /** Does [act] once the app is in sight, which does not leave it until that is done. */
    suspend fun <T> only(act: () -> T): T {
        while (true) {
            isInSight.first { it }
            synchronized(lock) { if (isInSight.value) return act() }
        }
    }
}
