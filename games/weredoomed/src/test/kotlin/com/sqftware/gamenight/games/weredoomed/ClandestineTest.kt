package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.games.weredoomed.Token.INFLUENCE
import com.sqftware.gamenight.games.weredoomed.Token.RESOURCE
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the events that are read in silence do, each played as it says it may be. */
class ClandestineTest {
    private fun holding(event: Event, seat: Seat, on: DoomedState = table()) = on.dealt(event, seat)

    @Test
    fun anAlibiLetsItsPlayerSlipTokensUntilSomeoneCatchesThem() {
        val slip = Move.Play(WereDoomed.held(DEMO), listOf(0), WereDoomed.bag(RESOURCE), word = "Slip one out")
        val slipped = holding(Event.AIRTIGHT_ALIBI, DEMO).dealt(Event.ENTRAPMENT, THEO).makes(DEMO, slip).makes(DEMO, slip)
        fun DoomedState.caught(seat: Seat) = makes(CORP, Move.PointAt(WereDoomed.held(seat), 0, word = "Caught cheating!"))

        assertEquals(12, slipped[DEMO].resources)
        assertEquals("nobody is told", null, slipped.notice)

        val inTime = slipped.caught(DEMO)
        assertEquals(10, inTime[DEMO].resources)
        assertEquals(emptyList<Event>(), inTime.hands[DEMO.index])
        assertEquals("too late", 12, slipped.passing(5).caught(DEMO)[DEMO].resources)
        assertEquals("someone else", 12, slipped.caught(THEO)[DEMO].resources)
        assertEquals("without the card by then", Event.entries.size, slipped.copy(hands = slipped.hands.map { emptyList() }, deck = slipped.deck + Event.AIRTIGHT_ALIBI + Event.ENTRAPMENT).dealt(Event.UNDER_THE_RADAR, DEMO).caught(DEMO).run { deck + hands.flatten() }.toSet().size)
    }

    @Test
    fun anAssassinInterruptsWhoeverReads() {
        val reading = holding(Event.ASSASSINATION_ATTEMPT, DEMO).run { copy(deck = listOf(Event.INFLATION) + (deck - Event.INFLATION), stage = Stage.Draw, coin = CORP).makes(CORP, WereDoomed.draw) }
        val thrown = reading.plays(DEMO, Event.ASSASSINATION_ATTEMPT)

        val hit = thrown.says(THEO, "Hit")
        assertEquals(0, hit[CORP].influence)
        assertEquals("the event is gone too", null, hit.lies(Event.INFLATION))
        assertEquals(Stage.Act(THEO, CORP), hit.stage)

        val missed = thrown.says(THEO, "Miss")
        assertEquals(10, missed[CORP].influence)
        assertTrue(missed.asks.last() is Ask.Read)
        assertEquals("thrown after the reading is over", 0, thrown.run { copy(asks = asks.filter { it !is Ask.Read }) }.says(THEO, "Hit")[CORP].influence)
        assertFalse("nobody reads", holding(Event.ASSASSINATION_ATTEMPT, DEMO).canPlay(DEMO, Event.ASSASSINATION_ATTEMPT))
    }

    @Test
    fun whatIsSharedIsDealtBackEvenly() {
        val table = table().having(AUTO, 3, 33).having(DEMO, 0, 0)

        val influence = holding(Event.BALANCE_OF_POWER, DEMO, table).plays(DEMO, Event.BALANCE_OF_POWER)
        assertEquals(List(5) { 63 / 5 }, influence.living.map { influence[it].influence })
        assertEquals(3, influence[AUTO].resources)

        val resources = holding(Event.REDISTRIBUTION, DEMO, table).plays(DEMO, Event.REDISTRIBUTION)
        assertEquals(List(5) { 33 / 5 }, resources.living.map { resources[it].resources })
        assertEquals(33, resources[AUTO].influence)
    }

    @Test
    fun aCorruptOfficialActsAsTheirBriberSays() {
        val bribed = holding(Event.CORRUPT_OFFICIAL, DEMO).plays(DEMO, Event.CORRUPT_OFFICIAL).points(DEMO, AUTO)

        assertEquals(Purse(8, 12), bribed[DEMO])
        assertEquals(Purse(12, 8), bribed[AUTO])
        assertTrue(bribed.moves(AUTO).none { it.isAction })
        val acted = bribed.does(DEMO, Action.NUKE, THEO)
        assertEquals("the official pays", 7, acted[AUTO].resources)
        assertEquals("only once", emptyMap<Seat, Seat>(), acted.ordered)
        assertFalse("with nothing to give", holding(Event.CORRUPT_OFFICIAL, DEMO, table().having(DEMO, resources = 1)).canPlay(DEMO, Event.CORRUPT_OFFICIAL))
    }

