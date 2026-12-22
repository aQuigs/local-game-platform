package com.sqftware.gamenight.games.netrunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each card of the Corp's does, by its text of 2012 and the Rules Reference. Each test has the name of its card, which [CardsTest] looks for. */
class CorpCardsTest {
    // Haas-Bioroid

    @Test
    fun engineeringTheFuture() = with(Laid(Side.CORP, corp = "engineering_the_future", hq = "enigma pad_campaign")) {
        installs("enigma", Spot.Ice(HQ))
        assertEquals(11, corp.credits)
        installs("pad_campaign", Spot.Root(REMOTE))
        assertEquals("only for the first of a turn", 11, corp.credits)
    }

    @Test
    fun acceleratedBetaTest() = with(Laid(Side.CORP, rnd = "hadrians_wall hedge_fund ice_wall pad_campaign")) {
        puts("accelerated_beta_test", Spot.Root(REMOTE), isUp = false, advanced = 3)
        scores("accelerated_beta_test", "Look", "hadrians_wall", Spot.Ice(HQ), "ice_wall", Spot.Ice(HQ))
        assertEquals(listOf(true, true), listOf("hadrians_wall", "ice_wall").map { thing(it).isUp })
        assertEquals("all of it is free", 10, corp.credits)
        assertEquals(listOf(Trashed(card("hedge_fund"), isUp = false)), corp.trash)
        assertEquals(cards("pad_campaign"), corp.deck)
    }

    @Test
    fun acceleratedBetaTestUnseen() = with(Laid(Side.CORP)) {
        puts("accelerated_beta_test", Spot.Root(REMOTE), isUp = false, advanced = 3)
        scores("accelerated_beta_test", "No")
        assertEquals(5, corp.deck.size)
    }

    @Test
    fun adonisCampaign() = with(Laid(Side.CORP)) {
        puts("adonis_campaign", Spot.Root(REMOTE), isUp = false)
        rezzes("adonis_campaign")
        assertEquals(listOf(12, 6), listOf(thing("adonis_campaign").credits, corp.credits))

        for (turn in 1..4) {
            passes()
            passes()
            assertEquals(6 + 3 * turn, corp.credits)
        }
        assertNull("it is trashed once it is empty", find("adonis_campaign"))
    }

    @Test
    fun aggressiveSecretary() = with(Laid(Side.RUNNER)) {
        listOf("corroder", "mimic", "djinn").forEach { puts(it) }
        puts("aggressive_secretary", Spot.Root(REMOTE), isUp = false, advanced = 2)
        runs(REMOTE, "Pay 2¢", "corroder", "djinn")
        assertEquals(8, corp.credits)
        assertEquals(cards("mimic"), table.rig.map { it.card })

        table = table.copy(things = table.things.filter { it.card.side == Side.CORP })
        runs(REMOTE)
        assertFalse("there is nothing left to trash", "Pay 2¢" in offered)
    }

    @Test
    fun archivedMemories() = with(Laid(Side.CORP, hq = "archived_memories")) {
        assertFalse(canPlay("archived_memories"))
        table = table.copy(corp = corp.copy(trash = cards("hostile_takeover enigma").map { Trashed(it) }))
        plays("archived_memories", "hostile_takeover")
        assertEquals(cards("hostile_takeover"), corp.hand)
        assertEquals(cards("enigma archived_memories"), corp.trash.map { it.card })
    }

    @Test
    fun bioticLabor() = with(Laid(Side.CORP, hq = "biotic_labor")) {
        plays("biotic_labor")
        assertEquals(6, corp.credits)
        assertEquals(4, clicks)
    }

    @Test
    fun shipmentFromMirrormorph() = with(Laid(Side.CORP, hq = "shipment_from_mirrormorph ice_wall enigma pad_campaign hunter")) {
        plays("shipment_from_mirrormorph", "ice_wall", Spot.Ice(HQ), "enigma", Spot.Ice(HQ), "pad_campaign")
        assertEquals(listOf("ice_wall", "enigma"), table.ice(HQ).map { it.card.id })
        assertEquals("1 for the card, and 1 for the second piece of ice", 8, corp.credits)
        assertEquals(cards("hunter"), corp.hand)
        assertEquals(2, clicks)
    }

