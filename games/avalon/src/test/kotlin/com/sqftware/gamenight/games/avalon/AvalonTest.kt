package com.sqftware.gamenight.games.avalon

import com.sqftware.gamenight.games.avalon.Avalon.assassinate
import com.sqftware.gamenight.games.avalon.Avalon.evilOption
import com.sqftware.gamenight.games.avalon.Avalon.ladyOption
import com.sqftware.gamenight.games.avalon.Avalon.loyalty
import com.sqftware.gamenight.games.avalon.Avalon.pass
import com.sqftware.gamenight.games.avalon.Avalon.percivalOption
import com.sqftware.gamenight.games.avalon.Avalon.role
import com.sqftware.gamenight.games.avalon.Avalon.tokens
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MissionStage
import com.sqftware.gamenight.table.MissionTable
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val five = listOf(Print.MERLIN, Print.PERCIVAL, Print.SERVANT_A, Print.MORGANA, Print.MERLINS_ASSASSIN)
private val seven = listOf(Print.MERLIN, Print.PERCIVAL, Print.SERVANT_A, Print.SERVANT_B, Print.MORGANA, Print.MERLINS_ASSASSIN, Print.MINION_A)
private val ten = listOf(Print.MERLIN, Print.PERCIVAL, Print.SERVANT_A, Print.SERVANT_B, Print.SERVANT_C, Print.SERVANT_D, Print.MERLINS_ASSASSIN, Print.MORGANA, Print.MORDRED, Print.OBERON)

/** Seat 0 is Merlin and leads, and evil is the last seats. */
class AvalonTest : MissionTable<AvalonState>(Avalon, Print.QUEST_SUCCESS, Print.QUEST_FAIL) {
    private val start = game(five)

    /** After three quests that succeeded, with the Assassin in seat 4. */
    private val lastChance = start.sent(0, 1).sent(0, 1, 2).sent(0, 1)

    /** Seat 6 has the Lady of the Lake, and one of two quests failed. */
    private val withLady = game(seven).copy(ladies = listOf(Seat(6)))
    private val looking = withLady.sent(0, 1).sent(0, 1, 6, failing = setOf(6))

    private val evilWon = won(by = setOf(3, 4))
    private val goodWon = won(by = setOf(0, 1, 2))

    private fun won(by: Set<Int>) = outcomeOf(listOf(by, (0..4).toSet() - by).map { side -> side.map(::Seat).toSet() }, tied = emptySet())

    private fun game(roles: List<Print>) = AvalonState(roles, Seat(0), seed = 7)

    private fun rules(percival: Boolean, evil: String) = Rules.DEFAULT.with(percivalOption, percival).with(evilOption, evilOption.choices.single { evilOption.said(it) == evil })

    private fun AvalonState.facts(seat: Int) = Avalon.view(this, Seat(seat)).facts

    /** Whom [seat] is told of in a peek, as they are marked. */
    private fun AvalonState.marked(seat: Int): Map<String, Set<Int>> = facts(seat).filter { it.isSecret && it.seats.isNotEmpty() }.associate { fact -> fact.label to fact.seats.map { it.index }.toSet() }

    private fun AvalonState.told(seat: Int) = facts(seat).single { it.isSecret && it.seats.isEmpty() }.label

    private fun AvalonState.naming(seat: Int) = making(4, Move.Point(Seat(seat)))

    /** This and each state that follows it by itself. */
    private fun AvalonState.steps() = generateSequence(this, Avalon::onward).toList()

    @Test
    fun whoPlaysIsAsTheRulesSay() {
        fun roles(players: Int, rules: Rules = Rules.DEFAULT) = Avalon.start(players, rules, seed = 1).roles.map { it.word }.sorted()
        val (servant, minion) = Print.SERVANT_A.word to Print.MINION_A.word

        assertEquals(listOf("Assassin", servant, "Merlin", "Morgana", "Percival"), roles(5))
        assertEquals(listOf("Assassin") + List(3) { servant } + listOf("Merlin", minion), roles(6, rules(percival = false, evil = "None")).sorted())
        assertEquals(listOf("Assassin") + List(4) { servant } + listOf("Merlin", "Mordred", "Morgana", "Oberon", "Percival"), roles(10, rules(percival = true, evil = "All three")))
        assertEquals(mapOf(5 to 2, 6 to 2, 7 to 3, 8 to 3, 9 to 3, 10 to 4), Avalon.players.associateWith { players -> Avalon.start(players, Rules.DEFAULT, seed = 1).roles.count { it in Avalon.EVIL } })
    }