    private val Move.isAction get() = this is Move.PointAt && pile in Action.entries.map(WereDoomed::action) || this is Move.Play && from in Action.entries.map(WereDoomed::action)

    @Test
    fun countermeasuresStopANukeInFlight() {
        val launched = holding(Event.COUNTERMEASURES, THEO).does(AUTO, Action.NUKE, DEMO)
        val stopped = launched.plays(THEO, Event.COUNTERMEASURES).passing(6)

        assertEquals(5, stopped.living.size)
        assertEquals(5, stopped[AUTO].resources)
        assertFalse("too late", launched.passing(5).canPlay(THEO, Event.COUNTERMEASURES))
    }

    @Test
    fun aWhispererGainsOnlyIfWhoeverNukedSaysSo() {
        val nuked = holding(Event.DARK_WHISPERS, THEO).does(AUTO, Action.NUKE, DEMO)
        val claimed = nuked.plays(THEO, Event.DARK_WHISPERS)

        assertEquals(20, claimed.says(AUTO, "Yes")[THEO].influence)
        val denied = claimed.says(AUTO, "No")
        assertEquals(listOf(Event.DARK_WHISPERS), denied.hands[THEO.index])
        assertFalse("asked once", denied.canPlay(THEO, Event.DARK_WHISPERS))
        assertTrue("nor is the nuke stopped", DEMO !in denied.passing(5).living)
    }

    @Test
    fun aDoomsdayMachineNukesOneMoreForSixOfTheProject() {
        val landed = holding(Event.DOOMSDAY_MACHINE, AUTO).does(AUTO, Action.NUKE, DEMO).passing(5)
        val both = landed.plays(AUTO, Event.DOOMSDAY_MACHINE).points(AUTO, CORP)

        assertEquals(44, both.project)
        assertEquals(5, both[AUTO].resources)
        assertEquals(listOf(AUTO, THEO, TECH), both.passing(5).living)
    }

    @Test
    fun whatLiesFaceDownCostsWhoeverPlacedItOrWhoeverLooks() {
        for ((event, caught) in listOf(Event.EMBEDDED_AGENT to DEMO, Event.ENTRAPMENT to CORP)) {
            val placed = holding(event, DEMO).plays(DEMO, event).points(DEMO, THEO)
            assertEquals("nobody sees which it is", listOf(null), placed.seenBy(CORP).pile(WereDoomed.before(THEO))!!.pieces)

            val looked = placed.makes(CORP, Move.PointAt(WereDoomed.before(THEO), 0, word = "Look"))
            assertEquals("$event", listOf(caught), looked.living.filter { looked[it].influence == 0 })
            assertEquals(emptyList<Laid>(), looked.laid)
            assertTrue(placed.moves(DEMO).none { it is Move.PointAt && it.word == "Look" })
        }
    }

    @Test
    fun fakeDocumentsTurnPropagandaAround() {
        val table = holding(Event.FAKE_DOCUMENTS, DEMO).does(AUTO, Action.PROPAGANDIZE, DEMO)
        assertEquals(Purse(9, 11), table[AUTO])

        val planted = table.plays(DEMO, Event.FAKE_DOCUMENTS)
        assertEquals(Purse(9, 7), planted[AUTO])
        assertEquals(13, planted[DEMO].influence)
        assertFalse("too late", table.passing(5).canPlay(DEMO, Event.FAKE_DOCUMENTS))
        assertFalse("against another", holding(Event.FAKE_DOCUMENTS, DEMO).does(AUTO, Action.PROPAGANDIZE, CORP).canPlay(DEMO, Event.FAKE_DOCUMENTS))
    }

    @Test
    fun aSpyTakesEightOfTheProjectForAllTheirInfluence() {
        val spied = holding(Event.INDUSTRIAL_ESPIONAGE, DEMO).plays(DEMO, Event.INDUSTRIAL_ESPIONAGE)

        assertEquals(Purse(18, 0), spied[DEMO])
        assertEquals(42, spied.project)
    }

    @Test
    fun aDiplomatHasToHaveContributedEightInOneRound() {
        fun given(many: Int) = holding(Event.SEASONED_DIPLOMAT, DEMO).copy(stage = Stage.Contribute()).makes(DEMO, WereDoomed.contributing(many))

        assertFalse(given(7).canPlay(DEMO, Event.SEASONED_DIPLOMAT))
        assertTrue("in two goes", given(7).makes(DEMO, WereDoomed.contributing(1)).canPlay(DEMO, Event.SEASONED_DIPLOMAT))
        assertEquals(20, given(8).plays(DEMO, Event.SEASONED_DIPLOMAT)[DEMO].influence)
    }