    @Test
    fun shipmentFromMirrormorphAsksWhatToTrash() = with(Laid(Side.CORP, hq = "shipment_from_mirrormorph enigma pad_campaign", credits = 2)) {
        puts("ice_wall", Spot.Ice(HQ))
        puts("archer", Spot.Ice(HQ), isUp = false)
        puts("accelerated_beta_test", Spot.Root(REMOTE), isUp = false, advanced = 2)
        plays("shipment_from_mirrormorph", "enigma", Spot.Ice(HQ), "Keep it", "enigma", Spot.Ice(HQ), "archer", "pad_campaign", "Server 1", "Keep it")
        assertEquals("1 credit is not enough for a third piece", listOf("ice_wall", "enigma"), table.ice(HQ).map { it.card.id })
        assertEquals(listOf("accelerated_beta_test"), table.root(REMOTE).map { it.card.id })
        assertEquals(cards("pad_campaign"), corp.hand)
    }

    @Test
    fun heimdall10() = with(Laid(Side.RUNNER, grip = "diesel diesel")) {
        puts("heimdall_1_0", Spot.Ice(HQ))
        runs(HQ, "heimdall_1_0 1", "heimdall_1_0 2")
        assertEquals("a click breaks a line, and the first does brain damage", listOf(1, 1), listOf(table.brain, clicks))
        assertTrue(succeeded)

        table = table.copy(turn = table.turn.copy(clicks = 3, marks = emptySet()))
        runs(HQ, "heimdall_1_0 0")
        assertFalse(succeeded)
    }

    @Test
    fun ichi10() = with(Laid(Side.RUNNER, grip = "diesel diesel", clicks = 5)) {
        listOf("corroder", "mimic", "djinn").forEach { puts(it) }
        puts("ichi_1_0", Spot.Ice(HQ))
        runs(HQ, "corroder", "mimic", 0, 0)
        assertEquals(cards("djinn"), table.rig.map { it.card })
        assertEquals("the trace gives a tag and does brain damage", listOf(1, 1), listOf(table.tags, table.brain))

        runs(HQ, "ichi_1_0 0", "ichi_1_0 1", 0, 1)
        assertEquals("1 against 1 is no success", listOf(1, 1), listOf(table.tags, table.brain))
        assertTrue(succeeded)
    }

    @Test
    fun viktor10() = with(Laid(Side.RUNNER, grip = "diesel diesel", clicks = 5)) {
        puts("viktor_1_0", Spot.Ice(HQ))
        runs(HQ)
        assertEquals(1, table.brain)
        assertFalse(succeeded)
        runs(HQ, "viktor_1_0 0", "viktor_1_0")
        assertEquals(1, table.brain)
        assertTrue(succeeded)
    }

    @Test
    fun rototurret() = with(Laid(Side.RUNNER)) {
        puts("corroder")
        puts("rototurret", Spot.Ice(HQ))
        runs(HQ)
        assertNull(find("corroder"))
        assertFalse(succeeded)
    }

    @Test
    fun corporateTroubleshooter() = with(Laid(Side.RUNNER, corp = "engineering_the_future")) {
        puts("mimic")
        puts("rototurret", Spot.Ice(HQ))
        puts("corporate_troubleshooter", Spot.Root(HQ), isUp = false)
        runs(HQ, "corporate_troubleshooter", "corporate_troubleshooter!", 4)
        assertFalse("Mimic has only 3 strength", "mimic" in offered)
        assertEquals(6, corp.credits)
        assertNull(find("corporate_troubleshooter"))
        assertEquals(4, strength("rototurret"))
        passes()
        assertEquals("until the turn ends", 0, strength("rototurret"))
    }

