package com.sqftware.gamenight.games.werewolf

import com.sqftware.gamenight.games.werewolf.Werewolf.heal
import com.sqftware.gamenight.games.werewolf.Werewolf.no
import com.sqftware.gamenight.games.werewolf.Werewolf.noHeal
import com.sqftware.gamenight.games.werewolf.Werewolf.sleep
import com.sqftware.gamenight.games.werewolf.Werewolf.yes
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.watched
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val everyone = Rules.DEFAULT.with(Werewolf.hunter, true).with(Werewolf.witch, true)

class WerewolfContractTest : GameContract<WerewolfState>(Werewolf) {
    override val hasSecretSides = true

    override val seeds = 1L..2L

    /** The same game, but for which of those alive is what. */
    private fun WerewolfState.dealtOtherwise(): WerewolfState {
        val dealt = roles.filterIndexed { index, _ -> Seat(index) !in dead }.shuffled(Random(1)).iterator()

        return copy(roles = roles.mapIndexed { index, role -> if (Seat(index) in dead) role else dealt.next() })
    }

    @Test
    fun whoASeatIsChangesNothingThatShowsWithoutAPeek() = everyMatch { match, told ->
        if (match.state.stage !in setOf(Stage.Ending.REVEALED, Stage.Ending.OVER)) assertAlikeWithoutAPeek(match, match.state.dealtOtherwise(), told)
    }
}

/** Seats 0 and 1 are werewolves, 2 the seer, 3 the doctor, and in turn after them the hunter, the witch and the villagers. */
class WerewolfTest {
    private val wolf = 0
    private val mate = 1
    private val seer = 2
    private val doctor = 3
    private val hunter = 4
    private val witch = 5
    private val villager = 6
    private val start = WerewolfState(Werewolf.roles(8, everyone), seed = 7)

    private fun WerewolfState.moves(seat: Int) = Werewolf.legalMoves(this, Seat(seat))

    private fun WerewolfState.making(seat: Int, move: Move) = Werewolf.making(this, Seat(seat), move)

    private fun WerewolfState.pointing(seat: Int, at: Int) = making(seat, Move.Point(Seat(at)))

    private val WerewolfState.living get() = roles.indices.filter { Seat(it) !in dead }

    /** With everyone else pointing at themselves. */
    private fun WerewolfState.pointing(vararg points: Pair<Int, Int>) = (living.associateWith { it } + points).entries.fold(this) { state, (seat, at) -> state.pointing(seat, at) }

    /** The night through, with the witch pointing at [poisoned] and everyone else saying to heal if they do not. */
    private fun WerewolfState.slept(vararg points: Pair<Int, Int>, poisoned: Int = witch, isHealed: Boolean = false) = pointing(*points).run {
        if (stage is Stage.Witching) living.fold(this) { state, seat -> state.making(seat, if ((seat == witch) == isHealed) heal else noHeal) }.pointing(witch to poisoned) else this
    }

    private fun WerewolfState.accused(seat: Int) = (living - seat).take(2).fold(this) { state, by -> state.pointing(by, seat) }

    /** With the first so many of those alive in favor. */
    private fun WerewolfState.voting(ayes: Int) = living.foldIndexed(this) { index, state, seat -> state.making(seat, if (index < ayes) yes else no) }

    private fun WerewolfState.votedOut(seat: Int) = accused(seat).voting(roles.size)

    private fun WerewolfState.secrets(seat: Int) = Werewolf.view(this, Seat(seat)).facts.filter { it.isSecret && it.seats.isNotEmpty() }.associate { it.seats.single().index to it.label }

    private fun dead(vararg seats: Int) = seats.map(::Seat).toSet()

    @Test
    fun thereAreMoreWerewolvesTheMorePlay() {
        val counts = Werewolf.players.groupBy { players -> Werewolf.roles(players, everyone).count { it == Print.WEREWOLF } }

        val fewest = counts.mapValues { (_, players) -> players.first() }

        assertEquals(mapOf(1 to 5, 2 to 7, 3 to 12, 4 to 17, 5 to 22, 6 to 27, 7 to 32, 8 to 37), fewest)
    }