    @Test
    fun evilHasRoomForMoreCharactersWithMorePlayers() {
        fun fitting(players: Int) = evilOption.choices.filter { evilOption.limit(it, players) == null }.map(evilOption::said)
        val one = listOf("Morgana", "Mordred", "Oberon")
        val two = listOf("Morgana and Mordred", "Morgana and Oberon", "Mordred and Oberon")

        assertEquals(listOf(one + "None", one + "None", one + two + "None", one + two + "None", one + two + "None", one + two + "All three" + "None"), Avalon.players.map(::fitting))
    }

    @Test
    fun everyoneIsToldOfWhomTheirCharacterSees() {
        val table = game(ten)

        assertEquals(mapOf("Evil" to setOf(6, 7, 9)), table.marked(0))
        assertEquals(mapOf("Merlin?" to setOf(0, 7)), table.marked(1))
        assertEquals(emptyMap<String, Set<Int>>(), table.marked(2))
        assertEquals(listOf(setOf(7, 8), setOf(6, 8), setOf(6, 7)), (6..8).map { table.marked(it)["Evil"] })
        assertEquals(emptyMap<String, Set<Int>>(), table.marked(9))
    }

    @Test
    fun percivalIsSureOfMerlinWithoutMorgana() {
        assertEquals(mapOf("Merlin" to setOf(0)), game(listOf(Print.MERLIN, Print.PERCIVAL, Print.SERVANT_A, Print.MORDRED, Print.MERLINS_ASSASSIN)).marked(1))
    }

    @Test
    fun aPeekSaysWhichSideOneIsOnAndOnAQuestWhatToPlay() {
        assertEquals(listOf("You're good", "You're good", "You're good", "You're evil", "You're evil"), (0..4).map { start.told(it).substringBefore(":") })
        assertEquals(listOf("You're good: play Success", "You're evil: play Success or Fail"), start.picking(0, 4).voting(5).run { listOf(0, 4).map { told(it) } })
    }

    @Test
    fun whoPlaysIsNoSecret() = assertTrue(Fact("With", "Percival, Morgana") in start.facts(2))

    @Test
    fun onlyEvilMayFailAQuest() {
        val quest = start.picking(0, 4).voting(ayes = 5)

        assertEquals(setOf(PrintedCard(Print.QUEST_SUCCESS)), quest.playable(0).keys)
        assertEquals(setOf(PrintedCard(Print.QUEST_SUCCESS), PrintedCard(Print.QUEST_FAIL)), quest.playable(4).keys)
    }

    @Test
    fun threeQuestsThatFailWinForEvilWithNobodyNamed() {
        val lost = start.sent(0, 4, failing = setOf(4)).sent(0, 1, 4, failing = setOf(4)).sent(0, 4, failing = setOf(4))

        assertEquals(evilWon, Avalon.outcome(lost))
        assertNull(lost.named)
    }

    @Test
    fun fiveTeamsTurnedDownWinForEvilEvenOnceTwoQuestsSucceeded() {
        val two = start.sent(0, 1).sent(0, 1, 2)

        assertEquals(evilWon, Avalon.outcome((1..5).fold(two) { state, _ -> state.picking(0, 1).voting(ayes = 0) }))
    }

    @Test
    fun afterThreeSuccessesOnlyTheAssassinMovesAndEveryoneSeesWhoIsEvil() {
        assertEquals(CourtStage.Naming, lastChance.stage)
        assertNull(Avalon.outcome(lastChance))
        assertEquals(listOf(emptyList<Move>(), emptyList(), emptyList(), emptyList(), (0..2).map { Move.Point(Seat(it)) }), (0..4).map { lastChance.moves(it) })
        assertTrue((0..4).all { seat -> Fact("Evil", seats = setOf(Seat(3), Seat(4))) in lastChance.facts(seat) })
    }

