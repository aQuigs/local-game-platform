package com.sqftware.gamenight.games.netrunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each card of the Runner's does, by its text of 2012 and the Rules Reference. Each test has the name of its card, which [CardsTest] looks for. */
class RunnerCardsTest {
    // Anarch

    @Test
    fun noise() = with(Laid(Side.RUNNER, grip = "corroder datasucker", rnd = "enigma hedge_fund")) {
        installs("corroder")
        assertEquals(0, corp.trash.size)

        installs("datasucker")
        assertEquals(listOf(Trashed(card("enigma"), isUp = false)), corp.trash)
        assertEquals(cards("hedge_fund"), corp.deck)
    }

    @Test
    fun dejaVu() = with(Laid(Side.RUNNER, grip = "deja_vu deja_vu")) {
        table = table.copy(runner = runner.copy(trash = cards("corroder datasucker parasite").map { Trashed(it) }))
        plays("deja_vu", "corroder")
        assertEquals(cards("deja_vu corroder"), runner.hand)

        plays("deja_vu", "datasucker", "parasite")
        assertEquals(cards("corroder datasucker parasite"), runner.hand)
        assertEquals(6, runner.credits)
    }

    @Test
    fun demolitionRun() = with(Laid(Side.RUNNER, grip = "demolition_run demolition_run", hq = "priority_requisition", rnd = "hedge_fund enigma")) {
        plays("demolition_run", "HQ", "Trash it")
        assertEquals(listOf(Trashed(card("priority_requisition"))), corp.trash)
        assertEquals(0, table.points(Side.RUNNER))

        plays("demolition_run", "R&D", "Trash it")
        assertEquals(cards("enigma"), corp.deck)
        assertEquals(6, runner.credits)
    }

    @Test
    fun stimhack() = with(Laid(Side.RUNNER, grip = "stimhack sure_gamble", credits = 1)) {
        puts("adonis_campaign", Spot.Root(REMOTE))
        plays("stimhack", "Server 1", "Trash it 3¢")
        assertEquals(cards("adonis_campaign"), corp.trash.map { it.card })
        assertEquals("what is left of the 9 is gone", 1, runner.credits)
        assertEquals("the brain damage is done after the run", emptyList<Card>(), runner.hand)
        assertEquals(1, table.brain)
        assertEquals(4, table.handSize(Side.RUNNER))
    }

    @Test
    fun cyberfeeder() = with(Laid(Side.RUNNER, runner = "gabriel_santiago", grip = "cyberfeeder datasucker corroder")) {
        installs("cyberfeeder")
        installs("datasucker")
        assertEquals("a virus is paid for with it", 8, runner.credits)
        installs("corroder")
        assertEquals("any other program is not", 6, runner.credits)

        passes()
        passes()
        puts("ice_wall", Spot.Ice(RND))
        runs(RND, "corroder")
        assertEquals("it is back the next turn, for an icebreaker", 6, runner.credits)
    }

    @Test
    fun grimoire() = with(Laid(Side.RUNNER, runner = "gabriel_santiago", grip = "grimoire datasucker corroder")) {
        installs("grimoire")
        assertEquals(6, table.memory)
        installs("datasucker")
        installs("corroder")
        assertEquals(listOf(1, 0), listOf("datasucker", "corroder").map { thing(it).counters })
    }

    @Test
    fun corroder() {
        assertEquals(1, priceToPass("corroder", "ice_wall"))
        assertEquals(2, priceToPass("corroder", "wall_of_static"))
        assertEquals(7, priceToPass("corroder", "hadrians_wall"))
        assertEquals("its strength lasts for one encounter", 4, priceToPass("corroder", "wall_of_static", many = 2))
        assertNull(priceToPass("corroder", "enigma"))
    }

    @Test
    fun datasucker() = with(Laid(Side.RUNNER)) {
        puts("datasucker")
        puts("mimic")
        puts("pad_campaign", Spot.Root(REMOTE))
        runs(REMOTE)
        assertEquals("a remote server gives it nothing", 0, thing("datasucker").counters)
        runs(ARCHIVES)
        runs(RND)
        assertEquals(2, thing("datasucker").counters)

        // Mimic has a strength of 3, and Hunter one of 4
        repeat(2) { puts("hunter", Spot.Ice(HQ)) }
        runs(HQ, "datasucker!", "mimic", "datasucker!", "mimic")
        assertEquals("one for each encounter, and a new one for HQ", 1, thing("datasucker").counters)
        assertEquals(0, table.tags)
        assertEquals(4, strength("hunter"))
    }