    @Test
    fun corporateTroubleshooterKeepsParasiteAwayForATurn() = with(Laid(Side.RUNNER)) {
        puts("parasite", Spot.On(puts("enigma", Spot.Ice(HQ))), counters = 1)
        puts("datasucker", counters = 1)
        puts("corporate_troubleshooter", Spot.Root(HQ))
        runs(HQ, "corporate_troubleshooter!", 1, "datasucker!")
        assertEquals(2, strength("enigma"))
        change("parasite") { copy(counters = 2) }
        passes()
        assertNull(find("enigma"))
        assertEquals("both are trashed, once", listOf(1, 1), listOf(corp.trash.count { it.card.id == "enigma" }, runner.trash.count { it.card.id == "parasite" }))
    }

    @Test
    fun experientialData() = with(Laid(Side.CORP)) {
        puts("ice_wall", Spot.Ice(REMOTE))
        puts("enigma", Spot.Ice(HQ))
        puts("experiential_data", Spot.Root(REMOTE), isUp = false)
        assertEquals(1, strength("ice_wall"))
        rezzes("experiential_data")
        assertEquals(listOf(2, 2), listOf(strength("ice_wall"), strength("enigma")))
    }

    @Test
    fun experientialDataTrashedLeavesItsIceToParasite() = with(Laid(Side.RUNNER)) {
        val enigma = puts("enigma", Spot.Ice(REMOTE))
        repeat(2) { puts("parasite", Spot.On(enigma), counters = 1) }
        puts("experiential_data", Spot.Root(REMOTE))
        puts("yog_0")
        assertEquals(1, strength("enigma"))
        runs(REMOTE, "yog_0", "Trash it 2¢")
        assertEquals(cards("yog_0"), table.rig.map { it.card })
        assertEquals("each is trashed once", listOf(1, 2), listOf(corp.trash.count { it.card.id == "enigma" }, runner.trash.count { it.card.id == "parasite" }))
    }

    // Jinteki

    @Test
    fun personalEvolution() {
        with(Laid(Side.CORP, corp = "personal_evolution", grip = "diesel diesel")) {
            puts("nisei_mk_ii", Spot.Root(REMOTE), isUp = false, advanced = 4)
            scores("nisei_mk_ii")
            assertEquals(1, runner.hand.size)
        }
        with(Laid(Side.RUNNER, corp = "personal_evolution", grip = "diesel diesel", hq = "nisei_mk_ii")) {
            runs(HQ)
            assertEquals(1, runner.hand.size)
            assertEquals(2, table.points(Side.RUNNER))
        }
    }

    @Test
    fun niseiMkIi() = with(Laid(Side.CORP)) {
        puts("nisei_mk_ii", Spot.Root(REMOTE), isUp = false, advanced = 4)
        scores("nisei_mk_ii")
        assertEquals(1, thing("nisei_mk_ii").counters)
        passes()
        runs(HQ, "nisei_mk_ii!")
        assertFalse(succeeded)
        assertEquals(0, thing("nisei_mk_ii").counters)
        runs(HQ)
        assertTrue(succeeded)
    }

    @Test
    fun projectJunebug() = with(Laid(Side.RUNNER, grip = "diesel diesel diesel diesel diesel")) {
        puts("project_junebug", Spot.Root(REMOTE), isUp = false)
        runs(REMOTE)
        assertFalse("it does nothing with no token on it", "Pay 1¢" in offered)

        table = table.with(thing("project_junebug")) { copy(advanced = 2) }
        runs(REMOTE, "Pay 1¢")
        assertEquals(9, corp.credits)
        assertEquals(1, runner.hand.size)
    }

