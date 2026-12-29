package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.KeptSounds
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.anyPace
import com.sqftware.gamenight.platform.recordings
import com.sqftware.gamenight.table.Recent
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioEngineConfigurationChangeNotification
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.AudioToolbox.kSystemSoundID_Vibrate
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationState

/** As many sounds at a time as on Android: the blocks of a tower that falls strike so often that fewer would run out. */
private const val VOICES = 32

/** Until it vibrates the second of two times. */
private val AGAIN = 450.milliseconds

/** How many bytes of sounds are kept decoded, of 80 MB in all. */
private const val ROOM = 32 * 1024 * 1024

/**
 * Recorded sounds, the vibration of a notification, and a notice of [yourTurn] while the app is out of sight, when iOS lets it make no sound itself. For the main
 * thread alone.
 */
class PhoneCues(private val speaker: Speaker, private val yourTurn: String) : Cues {
    private val scope = MainScope()

    /** The last ones that were heard or that a game is to have ready. */
    private val decoded = Recent<String, AVAudioPCMBuffer>(ROOM) { it.frameLength.toInt() * Float.SIZE_BYTES }
    private var readying: Job? = null

    /** Those that are not kept going. */
    private val voices = mutableListOf<Voice>()

    private val kept = KeptSounds(
        start = { heard, volume, pace -> freeVoice().apply { play(soundOf(heard), volume, pace, isLoop = true) } },
        change = Voice::change,
        stop = {
            it.stop()
            voices += it
        },
    )

    /** Whether a game's own music is kept going, which the app's gives way to. */
    val playsMusic: StateFlow<Boolean> get() = kept.playsMusic

    private val isInSight get() = UIApplication.sharedApplication.applicationState != UIApplicationState.UIApplicationStateBackground

    init {
        whenever(UIApplicationDidBecomeActiveNotification, ::callOff)
        whenever(UIApplicationDidEnterBackgroundNotification, kept::hide)

        // What put the speaker to sleep is over, as a call, or there is another now, as headphones
        for (notice in listOf(AVAudioSessionInterruptionNotification, AVAudioEngineConfigurationChangeNotification, UIApplicationDidBecomeActiveNotification)) {
            whenever(notice) { kept.all.forEach { it.goOn() } }
        }
    }

    override fun ready(all: List<Heard>) {
        readying?.cancel()
        readying = scope.launch {
            for (recording in all.flatMap { it.recordings }) {
                if (recording !in decoded.all) decoded[recording] = withContext(Dispatchers.Default) { decode(recording) }
            }
        }
    }

    private fun decode(name: String) = checkNotNull(Decoding(recording(name)).next()) { "$name is empty" }

    /** One that was not ready is decoded by now all the same: that takes about a hundredth of the time that it is heard for. */
    private fun soundOf(heard: Heard) = heard.recordings.random().let { recording -> decoded[recording] ?: decode(recording).also { decoded[recording] = it } }

    /** The one that is over, or will be first where there are no more to be had. */
    private fun freeVoice(): Voice {
        val first = voices.minByOrNull { it.end }
        val areAllMade = voices.size + kept.all.size >= VOICES

        return if (first != null && (first.end.hasPassedNow() || areAllMade)) first.also(voices::remove) else Voice(speaker)
    }

    override fun sound(heard: Heard, volume: Float) {
        if (heard is Softly) return sound(heard.what, volume * heard.percent / 100)
        if (isInSight) voices += freeVoice().apply { play(soundOf(heard), volume, heard.anyPace()) }
    }

    override fun keep(heard: Heard, volume: Float, pace: Float) = kept.keep(heard, if (isInSight) volume else 0f, pace)

    override fun vibrate(cue: Cue, evenInSight: Boolean) {
        if (!isInSight || !evenInSight) return

        scope.launch {
            AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
            if (cue == Cue.YOUR_TURN) {
                delay(AGAIN)
                AudioServicesPlaySystemSound(kSystemSoundID_Vibrate)
            }
        }
    }

    override fun call(isLoud: Boolean) {
        if (!isInSight) Notices.call(yourTurn, isLoud)
    }

    override fun callOff() = Notices.callOff()

    override suspend fun standBy(): Nothing {
        speaker.isReady = true

        try {
            // The first time takes a quarter of a second
            withContext(Dispatchers.Default) { speaker.wake() }
            awaitCancellation()
        } finally {
            speaker.isReady = false
        }
    }

    // Nothing here can keep an iPhone from it
    override suspend fun stayAwake(wait: suspend () -> Unit) = wait()
}
