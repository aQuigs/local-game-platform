package com.sqftware.gamenight

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Candidate
import com.sqftware.gamenight.platform.Goal
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** A table of phones nearby going from one game to another without closing. */
@RunWith(AndroidJUnit4::class)
class NextGameNearbyTest : PhonesNearby() {
    private val GameNightModel.hosted get() = (screen as Screen.Hosting).table

    private fun GameNightModel.votes(vararg games: String) = does { games.forEach { (screen as Screen.Visiting).visited.vote(it, isFor = true) } }

    private fun GameNightModel.ballot(): List<Candidate>? = visit().place?.ballot

    @Test
    fun aHostChangesGamesAndItsHouseRulesWithoutClosingTheTable() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        bea.joins()
        awaitText("Bea")
        shoot("host-lobby-two")

        tap("Change game")
        awaitText("Speed")
        // Every game, since the host can have anyone sit out, until the host says how many play
        compose.onNodeWithText("Bridge").assertExists()
        compose.filterBy("2")
        compose.onNodeWithText("Bridge").assertDoesNotExist()
        shoot("change-game")
        tap("Shithead")

        awaitText("Keep score")
        compose.onNodeWithText("Shithead").assertExists()
        await("Bea to hear of the game") { bea.visit().place?.game == "Shithead" }
        assertNull(bea.visit().parted)
        assertEquals("Shithead", theTable().sign?.game)
        compose.onNodeWithTag("shithead.jokers").performScrollTo().assertIsOff()
        tap("Jokers")
        await("Bea to hear of the jokers") { HouseRule.Switch("Jokers", on = true) in bea.visit().place?.guide?.rules.orEmpty() }

        // Its house rules are those last chosen for it
        tap("Change game")
        tap("Shithead")
        awaitText("Keep score")
        compose.onNodeWithTag("shithead.jokers").performScrollTo().assertIsOn()

