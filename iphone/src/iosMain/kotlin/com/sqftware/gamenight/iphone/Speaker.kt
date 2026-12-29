package com.sqftware.gamenight.iphone

import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioNode
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPlayerNode
import platform.AVFAudio.AVAudioPlayerNodeBufferInterrupts
import platform.AVFAudio.AVAudioPlayerNodeBufferLoops
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioUnitVarispeed
import platform.AVFAudio.setActive
import platform.AVFAudio.setPreferredIOBufferDuration

/** How long the phone takes to play what it is given, in seconds, for a sound to come with what is seen. */
private const val AT_ONCE = 0.005

/** Until it is tried again where it could not be woken, as during a call: each try takes a while. */
private val TRIED = 1.seconds

/**
 * What all that the app plays goes through. It is heard with whatever else the phone plays, and not at all while that is on silent, as other games on an iPhone.
 * It falls asleep by itself, as for a call, for headphones, or once the app is out of sight, and is woken by whoever has something to play.
 */
@OptIn(ExperimentalForeignApi::class)
class Speaker {
    private val lock = SynchronizedObject()
    private val session = AVAudioSession.sharedInstance()
    private val engine = AVAudioEngine()
    private var wakes = 0
    private var failed: TimeSource.Monotonic.ValueTimeMark? = null

    /** Whether it is kept ready with nothing to play, for what comes to be heard at once, or rests meanwhile. */
    var isReady: Boolean
        get() = !engine.autoShutdownEnabled
        set(isReady) = synchronized(lock) { engine.autoShutdownEnabled = !isReady }

    init {
        isReady = false
        session.setCategory(AVAudioSessionCategoryAmbient, error = null)
        session.setPreferredIOBufferDuration(AT_ONCE, error = null)
    }

    /** Wakes it if it sleeps, with nothing playing. Answers how many times it was woken by now, or null where it cannot be, when to have anything play would end the app. */
    fun wake(): Int? = synchronized(lock) {
        if (engine.running) return wakes
        if (failed?.let { it.elapsedNow() < TRIED } == true) return null

        wakes++
        // One that was playing says that it still is, and is never heard again unless it is stopped
        engine.attachedNodes.forEach { (it as? AVAudioPlayerNode)?.stop() }
        session.setActive(true, error = null)
        failed = if (engine.startAndReturnError(null)) null else TimeSource.Monotonic.markNow()

        return wakes.takeIf { failed == null }
    }

    /** Whether it has been awake ever since it [woke] for that time, and so still plays what it was given then. */
    fun isAwakeSince(woke: Int?): Boolean = synchronized(lock) { engine.running && wakes == woke }

    /** Has what the first plays heard through it, by [way] of the others. */
    fun connect(channels: Int, vararg way: AVAudioNode) = synchronized(lock) {
        way.forEach(engine::attachNode)
        for ((from, to) in way.zip(way.drop(1) + engine.mainMixerNode)) engine.connect(from, to, soundOf(channels))
    }
}

/** One of the sounds that are heard at a time, for the main thread alone. */
@OptIn(ExperimentalForeignApi::class)
internal class Voice(private val speaker: Speaker) {
    private val player = AVAudioPlayerNode()
    private val speed = AVAudioUnitVarispeed()
    private var woke: Int? = null
    private var loop: AVAudioPCMBuffer? = null

    /** When what it plays once is over. */
    var end = TimeSource.Monotonic.markNow()
        private set

    init {
        speaker.connect(1, player, speed)
    }

    /** Has it play [sound] in place of whatever it plays, once or over and over. */
    fun play(sound: AVAudioPCMBuffer, volume: Float, pace: Float, isLoop: Boolean = false) {
        change(volume, pace)
        loop = sound.takeIf { isLoop }
        woke = speaker.wake() ?: return

        end = TimeSource.Monotonic.markNow() + (sound.frameLength.toDouble() / RATE / pace).seconds
        player.scheduleBuffer(sound, atTime = null, options = AVAudioPlayerNodeBufferInterrupts or if (isLoop) AVAudioPlayerNodeBufferLoops else 0u, completionHandler = null)
        player.play()
    }

    /** Goes on with what it plays over and over, if the speaker fell asleep on it. */
    fun goOn() {
        if (!speaker.isAwakeSince(woke)) loop?.let { play(it, player.volume, speed.rate, isLoop = true) }
    }

    fun change(volume: Float, pace: Float) {
        player.volume = volume
        speed.rate = pace
    }

    fun stop() {
        loop = null
        end = TimeSource.Monotonic.markNow()
        player.stop()
    }
}