    @Test
    fun snare() {
        for (server in listOf(HQ, RND)) with(Laid(Side.RUNNER, hq = "snare", rnd = "snare", grip = "diesel diesel diesel diesel")) {
            runs(server, "Pay 4¢")
            assertEquals(listOf(6, 1, 1), listOf(corp.credits, runner.hand.size, table.tags))
        }
        with(Laid(Side.RUNNER)) {
            table = table.copy(corp = corp.copy(trash = listOf(Trashed(card("snare"), isUp = false))))
            runs(ARCHIVES)
            assertFalse("it does nothing in Archives", "Pay 4¢" in offered)
        }
        for (id in listOf("snare", "hedge_fund")) with(Laid(Side.RUNNER, rnd = id, credits = 3).table.after(Action.Runs(RND))) {
            assertEquals("the Corp is shown it even where it cannot pay", id == "snare", seen(seat(Side.CORP)).piles.any { pile -> pile.pieces.any { it == card(id).piece() } })
        }
    }

    @Test
    fun zaibatsuLoyalty() = with(Laid(Side.RUNNER, corp = "personal_evolution", grip = "infiltration infiltration infiltration")) {
        puts("zaibatsu_loyalty", Spot.Root(REMOTE), isUp = false)
        puts("snare", Spot.Root(REMOTE + 1), isUp = false)
        plays("infiltration", "Expose a card", "snare", "zaibatsu_loyalty", "zaibatsu_loyalty!")
        assertEquals("1 credit keeps it hidden", listOf(emptyList<String>(), 9), listOf(seen, corp.credits))

        plays("infiltration", "Expose a card", "zaibatsu_loyalty!1")
        assertEquals("or it is trashed", listOf(emptyList<String>(), 9), listOf(seen, corp.credits))
        assertNull(find("zaibatsu_loyalty"))

        plays("infiltration", "Expose a card")
        assertEquals(listOf("snare"), seen)
    }

    @Test
    fun neuralEmp() = with(Laid(Side.RUNNER, hq = "neural_emp neural_emp", grip = "diesel diesel diesel")) {
        runs(ARCHIVES)
        passes()
        plays("neural_emp")
        assertEquals(2, runner.hand.size)

        passes()
        passes()
        assertFalse("they made no run", canPlay("neural_emp"))
    }

    @Test
    fun precognition() = with(Laid(Side.CORP, hq = "precognition", rnd = "enigma ice_wall hunter snare tollbooth hedge_fund")) {
        plays("precognition", "tollbooth", "snare", "hunter", "ice_wall")
        assertEquals(cards("tollbooth snare hunter ice_wall enigma hedge_fund"), corp.deck)
    }

    @Test
    fun cellPortal() = with(Laid(Side.RUNNER)) {
        puts("cell_portal", Spot.Ice(HQ))
        puts("hunter", Spot.Ice(HQ))
        runs(HQ)
        assertEquals("the outer ice is met twice", 2, table.tags)
        assertFalse(thing("cell_portal").isUp)
        assertTrue(succeeded)
    }

    @Test
    fun chum() {
        fun laid() = Laid(Side.RUNNER, grip = "diesel diesel diesel diesel").apply {
            puts("corroder")
            puts("ice_wall", Spot.Ice(HQ))
            puts("enigma", Spot.Ice(HQ), isUp = false)
            puts("chum", Spot.Ice(HQ))
        }
        with(laid()) {
            runs(HQ)
            assertEquals("the ice they meet next is not broken", 1, runner.hand.size)
        }
        with(laid()) {
            runs(HQ, "corroder")
            assertEquals("Ice Wall has 3 strength", 8, runner.credits)
            assertEquals(4, runner.hand.size)
        }
    }

    @Test
    fun dataMine() = with(Laid(Side.RUNNER, grip = "diesel diesel")) {
        puts("data_mine", Spot.Ice(HQ))
        runs(HQ)
        assertEquals(1, runner.hand.size)
        assertNull(find("data_mine"))
        assertTrue(succeeded)
    }

    @Test
    fun neuralKatana() = with(Laid(Side.RUNNER, grip = "diesel diesel diesel diesel")) {
        puts("neural_katana", Spot.Ice(HQ))
        runs(HQ)
        assertEquals(1, runner.hand.size)
        assertTrue(succeeded)
    }

