package com.sqftware.gamenight.games.netrunner

private val DURING_RUNS = setOf(Moment.APPROACH, Moment.ENCOUNTER, Moment.SUCCESS)

private fun Doing.badPublicity() {
    table = table.copy(badPublicity = table.badPublicity + 1)
}

/** An ambush, for which the Corp pays [price] once the Runner looks at it with any advancement tokens on it, whose number it is given. */
private fun ambush(price: Int, says: (Int) -> String, does: suspend Doing.(tokens: Int) -> Unit): Does.() -> Unit = {
    isAdvanced = true
    onAccess = { thing ->
        val tokens = thing?.advanced ?: 0
        if (tokens > 0 && table.corp.credits >= price && wants(Side.CORP, says(tokens), yes = if (price > 0) "Pay $price" else "Yes", no = "No")) {
            pay(Side.CORP, price)
            does(tokens)
        }
    }
}

private val growing: Does.() -> Unit = {
    isAdvanced = true
    growsAsAdvanced = true
}

/** What each of the Corp's cards does, by its id, but for the lines of its ice. */
internal val corpDeeds: Map<String, Does.() -> Unit> = mapOf(
    // Haas-Bioroid
    "engineering_the_future" to { onInstall = { _, _ -> gain(Side.CORP, 1) } },
    "accelerated_beta_test" to { onScored = { if (wants(Side.CORP, "Look at the top 3 cards of R&D?", yes = "Look", no = "No")) testsBeta() } },
    "adonis_campaign" to {
        stock = 12
        onTurn = { take(it, 3) }
    },
    "aggressive_secretary" to {
        ambush(2, { "Trash ${counted(it, "program")}?" }) { tokens ->
            val programs = table.rig.filter { it.card.kind == Kind.PROGRAM }
            val doomed = mutableListOf<Thing>()
            repeat(minOf(tokens, programs.size)) { doomed += checkNotNull(chooseThing(Side.CORP, "Trash which program?", programs - doomed.toSet())) }
            trash(doomed)
        }()
    },
    "archived_memories" to {
        plays({ corp.trash.isNotEmpty() }) {
            val at = checkNotNull(chooseCard(Side.CORP, "Add which card to HQ?", table.corp.trash.map { it.card }))
            table = table.with(Side.CORP) { copy(hand = hand + trash[at].card, trash = trash.filterIndexed { index, _ -> index != at }) }
        }
    },
    "biotic_labor" to { plays { click(2) } },
    "shipment_from_mirrormorph" to { plays({ corp.hand.any { spotsFor(it).isNotEmpty() } }) { repeat(3) { if (!installsFromHand()) return@plays } } },
    "corporate_troubleshooter" to {
        matters += Moment.APPROACH
        uses("Strengthen a piece of ice", isTrashed = true, at = setOf(Moment.APPROACH, Moment.ENCOUNTER), can = { me -> run?.server == me.server && corp.credits > 0 && ice(checkNotNull(me.server)).any { it.isUp } }) { me ->
            val by = chooseNumber(Side.CORP, "Pay how much, for as much strength?", 1..table.corp.credits)
            pay(Side.CORP, by)
            chooseThing(Side.CORP, "Which ice has +$by strength?", table.ice(checkNotNull(me.server)).filter { it.isUp })?.let { change(it) { copy(lent = lent + by) } }
        }
    },
    "experiential_data" to {
        matters += Moment.APPROACH
        changesStrength = { me, ice -> if (ice.server == me.server) 1 else 0 }
    },

    // Jinteki
    "personal_evolution" to { onAgenda = { hurts(net = 1) } },
    "nisei_mk_ii" to {
        onScored = { change(it) { copy(counters = 1) } }
        uses("End the run", counters = 1, at = DURING_RUNS) { endRun() }
    },
    "project_junebug" to ambush(1, { "Do ${2 * it} net damage?" }) { hurts(net = 2 * it) },
    "snare" to {
        onAccess = {
            if (table.corp.credits >= SNARE && wants(Side.CORP, "The Runner is in a Snare! Do 3 net damage and give them a tag?", yes = "Pay $SNARE", no = "No")) {
                pay(Side.CORP, SNARE)
                hurts(net = 3, tags = 1)
            }
        }
    },
    "zaibatsu_loyalty" to { hidesFor = 1 },
    "neural_emp" to { plays({ Mark.RAN in turn.before }) { hurts(net = 1) } },
    "precognition" to {
        plays({ corp.deck.isNotEmpty() }) {
            var left = table.corp.deck.take(5)
            val ordered = mutableListOf<Card>()
            while (left.size > 1) {
                val at = checkNotNull(chooseCard(Side.CORP, "Which is drawn ${if (ordered.isEmpty()) "first" else "next"}?", left))
                ordered += left[at]
                left = left.filterIndexed { index, _ -> index != at }
            }
            table = table.with(Side.CORP) { copy(deck = ordered + left + deck.drop(ordered.size + left.size)) }
        }
    },
    "akitaro_watanabe" to { changesRezCost = { me, thing -> if (thing.at == Spot.Ice(checkNotNull(me.server))) -2 else 0 } },

    // NBN
    "making_news" to { recurring = Recurring(2) { it == Spending.Trace } },
    "astroscript_pilot_program" to {
        onScored = { change(it) { copy(counters = 1) } }
        uses("Place an advancement token", counters = 1, at = setOf(Moment.TURN_STARTS, Moment.SUCCESS), can = { things.any(::canAdvance) }) { places(1) }
    },
    "breaking_news" to {
        onScored = { hurts(tags = 2) }
        onTurnScoredIn = { table = table.copy(tags = maxOf(table.tags - 2, 0)) }
    },
    "anonymous_tip" to { plays({ corp.deck.isNotEmpty() }) { draw(Side.CORP, 3) } },
    "closed_accounts" to { plays({ tags > 0 && runner.credits > 0 }) { lose(Side.RUNNER, table.runner.credits) } },
    "psychographics" to {
        plays({ tags > 0 && corp.credits > 0 && things.any(::canAdvance) }) {
            val tokens = chooseNumber(Side.CORP, "Pay how much, for as many advancement tokens?", 1..minOf(table.tags, table.corp.credits))
            pay(Side.CORP, tokens)
            places(tokens)
        }
    },
    "sea_source" to { plays({ Mark.SUCCEEDED in turn.before }) { if (trace(3)) hurts(tags = 1) } },
    "ghost_branch" to ambush(0, { "Give the Runner ${counted(it, "tag")}?" }) { hurts(tags = it) },
    "data_raven" to {
        onEncounter = { if (wants(Side.RUNNER, "Data Raven", yes = "Take a tag", no = "End the run")) hurts(tags = 1) else endRun() }
        uses("Give the Runner a tag", counters = 1, at = setOf(Moment.TURN_STARTS)) { hurts(tags = 1) }
    },
    "matrix_analyzer" to {
        onEncounter = {
            // Asked even where nothing can be advanced, for the Runner to learn nothing from it
            if (table.corp.credits > 0 && table.things.any { table.canAdvance(it) || it.at is Spot.Root && !it.isUp }) {
                val answer = ask(Side.CORP, "Pay 1 to place an advancement token?", table.things.filter(table::canAdvance).map { Pick.It(it.number) } + Pick.Word("No"))
                if (answer is Pick.It) {
                    pay(Side.CORP, 1)
                    advance(checkNotNull(table[answer.number]))
                }
            }
        }
    },
    "tollbooth" to { onEncounter = { if (table.funds(Side.RUNNER, Spending.Else) >= TOLL) pay(Side.RUNNER, TOLL) else endRun() } },
    "red_herrings" to {
        matters += Moment.SUCCESS
        taxesSteals = 5
    },
    "sansan_city_grid" to { changesRequirement = { me, agenda -> if (agenda.at == me.at) -1 else 0 } },

    // Weyland
    "building_a_better_world" to { onPlayed = { if ("transaction" in it.words) gain(Side.CORP, 1) } },
    "hostile_takeover" to {
        onScored = {
            gain(Side.CORP, 7)
            badPublicity()
        }
    },
    "posted_bounty" to {
        onScored = { me ->
            if (wants(Side.CORP, "Forfeit Posted Bounty to give the Runner a tag, for 1 bad publicity?", yes = "Forfeit it", no = "Keep it")) {
                table = table.copy(things = table.things.filter { it.number != me.number })
                hurts(tags = 1)
                badPublicity()
            }
        }
    },
    "security_subcontract" to {
        uses("Trash ice for 4 credits", clicks = 1, can = { things.any { it.isIce && it.isUp } }) {
            chooseThing(Side.CORP, "Trash which ice?", table.things.filter { it.isIce && it.isUp })?.let { ice -> uninstall(ice) }
            gain(Side.CORP, 4)
        }
    },
    "aggressive_negotiation" to { plays({ Mark.SCORED in turn.marks && corp.deck.isNotEmpty() }) { search(Side.CORP, "Add which card to HQ?", isShown = false) { true }?.let { table = table.with(Side.CORP) { copy(hand = hand + it) } } } },
    "beanstalk_royalties" to { plays { gain(Side.CORP, 3) } },
    "scorched_earth" to { plays({ tags > 0 }) { hurts(meat = 4) } },
    "shipment_from_kaguya" to {
        plays({ things.any(::canAdvance) }) {
            val first = places(1)
            chooseThing(Side.CORP, "Place another?", table.things.filter { table.canAdvance(it) && it.number != first.number }, not = "No")?.let { advance(it) }
        }
    },
    "archer" to { forfeits = true },
    "hadrians_wall" to growing,
    "ice_wall" to growing,
    "shadow" to growing,
    "research_station" to {
        installsOn = { it == Spot.Root(HQ) }
        handSize = 2
    },

    // Of no faction
    "priority_requisition" to { onScored = { chooseThing(Side.CORP, "Rez which ice for nothing?", table.faceDown.filter { it.isIce }, not = "None")?.let { rez(it, isFree = true) } } },
    "private_security_force" to { uses("Do 1 meat damage", clicks = 1, can = { tags > 0 }) { hurts(meat = 1) } },
    "melange_mining_corp" to { uses("Take 7 credits", clicks = 3) { gain(Side.CORP, 7) } },
    "pad_campaign" to { onTurn = { gain(Side.CORP, 1) } },
    "hedge_fund" to { plays { gain(Side.CORP, 9) } },
)

