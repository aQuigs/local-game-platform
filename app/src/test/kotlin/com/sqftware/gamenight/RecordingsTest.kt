package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.allHeard
import com.sqftware.gamenight.platform.pieces
import com.sqftware.gamenight.platform.recordings
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerTune
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PACKET_MILLIS = 20

/** What Opus makes of a packet of silence. */
private const val SILENT_BYTES = 3

/** How long a recording may go on into what comes next, its last packet included. */
private const val LINGERS = 100

/** What is heard each time that physics makes something hit something. */
private val HITS = setOf(
    "balls", "base", "block", "border", "bounce", "bounce_soft", "cage", "clack", "cue_strike", "cushion", "disc_hit", "glass", "pocket", "pool_break", "pool_click", "rim", "ring_click",
    "ring_pocket", "ring_rim", "ring_strike", "stuck", "tear", "wall_tick", "weights",
)

/** How many packets one hit may take to be all heard, after which it only rings on. */
private const val STRIKING = 9

/** Opus takes so many times as many bytes as is usual for a packet in which something starts. */
private const val STARTS = 1.35

/**
 * How many milliseconds of silence the recordings of a cue may start with, by what they are called, where it waits: for its piece, still
 * seen to fall or turn over, to be about to land, or for the move that brought it about to be heard first.
 */
internal val WAITS = mapOf(
    Cue.FLAP_MOVED to ("flap" to 80),
    Cue.PIECE_TURNED to ("turned" to 200),
    Cue.PIECE_DROPPED to ("dropped" to 280),
    Cue.PIECE_TAKEN to ("taken" to 140),
    Cue.YOUR_TURN to ("your_turn" to 240),
    Cue.GAME_OVER to ("game_over" to 240),
)

/** All but the music. */
internal fun recordings(): List<File> = File("../sounds/raw").listFiles().orEmpty().filterNot { it.name.startsWith("music") }

class RecordingsTest {
    /** They are found by their names, so one that is spelled otherwise would only be silent. */
    @Test
    fun whatIsHeardHasItsRecordingsAndNoneIsLeftOver() =
        assertEquals((allHeard.flatMap { it.recordings } + Mood.entries.flatMap { it.pieces }).toSet(), File("../sounds/raw").list().orEmpty().map { it.removeSuffix(".ogg") }.toSet())

    @Test
    fun aMoveIsHeardAsItIsMade() {
        val waits = WAITS.values.toMap()
        val silences = recordings().associate { it.nameWithoutExtension to silence(it) }

        assertTrue(silences.isNotEmpty())
        assertEquals("starts late", emptyMap<String, Int>(), silences.filter { (name, silence) -> silence > (waits[name.replace(Regex("_\\d+$"), "")] ?: PACKET_MILLIS) })
    }

    /** Whatever it goes on to hit is heard as it does, so a clatter in a recording would be heard with nothing to see. */
    @Test
    fun whatPhysicsHitsIsHeardAsOneHit() {
        val hits = recordings().filter { it.nameWithoutExtension.replace(Regex("_\\d+$"), "") in HITS }

        assertTrue("some are gone", hits.size >= HITS.size)
        // The last two are of how it is cut off
        assertEquals(emptyList<String>(), hits.filter { hit -> audio(hit).let { all -> all.drop(STRIKING).dropLast(2).any { it > STARTS * all.sorted()[all.size / 2] } } }.map { it.name })
    }

    @Test
    fun aTowersTuneIsOverBeforeWhatComesAfterIt() {
        val over = TowerTune.entries.associateWith { tune -> audio(File("../sounds/raw/tower_${tune.name.lowercase()}_1.ogg")).size * PACKET_MILLIS - tune.millis }

        assertEquals(emptyMap<TowerTune, Int>(), over.filterValues { it > LINGERS })
    }

    @Test
    fun aTowersMotorIsOverOnceItsDrumIsStill() {
        for (tower in listOf(false, true).flatMap { isFast -> (1 until Tower.STOPS).map { Tower(0, it, isFast = isFast) } }) {
            val (motor, at) = tower.beats.last()
            val over = at + audio(File("../sounds/raw/tower_${(motor as Cue).name.lowercase()}_1.ogg")).size * PACKET_MILLIS

            assertTrue("$tower is heard for $over of ${tower.millis} ms", over <= tower.millis + PACKET_MILLIS)
        }
    }

    private fun silence(recording: File): Int = audio(recording).takeWhile { it <= SILENT_BYTES }.size * PACKET_MILLIS

    /** The size of each packet of sound. */
    private fun audio(recording: File): List<Int> {
        val ogg = recording.readBytes()
        assertTrue("$recording is not in Opus", "OpusHead" in ogg.decodeToString())

        // The first two are about the rest
        return packets(ogg).drop(2)
    }

    /** The size of each packet in an Ogg file. */
    private fun packets(ogg: ByteArray): List<Int> = buildList {
        var page = 0
        var size = 0

        while (page < ogg.size) {
            val segments = ogg.drop(page + 27).take(ogg[page + 26].toUByte().toInt()).map { it.toUByte().toInt() }

            for (segment in segments) {
                size += segment
                // A packet that fills a segment goes on in the next
                if (segment < 255) {
                    add(size)
                    size = 0
                }
            }
            page += 27 + segments.size + segments.sum()
        }
    }
}