    @Test
    fun wallOfThorns() = with(Laid(Side.RUNNER, grip = "diesel diesel diesel diesel")) {
        puts("wall_of_thorns", Spot.Ice(HQ))
        runs(HQ)
        assertEquals(2, runner.hand.size)
        assertFalse(succeeded)
    }

    @Test
    fun akitaroWatanabe() = with(Laid(Side.RUNNER)) {
        puts("akitaro_watanabe", Spot.Root(HQ))
        puts("ice_wall", Spot.Ice(HQ), isUp = false)
        puts("enigma", Spot.Ice(HQ), isUp = false)
        puts("enigma", Spot.Ice(RND), isUp = false)
        runs(RND, "enigma")
        assertEquals("another server's costs as much as it says", 7, corp.credits)
        runs(HQ, "enigma")
        assertEquals(6, corp.credits)
        assertEquals("nothing costs less than nothing", 0, table.priceToRez(thing("ice_wall")))
    }

    // NBN

    @Test
    fun makingNews() = with(Laid(Side.RUNNER, hq = "sea_source")) {
        runs(ARCHIVES)
        passes()
        plays("sea_source", 2, 0)
        assertEquals("2 for the card, and nothing for the trace", 8, corp.credits)
        assertEquals(1, table.tags)
    }

    @Test
    fun astroscriptPilotProgram() = with(Laid(Side.CORP)) {
        puts("astroscript_pilot_program", Spot.Root(REMOTE), isUp = false, advanced = 3)
        scores("astroscript_pilot_program")
        assertFalse("there is nothing to advance", canUse("astroscript_pilot_program"))
        puts("enigma", Spot.Ice(HQ))
        puts("ice_wall", Spot.Ice(HQ))
        uses("astroscript_pilot_program")
        assertEquals(1, thing("ice_wall").advanced)
        assertEquals("it takes no click", 3, clicks)
        assertFalse(canUse("astroscript_pilot_program"))
    }

    @Test
    fun breakingNews() = with(Laid(Side.CORP)) {
        puts("breaking_news", Spot.Root(REMOTE), isUp = false, advanced = 2)
        scores("breaking_news")
        assertEquals(2, table.tags)
        passes()
        assertEquals(0, table.tags)
    }

    @Test
    fun anonymousTip() = with(Laid(Side.CORP, hq = "anonymous_tip")) {
        plays("anonymous_tip")
        assertEquals(3, corp.hand.size)
    }

    @Test
    fun closedAccounts() = with(Laid(Side.CORP, hq = "closed_accounts")) {
        assertFalse(canPlay("closed_accounts"))
        table = table.copy(tags = 1)
        plays("closed_accounts")
        assertEquals(0, runner.credits)
    }

    @Test
    fun psychographics() = with(Laid(Side.CORP, hq = "psychographics")) {
        puts("project_junebug", Spot.Root(REMOTE), isUp = false)
        assertFalse(canPlay("psychographics"))
        table = table.copy(tags = 3)
        plays("psychographics", 3)
        assertFalse("no more than there are tags", 4 in offered)
        assertEquals(3, thing("project_junebug").advanced)
        assertEquals(7, corp.credits)
    }

    @Test
    fun seaSource() = with(Laid(Side.RUNNER, hq = "sea_source sea_source")) {
        puts("access_to_globalsec")
        puts("ice_wall", Spot.Ice(ARCHIVES))
        runs(ARCHIVES)
        passes()
        assertFalse("no run was successful", canPlay("sea_source"))

        table = table.copy(turn = table.turn.copy(before = setOf(Mark.SUCCEEDED)))
        plays("sea_source", 0, 2)
        assertEquals("3 against 1 link and 2 credits", 0, table.tags)
        plays("sea_source", 0, 1)
        assertEquals(1, table.tags)
    }

    @Test
    fun ghostBranch() = with(Laid(Side.RUNNER)) {
        puts("ghost_branch", Spot.Root(REMOTE), isUp = false, advanced = 2)
        runs(REMOTE, "Yes")
        assertEquals(2, table.tags)
        assertEquals(10, corp.credits)
    }

