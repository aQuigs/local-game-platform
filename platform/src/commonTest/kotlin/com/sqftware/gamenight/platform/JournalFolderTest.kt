package com.sqftware.gamenight.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString

class JournalFolderTest {
    private val folder = Path(SystemTemporaryDirectory, "journals-${Uuid.random()}")
    private val journals = JournalFolder(folder)

    @Test
    fun wholeLinesAreReadBackInOrderUntilTheyAreCleared() {
        assertEquals(emptyList(), journals["game"].read())

        listOf("one", "zwö🂡lf").forEach { assertTrue(journals["game"].add(it)) }
        SystemFileSystem.sink(Path(folder, "game"), append = true).buffered().use { it.writeString("cut o") }
        assertEquals(listOf("one", "zwö🂡lf"), journals["game"].read())
        journals["game"].add("three")
        assertEquals(listOf("one", "zwö🂡lf", "three"), journals["game"].read())

        journals["game"].clear()
        journals["game"].clear()
        assertEquals(emptyList(), journals["game"].read())
    }

    @Test
    fun allOfItIsReplacedAtOnceOrNoneOfIt() {
        listOf("one", "two").forEach { journals["first"].add(it) }

        assertTrue(journals["first"].replace(listOf("three")))
        journals["first"].add("four")
        assertEquals(listOf("three", "four"), journals["first"].read())
        assertEquals(setOf("first"), journals.addedTo.keys, "with nothing beside it")

        // Nothing can be written where there is a folder
        SystemFileSystem.createDirectories(Path(folder, "unfinished", "first"))
        assertFalse(journals["first"].replace(listOf("five")))
        assertEquals(listOf("three", "four"), journals["first"].read())
    }

    @Test
    fun aFolderTellsWhenEachJournalInItWasLastAddedTo() {
        assertEquals(emptyMap(), journals.addedTo)

        listOf("first", "second", "third").forEach { journals[it].add(it) }
        journals["second"].clear()

        assertEquals(setOf("first", "third"), journals.addedTo.keys)
        assertTrue(journals.addedTo.values.all { (Clock.System.now() - it).absoluteValue < 1.minutes })
        assertEquals(listOf("third"), journals["third"].read())
    }

    @Test
    fun aJournalThatCannotBeWrittenIsNoReasonToStop() {
        SystemFileSystem.createDirectories(Path(folder, "game"))

        assertFalse(journals["game"].add("one"))
    }
}
