package com.sqftware.gamenight.device

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.hardDeadline
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** As the device itself tells what it is playing. */
@RunWith(AndroidJUnit4::class)
class DeviceMusicTest {
    @get:Rule
    val deadline = hardDeadline()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val isHeard get() = context.getSystemService(AudioManager::class.java).activePlaybackConfigurations.map { it.audioAttributes }
        .any { it.usage == AudioAttributes.USAGE_GAME && it.contentType == AudioAttributes.CONTENT_TYPE_MUSIC }

    private suspend fun awaitHeard(heard: Boolean) = withTimeout(10.seconds) {
        while (isHeard != heard) delay(50.milliseconds)
    }

    /** Runs [test] with the [mood] of [device] playing until it is done. */
    private fun during(device: DeviceMusic, mood: Mood = Mood.CALM, test: suspend () -> Unit) = runBlocking {
        val playing = launch(Dispatchers.Default) { device.play(mood, flowOf(0.5f)) }

        try {
            awaitHeard(true)
            test()
        } finally {
            playing.cancelAndJoin()
        }
        awaitHeard(false)
    }

    @Test
    fun itGivesWayToAnythingElseThatPlays() = during(DeviceMusic(context)) {
        val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
        val other = MediaPlayer.create(context, R.raw.music_piano, media, AudioManager.AUDIO_SESSION_ID_GENERATE)

        try {
            other.start()
            awaitHeard(false)
        } finally {
            other.release()
        }
        awaitHeard(true)
    }

    @Test
    fun everyMoodHasMusic() {
        val device = DeviceMusic(context)

        for (mood in Mood.entries) during(device, mood) {}
    }

    @Test
    fun onePieceFollowsAnother() = during(DeviceMusic(context, mapOf(Mood.CALM to listOf(R.raw.game_over, R.raw.music_piano)))) {
        // The first lasts a second, and would be heard to start over
        delay(4.seconds)

        repeat(40) {
            assertTrue(isHeard)
            delay(50.milliseconds)
        }
    }
}