    @Test
    fun aMineHoldsAnInvaderUntilTheyLetGo() {
        val invaded = holding(Event.MINEFIELD, DEMO).does(AUTO, Action.INVADE, DEMO)
        assertEquals(8, invaded[DEMO].resources)

        val mined = invaded.plays(DEMO, Event.MINEFIELD)
        assertEquals(listOf(Purse(10, 9), Purse(10, 10)), listOf(mined[AUTO], mined[DEMO]))

        val mine = WereDoomed.button(Event.MINEFIELD)
        val held = mined.makes(AUTO, Move.Touch(mine, 0, isDown = true))
        assertTrue(AUTO in held.passing(60).living)
        assertFalse("lets go", AUTO in held.makes(AUTO, Move.Touch(mine, 0, isDown = false)).living)
        assertFalse("never puts a finger there", AUTO in mined.passing(Laid.GRACE).living)
    }

    @Test
    fun aPrivateRocketTakesTwentyFive() {
        val fled = holding(Event.PREMATURE_EVACUATION, DEMO).plays(DEMO, Event.PREMATURE_EVACUATION)
        assertEquals(25, fled.project)
        assertFalse(DEMO in fled.living)
        assertTrue(DEMO in fled.boarded().run { winners(stage as Stage.Over) })

        val short = holding(Event.PREMATURE_EVACUATION, DEMO, table(project = 24)).plays(DEMO, Event.PREMATURE_EVACUATION)
        assertEquals(24, short.project)
        assertTrue(DEMO in short.living)
        assertEquals(emptyList<Event>(), short.hands[DEMO.index])
    }

    @Test
    fun whoeverChangedTheirMindIsTakenEightTokensFrom() {
        val taking = holding(Event.PSYCHOLOGICAL_WARFARE, DEMO).does(AUTO, Action.PRODUCE).plays(DEMO, Event.PSYCHOLOGICAL_WARFARE).says(AUTO, "Yes")
        val taken = taking.hands(DEMO, RESOURCE, 5, AUTO).hands(DEMO, INFLUENCE, 3, AUTO)

        assertEquals(Purse(15, 13), taken[DEMO])
        assertEquals(Purse(7, 7), taken[AUTO])
        assertEquals(emptyList<Ask>(), taken.asks)
    }

    @Test
    fun aSaboteurUndoesWhatWasProduced() {
        val sabotaged = holding(Event.SABOTAGE, DEMO).copy(stage = Stage.Act(TECH, TECH)).does(TECH, Action.PRODUCE).plays(DEMO, Event.SABOTAGE)

        assertEquals(Purse(10, 8), sabotaged[TECH])
    }

    @Test
    fun napalmTakesEverythingAnInvasionLeft() {
        val burnt = holding(Event.SMELL_OF_NAPALM, AUTO).does(AUTO, Action.INVADE, DEMO).plays(AUTO, Event.SMELL_OF_NAPALM)

        assertEquals(Purse(20, 9), burnt[AUTO])
        assertEquals(Purse(0, 10), burnt[DEMO])
    }

    @Test
    fun whoeverComesOutOfABunkerTakesSixFromSomeone() {
        val hidden = holding(Event.SECRET_BUNKER, THEO)
        assertFalse("nobody is out", hidden.canPlay(THEO, Event.SECRET_BUNKER))

        val out = hidden.does(AUTO, Action.NUKE, DEMO).passing(5).plays(THEO, Event.SECRET_BUNKER).points(THEO, DEMO).points(THEO, CORP)
        assertTrue(DEMO in out.living)
        assertEquals(Purse(4, 2), out.hands(DEMO, RESOURCE, 4, CORP).hands(DEMO, INFLUENCE, 2, CORP)[DEMO])
    }

    @Test
    fun aStrategistCancelsAnyOtherEvent() {
        val table = table().dealt(Event.STRATEGIC_DEFENSE, DEMO)

        val lasting = table.drawn(Event.INFLATION).plays(DEMO, Event.STRATEGIC_DEFENSE).makes(DEMO, Move.PointAt(WereDoomed.inForce, 0))
        assertFalse(lasting.isUp(Event.INFLATION))
        assertEquals(40, lasting.project)

        val held = table.dealt(Event.SABOTAGE, CORP).plays(DEMO, Event.STRATEGIC_DEFENSE).makes(DEMO, Move.PointAt(WereDoomed.held(CORP), 0))
        assertEquals(emptyList<Event>(), held.hands[CORP.index])

        val underway = table.copy(deck = listOf(Event.UNITED_FRONT) + (table.deck - Event.UNITED_FRONT), stage = Stage.Draw).makes(AUTO, WereDoomed.draw).plays(DEMO, Event.STRATEGIC_DEFENSE).makes(DEMO, Move.PointAt(UNDERWAY, 0))
        assertEquals(emptyList<Ask>(), underway.asks)
        assertTrue(underway.stage is Stage.Act)
    }

