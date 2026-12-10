package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.elementDescriptors
import org.junit.Assert.assertEquals
import org.junit.Test

/** The page knows everything by name that the app's compiler makes sure the app does. */
class PageWordsTest {
    @OptIn(ExperimentalSerializationApi::class)
    private fun KSerializer<*>.names() = descriptor.getElementDescriptor(1).elementDescriptors.map { it.serialName }

    private fun assertNamed(file: String, names: List<String>, written: (String) -> String) {
        val text = checkNotNull(javaClass.getResource("/browser/$file")).readText()

        assertEquals("not in $file", emptyList<String>(), names.filter { written(it) !in text })
    }

    @Test
    fun everyMove() = assertNamed("offer.js", Move.serializer().names()) { "kind('$it')" }

    @Test
    fun everyKindOfPiece() = assertNamed("pieces.js", PieceKind.entries.map { it.name }) { " $it: {" }

    @Test
    fun everyPlaceOfAPile() = assertNamed("table.js", PilePlace.serializer().names()) { "'$it'" }

    @Test
    fun everyLayoutButTheOneWithNothingToIt() = assertNamed("table.js", (PileLayout.entries - PileLayout.ROW).map { it.name }) { "'$it'" }
}