    @Test
    fun theHunterAndTheWitchPlayOnlyWhereTwoPlainVillagersAreLeft() {
        val extra = setOf(Print.HUNTER, Print.WITCH)

        assertEquals(listOf(0, 1, 1, 2), (5..8).map { players -> Werewolf.roles(players, everyone).count { it in extra } })
        assertTrue(Werewolf.players.all { players -> Werewolf.roles(players, everyone).count { it == Print.VILLAGER } >= 2 })
        assertEquals(0, Werewolf.roles(16, Rules.DEFAULT).count { it in extra })
    }

    @Test
    fun atNightEveryoneAlivePointsAndCanPointElsewhere() {
        val pointed = start.pointing(villager, wolf).pointing(villager, seer)

        assertEquals(Seat(seer), pointed.points[Seat(villager)])
        assertEquals(seats(8).map(Move::Point), pointed.moves(villager))
        assertEquals(Stage.Day, start.slept().stage)
    }

    @Test
    fun theWerewolvesKillWhomMostOfThemPointAt() {
        assertEquals(dead(villager), start.slept(wolf to villager, mate to villager).dead)
        assertEquals("none if they only point at each other", dead(), start.slept(wolf to mate, mate to wolf).dead)
        assertTrue(start.slept(wolf to villager, mate to seer).dead in listOf(dead(villager), dead(seer)))
    }

    @Test
    fun theDoctorSaves() = assertEquals(dead(), start.slept(wolf to villager, mate to villager, doctor to villager).dead)

    @Test
    fun theSeerLearnsWhoIsAWerewolfAndRemembers() {
        val second = start.slept(seer to wolf).making(wolf, sleep).making(mate, sleep).voting(ayes = 8).slept(seer to villager)

        assertEquals(mapOf(wolf to "Wolf", villager to "Not a wolf"), second.secrets(seer))
        assertEquals(emptyMap<Int, String>(), second.secrets(villager))
    }

    @Test
    fun theWerewolvesSeeEachOtherAndWhomEachPointsAt() {
        val night = start.pointing(mate, villager)

        assertEquals(mapOf(mate to "Wolf", villager to "Prey 1/2"), night.secrets(wolf))
        assertEquals(mapOf(wolf to "Wolf", villager to "Yours 2/2"), night.pointing(wolf, villager).secrets(mate))
    }

    @Test
    fun theWitchHealsWhoIsAttackedAndPoisonsAnyoneElseOnceEach() {
        fun WerewolfState.brewing(isHealed: Boolean, poisoned: Int) = slept(wolf to villager, mate to villager, poisoned = poisoned, isHealed = isHealed).run { dead to potions }

        assertEquals(dead() to setOf(Potion.POISON), start.brewing(isHealed = true, poisoned = witch))
        assertEquals(dead(villager, wolf) to setOf(Potion.HEAL), start.brewing(isHealed = false, poisoned = wolf))
        assertEquals("both in one night", dead(wolf) to emptySet<Potion>(), start.brewing(isHealed = true, poisoned = wolf))
        assertEquals(dead(villager) to Potion.entries.toSet(), start.brewing(isHealed = false, poisoned = witch))
        assertEquals(dead(villager) to emptySet<Potion>(), start.copy(potions = emptySet()).brewing(isHealed = true, poisoned = wolf))
    }

    @Test
    fun aHealIsKeptIfNobodyWasAttacked() {
        assertEquals(Potion.entries.toSet(), start.slept(wolf to villager, mate to villager, doctor to villager, isHealed = true).potions)
    }

    @Test
    fun theWitchHasAnHourOfTheirOwnInWhichEveryonePointsAgain() {
        val hour = start.pointing(wolf to villager, mate to villager)

        assertEquals(Stage.Witching(Seat(villager)), hour.stage)
        assertEquals(mapOf(villager to "Attacked"), hour.secrets(witch))
        assertEquals(seats(8).map(Move::Point) + heal + noHeal, hour.moves(doctor))
        assertEquals("which it said does not show", hour.moves(doctor), hour.making(doctor, heal).moves(doctor))
        assertEquals("until everyone has said both", Stage.Witching(Seat(villager)), hour.pointing().stage)
        assertEquals(Stage.Witching(null), start.pointing(wolf to villager, mate to villager, doctor to villager).stage)
        assertEquals("none for a dead one", Stage.Day, start.copy(dead = dead(witch)).pointing().stage)
    }