    @Test
    fun aConspiracyIsWorthFourMore() {
        val exposed = holding(Event.CONSPIRACY_EXPOSED, CORP).copy(stage = Stage.Act(CORP, CORP)).does(CORP, Action.PROPAGANDIZE, DEMO).plays(CORP, Event.CONSPIRACY_EXPOSED)

        assertEquals(Purse(10, 15), exposed[CORP])
        assertEquals(5, exposed[DEMO].influence)
    }

    @Test
    fun whoeverHasGivenNothingForThreeRoundsFliesUnderTheRadar() {
        val table = holding(Event.UNDER_THE_RADAR, DEMO)

        assertFalse(table.copy(idle = List(5) { 2 }).canPlay(DEMO, Event.UNDER_THE_RADAR))
        assertEquals(18, table.copy(idle = List(5) { 3 }).plays(DEMO, Event.UNDER_THE_RADAR)[DEMO].influence)
    }

    @Test
    fun twoCardsMayAnswerOneAction() {
        val produced = table().dealt(Event.PSYCHOLOGICAL_WARFARE, DEMO).dealt(Event.SABOTAGE, CORP).does(AUTO, Action.PRODUCE)
        val both = produced.plays(DEMO, Event.PSYCHOLOGICAL_WARFARE).plays(CORP, Event.SABOTAGE).says(AUTO, "Yes")

        assertEquals(Purse(10, 8), both[AUTO])
        assertTrue(both.asks.last() is Ask.Tokens)
    }

    @Test
    fun anActionCanBeAnsweredWhateverIsDoneAfterIt() {
        val acted = holding(Event.SABOTAGE, THEO).does(AUTO, Action.PRODUCE).does(DEMO, Action.PRODUCE)

        assertEquals("the first", 10, acted.plays(THEO, Event.SABOTAGE, by = AUTO)[AUTO].resources)
        assertEquals("or the second", 10, acted.plays(THEO, Event.SABOTAGE, by = DEMO)[DEMO].resources)
        assertFalse("too late", acted.passing(5).canPlay(THEO, Event.SABOTAGE))
    }

    @Test
    fun aClaimIsDeniedForGood() {
        val launched = holding(Event.DARK_WHISPERS, THEO).does(AUTO, Action.NUKE, CORP)
        val denied = launched.plays(THEO, Event.DARK_WHISPERS).says(AUTO, "No")

        assertFalse("once it has landed too", denied.passing(5).run { CORP in living || canPlay(THEO, Event.DARK_WHISPERS) })
        assertEquals("by someone who is gone", null, launched.plays(THEO, Event.DARK_WHISPERS).eliminating(THEO).goingOn().says(AUTO, "Yes").hands.flatten().firstOrNull())
    }

    @Test
    fun nobodyIsToldWhatLiesFaceDown() {
        val laid = holding(Event.EMBEDDED_AGENT, DEMO).plays(DEMO, Event.EMBEDDED_AGENT)

        assertTrue(laid.seenBy(CORP).toString().let { Event.EMBEDDED_AGENT.title !in it })
        assertTrue(laid.points(DEMO, AUTO).seenBy(CORP).toString().let { Event.EMBEDDED_AGENT.title !in it })
    }

    @Test
    fun aCardIsCanceledWhereverItIsByThen() {
        val table = holding(Event.STRATEGIC_DEFENSE, DEMO).dealt(Event.SEASONED_DIPLOMAT, CORP).dealt(Event.ENTRAPMENT, CORP).dealt(Event.SECRET_BUNKER, CORP)
        val picking = table.plays(DEMO, Event.STRATEGIC_DEFENSE)
        val played = picking.copy(hands = picking.hands.map { it - Event.SEASONED_DIPLOMAT }, deck = picking.deck + Event.SEASONED_DIPLOMAT)
        val gone = played.goingOn()

        assertEquals(listOf(Event.ENTRAPMENT), gone.makes(DEMO, Move.PointAt(WereDoomed.held(CORP), 1)).hands[CORP.index])
        assertTrue("nothing is left to cancel", picking.copy(hands = picking.hands.map { emptyList() }).goingOn().asks.isEmpty())
    }
}
