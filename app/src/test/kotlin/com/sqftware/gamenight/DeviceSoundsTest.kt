package com.sqftware.gamenight

import android.app.Notification
import android.content.Context
import android.media.SoundPool
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.device.DeviceCues
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSoundPool

/** Android's own limit. */
private const val MOST_WAITING = 128

@RunWith(AndroidJUnit4::class)
@Config(shadows = [SlowSoundPool::class])
class DeviceSoundsTest {
    @Test
    fun theAppOpensWithoutWaitingForItsSounds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val waiting = SlowSoundPool.waiting
        val loaded = mutableSetOf<String>()

        DeviceCues(View(context)) { Notification() }

        while (waiting.isNotEmpty()) {
            val (pool, sound) = waiting.removeFirst()
            loaded += context.resources.getResourceEntryName(sound)
            pool.notifyResourceLoaded(sound, true)
        }

        assertEquals(listOf("your_turn", "tick_1", "game_over"), loaded.take(3))
        assertEquals(recordings().map { it.nameWithoutExtension }.toSet(), loaded)
    }
}

/** Decodes a sound only as it is told to, and fails where Android's would hold up the app until it had decoded another. */
@Implements(SoundPool::class)
class SlowSoundPool : ShadowSoundPool() {
    @Implementation
    override fun load(context: Context, sound: Int, priority: Int): Int {
        check(waiting.size < MOST_WAITING) { "The app is held up by its sounds" }
        waiting += this to sound

        return super.load(context, sound, priority)
    }

    companion object {
        val waiting = ArrayDeque<Pair<SlowSoundPool, Int>>()
    }
}
