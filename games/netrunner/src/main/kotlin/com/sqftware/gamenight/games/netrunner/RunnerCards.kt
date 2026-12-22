package com.sqftware.gamenight.games.netrunner

private const val STIMULUS = 9
private val AN_ENCOUNTER = setOf(Moment.ENCOUNTER)

private fun breaks(kind: String?, price: Int, boost: Int = 0, stronger: Int = 0, many: Int = 1, lasts: Boolean = false): Does.() -> Unit = { breaker = Breaker(kind, price, many, boost, stronger, lasts) }
private val Spending.isUseOfIcebreaker get() = this is Spending.Uses && "icebreaker" in card.words
private val Card.isVirus get() = kind == Kind.PROGRAM && "virus" in words
private fun Doing.addCounter(thing: Thing) = change(thing) { copy(counters = counters + 1) }
private suspend fun Doing.chooseServer(among: List<Int> = table.servers): Int = ((ask(Side.RUNNER, "Run on which server?", among.map { Pick.Place(Spot.Root(it)) }) as Pick.Place).spot as Spot.Root).server

private fun Doing.toHand(card: Card) {
    table = table.with(card.side) { copy(hand = hand + card) }
}

/** What each of the Runner's cards does, by its id. */
internal val runnerDeeds: Map<String, Does.() -> Unit> = mapOf(
    // Anarch
    "noise" to {
        onInstall = { _, new ->
            val top = table.corp.deck.firstOrNull()
            if (new.card.isVirus && top != null) {
                table = table.with(Side.CORP) { copy(deck = deck.drop(1)) }
                toTrash(top, isUp = false)
            }
        }
    },
    "deja_vu" to {
        plays({ runner.trash.isNotEmpty() }) {
            if (addFromHeap("Add which card to your grip?") { true }?.isVirus == true) addFromHeap("Add another virus?", not = "No") { it.isVirus }
        }
    },
    "demolition_run" to { plays { runs(Run(chooseServer(listOf(HQ, RND)), trashesAll = true)) } },
    "stimhack" to {
        plays {
            runs(Run(chooseServer(), credits = STIMULUS))
            hurts(brain = 1)
        }
    },
    "cyberfeeder" to { recurring = Recurring(1) { it.isUseOfIcebreaker || it is Spending.Installs && it.card.isVirus } },
    "grimoire" to {
        memory = 2
        onInstall = { _, new -> if (new.card.isVirus) addCounter(new) }
    },
    "corroder" to breaks("barrier", 1, boost = 1, stronger = 1),
    "datasucker" to {
        onSuccess = { if (!checkNotNull(table.run).server.isRemote) addCounter(it) }
        uses("Ice has -1 strength", counters = 1, at = AN_ENCOUNTER) { changeEncounter { copy(change = change - 1) } }
    },
    "djinn" to {
        hosts = 3
        uses("Search for a virus", clicks = 1, credits = 1, can = { runner.deck.isNotEmpty() }) { search(Side.RUNNER, "Add which virus to your grip?", isShown = true) { it.isVirus }?.let(::toHand) }
    },
    "medium" to {
        onSuccess = { if (checkNotNull(table.run).server == RND) addCounter(it) }
        moreOfRnd = { it.counters - 1 }
    },
    "mimic" to breaks("sentry", 1),
    "parasite" to {
        installsOn = { spot -> spot is Spot.On && this[spot.number]?.let { it.isIce && it.isUp } == true }
        eatsHost = true
        changesStrength = { me, ice -> if (me.at == Spot.On(ice.number)) -me.counters else 0 }
        onTurn = {
            addCounter(it)
            wither()
        }
    },
    "wyrm" to {
        breaker = Breaker(null, price = 3, boost = 1, stronger = 1, weakens = 1)
        // It can do nothing to ice that is stronger
        uses("Ice has -1 strength", credits = 1, at = AN_ENCOUNTER, can = { me -> run?.encounter?.let { met -> this[met.ice] }?.let { strength(it) <= strength(me) } == true }) { changeEncounter { copy(change = change - 1) } }
    },
    "yog_0" to breaks("code gate", 0),
    "ice_carver" to { changesStrength = { _, ice -> if (run?.encounter?.ice == ice.number) -1 else 0 } },
    "wyldside" to {
        onTurn = {
            draw(Side.RUNNER, 2)
            click(-1)
        }
    },

    // Criminal
    "gabriel_santiago" to { onSuccess = { if (checkNotNull(table.run).server == HQ && Mark.SUCCEEDED_ON_HQ !in table.turn.marks) gain(Side.RUNNER, 2) } },
    "account_siphon" to { plays { runs(Run(HQ, siphons = true)) } },
    "easy_mark" to { plays { gain(Side.RUNNER, 3) } },
    "forged_activation_orders" to {
        plays({ faceDown.any { it.isIce } }) {
            val ice = checkNotNull(chooseThing(Side.RUNNER, "Which ice must the Corp rez or trash?", table.faceDown.filter { it.isIce }))
            val rez = Pick.Word("Rez it").takeIf { table.canRez(ice) }

            if (ask(Side.CORP, "Rez this ice or trash it?", listOfNotNull(rez, Pick.It(ice.number), Pick.Word("Trash it")).filter { it !is Pick.It }) == rez) rez(ice) else uninstall(ice)
        }
    },
    "inside_job" to { plays { runs(Run(chooseServer(), bypasses = true)) } },
    "special_order" to { plays({ runner.deck.isNotEmpty() }) { search(Side.RUNNER, "Add which icebreaker to your grip?", isShown = true) { "icebreaker" in it.words }?.let(::toHand) } },
    "lemuria_codecracker" to { uses("Expose a card", clicks = 1, credits = 1, can = { Mark.SUCCEEDED_ON_HQ in turn.marks && hidesAny }) { expose() } },
    "desperado" to {
        memory = 1
        onSuccess = { gain(Side.RUNNER, 1) }
    },
    "aurora" to breaks("barrier", 2, boost = 2, stronger = 3),
    "femme_fatale" to {
        breaker = Breaker("sentry", price = 1, boost = 2, stronger = 1)
        onInstalled = { me -> chooseThing(Side.RUNNER, "Femme Fatale: choose a piece of ice", table.things.filter { it.isIce })?.let { ice -> change(me) { copy(aim = ice.number) } } }
        bypasses = { me, ice ->
            val price = ice.card.subroutines.size
            val pays = me.aim == ice.number && table.funds(Side.RUNNER, Spending.Uses(me.card)) >= price && wants(Side.RUNNER, "Pass ${ice.card.name} with Femme Fatale?", yes = "Pay $price", no = "No")
            if (pays) pay(Side.RUNNER, price, Spending.Uses(me.card))

            pays
        }
    },
    "ninja" to breaks("sentry", 1, boost = 3, stronger = 5),
    "sneakdoor_beta" to { uses("Run on Archives", clicks = 1) { runs(Run(ARCHIVES, endsOnHq = true)) } },
    "bank_job" to {
        stock = 8
        insteadOfAccess = { checkNotNull(run).server.isRemote }
        instead = { take(it, chooseNumber(Side.RUNNER, "Take how many credits?", 1..it.credits)) }
    },
    "crash_space" to {
        recurring = Recurring(2) { it == Spending.Tags }
        prevents = Prevention(Harm.MEAT, many = 3)
    },
    "data_dealer" to {
        uses("Forfeit an agenda for 9 credits", clicks = 1, can = { scored(Side.RUNNER).isNotEmpty() }) {
            forfeit(Side.RUNNER)
            gain(Side.RUNNER, 9)
        }
    },
    "decoy" to { prevents = Prevention(Harm.TAG) },

    // Shaper
    "kate_mac_mccaffrey" to { changesInstallCost = { if (it.kind != Kind.RESOURCE && Mark.INSTALLED !in turn.marks) -1 else 0 } },
    "diesel" to { plays({ runner.deck.isNotEmpty() }) { draw(Side.RUNNER, 3) } },
    "modded" to {
        plays({ moddable.isNotEmpty() }) {
            val card = (ask(Side.RUNNER, "Install which card for 3 less?", table.moddable.map(Pick::InHand)) as Pick.InHand).card
            val spots = table.spotsFor(card)
            val spot = spots.singleOrNull() ?: (ask(Side.RUNNER, "Install ${card.name} where?", spots.map(Pick::Place)) as Pick.Place).spot
            removeFromHand(Side.RUNNER, card)
            installs(card, spot, by = MODDED)
        }
    },
    "the_makers_eye" to { plays { runs(Run(RND, more = 2)) } },
    "tinkering" to { plays({ things.any { it.isIce } }) { chooseThing(Side.RUNNER, "Which ice is of every kind this turn?", table.things.filter { it.isIce })?.let { change(it) { copy(isEveryKind = true) } } } },
    "akamatsu_mem_chip" to { memory = 1 },
    "rabbit_hole" to {
        link = 1
        onInstalled = { me ->
            if (table.runner.deck.isNotEmpty() && table.funds(Side.RUNNER, Spending.Installs(me.card)) >= priceToInstall(me.card) && wants(Side.RUNNER, "Search for another Rabbit Hole to install?", yes = "Search", no = "No")) {
                search(Side.RUNNER, "Install which?", isShown = false) { it == me.card }?.let { installs(it, Spot.Rig) }
            }
        }
    },
    "the_personal_touch" to { installsOn = { spot -> spot is Spot.On && this[spot.number]?.card?.words?.contains("icebreaker") == true } },
    "the_toolbox" to {
        memory = 2
        link = 2
        recurring = Recurring(2) { it.isUseOfIcebreaker }
    },
    "battering_ram" to breaks("barrier", 2, boost = 1, stronger = 1, many = 2, lasts = true),
    "gordian_blade" to breaks("code gate", 1, boost = 1, stronger = 1, lasts = true),
    "magnum_opus" to { uses("Take 2 credits", clicks = 1) { gain(Side.RUNNER, 2) } },
    "net_shield" to { prevents = Prevention(Harm.NET, price = 1) },
    "pipeline" to breaks("sentry", 1, boost = 2, stronger = 1, lasts = true),
    "aesops_pawnshop" to {
        // A card sold does nothing as the turn begins
        beginsFirst = true
        onTurn = { me ->
            chooseThing(Side.RUNNER, "Aesop's Pawnshop: trash a card for 3 credits?", table.rig.filter { it.number != me.number }, not = "No")?.let {
                uninstall(it)
                gain(Side.RUNNER, 3)
                fitsMemory()
            }
        }
    },
    "sacrificial_construct" to { prevents = Prevention(Harm.TRASH) },

    // Of no faction
    "infiltration" to {
        plays {
            if (!table.hidesAny || wants(Side.RUNNER, "Infiltration", yes = "Take 2 credits", no = "Expose a card")) gain(Side.RUNNER, 2) else expose()
        }
    },
    "sure_gamble" to { plays { gain(Side.RUNNER, 9) } },
    "crypsis" to {
        breaker = Breaker(null, price = 1, boost = 1, stronger = 1, wearsOut = true)
        uses("Place a virus counter", clicks = 1) { addCounter(it) }
    },
    "access_to_globalsec" to { link = 1 },
    "armitage_codebusting" to {
        stock = 12
        uses("Take 2 credits", clicks = 1) { take(it, 2) }
    },
)

private const val MODDED = 3

/** Whether any card could be exposed. */
private val Table.hidesAny: Boolean get() = faceDown.any { it.isInstalled }

private val Table.moddable: List<Card> get() = runner.hand.distinct().filter { (it.kind == Kind.PROGRAM || it.kind == Kind.HARDWARE) && spotsFor(it).isNotEmpty() && funds(Side.RUNNER, Spending.Installs(it)) >= priceToInstall(it, MODDED) }

private suspend fun Doing.addFromHeap(says: String, not: String? = null, what: (Card) -> Boolean): Card? {
    val heap = table.runner.trash.map { it.card }
    if (heap.none(what)) return null
    val at = chooseCard(Side.RUNNER, says, heap, not, what) ?: return null
    table = table.with(Side.RUNNER) { copy(hand = hand + heap[at], trash = trash.filterIndexed { index, _ -> index != at }) }

    return heap[at]
}