    @Test
    fun twoWhoAccuseTheSameOneCallAVoteWhichTakesMoreThanHalf() {
        val day = start.slept()
        assertEquals(Stage.Day, day.pointing(wolf, villager).pointing(mate, seer).stage)

        val vote = day.accused(villager)
        assertEquals(Stage.Voting(Seat(villager)), vote.stage)
        assertEquals(Stage.Day to dead(), vote.voting(ayes = 4).run { stage to dead })
        assertEquals(Stage.Night to dead(villager), vote.voting(ayes = 5).run { stage to dead })
    }

    @Test
    fun aVoteTellsWhoAskedForIt() {
        val day = start.slept()

        assertEquals("{0} and {1} accuse {6}. Vote out {6}?", day.accused(villager).notice?.text)
        assertEquals("{0} and {2} want to sleep. Go to sleep?", day.making(wolf, sleep).making(seer, sleep).notice?.text)
    }

    @Test
    fun aWatcherSeesEveryAccusationVoteAndWhoIsSafe() {
        fun WerewolfState.watchedOf(seat: Int) = watched(seats(roles.size).map { Werewolf.view(this, it) }, null).facts.filter { Seat(seat) in it.seats }.map { it.label }
        val day = start.slept()
        val kept = day.accused(villager).voting(ayes = 4)

        assertEquals(listOf("→ {0}"), day.pointing(villager, wolf).watchedOf(villager))
        assertEquals(listOf(listOf("Yes"), listOf("Safe")), listOf(wolf, villager).map { kept.watchedOf(it) })
    }

    @Test
    fun whoWasKilledInTheNightIsToldAllDay() {
        fun WerewolfState.killed() = Werewolf.view(this, Seat(wolf)).facts.find { it.label == "Killed last night:" }?.value
        val day = start.slept(wolf to villager, mate to villager)

        assertEquals(listOf("{6}", "{6}", "{6}"), listOf(day, day.accused(doctor), day.accused(doctor).voting(ayes = 2)).map { it.killed() })
        assertEquals("nobody", start.slept().killed())
        assertNull(day.votedOut(doctor).killed())
    }

    @Test
    fun aPeekTellsEachWhatTheyAreAndWhatThatHasThemDo() {
        fun WerewolfState.told(seat: Int) = Werewolf.view(this, Seat(seat)).facts.filter { it.isSecret && it.seats.isEmpty() }.joinToString { it.label }
        val hour = start.pointing(wolf to villager, mate to villager)

        assertEquals("You're a werewolf: pick who to kill", start.told(wolf))
        assertEquals("You're the seer: pick who to look at", start.told(seer))
        assertEquals("You're a villager: pick anyone", start.told(villager))
        assertEquals("You're the witch: heal or poison?", hour.told(witch))
        assertEquals("You're the witch: healing", hour.making(witch, heal).told(witch))
        assertEquals("You're the doctor: pick anyone", hour.told(doctor))
        assertEquals("You're the seer: accuse someone, or sleep", start.slept().told(seer))
        assertEquals("", start.slept().accused(villager).told(seer))
    }

    @Test
    fun nobodyIsVotedOnTwiceInADay() {
        val kept = start.slept().accused(villager).voting(ayes = 4)
        assertFalse(Move.Point(Seat(villager)) in kept.moves(wolf))

        val tomorrow = kept.making(wolf, sleep).making(mate, sleep).voting(ayes = 8).slept()
        assertTrue(Move.Point(Seat(villager)) in tomorrow.moves(wolf))
    }

    @Test
    fun theVillageCanVoteToSleep() {
        val vote = start.slept().making(wolf, sleep).making(seer, sleep)

        assertEquals(Stage.Voting(null), vote.stage)
        assertEquals(Stage.Night to dead(), vote.voting(ayes = 5).run { stage to dead })
    }