    @Test
    fun djinn() = with(Laid(Side.RUNNER, runner = "gabriel_santiago", grip = "datasucker medium parasite corroder", stack = "crypsis sure_gamble")) {
        val djinn = Spot.On(puts("djinn"))
        assertFalse("no icebreaker goes there", canInstall("corroder", djinn))
        installs("datasucker", djinn)
        installs("medium", djinn)
        assertEquals("what it hosts takes up no memory", 1, table.memoryUsed)

        uses("djinn", "crypsis")
        assertTrue(card("crypsis") in runner.hand)
        assertEquals(listOf("crypsis"), shown)
        assertEquals(10 - 1 - 3 - 1, runner.credits)
        assertEquals(1, clicks)

        puts("medium", djinn)
        assertFalse("it has room for 3 MU", canInstall("datasucker", djinn))
    }

    @Test
    fun medium() = with(Laid(Side.RUNNER, rnd = "enigma ice_wall hunter hedge_fund")) {
        puts("medium")
        runs(RND)
        assertEquals("the first counter shows nothing more", listOf("enigma"), seen)
        assertEquals(1, thing("medium").counters)

        runs(RND)
        runs(RND, 2)
        assertEquals(3, thing("medium").counters)
        assertEquals(listOf("enigma", "enigma", "enigma", "ice_wall", "hunter"), seen)
    }

    @Test
    fun mimic() {
        assertEquals(2, priceToPass("mimic", "rototurret"))
        assertEquals(1, priceToPass("mimic", "neural_katana"))
        assertNull("it cannot get stronger", priceToPass("mimic", "hunter"))
        assertNull(priceToPass("mimic", "ice_wall"))
    }

    @Test
    fun parasite() = with(Laid(Side.RUNNER, runner = "gabriel_santiago", grip = "parasite")) {
        val enigma = puts("enigma", Spot.Ice(HQ))
        val hidden = puts("ice_wall", Spot.Ice(HQ), isUp = false)
        assertFalse("the ice has to be face up", canInstall("parasite", Spot.On(hidden)))
        installs("parasite", Spot.On(enigma))
        assertEquals(1, table.memoryUsed)
        assertEquals(2, strength("enigma"))

        passes()
        passes()
        assertEquals(1, strength("enigma"))
        passes()
        passes()
        assertEquals("both are trashed", listOf(null, null), listOf(find("enigma"), find("parasite")))
        assertEquals(cards("parasite"), runner.trash.map { it.card })
    }

    @Test
    fun parasiteWithDatasucker() = with(Laid(Side.RUNNER)) {
        puts("parasite", Spot.On(puts("enigma", Spot.Ice(HQ))), counters = 1)
        puts("datasucker", counters = 1)
        runs(HQ, "datasucker!")
        assertNull("eaten up in the middle of an encounter", find("enigma"))
        assertTrue(succeeded)
    }

    @Test
    fun wyrm() {
        assertEquals("1 to weaken it, 3 to break", 4, priceToPass("wyrm", "ice_wall"))
        assertEquals("1 to be as strong, 2 to weaken it, 6 to break", 9, priceToPass("wyrm", "enigma"))
    }

    @Test
    fun yog0() {
        assertEquals(0, priceToPass("yog_0", "enigma"))
        assertEquals(0, priceToPass("yog_0", "viktor_1_0"))
        assertNull(priceToPass("yog_0", "chum"))
        assertNull(priceToPass("yog_0", "neural_katana"))
    }

    @Test
    fun iceCarver() = with(Laid(Side.RUNNER)) {
        puts("ice_carver")
        puts("mimic")
        puts("hunter", Spot.Ice(HQ))
        runs(HQ, "mimic")
        assertEquals(9, runner.credits)
        assertEquals("it is as strong as ever once met", 4, strength("hunter"))
    }

    @Test
    fun wyldside() = with(Laid(Side.CORP)) {
        puts("wyldside")
        passes()
        assertEquals(2, runner.hand.size)
        assertEquals(3, clicks)
    }

    // Criminal

    @Test
    fun gabrielSantiago() = with(Laid(Side.RUNNER, runner = "gabriel_santiago")) {
        runs(RND)
        assertEquals(10, runner.credits)
        runs(HQ)
        assertEquals(12, runner.credits)
        runs(HQ)
        assertEquals(12, runner.credits)
    }

