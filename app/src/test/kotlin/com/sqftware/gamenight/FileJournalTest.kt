package com.sqftware.gamenight

import com.sqftware.gamenight.device.FileJournal
import com.sqftware.gamenight.device.JournalFolder
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileJournalTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { folder.root.resolve("journal") }

    @Test
    fun wholeLinesAreReadBackInOrderUntilTheyAreCleared() {
        assertEquals(emptyList<String>(), FileJournal(file).read())

        listOf("one", "two").forEach { FileJournal(file).add(it) }
        file.appendText("cut o")
        assertEquals(listOf("one", "two"), FileJournal(file).read())
        FileJournal(file).add("three")
        assertEquals(listOf("one", "two", "three"), FileJournal(file).read())

        FileJournal(file).clear()
        assertEquals(emptyList<String>(), FileJournal(file).read())
    }

    @Test
    fun allOfItIsReplacedAtOnceOrNoneOfIt() {
        val journals = JournalFolder(folder.root.resolve("journals"))
        listOf("one", "two").forEach { journals["first"].add(it) }

        assertTrue(journals["first"].replace(listOf("three")))
        journals["first"].add("four")
        assertEquals(listOf("three", "four"), journals["first"].read())
        assertEquals("with nothing beside it", setOf("first"), journals.addedTo.keys)

        // No folder can be made where there is a file
        val unwritable = JournalFolder(folder.root.resolve("full")).also { folder.root.resolve("full/unfinished").writeText("") }
        unwritable["first"].add("one")
        assertFalse(unwritable["first"].replace(listOf("two")))
        assertEquals(listOf("one"), unwritable["first"].read())
    }

    @Test
    fun aFolderTellsWhenEachJournalInItWasLastAddedTo() {
        val journals = JournalFolder(folder.root.resolve("journals"))
        assertEquals(emptyMap<String, Instant>(), journals.addedTo)

        listOf("first" to 2_000L, "second" to 3_000L, "third" to 1_000L).forEach { (name, addedAt) ->
            journals[name].add(name)
            folder.root.resolve("journals/$name").setLastModified(addedAt)
        }
        journals["second"].clear()

        assertEquals(mapOf("first" to Instant.fromEpochSeconds(2), "third" to Instant.fromEpochSeconds(1)), journals.addedTo)
        assertEquals(listOf("third"), journals["third"].read())
    }

    @Test
    fun aJournalThatCannotBeWrittenIsNoReasonToStop() = assertFalse(FileJournal(folder.root).add("one"))
}
