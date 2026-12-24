package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Shade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules that no card has, by the Rules Reference of 2017. */
class RulesTest {
    // Before the first turn

    @Test
    fun theCorpGoesFirstAndDrawsASixthCard() {
        val dealt = opened(1).picked(card("making_news")).picked(card("noise"))
        assertEquals(listOf(5, 5), Side.entries.map { dealt[it].hand.size })
        assertEquals(listOf(5, 5), Side.entries.map { dealt[it].credits })

        val table = dealt.afterAnswer(Pick.Word("Keep")).afterAnswer(Pick.Word("Keep"))
        assertEquals(Triple(Side.CORP, 3, 6), Triple(table.turn.side, table.turn.clicks, table.corp.hand.size))
    }

    @Test
    fun aMulliganIsFiveOtherCards() {
        val dealt = opened(1).picked(card("making_news")).picked(card("noise"))
        val table = dealt.afterAnswer(Pick.Word("Mulligan"))

        assertEquals(5, table.corp.hand.size)
        assertFalse(dealt.corp.hand == table.corp.hand)
        assertEquals("only once", Side.RUNNER, table.asked?.question?.by)
    }

    @Test
    fun aDeckIsOneFactionAndAllThatIsNeutral() = allCards.filter { it.kind == Kind.IDENTITY }.forEach { identity ->
        val deck = deckOf(identity)

        assertTrue("${identity.name} has ${deck.size} cards", deck.size >= identity.deck)
        assertEquals(setOf(identity.faction, Faction.NEUTRAL), deck.map { it.faction }.toSet())
        assertTrue(deck.groupingBy { it }.eachCount().values.all { it <= 3 })
    }

    // Clicks

    @Test
    fun aClickIsACreditOrACard() = with(Laid(Side.RUNNER)) {
        does(Action.Gains)
        does(Action.Draws)
        assertEquals(listOf(11, 1, 2), listOf(runner.credits, runner.hand.size, clicks))
    }

    @Test
    fun theTurnEndsWithAFullHandDiscardedToFive() = with(Laid(Side.RUNNER, grip = "diesel corroder mimic djinn medium yog_0 wyrm")) {
        passes("corroder", "wyrm")
        assertEquals(cards("diesel mimic djinn medium yog_0"), runner.hand)
        assertEquals(cards("corroder wyrm"), runner.trash.map { it.card })
        assertEquals(Side.CORP, table.turn.side)
    }

    @Test
    fun whatTheCorpDiscardsIsFaceDown() = with(Laid(Side.CORP, hq = "snare enigma enigma enigma enigma enigma")) {
        passes("snare")
        assertEquals(listOf(Trashed(card("snare"), isUp = false)), corp.trash)
    }

    @Test
    fun theCorpLosesOnceItCannotDraw() = with(Laid(Side.RUNNER, rnd = "")) {
        passes()
        assertEquals(Side.RUNNER, table.end?.winner)
    }

    @Test
    fun aTagIsRemovedForTwoCredits() = with(Laid(Side.RUNNER)) {
        assertFalse(Action.RemovesTag in table.actions())
        table = table.copy(tags = 2)
        does(Action.RemovesTag)
        assertEquals(listOf(1, 8, 3), listOf(table.tags, runner.credits, clicks))
    }

    @Test
    fun theCorpTrashesAResourceOfATaggedRunner() = with(Laid(Side.CORP)) {
        val opus = puts("magnum_opus")
        val job = puts("armitage_codebusting")
        assertFalse(Action.TrashesResource(job) in table.actions())
        table = table.copy(tags = 1)
        assertFalse("that is no resource", Action.TrashesResource(opus) in table.actions())
        does(Action.TrashesResource(job))
        assertEquals(listOf(8, 2, 1), listOf(corp.credits, clicks, table.tags))
        assertNull(find("armitage_codebusting"))
    }

    @Test
    fun virusCountersArePurgedForAWholeTurn() = with(Laid(Side.CORP)) {
        puts("datasucker", counters = 3)
        puts("medium", counters = 2)
        does(Action.Purges)
        assertEquals(listOf(0, 0, 0), listOf(thing("datasucker").counters, thing("medium").counters, clicks))
    }

    // Installing

    @Test
    fun iceCostsOneForEachPieceThatIsThere() = with(Laid(Side.CORP, hq = "ice_wall enigma hunter")) {
        installs("ice_wall", Spot.Ice(HQ))
        installs("enigma", Spot.Ice(HQ))
        installs("hunter", Spot.Ice(HQ))
        assertEquals(10 - 0 - 1 - 2, corp.credits)
        assertEquals("the last is the outermost", listOf("ice_wall", "enigma", "hunter"), table.ice(HQ).map { it.card.id })
    }

    @Test
    fun iceMayBeTrashedToMakeTheNextCheaper() = with(Laid(Side.CORP, hq = "enigma")) {
        val wall = puts("ice_wall", Spot.Ice(HQ))
        val before = table
        does(Action.Installs(card("enigma"), Spot.Ice(HQ), over = wall), "Keep it")
        assertEquals("nothing happens where that was a slip", before, table)
        does(Action.Installs(card("enigma"), Spot.Ice(HQ), over = wall), "Trash it")
        assertEquals(10, corp.credits)
        assertEquals(listOf("enigma"), table.ice(HQ).map { it.card.id })
    }