    @Test
    fun theThirdSuccessIsSeenBeforeTheLastChance() {
        val told = start.sent(0, 1).sent(0, 1, 2).picking(0, 1).voting(5).playing(0, Print.QUEST_SUCCESS).run { Avalon.play(this, Seat(1), playable(1).values.single()) }.steps()

        assertEquals(listOf("Quest 3 succeeds", "Evil has one last chance: {4} names Merlin!"), told.takeLast(2).map { it.notice?.text })
        assertTrue(told.dropLast(1).none { state -> state.facts(2).any { it.label == "Evil" && !it.isSecret && it.seats.isNotEmpty() } })
    }

    @Test
    fun theAssassinMayThinkAgainUntilTheySaySo() {
        val meant = lastChance.naming(1)

        assertEquals(listOf(Print.MERLINS_ASSASSIN), (0..4).flatMap { seat -> Avalon.view(meant, Seat(0)).piles.filter { it.id == tokens(Seat(seat)) }.flatMap { it.pieces } }.map { (it as PrintedCard).print })
        assertEquals(listOf(Move.Point(Seat(0)), Move.Point(Seat(2)), assassinate), meant.moves(4))
        assertEquals(Seat(2), meant.naming(2).named)
        assertTrue((0..3).all { meant.moves(it).isEmpty() })
    }

    @Test
    fun evilStillWinsIfTheAssassinNamesMerlin() {
        assertEquals(listOf(evilWon, goodWon, goodWon), (0..2).map { Avalon.outcome(lastChance.naming(it).making(4, assassinate)) })
    }

    @Test
    fun theOneWhoIsNamedIsTurnedUpAloneAndThenEveryone() {
        val steps = Avalon.play(lastChance.naming(1), Seat(4), assassinate).steps()
        fun AvalonState.seen(by: Int) = Avalon.view(this, Seat(by)).piles.filter { pile -> pile.id in seats(5).map(::role) && pile.pieces.single() != null }.map { it.id.seat?.index }.sortedBy { it }

        assertEquals(listOf(CourtStage.Named, MissionStage.Ending.WON, MissionStage.Ending.REVEALED, MissionStage.Ending.OVER), steps.map { it.stage })
        for (by in 0..4) assertEquals("by $by", listOf(emptyList(), listOf(1), listOf(0, 1, 2, 3, 4), listOf(0, 1, 2, 3, 4)), steps.map { it.seen(by) })
        assertEquals("isn't Merlin. Good wins!" to Seat(1), steps[1].notice?.run { text to seat })
        assertEquals(listOf(role(Seat(1))), steps.take(2).watched().piles.map { it.id }.filter { it.seat == Seat(1) })
    }

    /** The private marks are gone by then, and everyone knows who is evil. */
    @Test
    fun atTheLastChanceAPeekSaysOnlyWhoOneIs() {
        val chances = listOf(game(ten).sent(0, 1, 2).sent(0, 1, 2, 3).sent(0, 1, 2, 3), game(seven).sent(0, 1).sent(0, 1, 2).sent(0, 1, 2))
        val said = chances.flatMap { chance -> chance.roles.indices.map { chance.told(it) } }.distinct()

        assertEquals(
            listOf(
                "You're good: Merlin", "You're good: Percival", "You're good: a Loyal Servant of Arthur", "You're evil: the Assassin",
                "You're evil: Morgana", "You're evil: Mordred", "You're evil: Oberon", "You're evil: a Minion of Mordred",
            ),
            said,
        )
    }

    /** Someone who looks on over Merlin's shoulder at the last chance sees what they would over any other good player's. */
    @Test
    fun merlinsScreenAtTheLastChanceIsAsAnyGoodPlayers() {
        val screens = listOf(lastChance, lastChance.naming(0), lastChance.naming(1)).map { chance ->
            listOf(chance, chance.copy(roles = listOf(Print.SERVANT_A, Print.PERCIVAL, Print.MERLIN) + five.drop(3)), chance.copy(roles = listOf(Print.PERCIVAL, Print.MERLIN, Print.SERVANT_A) + five.drop(3))).map { Avalon.view(it, Seat(0)).unpeeked to it.moves(0) }
        }

        assertEquals(listOf(1, 1, 1), screens.map { it.distinct().size })
    }

