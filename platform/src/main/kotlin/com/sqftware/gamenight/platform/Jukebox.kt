package com.sqftware.gamenight.platform

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** A piece of music as a device plays it, which goes on from where it was, or anew once it has ended. */
interface Record {
    /** Plays it to its end, or until this is canceled, as loud as [volume] has it. */
    suspend fun play(volume: Flow<Float>)
}

/**
 * Plays the [pieces] of each mood one after another, each by the [record] of it, and gives way to anything else that is heard rather than stopping it:
 * what the device plays [elsewhere], and a game's [own] music.
 */
class Jukebox(
    elsewhere: Flow<Boolean>,
    own: Flow<Boolean>,
    pieces: Map<Mood, List<String>> = Mood.entries.associateWith { it.pieces.shuffled() },
    record: (String) -> Record,
) : Music {
    private val givesWay = combine(elsewhere, own) { isElsewhere, isOwn -> isElsewhere || isOwn }.distinctUntilChanged()

    /** The next of each mood first. */
    private val playlists = pieces.mapValues { (_, pieces) -> ArrayDeque(pieces.map(record)) }

    override suspend fun play(mood: Mood, volume: Flow<Float>) {
        val playlist = playlists.getValue(mood)

        givesWay.collectLatest { givesWay ->
            // It may be no more than the gap between two songs
            delay(1.seconds)

            while (!givesWay) {
                playlist.first().play(volume)
                playlist += playlist.removeFirst()
            }
        }
    }
}