    @Test
    fun theDeadDoNothingAndSeeEveryCardInAPeek() {
        val night = start.slept().votedOut(villager)
        val cards = Werewolf.view(night, Seat(villager)).peeked.piles.map { it.pieces.single() }

        assertEquals(emptyList<Move>(), night.moves(villager))
        assertEquals(night.roles.map(::PrintedCard), cards)
        assertFalse(Move.Point(Seat(villager)) in night.moves(wolf))
    }

    @Test
    fun theHunterTakesSomeoneAlongBeforeSeeingAnything() {
        val out = start.slept().votedOut(hunter)
        assertEquals(Stage.LastShot(Seat(hunter), Stage.Night), out.stage)
        assertTrue(Werewolf.view(out, Seat(hunter)).piles.none { it.secret.isNotEmpty() })
        assertEquals(emptyList<Move>(), out.moves(wolf))

        assertEquals(Stage.Night to dead(hunter, wolf), out.pointing(hunter, wolf).run { stage to dead })
        assertEquals(Stage.LastShot(Seat(hunter), Stage.Day), start.slept(wolf to hunter, mate to hunter).stage)
    }

    @Test
    fun theHunterCanStillSaveTheVillage() {
        val last = start.copy(dead = dead(mate, seer, doctor, witch, 7)).slept(wolf to hunter)

        assertNull(Werewolf.outcome(last))
        assertEquals(seats(8).drop(2).toSet(), Werewolf.outcome(last.pointing(hunter, wolf))?.places?.first())
    }

    @Test
    fun theVillageWinsOnceEveryWerewolfIsDead() {
        val won = start.slept().votedOut(wolf).slept().votedOut(mate)

        assertEquals(outcomeOf(listOf(seats(8).drop(2).toSet(), dead(wolf, mate)), tied = emptySet()), Werewolf.outcome(won))
    }

    @Test
    fun theWerewolvesWinOnceTheyAreHalfOfThoseAlive() {
        val before = start.copy(dead = dead(seer, doctor, hunter))

        assertNull(Werewolf.outcome(before))
        assertEquals(outcomeOf(listOf(dead(wolf, mate), seats(8).drop(2).toSet()), tied = emptySet()), Werewolf.outcome(before.slept(wolf to villager, mate to villager)))
    }

    @Test
    fun theEndTellsWhoSavedWhomAndHowEachVoted() {
        fun night(living: List<Int>, vararg points: Pair<Int, Int>) = (living.associateWith { it } + points).map { (seat, at) -> seat to Move.Point(Seat(at)) }
        fun hour(living: List<Int>, isHealed: Boolean = false) = living.map { it to if (it == witch && isHealed) heal else noHeal } + night(living)
        fun vote(living: List<Int>, at: Int, ayes: Int) = (living - at).take(2).map { it to Move.Point(Seat(at)) } + living.mapIndexed { index, seat -> seat to if (index < ayes) yes else no }

        val all = (0..7).toList()
        val rest = all - wolf
        val moves = night(all, wolf to villager, mate to villager, doctor to villager) + hour(all) + vote(all, villager, ayes = 3) + vote(all, wolf, ayes = 5) +
            night(rest, mate to villager) + hour(rest, isHealed = true) + vote(rest, mate, ayes = 7)
        val results = Werewolf.results(start, players = 8, *moves.map { (seat, move) -> Seat(seat) to move }.toTypedArray(), rules = everyone)

        assertEquals(listOf(0, 0, 0, 1, 0, 1, 0, 0), results.line("Lives saved"))
        assertEquals(listOf(1, 2, 2, 2, 2, 1, 1, 1), results.line("Wolves voted on"))
        assertEquals(listOf(1, 1, 1, 0, 0, 0, 0, 0), results.line("Innocents voted on"))
        assertEquals(listOf(1, 1, 0, 0, 0, 0, 1, 0), results.line("Times accused"))
        assertEquals(listOf(1, 2, 2, 2, 2, 2, 2, 2), results.line("Nights survived"))
    }
}