    @Test
    fun theLadyStartsWithTheSeatBeforeTheFirstLeader() {
        val dealt = Avalon.start(7, Rules.DEFAULT.with(ladyOption, true), seed = 3)

        assertEquals(listOf(dealt.leader), dealt.ladies.map { it.after(7) })
        assertEquals(emptyList<Seat>(), Avalon.start(7, Rules.DEFAULT, seed = 3).ladies)
    }

    @Test
    fun theLadyIsUsedAfterTheSecondThirdAndFourthQuests() {
        val second = looking.making(6, Move.Point(Seat(0))).making(6, pass(Seat(0)))
        val third = second.sent(0, 1, 6, failing = setOf(6))
        val fourth = third.making(0, Move.Point(Seat(1))).making(0, pass(Seat(1))).sent(0, 1, 2, 3)

        assertEquals(MissionStage.Choosing, withLady.sent(0, 1).stage)
        assertEquals(listOf(CourtStage.Looking(), CourtStage.Looking(), CourtStage.Looking()), listOf(looking, third, fourth).map { it.stage })
        assertEquals(listOf(Seat(2), Seat(3), Seat(4)), listOf(looking, third, fourth).map { it.leader })
        assertEquals(listOf(6, 0, 1).map(::Seat), fourth.ladies)
        assertEquals((2..5).map { Move.Point(Seat(it)) }, fourth.moves(1))
        assertEquals(MissionStage.Choosing, second.stage)
    }

    @Test
    fun thereIsNoLadyOnceAThirdQuestSucceededOrFailed() {
        val passed = withLady.sent(0, 1).sent(0, 1, 2).making(6, Move.Point(Seat(0))).making(6, pass(Seat(0)))

        assertEquals(CourtStage.Naming, passed.sent(0, 1, 2).stage)
        assertNotNull(Avalon.outcome(looking.making(6, Move.Point(Seat(0))).making(6, pass(Seat(0))).sent(0, 1, 6, failing = setOf(6)).making(0, Move.Point(Seat(1))).making(0, pass(Seat(1))).sent(0, 1, 5, 6, failing = setOf(5, 6))))
    }

    @Test
    fun theLadyShowsHerHolderAloneASideAndNoMore() {
        val shown = looking.making(6, Move.Point(Seat(0)))

        assertEquals(listOf(PrintedCard(Print.GOOD)), shown.pile(loyalty(Seat(6)), by = 6).secret)
        assertEquals("{0} is good. Say what you like", shown.told(6))
        assertEquals(mapOf("Evil" to setOf(4, 5), "Good" to setOf(0)), shown.marked(6))
        assertEquals(listOf(emptyMap(), mapOf("Evil" to setOf(4, 5, 6))), listOf(2, 0).map { shown.marked(it) })
        assertEquals(listOf(pass(Seat(0))), shown.moves(6))
    }

    @Test
    fun whatTheLadyShowedIsMarkedForTheRestOfTheGame() {
        val passed = looking.making(6, Move.Point(Seat(1))).making(6, pass(Seat(1))).sent(0, 1, 2)
        val percival = passed.making(1, Move.Point(Seat(4))).making(1, pass(Seat(4)))

        assertEquals(mapOf("Evil" to setOf(4, 5), "Good" to setOf(1)), percival.marked(6))
        assertEquals(mapOf("Merlin?" to setOf(0, 4), "Evil" to setOf(4)), percival.marked(1))
    }

    @Test
    fun theGuideTellsOfTheCharactersInPlayAndOfNoOther() {
        fun said(rules: Rules) = Avalon.howToPlay(rules).joinToString(" ") { it.told }
        val names = listOf("Percival", "Morgana", "Mordred,", "Mordred.", "Oberon", "Lady")
        fun named(rules: Rules) = names.filter { it in said(rules).replace("Minions of Mordred", "").replace("Minion of Mordred", "") }

        assertEquals(listOf("Percival", "Morgana"), named(Rules.DEFAULT))
        assertEquals(emptyList<String>(), named(rules(percival = false, evil = "None")))
        assertEquals(listOf("Percival", "Morgana", "Mordred.", "Oberon"), named(rules(percival = true, evil = "All three")))
        assertEquals(listOf("Lady"), named(rules(percival = false, evil = "None").with(ladyOption, true)))
    }}
