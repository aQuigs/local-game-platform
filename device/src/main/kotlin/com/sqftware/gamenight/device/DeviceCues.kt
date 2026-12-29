package com.sqftware.gamenight.device

import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.KeptSounds
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.allHeard
import com.sqftware.gamenight.platform.anyPace
import com.sqftware.gamenight.platform.recordings
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private const val TAG = "DeviceCues"

private val ONCE = VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE)
private val TWICE = VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1)

// For a player who has left their phone for good: after this, reminders come only when something else wakes it
private val AWAKE = 10.minutes

// So many sounds at a time, since a SoundPool with 128 still to decode holds up whoever has it load another, and that is the app as it opens. Few, for
// those that are to be ready first to wait for no more
private const val LOADING = 8

/**
 * Recorded sounds, at the volume of music and games, which the volume keys set and a phone on vibrate still plays, the
 * vibration of a notification, and [turnNotice] while the app's [window] is out of sight.
 */
class DeviceCues(private val window: View, private val turnNotice: () -> Notification) : Cues, AutoCloseable {
    private val vibrator = window.context.getSystemService(Vibrator::class.java)
    private val notices = window.context.getSystemService(NotificationManager::class.java)
    private val awake = window.context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gamenight:reminder")
        // Or letting go of it after its time is up would be an error
        .apply { setReferenceCounted(false) }
    private val isInSight get() = window.windowVisibility == View.VISIBLE

    private val pool = SoundPool.Builder()
        // As many as Android gives, since a sound that cuts another short has to wait for that: the blocks of a tower that falls and marbles that pour into a
        // tube strike so often that fewer would run out
        .setMaxStreams(32)
        .setAudioAttributes(gameAudio(AudioAttributes.CONTENT_TYPE_SONIFICATION))
        .build()
        .apply {
            setOnLoadCompleteListener { _, sound, status ->
                if (status != 0) Log.w(TAG, "Sound $sound is not heard: $status")
                loadNext()
            }
        }

    private val unloaded = ArrayDeque(allHeard.flatMap { heard -> heard.recordings.map { heard to it } })
    private val sounds = mutableMapOf<Heard, MutableList<Int>>()

    /** By the stream of each. */
    private val kept = KeptSounds(
        // 0 for one not loaded yet, which plays nothing
        start = { heard, volume, pace -> pool.play(soundOf(heard), volume, volume, 1, -1, pace).takeIf { it != 0 } },
        change = { stream, volume, pace ->
            pool.setVolume(stream, volume, volume)
            pool.setRate(stream, pace)
        },
        stop = pool::stop,
    )

    /** Whether a game's own music is kept going, which the app's gives way to. */
    val playsMusic: StateFlow<Boolean> get() = kept.playsMusic

    private val hidden = ViewTreeObserver.OnWindowVisibilityChangeListener { visibility -> if (visibility != View.VISIBLE) kept.hide() }

    init {
        window.viewTreeObserver.addOnWindowVisibilityChangeListener(hidden)
        repeat(LOADING) { loadNext() }
    }

    private fun loadNext() {
        val (heard, recording) = unloaded.removeFirstOrNull() ?: return

        sounds.getOrPut(heard) { mutableListOf() } += pool.load(window.context, window.context.recording(recording), 1)
    }

    override fun ready(all: List<Heard>) = unloaded.sortBy { (heard) -> if (heard in all) all.indexOf(heard) else all.size }

    /** 0, which plays nothing, for one whose turn to load has not come. */
    private fun soundOf(heard: Heard) = sounds[heard]?.random() ?: 0

    // Out of sight, the app speaks up only for what its player may want to come back to
    private fun isHeardNow(heard: Heard) = !heard.isSoundOfPlay || isInSight

    override fun sound(heard: Heard, volume: Float) {
        if (heard is Softly) {
            return sound(heard.what, volume * heard.percent / 100)
        }
        if (!isHeardNow(heard)) {
            return
        }

        pool.play(soundOf(heard), volume, volume, 1, 0, heard.anyPace())
    }

    override fun keep(heard: Heard, volume: Float, pace: Float) = kept.keep(heard, if (isHeardNow(heard)) volume else 0f, pace)

    override fun vibrate(cue: Cue, evenInSight: Boolean) {
        if (isInSight && !evenInSight) {
            return
        }

        // Never as a touch, which a player may have turned off. Only a notification is felt out of sight, and not on a silenced phone
        val usage = if (isInSight) VibrationAttributes.USAGE_MEDIA else VibrationAttributes.USAGE_NOTIFICATION

        vibrator.vibrate(if (cue == Cue.YOUR_TURN) TWICE else ONCE, VibrationAttributes.createForUsage(usage))
    }

    override fun call(isLoud: Boolean) {
        if (!isInSight) {
            notices.notify(TURN_NOTICE_ID, turnNotice())
        }
    }

    override fun callOff() = notices.cancel(TURN_NOTICE_ID)

    /** A phone's speaker sleeps after a few seconds with nothing to play, so this plays it a sound at no volume, over and over. */
    override suspend fun standBy(): Nothing {
        var unheard = 0

        try {
            // Nothing plays until it has been loaded
            while (unheard == 0) {
                // Of a higher priority than any sound, so that none takes its place
                unheard = pool.play(soundOf(Cue.YOUR_TURN), 0f, 0f, 2, -1, 1f)
                delay(100.milliseconds)
            }
            awaitCancellation()
        } finally {
            pool.stop(unheard)
        }
    }

    override suspend fun stayAwake(wait: suspend () -> Unit) {
        awake.acquire(AWAKE.inWholeMilliseconds)
        try {
            wait()
        } finally {
            awake.release()
        }
    }

    override fun close() {
        window.viewTreeObserver.removeOnWindowVisibilityChangeListener(hidden)
        callOff()
        pool.release()
    }
}