/** What a line of ice does that is not broken, by what is printed there. */
internal val lines: Map<String, suspend Doing.(ice: Thing) -> Unit> = mapOf(
    "End the run." to { endRun() },
    "Do 1 brain damage." to { hurts(brain = 1) },
    "Do 2 net damage." to { hurts(net = 2) },
    "Do 3 net damage." to { hurts(net = 3) },
    "Do 1 net damage. Trash Data Mine." to {
        hurts(net = 1)
        uninstall(it)
    },
    "Trash 1 program." to { chooseThing(Side.CORP, "Trash which program?", table.rig.filter { it.card.kind == Kind.PROGRAM })?.let { trash(listOf(it)) } },
    "The Corp gains 2[credit]." to { gain(Side.CORP, 2) },
    "The Runner loses [click], if able." to { click(-1) },
    "Trace 1 - If successful, give the Runner 1 tag and do 1 brain damage." to { if (trace(1)) hurts(brain = 1, tags = 1) },
    "Trace 2 - If successful, give the Runner 1 tag." to { if (trace(2)) hurts(tags = 1) },
    "Trace 3 - If successful, give the Runner 1 tag." to { if (trace(3)) hurts(tags = 1) },
    "Trace 3 - If successful, place 1 power counter on Data Raven." to { if (trace(3)) change(it) { copy(counters = counters + 1) } },
    "The Runner approaches the outermost piece of ice protecting the attacked server. Derez Cell Portal." to { portal ->
        change(portal) { copy(isUp = false) }
        changeRun { copy(ahead = table.ice(server).map { it.number }) }
    },
    "The next piece of ice the Runner encounters during this run has +2 strength. Do 3 net damage unless the Runner breaks all subroutines on that piece of ice." to { changeRun { copy(chum = 2) } },
)