    @Test
    fun dataRaven() = with(Laid(Side.RUNNER)) {
        puts("data_raven", Spot.Ice(HQ))
        runs(HQ, "End the run")
        assertFalse(succeeded)
        runs(HQ, "Take a tag", 0, 0)
        assertTrue(succeeded)
        assertEquals(listOf(1, 1), listOf(table.tags, thing("data_raven").counters))

        passes()
        uses("data_raven")
        assertEquals(listOf(2, 0), listOf(table.tags, thing("data_raven").counters))
    }

    @Test
    fun matrixAnalyzer() = with(Laid(Side.RUNNER)) {
        puts("matrix_analyzer", Spot.Ice(HQ))
        puts("ice_wall", Spot.Ice(RND))
        runs(HQ, "ice_wall", 0, 2)
        assertEquals(listOf(9, 1, 0), listOf(corp.credits, thing("ice_wall").advanced, table.tags))
        runs(HQ, 0, 1)
        assertEquals("the trace is of 2", 1, table.tags)
    }

    @Test
    fun tollbooth() = with(Laid(Side.RUNNER, credits = 5)) {
        puts("yog_0")
        puts("tollbooth", Spot.Ice(HQ))
        puts("ice_carver")
        puts("datasucker", counters = 1)
        runs(HQ, "datasucker!", "yog_0")
        assertEquals("3 even where it is broken", 2, runner.credits)
        assertTrue(succeeded)

        table = table.copy(turn = table.turn.copy(marks = emptySet()))
        runs(HQ)
        assertEquals("with less than 3 they pay nothing, and are out", 2, runner.credits)
        assertFalse(succeeded)
        assertFalse("Let it happen" in offered)

        table = table.copy(runner = runner.copy(credits = 5))
        runs(HQ)
        assertFalse("it has to be broken as well", succeeded)
    }

    @Test
    fun redHerrings() {
        fun laid() = Laid(Side.RUNNER, credits = 7).apply {
            puts("red_herrings", Spot.Root(REMOTE))
            puts("nisei_mk_ii", Spot.Root(REMOTE), isUp = false)
        }
        with(laid()) {
            runs(REMOTE, "nisei_mk_ii", "Steal it 5¢")
            assertEquals(2, runner.credits)
            assertEquals(2, table.points(Side.RUNNER))
        }
        with(laid()) {
            runs(REMOTE, "red_herrings", "Trash it 1¢", "Steal it 5¢")
            assertEquals("even once it is trashed", 1, runner.credits)
        }
        with(laid()) {
            table = table.copy(runner = runner.copy(credits = 4))
            runs(REMOTE, "nisei_mk_ii")
            assertEquals(0, table.points(Side.RUNNER))
        }
    }

    @Test
    fun sansanCityGrid() = with(Laid(Side.CORP)) {
        puts("nisei_mk_ii", Spot.Root(REMOTE), isUp = false, advanced = 3)
        puts("sansan_city_grid", Spot.Root(REMOTE), isUp = false)
        assertFalse(Pick.Scores(thing("nisei_mk_ii").number) in table.actions())
        rezzes("sansan_city_grid")
        scores("nisei_mk_ii")
        assertEquals(2, table.points(Side.CORP))
    }

    // Weyland

    @Test
    fun buildingABetterWorld() = with(Laid(Side.CORP, corp = "building_a_better_world", hq = "hedge_fund biotic_labor")) {
        plays("hedge_fund")
        assertEquals(10 - 5 + 9 + 1, corp.credits)
        plays("biotic_labor")
        assertEquals("that is no transaction", 11, corp.credits)
    }

    @Test
    fun hostileTakeover() = with(Laid(Side.CORP)) {
        puts("hostile_takeover", Spot.Root(REMOTE), isUp = false, advanced = 2)
        scores("hostile_takeover")
        assertEquals(listOf(17, 1, 1), listOf(corp.credits, table.badPublicity, table.points(Side.CORP)))
    }