    @Test
    fun asMuchIceAsTheCorpLikesIsTrashedForTheNextOrAsMuchAsItIsShortOfThePrice() = with(Laid(Side.CORP, hq = "enigma hunter")) {
        val walls = List(3) { puts("ice_wall", Spot.Ice(HQ)) }
        does(Action.Installs(card("enigma"), Spot.Ice(HQ), over = walls[0]), "Trash it", "ice_wall", "No")
        assertEquals("one was left to pay for", listOf(9, 2), listOf(corp.credits, table.ice(HQ).size))

        table = table.with(Side.CORP) { copy(credits = 0) }
        does(Action.Installs(card("hunter"), Spot.Ice(HQ), over = walls[2]), "Trash them")
        assertEquals("with nothing to pay with, none can stay, which it is told first", listOf("hunter"), table.ice(HQ).map { it.card.id })
    }

    @Test
    fun whatIsInTheRootOfAServerMayBeTrashedForWhatComesThere() = with(Laid(Side.CORP, hq = "red_herrings nisei_mk_ii")) {
        val pad = puts("pad_campaign", Spot.Root(REMOTE))
        installs("red_herrings", Spot.Root(REMOTE), "No")
        does(Action.Installs(card("nisei_mk_ii"), Spot.Root(REMOTE), over = pad), "Trash it", "red_herrings")
        assertEquals(listOf("nisei_mk_ii"), table.root(REMOTE).map { it.card.id })
    }

    @Test
    fun aRemoteServerHoldsOneAgendaOrAssetAndAnyUpgrades() = with(Laid(Side.CORP, hq = "nisei_mk_ii red_herrings")) {
        val pad = puts("pad_campaign", Spot.Root(REMOTE))
        assertFalse(canInstall("nisei_mk_ii", Spot.Root(REMOTE)))
        installs("red_herrings", Spot.Root(REMOTE), "No")
        does(Action.Installs(card("nisei_mk_ii"), Spot.Root(REMOTE), over = pad), "Trash it", "No")
        assertEquals(listOf("red_herrings", "nisei_mk_ii"), table.root(REMOTE).map { it.card.id })
    }

    @Test
    fun aCentralServerHoldsOnlyUpgrades() = with(Laid(Side.CORP, hq = "pad_campaign nisei_mk_ii red_herrings")) {
        for (server in listOf(HQ, RND, ARCHIVES)) assertEquals(listOf(false, false, true), corp.hand.map { canInstall(it.id, Spot.Root(server)) })
    }

    @Test
    fun aProgramNeedsMemory() = with(Laid(Side.RUNNER, grip = "corroder")) {
        listOf("magnum_opus", "mimic", "yog_0").forEach { puts(it) }
        installs("corroder", Spot.Rig, "mimic", "No")
        assertEquals(listOf("magnum_opus", "yog_0", "corroder"), table.rig.map { it.card.id })
        assertEquals(cards("mimic"), runner.trash.map { it.card })
    }

    @Test
    fun theRunnerMayTrashMoreProgramsThanTheNextNeeds() = with(Laid(Side.RUNNER, grip = "corroder")) {
        listOf("magnum_opus", "mimic", "yog_0").forEach { puts(it) }
        installs("corroder", Spot.Rig, "mimic", "yog_0", "No")
        assertEquals(listOf("magnum_opus", "corroder"), table.rig.map { it.card.id })
    }

    @Test
    fun theRunnerMayThinkBetterOfAProgramThatNeedsMoreMemory() = with(Laid(Side.RUNNER, grip = "corroder magnum_opus")) {
        val djinn = puts("djinn")
        listOf("magnum_opus", "yog_0").forEach { puts(it) }
        puts("medium", Spot.On(djinn))
        val before = table
        installs("corroder", Spot.Rig, "Keep them")
        assertEquals("nothing happens where that was a slip", before, table)
        assertFalse("what lies on Djinn takes up none", "medium" in offered)

        installs("magnum_opus", Spot.Rig, "djinn", "yog_0")
        assertEquals(listOf(3, 2), listOf(clicks, table.rig.size))
    }

    @Test
    fun whatTheCorpPicksFromLiesOverTheServers() = with(Laid(Side.RUNNER)) {
        puts("parasite", Spot.On(puts("enigma", Spot.Ice(HQ))))
        puts("corroder")
        puts("rototurret", Spot.Ice(HQ))
        val asked = generateSequence(table.after(Action.Runs(HQ))) { it.afterAnswer(checkNotNull(it.asked).question.options.last()) }.first { it.asked?.question?.by == Side.CORP }

        val laid = asked.seen(asked.seat(Side.CORP)).piles.filter { (it.place as? PilePlace.Cell)?.shade == Shade.CHOICE && it.pieces.isNotEmpty() }
        assertEquals(setOf("parasite", "corroder"), laid.map { (it.pieces.single() as ScannedCard).card }.toSet())
        assertEquals(laid.map { Move.PointAt(it.id, 0) }.toSet(), checkNotNull(asked.asked).question.options.flatMap { asked.movesFor(Side.CORP, it) }.toSet())
    }