internal val deeds: Map<String, Does.() -> Unit> = runnerDeeds + corpDeeds

private const val SNARE = 4
private const val TOLL = 3

private fun counted(many: Int, what: String) = if (many == 1) "1 $what" else "$many ${what}s"

/** Puts so many tokens on one card, and which it was. */
private suspend fun Doing.places(tokens: Int): Thing = checkNotNull(chooseThing(Side.CORP, "Advance which card?", table.things.filter(table::canAdvance))).also { advance(it, tokens) }

private suspend fun Doing.chooseSpot(card: Card): Pair<Spot, Thing?> {
    val ways = table.waysToInstall(card)
    val spot = (ask(Side.CORP, "Install ${card.name} where?", ways.map { it.at }.distinct().map(Pick::Place)) as Pick.Place).spot
    val over = ways.filter { it.at == spot }

    // An agenda or an asset has to take the place of another, while ice only may
    return spot to over.first().over?.takeIf { over.none { it.over == null } }?.let { table[it] }
}

/** Installs a card of the Corp's choice, and whether there was one. */
private suspend fun Doing.installsFromHand(): Boolean {
    val cards = table.corp.hand.distinct().filter { table.waysToInstall(it).isNotEmpty() }
    val card = (ask(Side.CORP, "Install which card?", cards.map(Pick::InHand) + Pick.Word("Done")) as? Pick.InHand)?.card ?: return false
    val (spot, over) = chooseSpot(card)
    removeFromHand(Side.CORP, card)
    installs(card, spot, over)

    return true
}

/** The Corp looks at three cards of R&D, puts what ice there is into play for nothing, and trashes the rest. */
private suspend fun Doing.testsBeta() {
    var cards = table.corp.deck.take(3)
    table = table.with(Side.CORP) { copy(deck = deck.drop(cards.size)) }

    while (true) {
        val at = chooseCard(Side.CORP, "Install and rez which ice?", cards, not = "Trash the rest") { it.kind == Kind.ICE } ?: break
        val card = cards[at]
        cards = cards.filterIndexed { index, _ -> index != at }
        val spot = (ask(Side.CORP, "Install ${card.name} where?", table.spotsFor(card).map(Pick::Place)) as Pick.Place).spot
        rez(installs(card, spot, over = null, isFree = true), isFree = true)
    }
    cards.forEach { toTrash(it, isUp = false) }
}
