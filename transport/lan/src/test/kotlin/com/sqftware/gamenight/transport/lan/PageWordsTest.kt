package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.ANYWHERE
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.ExampleStep
import com.sqftware.gamenight.platform.sounds
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.capitalized
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import org.junit.Assert.assertEquals
import org.junit.Test

/** The page knows everything by name that the app's compiler makes sure the app does. */
class PageWordsTest {
    @OptIn(ExperimentalSerializationApi::class)
    private fun KSerializer<*>.names() = descriptor.getElementDescriptor(1).elementDescriptors.map { it.serialName }

    private fun textOf(file: String) = checkNotNull(javaClass.getResource("/browser/$file")).readText()

    private fun assertNamed(file: String, names: List<String>, written: (String) -> String) = assertNamed(listOf(file), names, written)

    private fun assertNamed(files: List<String>, names: List<String>, written: (String) -> String) {
        val text = files.joinToString("\n") { textOf(it) }

        assertEquals("not in $files", emptyList<String>(), names.filter { written(it) !in text })
    }

    @Test
    fun everyMove() = assertNamed("offer.js", Move.serializer().names()) { "kind('$it')" }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun everyPartOfAnExampleAndItsSteps() = assertNamed(listOf("draw.js", "example.js", "replay.js"), (Example.serializer().descriptor.elementNames + ExampleStep.serializer().descriptor.elementNames).distinct()) { ".$it" }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun everyPartOfALesson() = assertNamed("lessons.js", listOf(Lesson.serializer(), Illustration.serializer(), Scene.serializer()).flatMap { it.descriptor.elementNames }) { it }

    @Test
    fun everyKindOfPiece() = assertNamed("pieces.js", PieceKind.entries.map { it.name }) { " $it: {" }

    /** Or the page breaks where one is on a board, as in a picture in How to play. */
    @Test
    fun everyPieceItDrawsIsSpoken() = assertEquals(emptyList<String>(), Regex("(?m)^ {4}(\\w+): \\{ draw: (?!.*spoken: ).*").findAll(textOf("pieces.js")).map { it.groupValues[1] }.toList())

    /** In order too, for the tabs to be as in the app. */
    @Test
    fun everyCategoryOfGames() = assertNamed("draw.js", listOf(GameCategory.entries.joinToString { "${it.medium}: '${it.name.lowercase().replaceFirstChar(Char::uppercase)}'" })) { "const CATEGORIES = { $it };" }

    @Test
    fun everyTraitOfAGame() {
        fun List<Enum<*>>.named() = joinToString { "${it.name}: '${capitalized(it.name)}'" }

        assertNamed("draw.js", listOf("difficulty: { ${Difficulty.entries.named()} }, length: { ${Length.entries.named()} }")) { "const TRAITS = { $it };" }
    }

    /** In order too, since a hand is sorted by it. */
    @Test
    fun everySignAndColorOfACard() {
        val signs = textOf("pieces.js").substringAfter("const SIGNS = {").substringBefore("};")

        assertEquals(CardSign.entries.map { it.name }, Regex("(?m)^ {4}(\\w+):").findAll(signs).map { it.groupValues[1] }.toList())
        assertNamed("pieces.js", listOf(CardColor.entries.joinToString { "'$it'" })) { "const COLORS = [$it];" }
    }

    @Test
    fun everySoundOfAPiece() = assertNamed("main.js", Regex("[A-Z]+_[A-Z]+(?=:)").findAll(textOf("heard.js")).map { it.value }.toList()) { "$it: sound(" }

    @Test
    fun everySoundThatATableWantsFirst() = assertNamed(listOf("main.js", "roll.js"), (PieceKind.entries.flatMap { it.sounds } + ANYWHERE).filterIsInstance<Cue>().map { it.name }) { " $it: " }

    @Test
    fun everyPlaceOfAPile() = assertNamed(listOf("table.js", "parting.js"), PilePlace.serializer().names()) { "'$it'" }

    @Test
    fun everyLayoutButTheOneWithNothingToIt() = assertNamed("table.js", (PileLayout.entries - PileLayout.ROW).map { it.name }) { "'$it'" }
}