    @Test
    fun accountSiphon() = with(Laid(Side.RUNNER, grip = "account_siphon account_siphon account_siphon", hq = "hedge_fund")) {
        plays("account_siphon", "Account Siphon", 5)
        assertEquals(listOf(5, 20, 2), listOf(corp.credits, runner.credits, table.tags))
        assertEquals("they look at no card", emptyList<String>(), seen)

        plays("account_siphon", "Access cards")
        assertEquals(listOf(5, 20, 2), listOf(corp.credits, runner.credits, table.tags))
        assertEquals(listOf("hedge_fund"), seen)

        table = table.copy(corp = corp.copy(credits = 1))
        plays("account_siphon", "Account Siphon", 1)
        assertEquals("2 for each that is lost", listOf(0, 22, 4), listOf(corp.credits, runner.credits, table.tags))
    }

    @Test
    fun easyMark() = with(Laid(Side.RUNNER, grip = "easy_mark")) {
        plays("easy_mark")
        assertEquals(13, runner.credits)
    }

    @Test
    fun forgedActivationOrders() = with(Laid(Side.RUNNER, grip = "forged_activation_orders forged_activation_orders forged_activation_orders forged_activation_orders")) {
        assertFalse(canPlay("forged_activation_orders"))
        puts("ice_wall", Spot.Ice(HQ), isUp = false)
        plays("forged_activation_orders", "ice_wall")
        assertTrue(thing("ice_wall").isUp)
        assertEquals(9, corp.credits)

        puts("enigma", Spot.Ice(HQ), isUp = false)
        plays("forged_activation_orders", "Trash it")
        assertNull(find("enigma"))

        puts("hadrians_wall", Spot.Ice(HQ), isUp = false)
        plays("forged_activation_orders")
        assertFalse("the Corp has 9, and it costs 10", "hadrians_wall" in offered)
        assertNull(find("hadrians_wall"))
    }

    @Test
    fun insideJob() = with(Laid(Side.RUNNER, grip = "inside_job inside_job")) {
        puts("wall_of_static", Spot.Ice(HQ))
        plays("inside_job", "HQ")
        assertTrue(succeeded)

        table = table.copy(turn = table.turn.copy(marks = emptySet()))
        puts("ice_wall", Spot.Ice(HQ))
        plays("inside_job", "HQ")
        assertFalse("only the first is passed", succeeded)
    }

    @Test
    fun specialOrder() = with(Laid(Side.RUNNER, grip = "special_order", stack = "sure_gamble corroder djinn")) {
        plays("special_order", "corroder")
        assertEquals(cards("corroder"), runner.hand)
        assertFalse("Djinn is no icebreaker", "djinn" in offered)
        assertEquals(2, runner.deck.size)
    }

    @Test
    fun lemuriaCodecracker() = with(Laid(Side.RUNNER)) {
        puts("lemuria_codecracker")
        puts("ice_wall", Spot.Ice(RND), isUp = false)
        assertFalse(canUse("lemuria_codecracker"))

        runs(HQ)
        uses("lemuria_codecracker")
        assertEquals(listOf("ice_wall"), seen)
        assertFalse("it is face down again", thing("ice_wall").isUp)
        assertEquals(9, runner.credits)
        assertEquals(2, clicks)
    }

    @Test
    fun desperado() = with(Laid(Side.RUNNER, grip = "grimoire")) {
        puts("desperado")
        assertEquals(5, table.memory)
        assertFalse("one console for each player", canInstall("grimoire"))
        runs(ARCHIVES)
        assertEquals(11, runner.credits)
    }

    @Test
    fun aurora() {
        assertEquals(2, priceToPass("aurora", "ice_wall"))
        assertEquals("2 for 3 strength, and 2", 4, priceToPass("aurora", "wall_of_static"))
        assertEquals("4 for 6 strength, and 4", 8, priceToPass("aurora", "hadrians_wall"))
        assertNull(priceToPass("aurora", "enigma"))
    }

    @Test
    fun femmeFatale() {
        assertEquals(2, priceToPass("femme_fatale", "rototurret"))
        assertEquals("4 for 2 strength, and 1", 5, priceToPass("femme_fatale", "hunter"))

        with(Laid(Side.RUNNER, grip = "femme_fatale", credits = 20)) {
            puts("enigma", Spot.Ice(HQ))
            puts("hadrians_wall", Spot.Ice(RND))
            installs("femme_fatale", Spot.Rig, "hadrians_wall")
            runs(RND, "Pay 2¢")
            assertTrue(succeeded)
            assertEquals(20 - 9 - 2, runner.credits)
            runs(HQ)
            assertFalse("no other ice is passed", "Pay 2¢" in offered)
            assertEquals("both see what it is for", List(2) { listOf("femme_fatale") }, Side.entries.map(::marksOnIce))
        }
    }