        tap("Deal")
        awaitText("Swap cards, then tap Ready")
    }

    @Test
    fun aHostOpensATableAndPicksItsFirstGameOnceFriendsAreThere() {
        val bea = phone("Bea")
        show(phone("Ann"))

        tap("Host a table")
        awaitText("Pick a game")
        shoot("host-lobby-empty")
        assertEquals(Sign("Ann"), theTable().sign)
        bea.joins()
        awaitText("Bea")
        assertNull(bea.visit().place?.game)
        compose.onNodeWithText("Deal").assertDoesNotExist()

        tap("Pick a game")
        tap("War")
        awaitText("Change game")
        await("Bea to hear of the game") { bea.visit().place?.game == "War" }
        tap("Deal")
        await("Bea to be dealt in") { bea.showing() != null }
    }

    @Test
    fun aHostChangesTheHouseRulesFromTheLobbyWithoutPickingTheGameAgain() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        bea.joins()
        awaitText("Bea")

        compose.onNodeWithTag("war.jokers").performScrollTo().assertIsOff()
        tap("Jokers")

        await("Bea to hear of the jokers") { HouseRule.Switch("Jokers", on = true) in bea.visit().place?.guide?.rules.orEmpty() }
        compose.onNodeWithTag("war.jokers").assertIsOn()
    }

    @Test
    fun aGameForFewerThanAreAtTheTableIsPlayedByThoseTheHostChecks() {
        show(phone("Ann"))
        hostByTouch()
        val bea = phone("Bea").also { it.joins() }
        val cy = phone("Cy").also { it.joins() }
        awaitText("Cy")

        tap("Change game")
        tap("Speed")
        awaitText("Speed takes 2 players. Uncheck someone to seat Cy, or change game.")
        shoot("sit-out-waiting")

        tap("Bea")
        await("Cy to take Bea's seat") { cy.visit().place?.players == listOf("Ann", "Cy") }
        await("Bea to hear of sitting out") { bea.visit().place?.sitsOut == true }
        shoot("sit-out-chosen")

        tap("Deal")
        await("Bea to watch Speed") { bea.link() != null }
        assertEquals(listOf("Ann", "Cy"), bea.visit().place?.players)
    }

    @Test
    fun aHostWhoSitsOutWatchesTheirGuestsPlayOnThePhoneThatRunsIt() {
        show(phone("Ann"))
        hostByTouch()
        val bea = phone("Bea").also { it.joins() }
        phone("Cy").joins()
        awaitText("Cy")

        tap("Ann")
        await("Ann to sit out") { bea.visit().place?.run { players == listOf("Bea", "Cy") && host == "Ann" } == true }
        shoot("host-sits-out")

        tap("Deal")
        awaitText("You're sitting out")
        shoot("host-watches")
        assertEquals(Seat(0), bea.link()?.seat)
    }

    @Test
    fun aHostTakesAVoteAndPlaysTheWinner() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        compose.onNodeWithText("Vote").performScrollTo().assertIsNotEnabled()
        bea.joins()
        awaitText("Bea")

        tap("Vote")
        awaitText("0 of 2 have voted")
        compose.onNodeWithText("Play the winner").assertIsNotEnabled()
        await("Bea's ballot of every game") { bea.ballot()?.map { it.game } == Catalog.map { it.name } }
        tap("Golf")
        awaitText("Play Golf")
        compose.onNodeWithText("Golf").assertIsOn()
        bea.votes("Rummy")
        awaitText("Break the tie")
        bea.votes("Golf")
        awaitText("Play Golf")
        compose.onNodeWithText("2 of 2 have voted").assertExists()
        shoot("host-vote")
        tap("Play Golf")

        awaitText("Keep score")
        compose.onNodeWithText("Golf").assertExists()
        await("the vote over") { bea.visit().place?.run { game == "Golf" && ballot == null } == true }
        tap("Deal")

        await("a game of Golf") { bea.visit().place?.run { game == "Golf" && ballot == null && link != null } == true }
    }

    @Test
    fun aNightIsPlayedToATargetOneGameAfterAnother() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        bea.joins()
        awaitText("Bea")

        tap("Keep score")
        awaitText("Play for as long as you like.")
        shoot("night-picking")
        tap("Wins")
        tap("Play to a target")
        tap("3")
        awaitText("First to 3 wins takes the night.")
        shoot("night-target")
        tap("Start the night")
        await("Bea to hear what is played for") { bea.visit().place?.goal == Goal(Prize.WINS, target = 3) }
        shoot("night-lobby")

        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")
        playToTheEnd(here = Seat(0), other = bea)
        awaitText("First to 3")
        shoot("night-over")
        tap("Back to the lobby")
        awaitText("Winner takes all: only winning a game counts. First to 3 wins takes the night.")
        compose.onNodeWithText("Last game").performScrollTo()
        compose.onNodeWithText("0").performScrollTo()
        shoot("night-lobby-after-one")
        assertEquals(listOf(1, 0), bea.visit().place?.standings?.map { it.score })

        tap("Change")
        tap("Places")
        tap("Save")
        await("the game to count for places") { bea.visit().place?.standings?.map { it.score } == listOf(5, 0) }
    }

    @Test
    fun aNightIsPlayedForMoney() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        bea.joins()
        awaitText("Bea")

        tap("Keep score")
        tap("Money")
        tap("$5k")
        tap("Play to a target")
        awaitText("First to $300,000 wins the night.")
        shoot("night-money")
        tap("$1M")
        tap("Start the night")
        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")
        playToTheEnd(here = Seat(0), other = bea)

        awaitText("First to $1M")
        compose.onNodeWithText("+$5,000").assertExists()
        compose.onNodeWithText("$95,000").assertExists()
        shoot("night-money-over")
    }

    @Test
    fun aVoteCanFollowAGameAndBeCalledOff() {
        val bea = phone("Bea")
        show(phone("Ann"))
        hostByTouch()
        bea.joins()
        awaitText("Bea")
        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")
        playToTheEnd(here = Seat(0), other = bea)
        shoot("host-over-vote")

        tap("Vote on next game")
        await("Bea's ballot") { bea.ballot() != null }
        compose.back()

        awaitText("Change game")
        await("the vote called off") { bea.ballot() == null }
        assertEquals(War.name, bea.visit().place?.game)
    }

    @Test
    fun aGuestVotes() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.hostsWar()
        show(bea)
        joinByTouch("Ann")
        awaitText("Waiting for Ann to start")

        ann.does { hosted.takeVote(Catalog) }
        awaitText("Waiting for Ann to end the vote")
        tap("Dice")
        compose.onNodeWithText("Yahtzee").assertIsOff()
        shoot("guest-vote-dice")
        tap("Cards")
        tap("Golf")
        ann.does { hosted.vote("Golf", isFor = true) }
        awaitText("2 of 2 have voted")
        shoot("guest-vote")
        tap("Golf")
        awaitText("1 of 2 have voted")

        tap("Dice")
        tap("Voted")
        compose.onNodeWithText("Golf").assertIsOff()
        compose.onNodeWithText("Hearts").assertDoesNotExist()
        shoot("guest-vote-voted")
        tap("Golf")
        awaitText("2 of 2 have voted")
        tap("Golf")
        ann.does { hosted.vote("Golf", isFor = false) }
        awaitText("No votes yet.")

        ann.does { change(screen as Screen.Hosting, War) }
        awaitText("Waiting for Ann to start")
    }
}
