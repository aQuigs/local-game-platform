package com.sqftware.gamenight

import com.sqftware.gamenight.device.FileJournal
import org.junit.Assert.assertEquals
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
    fun aJournalThatCannotBeWrittenIsNoReasonToStop() = FileJournal(folder.root).add("one")
}