    @Test
    fun ninja() {
        assertEquals(2, priceToPass("ninja", "rototurret"))
        assertEquals("3 for 5 strength, and 1", 4, priceToPass("ninja", "hunter"))
        assertEquals("6 for 10 strength, and 4", 10, priceToPass("ninja", "archer"))
    }

    @Test
    fun sneakdoorBeta() = with(Laid(Side.RUNNER, runner = "gabriel_santiago", hq = "hunter", grip = "diesel")) {
        puts("sneakdoor_beta")
        puts("wall_of_static", Spot.Ice(HQ))
        uses("sneakdoor_beta")
        assertEquals(listOf("hunter"), seen)
        assertEquals("it is a successful run on HQ", 12, runner.credits)

        puts("ichi_1_0", Spot.Ice(ARCHIVES))
        uses("sneakdoor_beta")
        assertNull(find("sneakdoor_beta"))
        assertEquals("even if it was trashed on the way", listOf("hunter", "hunter"), seen)
    }

    @Test
    fun bankJob() = with(Laid(Side.RUNNER, grip = "bank_job")) {
        puts("pad_campaign", Spot.Root(REMOTE))
        installs("bank_job")
        assertEquals(8, thing("bank_job").credits)
        runs(HQ)
        assertFalse("bank_job" in offered)

        runs(REMOTE, "bank_job", 3)
        assertEquals(9 + 3, runner.credits)
        assertEquals("they look at no card", emptyList<String>(), seen)
        runs(REMOTE, "bank_job", 5)
        assertEquals(9 + 8, runner.credits)
        assertNull("it is trashed once it is empty", find("bank_job"))
    }

    @Test
    fun crashSpace() {
        with(Laid(Side.RUNNER)) {
            puts("crash_space", credits = 2)
            table = table.copy(tags = 1)
            does(Action.RemovesTag)
            assertEquals(listOf(0, 10, 0), listOf(table.tags, runner.credits, thing("crash_space").credits))
        }
        with(Laid(Side.CORP, hq = "scorched_earth", grip = "diesel diesel diesel diesel diesel")) {
            puts("crash_space")
            table = table.copy(tags = 1)
            plays("scorched_earth", "crash_space")
            assertEquals("3 of 4 meat damage are kept off", 4, runner.hand.size)
            assertNull(find("crash_space"))
        }
    }

    @Test
    fun dataDealer() = with(Laid(Side.RUNNER)) {
        puts("data_dealer")
        assertFalse(canUse("data_dealer"))
        puts("nisei_mk_ii", Spot.Scored(Side.RUNNER))
        uses("data_dealer")
        assertEquals(19, runner.credits)
        assertEquals(0, table.points(Side.RUNNER))
        assertEquals(3, clicks)
    }

    @Test
    fun decoy() = with(Laid(Side.CORP)) {
        puts("decoy")
        puts("breaking_news", Spot.Root(REMOTE), isUp = false, advanced = 2)
        scores("breaking_news", "decoy")
        assertEquals("one of the 2", 1, table.tags)
        assertNull(find("decoy"))
    }

    // Shaper

    @Test
    fun kateMacMccaffrey() = with(Laid(Side.RUNNER, runner = "kate_mac_mccaffrey", grip = "armitage_codebusting magnum_opus corroder", credits = 7)) {
        assertEquals(1, table.link)
        installs("armitage_codebusting")
        assertEquals("a resource costs as much as it says", 6, runner.credits)
        installs("magnum_opus")
        assertEquals(2, runner.credits)
        installs("corroder")
        assertEquals("only the first is cheaper", 0, runner.credits)
    }

    @Test
    fun diesel() = with(Laid(Side.RUNNER, grip = "diesel")) {
        plays("diesel")
        assertEquals(3, runner.hand.size)
    }

    @Test
    fun modded() = with(Laid(Side.RUNNER, grip = "modded modded the_toolbox corroder armitage_codebusting", credits = 6)) {
        plays("modded", "the_toolbox")
        assertFalse("armitage_codebusting" in offered)
        assertEquals(0, runner.credits)
        plays("modded", "corroder")
        assertEquals("nothing costs less than nothing", 0, runner.credits)
        assertEquals(2, clicks)
    }