    @Test
    fun aUniqueCardTakesThePlaceOfTheOther() = with(Laid(Side.RUNNER, grip = "wyldside")) {
        val old = puts("wyldside")
        installs("wyldside")
        assertNull(table[old])
        assertTrue(find("wyldside") != null)
    }

    // Agendas

    @Test
    fun anAgendaIsAdvancedAndThenScored() = with(Laid(Side.CORP)) {
        val agenda = puts("hostile_takeover", Spot.Root(REMOTE), isUp = false)
        does(Action.Advances(agenda))
        assertFalse(Pick.Scores(agenda) in table.actions())
        does(Action.Advances(agenda))
        scores("hostile_takeover")
        assertEquals(listOf(1, 1, 8 + 7), listOf(clicks, table.points(Side.CORP), corp.credits))
    }

    @Test
    fun sevenPointsWin() {
        with(Laid(Side.CORP)) {
            repeat(3) { puts("nisei_mk_ii", Spot.Scored(Side.CORP)) }
            puts("breaking_news", Spot.Root(REMOTE), isUp = false, advanced = 2)
            scores("breaking_news")
            assertEquals(Side.CORP, table.end?.winner)
        }
        with(Laid(Side.RUNNER, hq = "breaking_news")) {
            repeat(3) { puts("nisei_mk_ii", Spot.Scored(Side.RUNNER)) }
            runs(HQ)
            assertEquals(Side.RUNNER, table.end?.winner)
        }
    }

    // Runs

    @Test
    fun theRunnerMayJackOutAfterIce() = with(Laid(Side.RUNNER)) {
        repeat(2) { puts("ice_wall", Spot.Ice(HQ), isUp = false) }
        runs(HQ, "Jack out")
        assertFalse(succeeded)
        assertEquals("the run took its click", 3, clicks)
    }

    @Test
    fun theyCannotJackOutBeforeTheFirstIce() = with(Laid(Side.RUNNER)) {
        puts("pad_campaign", Spot.Root(REMOTE))
        runs(REMOTE)
        assertFalse("Jack out" in offered)
    }

    @Test
    fun iceIsTurnedUpOnlyAsItIsApproached() = with(Laid(Side.RUNNER)) {
        puts("ice_wall", Spot.Ice(HQ), isUp = false)
        val outer = puts("enigma", Spot.Ice(HQ), isUp = false)
        runs(HQ, outer)
        assertEquals("only the ice the Runner is at", listOf("enigma"), table.things.filter { it.isIce && it.isUp }.map { it.card.id })
        assertEquals(7, corp.credits)
        assertFalse(succeeded)
    }

    @Test
    fun aCardLookedAtMayBeTrashedForItsPrice() = with(Laid(Side.RUNNER, hq = "pad_campaign", credits = 5)) {
        runs(HQ, "Trash it 4¢")
        assertEquals(1, runner.credits)
        assertEquals("the Runner has seen it", listOf(Trashed(card("pad_campaign"))), corp.trash)
        assertEquals(emptyList<Card>(), corp.hand)
    }

    @Test
    fun allOfArchivesIsTurnedUpAndItsAgendasStolen() = with(Laid(Side.RUNNER)) {
        table = table.copy(corp = corp.copy(trash = cards("snare nisei_mk_ii enigma breaking_news").map { Trashed(it, isUp = false) }))
        runs(ARCHIVES)
        assertEquals(3, table.points(Side.RUNNER))
        assertEquals(cards("snare enigma").map { Trashed(it) }, corp.trash)
    }

    @Test
    fun rootsAreLookedAtToo() = with(Laid(Side.RUNNER, rnd = "enigma")) {
        puts("red_herrings", Spot.Root(RND), isUp = false)
        runs(RND, "Go on", "red_herrings")
        assertEquals(listOf("red_herrings", "enigma"), seen)
    }

    @Test
    fun badPublicityPaysInEachRun() = with(Laid(Side.RUNNER, credits = 0)) {
        table = table.copy(badPublicity = 2)
        puts("corroder")
        puts("ice_wall", Spot.Ice(HQ))
        runs(HQ, "corroder")
        assertTrue(succeeded)
        assertEquals("what is left of it is gone", 0, runner.credits)
    }

    @Test
    fun damageTakesCardsAndThenTheRunner() = with(Laid(Side.RUNNER, grip = "diesel diesel")) {
        puts("neural_katana", Spot.Ice(HQ))
        runs(HQ)
        assertEquals(Side.CORP, table.end?.winner)
        assertEquals("The Runner is flatlined", table.end?.how)
    }

    @Test
    fun brainDamageThatLeavesNoHandIsTheEnd() = with(Laid(Side.RUNNER)) {
        table = table.copy(brain = 6)
        passes()
        assertEquals(Side.CORP, table.end?.winner)
    }
}