    @Test
    fun postedBounty() {
        fun laid() = Laid(Side.CORP).apply { puts("posted_bounty", Spot.Root(REMOTE), isUp = false, advanced = 3) }
        with(laid()) {
            scores("posted_bounty", "Forfeit it")
            assertEquals(listOf(0, 1, 1), listOf(table.points(Side.CORP), table.tags, table.badPublicity))
        }
        with(laid()) {
            scores("posted_bounty", "Keep it")
            assertEquals(listOf(1, 0, 0), listOf(table.points(Side.CORP), table.tags, table.badPublicity))
        }
    }

    @Test
    fun securitySubcontract() = with(Laid(Side.CORP)) {
        puts("security_subcontract", Spot.Root(REMOTE))
        puts("enigma", Spot.Ice(HQ), isUp = false)
        assertFalse("the ice has to be face up", canUse("security_subcontract"))
        puts("ice_wall", Spot.Ice(HQ))
        uses("security_subcontract")
        assertEquals(14, corp.credits)
        assertNull(find("ice_wall"))
        assertEquals(2, clicks)
    }

    @Test
    fun aggressiveNegotiation() = with(Laid(Side.CORP, hq = "aggressive_negotiation", rnd = "hedge_fund snare enigma")) {
        assertFalse(canPlay("aggressive_negotiation"))
        puts("hostile_takeover", Spot.Root(REMOTE), isUp = false, advanced = 2)
        scores("hostile_takeover")
        plays("aggressive_negotiation", "snare")
        assertEquals(cards("snare"), corp.hand)
        assertEquals("the Runner is not shown it", emptyList<String>(), seen)
        assertEquals(2, corp.deck.size)
    }

    @Test
    fun beanstalkRoyalties() = with(Laid(Side.CORP, hq = "beanstalk_royalties")) {
        plays("beanstalk_royalties")
        assertEquals(13, corp.credits)
    }

    @Test
    fun scorchedEarth() = with(Laid(Side.CORP, hq = "scorched_earth scorched_earth", grip = "diesel diesel diesel diesel diesel")) {
        assertFalse(canPlay("scorched_earth"))
        table = table.copy(tags = 1)
        plays("scorched_earth")
        assertEquals(1, runner.hand.size)
        plays("scorched_earth")
        assertEquals(Side.CORP, table.end?.winner)
    }

    @Test
    fun shipmentFromKaguya() = with(Laid(Side.CORP, hq = "shipment_from_kaguya shipment_from_kaguya")) {
        puts("ice_wall", Spot.Ice(HQ))
        puts("nisei_mk_ii", Spot.Root(REMOTE), isUp = false)
        plays("shipment_from_kaguya", "ice_wall", "nisei_mk_ii")
        assertEquals(listOf(1, 1), listOf("ice_wall", "nisei_mk_ii").map { thing(it).advanced })
        plays("shipment_from_kaguya", "ice_wall", "No")
        assertEquals("no more than 1 on each", listOf(2, 1), listOf("ice_wall", "nisei_mk_ii").map { thing(it).advanced })
    }

    @Test
    fun archer() = with(Laid(Side.RUNNER, hq = "enigma")) {
        listOf("corroder", "mimic", "djinn").forEach { puts(it) }
        puts("archer", Spot.Ice(HQ), isUp = false)
        runs(HQ)
        assertFalse("there is no agenda to forfeit", "archer" in offered)
        assertEquals(1, seen.size)

        puts("hostile_takeover", Spot.Scored(Side.CORP))
        runs(HQ, "archer", "corroder", "mimic")
        assertEquals("4 to rez it, and 2 back", 8, corp.credits)
        assertEquals(0, table.points(Side.CORP))
        assertEquals(cards("djinn"), table.rig.map { it.card })
        assertEquals("the second run is ended", 1, seen.size)
    }

    @Test
    fun hadriansWall() = with(Laid(Side.CORP)) {
        val wall = puts("hadrians_wall", Spot.Ice(HQ))
        does(Action.Advances(wall))
        assertEquals(8, strength("hadrians_wall"))
        passes()
        runs(HQ)
        assertFalse(succeeded)
    }