    @Test
    fun theMakersEye() = with(Laid(Side.RUNNER, grip = "the_makers_eye", rnd = "enigma nisei_mk_ii hunter ice_wall")) {
        plays("the_makers_eye")
        assertEquals(listOf("enigma", "nisei_mk_ii", "hunter"), seen)
        assertEquals(2, table.points(Side.RUNNER))
        assertEquals(cards("enigma hunter ice_wall"), corp.deck)
    }

    @Test
    fun tinkering() = with(Laid(Side.RUNNER, grip = "tinkering")) {
        puts("mimic")
        puts("ice_wall", Spot.Ice(HQ))
        plays("tinkering")
        assertEquals(listOf("tinkering"), marksOnIce(Side.CORP))
        runs(HQ, "mimic")
        assertTrue(succeeded)
        passes()
        assertFalse("until the turn ends", thing("ice_wall").isOf("sentry"))
        assertEquals(emptyList<String>(), marksOnIce(Side.CORP))
        assertTrue(thing("ice_wall").isOf("barrier"))
    }

    @Test
    fun akamatsuMemChip() = with(Laid(Side.RUNNER, grip = "akamatsu_mem_chip akamatsu_mem_chip")) {
        repeat(2) { installs("akamatsu_mem_chip") }
        assertEquals(6, table.memory)
    }

    @Test
    fun rabbitHole() = with(Laid(Side.RUNNER, grip = "rabbit_hole", stack = "rabbit_hole sure_gamble rabbit_hole")) {
        installs("rabbit_hole", Spot.Rig, "Search", "rabbit_hole", "Search", "rabbit_hole")
        assertEquals(3, table.link)
        assertEquals("each is paid for", 4, runner.credits)
        assertEquals("but takes no click", 3, clicks)
        assertEquals(cards("sure_gamble"), runner.deck)
    }

    @Test
    fun thePersonalTouch() = with(Laid(Side.RUNNER, grip = "the_personal_touch")) {
        val datasucker = puts("datasucker")
        val corroder = puts("corroder")
        assertFalse(canInstall("the_personal_touch", Spot.Rig))
        assertFalse(canInstall("the_personal_touch", Spot.On(datasucker)))
        installs("the_personal_touch", Spot.On(corroder))
        assertEquals(3, strength("corroder"))
    }

    @Test
    fun theToolbox() = with(Laid(Side.RUNNER, grip = "the_toolbox corroder")) {
        installs("the_toolbox")
        assertEquals(6, table.memory)
        assertEquals(2, table.link)
        table = table.copy(runner = runner.copy(credits = 3))
        installs("corroder")
        assertEquals("it pays for no program", 1, runner.credits)
        puts("wall_of_static", Spot.Ice(HQ))
        runs(HQ, "corroder")
        assertEquals("but for using it", 1, runner.credits)
    }

    @Test
    fun batteringRam() {
        assertEquals("2 for strength, 2 for both lines", 4, priceToPass("battering_ram", "wall_of_thorns"))
        assertEquals("4 for strength, 2 for 2 lines", 6, priceToPass("battering_ram", "hadrians_wall"))
        assertEquals("3 for strength, 4 for 3 lines", 7, priceToPass("battering_ram", "heimdall_1_0"))
        assertEquals("its strength lasts all run", 8, priceToPass("battering_ram", "hadrians_wall", many = 2))
    }

    @Test
    fun gordianBlade() {
        assertEquals(2, priceToPass("gordian_blade", "enigma"))
        assertEquals("1 for strength, and 2", 3, priceToPass("gordian_blade", "viktor_1_0"))
        assertEquals("its strength lasts all run", 5, priceToPass("gordian_blade", "viktor_1_0", many = 2))
        assertNull(priceToPass("gordian_blade", "ice_wall"))
    }

    @Test
    fun magnumOpus() = with(Laid(Side.RUNNER, grip = "magnum_opus")) {
        installs("magnum_opus")
        assertEquals(2, table.memoryUsed)
        uses("magnum_opus")
        assertEquals(10 - 5 + 2, runner.credits)
        assertEquals(2, clicks)
    }

