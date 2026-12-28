package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.matchFrom
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a move answers, and how long there is for it. */
class MatchTest {
    private fun Table.match(): Match<Table> = Munchkin.matchFrom(copy(seconds = 5), players.size)

    /** As [seat] taps [word], having seen the table [as it was then][seen]. Null where that comes too late. */
    private fun Match<Table>.says(seat: Seat, word: String, seen: Match<Table> = this): Match<Table>? = play(seat, seen.snapshot(seat).moves.first { it is Move.Say && it.word == word }, seen.version)
    private fun Match<Table>.done(seat: Seat, word: String) = checkNotNull(says(seat, word)) { "$word comes too late" }

    /** Ann is ahead of a goblin, and each of the others has something that could change it. */
    private val winning = table(player(8), player(hand = listOf(Card.ANCIENT)), player(hand = listOf(Card.MAGIC_MISSILE, Card.ELF))).facing(Card.LAME_GOBLIN)
    private val claimed = winning.match().done(ANN, "Kill it!")

    private fun Match<Table>.plays(seat: Seat, card: Card, seen: Match<Table> = this) =
        play(seat, seen.snapshot(seat).moves.filterIsInstance<Move.Play>().first { it.from.seat == seat && it.positions == listOf(seen.state[seat].hand.indexOf(card.one)) }, seen.version)

    @Test
    fun `what one says to a win leaves the others theirs, and as long as they had`() {
        for (word in listOf("OK", "Wait!")) assertNotNull(word, claimed.done(BEN, word).says(CAT, "OK", seen = claimed))

        assertEquals(claimed.timerSince, claimed.done(BEN, "OK").timerSince)
        assertEquals(claimed.snapshot(CAT).promptedSince, claimed.done(BEN, "OK").snapshot(CAT).promptedSince)
    }

    @Test
    fun `a card on its way as the win is claimed still counts, but an OK to a fight that has changed does not`() {
        val changed = checkNotNull(claimed.plays(BEN, Card.ANCIENT, seen = winning.match()))

        assertNull(changed.state.fight?.claim)
        assertNull(changed.says(ANN, "Run away", seen = changed)?.says(CAT, "OK", seen = claimed))
    }

    @Test
    fun `whoever holds a win up has longer, but not forever, and then the others have their time again`() {
        val held = claimed.done(BEN, "Wait!")
        assertEquals(listOf(5.seconds, 20.seconds), listOf(claimed.timer, held.timer))

        val on = held.done(BEN, "OK")
        assertEquals(5.seconds to on.version, on.timer to on.timerSince)
        assertNull(held.timeUp().state.fight)
    }

    @Test
    fun `nobody agrees to a trade that they have not seen`() {
        val goods = listOf(Card.HUGE_ROCK, Card.LEATHER_ARMOR).map { setOf(it.one) }
        fun Table.offers(by: Seat, copies: Set<Copy>) = with(by) { copy(desk = Desk.Trading(ANN, copies, isOffered = true)) }
        val first = table(player(), player(1, Card.LEATHER_ARMOR), player(1, Card.HUGE_ROCK)).offers(CAT, goods[0]).match()
        val both = checkNotNull(table(player(), player(1, Card.LEATHER_ARMOR), player(1, Card.HUGE_ROCK)).offers(CAT, goods[0]).with(BEN) { copy(desk = Desk.Trading(ANN, goods[1])) }.match().let { before -> before.says(BEN, "Offer it")?.let { before to it } })

        assertNotNull(first.says(ANN, "Agree"))
        assertNull("Ben's came before Cat's", both.second.says(ANN, "Agree", seen = both.first))
    }

    @Test
    fun `it is a race only while others could change what a move is for`() {
        assertTrue(claimed.isRace)
        assertFalse(table(player(), player(), player()).match().isRace)
        assertFalse(claimed.done(BEN, "OK").done(CAT, "OK").isRace)
    }

    @Test
    fun `everything that can be done about a win is there to race for, so that nobody is told it is their turn`() {
        val geared = winning.with(BEN) { copy(laid = listOf(Laid(Card.HELM_OF_COURAGE.one))) }.match().done(ANN, "Kill it!").snapshot(BEN)

        assertEquals(geared.moves.toSet(), geared.raced)
    }

    @Test
    fun `asking for help twice takes it back, and never runs away`() {
        val losing = table(player(), player(), player()).facing(Card.ORCS).match()
        fun Match<Table>.words() = snapshot(ANN).moves.filterIsInstance<Move.Say>().map { it.word }
        val asked = losing.done(ANN, "Ask for help")

        assertEquals(losing.words().map { if (it == "Ask for help") "Never mind" else it }, asked.words())
        assertEquals(losing.words(), asked.done(ANN, "Never mind").words())
    }

    @Test
    fun `whoever asked for help and then comes out ahead is no longer told to wait for it`() {
        val losing = table(player(2), player(hand = listOf(Card.MAGIC_MISSILE)), player()).facing(Card.PIT_BULL)
        val asking = losing.after(Deed.AsksForHelp(ANN))
        val saved = asking.after(asking.deeds(BEN).first { it is Deed.Plays && it.at == Aim.OfSide(isAgainst = false) })
        fun Table.prompt() = match().snapshot(ANN).view.ask

        assertEquals("You lose a tie", losing.prompt())
        assertEquals("Waiting for help", asking.prompt())
        assertEquals("You're winning", saved.prompt())
    }

    @Test
    fun `a fight counts as won by the levels it brought, however it ended`() {
        val lunch = winning.with(BEN) { copy(hand = listOf(Card.OUT_TO_LUNCH.one)) }.after(Deed.Claims(ANN))

        assertTrue(claimed.state.after(Deed.SaysOkay(BEN)).run { isWonBy(ANN, after(Deed.SaysOkay(CAT))) })
        assertTrue("at once", table(player(8), player(), player()).facing(Card.LAME_GOBLIN).run { isWonBy(ANN, after(Deed.Claims(ANN))) })
        assertFalse(lunch.isWonBy(ANN, lunch.after(Deed.Plays(BEN, Card.OUT_TO_LUNCH.one))))
    }
}