    @Test
    fun iceWall() = with(Laid(Side.CORP)) {
        val wall = puts("ice_wall", Spot.Ice(HQ), isUp = false)
        repeat(2) { does(Action.Advances(wall)) }
        assertEquals(3, strength("ice_wall"))
        assertEquals(8, corp.credits)
        passes()
        runs(HQ, "ice_wall")
        assertFalse(succeeded)
    }

    @Test
    fun shadow() = with(Laid(Side.RUNNER)) {
        puts("shadow", Spot.Ice(HQ), advanced = 2)
        assertEquals(3, strength("shadow"))
        runs(HQ, 0, 3)
        assertEquals(12, corp.credits)
        assertEquals("3 against 3 is no success", 0, table.tags)
        runs(HQ, 0, 2)
        assertEquals(1, table.tags)
        assertTrue(succeeded)
    }

    @Test
    fun researchStation() = with(Laid(Side.CORP, hq = "research_station hedge_fund hedge_fund hedge_fund hedge_fund hedge_fund hedge_fund hedge_fund")) {
        assertFalse(canInstall("research_station", Spot.Root(REMOTE)))
        assertFalse(canInstall("research_station", Spot.Root(RND)))
        installs("research_station", Spot.Root(HQ))
        rezzes("research_station")
        passes()
        assertEquals(7, corp.hand.size)
    }

    // Of no faction

    @Test
    fun priorityRequisition() = with(Laid(Side.CORP)) {
        puts("priority_requisition", Spot.Root(REMOTE), isUp = false, advanced = 5)
        puts("archer", Spot.Ice(HQ), isUp = false)
        scores("priority_requisition", "archer")
        assertTrue(thing("archer").isUp)
        assertEquals("no cost is paid, the agenda for Archer included", listOf(10, 3), listOf(corp.credits, table.points(Side.CORP)))
    }

    @Test
    fun privateSecurityForce() = with(Laid(Side.CORP, grip = "diesel")) {
        puts("private_security_force", Spot.Scored(Side.CORP))
        assertFalse(canUse("private_security_force"))
        table = table.copy(tags = 1)
        uses("private_security_force")
        assertEquals(0, runner.hand.size)
        assertEquals(2, clicks)
        uses("private_security_force")
        assertEquals(Side.CORP, table.end?.winner)
    }

    @Test
    fun melangeMiningCorp() = with(Laid(Side.CORP)) {
        puts("melange_mining_corp", Spot.Root(REMOTE))
        uses("melange_mining_corp")
        assertEquals(17, corp.credits)
        assertEquals(0, clicks)
    }

    @Test
    fun padCampaign() = with(Laid(Side.RUNNER)) {
        puts("pad_campaign", Spot.Root(REMOTE), isUp = false)
        passes("pad_campaign")
        assertEquals("turned up just before the turn, it pays at once", 10 - 2 + 1, corp.credits)
    }

    @Test
    fun hedgeFund() = with(Laid(Side.CORP, hq = "hedge_fund", credits = 5)) {
        plays("hedge_fund")
        assertEquals(9, corp.credits)
    }

    @Test
    fun enigma() = with(Laid(Side.RUNNER)) {
        puts("enigma", Spot.Ice(HQ))
        runs(HQ)
        assertEquals("1 for the run, and 1 lost", 2, clicks)
        assertFalse(succeeded)
    }

    @Test
    fun hunter() = with(Laid(Side.RUNNER)) {
        puts("hunter", Spot.Ice(HQ))
        runs(HQ, 0, 3)
        assertEquals(0, table.tags)
        runs(HQ, 1, 3)
        assertEquals(1, table.tags)
        assertEquals("both have paid for the traces", listOf(9, 4), listOf(corp.credits, runner.credits))
    }

    @Test
    fun wallOfStatic() = with(Laid(Side.RUNNER)) {
        puts("wall_of_static", Spot.Ice(HQ))
        runs(HQ)
        assertFalse(succeeded)
    }
}
