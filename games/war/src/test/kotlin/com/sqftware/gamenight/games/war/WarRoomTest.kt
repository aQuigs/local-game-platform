package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.hostLink
import com.sqftware.gamenight.platform.join
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class WarRoomTest {
    /** Every card a message names, with the name of the pile it lies in, read the way any stranger to the app could. */
    private fun cardsNamedIn(message: String): List<String> {
        val piles = Json.parseToJsonElement(message).jsonObject["view"]?.jsonObject?.get("piles")?.jsonArray.orEmpty()

        return piles.flatMap { pile ->
            val name = pile.jsonObject.getValue("id").jsonObject.getValue("name").jsonPrimitive.content

            pile.jsonObject.getValue("cards").jsonArray.filter { it !is JsonNull }.map { name }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aWholeGameIsPlayedBetweenAHostAndGuestsWhoEachKnowOnlyWhatTheyAreSent() = runTest {
        val room = Room(War, CardWire, host = "Ann", seeds = { 4 })
        val guests = listOf("Bea", "Cy").map { backgroundScope.join(room, CardWire, it).also { guest -> guest.place() } }
        room.deal(Rules.DEFAULT)
        val everyone = listOf(room.hostLink()) + guests.map { it.link() }

        var rounds = 0
        while (true) {
            // Every device hears what the last moves came to before anyone plays again
            runCurrent()
            val showing = everyone.map { it.snapshots.first() }
            if (showing.all { it.outcome != null }) {
                break
            }

            everyone.zip(showing).forEach { (link, now) -> now.moves.singleOrNull()?.let { link.play(it, now.version) } }
            check(++rounds < 20_000) { "still playing after $rounds rounds" }
        }

        assertEquals("everyone is told the same result", 1, everyone.map { it.snapshots.first().outcome }.toSet().size)

        val named = guests.flatMap { it.hostEnd.sent }.flatMap(::cardsNamedIn)
        assertEquals("the only cards ever named to a guest are those turned face up", setOf("faceUp"), named.toSet())
    }
}