    @Test
    fun netShield() = with(Laid(Side.CORP, hq = "neural_emp neural_emp", grip = "diesel diesel diesel")) {
        puts("net_shield")
        table = table.copy(turn = table.turn.copy(before = setOf(Mark.RAN)))
        plays("neural_emp", "net_shield")
        assertEquals(3, runner.hand.size)
        assertEquals(9, runner.credits)

        plays("neural_emp")
        assertFalse("only the first of a turn", "net_shield" in offered)
        assertEquals(2, runner.hand.size)
    }

    @Test
    fun netShieldTwiceIsNoBetterThanOnce() = with(Laid(Side.RUNNER, grip = "diesel diesel diesel")) {
        repeat(2) { puts("net_shield") }
        puts("data_mine", Spot.Ice(HQ))
        puts("neural_katana", Spot.Ice(RND))
        runs(RND, "net_shield")
        assertEquals(1, runner.hand.size)
        runs(HQ)
        assertFalse("net_shield" in offered)
    }

    @Test
    fun pipeline() {
        assertEquals(2, priceToPass("pipeline", "shadow"))
        assertEquals("4 for 2 strength, and 1", 5, priceToPass("pipeline", "neural_katana"))
        assertEquals("its strength lasts all run", 6, priceToPass("pipeline", "neural_katana", many = 2))
    }

    @Test
    fun aesopsPawnshop() = with(Laid(Side.CORP)) {
        puts("aesops_pawnshop")
        puts("corroder")
        passes("corroder")
        assertEquals(13, runner.credits)
        assertNull(find("corroder"))
        assertFalse("another card than itself", "aesops_pawnshop" in offered)
        assertEquals(4, clicks)
    }

    @Test
    fun sacrificialConstruct() {
        with(Laid(Side.RUNNER)) {
            puts("sacrificial_construct")
            puts("corroder")
            puts("rototurret", Spot.Ice(HQ))
            runs(HQ, "sacrificial_construct")
            assertTrue(find("corroder") != null)
            assertNull(find("sacrificial_construct"))
        }
        with(Laid(Side.CORP)) {
            puts("sacrificial_construct")
            table = table.copy(tags = 1)
            does(Action.TrashesResource(puts("armitage_codebusting")))
            assertFalse("it saves no resource", "sacrificial_construct" in offered)
            assertNull(find("armitage_codebusting"))
        }
    }

    // Of no faction

    @Test
    fun infiltration() = with(Laid(Side.RUNNER, grip = "infiltration infiltration")) {
        puts("enigma", Spot.Ice(HQ), isUp = false)
        plays("infiltration", "Take 2¢")
        assertEquals(12, runner.credits)
        plays("infiltration", "Expose a card")
        assertEquals(12, runner.credits)
        assertEquals(listOf("enigma"), seen)
    }

    @Test
    fun sureGamble() = with(Laid(Side.RUNNER, grip = "sure_gamble", credits = 5)) {
        plays("sure_gamble")
        assertEquals(9, runner.credits)
    }

    @Test
    fun crypsis() = with(Laid(Side.RUNNER)) {
        puts("crypsis")
        puts("enigma", Spot.Ice(HQ))
        uses("crypsis")
        assertEquals(1, thing("crypsis").counters)

        runs(HQ, "crypsis")
        assertTrue(succeeded)
        assertEquals("2 for strength, and 2", 6, runner.credits)
        assertEquals(0, thing("crypsis").counters)

        runs(HQ, "crypsis")
        assertNull("it is trashed where it has no counter", find("crypsis"))
        assertTrue(succeeded)
    }

    @Test
    fun crypsisMayBeSaved() = with(Laid(Side.RUNNER)) {
        puts("crypsis")
        puts("sacrificial_construct")
        puts("enigma", Spot.Ice(HQ))
        runs(HQ, "crypsis", "sacrificial_construct")
        assertEquals(cards("crypsis"), table.rig.map { it.card })
    }

    @Test
    fun accessToGlobalsec() = with(Laid(Side.RUNNER, grip = "access_to_globalsec access_to_globalsec")) {
        repeat(2) { installs("access_to_globalsec") }
        assertEquals(2, table.link)
    }

    @Test
    fun armitageCodebusting() = with(Laid(Side.RUNNER, grip = "armitage_codebusting")) {
        installs("armitage_codebusting")
        assertEquals(12, thing("armitage_codebusting").credits)
        uses("armitage_codebusting")
        assertEquals(10 - 1 + 2, runner.credits)

        table = table.with(thing("armitage_codebusting")) { copy(credits = 2) }
        uses("armitage_codebusting")
        assertNull("it is trashed once it is empty", find("armitage_codebusting"))
    }
}
