package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.named

/** What is worn below the waist, besides footgear. */
private val BELOW_THE_WAIST = setOf(Card.PANTYHOSE_OF_GIANT_STRENGTH, Card.SPIKY_KNEES, Card.KNEEPADS_OF_ALLURE)

private val List<Copy>.cheapestFirst get() = sortedBy { it.card.item?.gold ?: 0 }

private fun Player.items(are: (Kind.Item) -> Boolean = { true }): List<Copy> = laid.map { it.copy }.filter { copy -> copy.card.item?.let(are) == true }

private fun Player.held(are: (Kind.Item) -> Boolean = { true }): List<Copy> = hand.filter { copy -> copy.card.item?.let(are) == true }

private fun Player.worn(slot: Slot): List<Copy> = used.filter { it.card.item?.slot == slot }.map { it.copy }

// Losing things

/**
 * Has [seat] discard one of the items before them that [are] so, or another such from their hand. They are asked even where there is only one, since not to be would tell that they hold no
 * other. Whether they had any, which those in hand are not until they are played.
 */
suspend fun Doing.losesItem(seat: Seat, says: String, are: (Kind.Item) -> Boolean): Boolean {
    val laid = table[seat].items(are).ifEmpty { return false }
    discardsOne(seat, says, laid + table[seat].held(are))

    return true
}

/** Has [seat] discard one of these [items], or say one of the [words] instead, which are what silence comes to where there are any. What they discarded. */
private suspend fun Doing.discardsOne(seat: Seat, says: String, items: List<Copy>, words: List<Option> = emptyList()): Copy? {
    val options = words + items.cheapestFirst.map { Option.OfCard(it, "Discard") }
    val answer = ask(mapOf(seat to Ask(says, options, options.cards)), silence = Answer(seat, options.first()).takeIf { seat != table.active }, isLong = true)

    return (answer.option as? Option.OfCard)?.copy?.also { lose(seat, listOf(it)) }
}

/** What [seat] wears there goes, or one thing of their choice where a card or their Hireling lets them wear more. Whether they wore any. */
private suspend fun Doing.losesWorn(seat: Seat, slot: Slot): Boolean = chooseCard(seat, "Lose which?", "Lose", table[seat].worn(slot))?.also { lose(seat, listOf(it)) } != null

/** Whatever takes a headgear that someone wears has a chicken on their head go with it. */
private suspend fun Doing.withChickens(harm: suspend Doing.() -> Unit) {
    val worn = table.around().associateWith { table[it].worn(Slot.HEADGEAR) }
    harm()

    for ((seat, headgear) in worn) if (!table[seat].cards.containsAll(headgear)) lose(seat, table[seat].laid.map { it.copy }.filter { it.card == Card.CHICKEN_ON_YOUR_HEAD })
}

private fun Doing.losesHand(seat: Seat) = lose(seat, table[seat].hand)

/** A card of [from]'s hand that [by] draws without looking. */
private suspend fun Doing.drawsFrom(from: Seat, by: Seat, of: List<Copy> = table[from].hand) {
    if (of.isEmpty() || table[by].isDead) return
    val drawn = random { of.random(it) }
    receive(by, listOf(take(from, drawn)))
}

private fun Table.canTake(by: Seat, copy: Copy): Boolean = copy.card.item?.let { this[by].canCarry(it) } != false

/** [by] takes an item that lies before [from], if there is any that they can carry. */
private suspend fun Doing.takesItem(from: Seat, by: Seat) {
    if (table[by].isDead) return
    chooseCard(by, "Take an item from ${from.named}", "Take", table[from].items().filter { table.canTake(by, it) })?.let { lay(by, take(from, it)) }
}

/**
 * Has [seat] discard items one by one until they come to as much as [gold], or all that lie before them. They may go on with those in their hand, and are asked whether they do
 * even if there are none, since not to be would tell. Whether they had enough.
 */
private suspend fun Doing.pays(seat: Seat, gold: Int): Boolean {
    var paid = 0

    while (paid < gold) {
        val player = table[seat]
        if (player.items().isEmpty() && player.hand.isEmpty()) return false

        val words = if (player.items().isEmpty()) listOf(Option.Word("That's all")) else emptyList()
        paid += discardsOne(seat, "Discard items worth ${gold - paid} more", player.items() + player.held(), words)?.card?.item?.gold ?: return false
    }

    return true
}

// Curses

/** [curse] is about to land on [victim], unless someone cancels it. */
suspend fun Doing.strikes(curse: Copy, victim: Seat) {
    show(curse)
    val isLifted = isLifted(victim)
    show()
    if (isLifted) return discard(listOf(curse))

    if ((curse.card.kind as Kind.Curse).stays) lay(victim, curse) else discard(listOf(curse))
    curses(curse.card, victim)
}

private fun Doing.rings(seat: Seat): List<Option> = table[seat].cards.filter { it.card == Card.WISHING_RING }.map { Option.OfCard(it, "Cancel the curse") }

private suspend fun Doing.isLifted(victim: Seat): Boolean {
    var others = table.others(victim).filter { !table[it].isDead }

    while (true) {
        val asks = mapOf(victim to Ask("You are cursed", listOf(OKAY) + rings(victim))) + others.associateWith { Ask("Curse ${victim.named}?", listOf(WAIT) + rings(it)) }
        val said = ask(asks, waitsFor = setOf(victim), silence = Answer(victim, OKAY).takeIf { victim != table.active })
        if (said.option == OKAY) return false

        val ring = if (said.option == WAIT) hears(said.by, "Cancel the curse?", rings(said.by)) else said
        if (ring != null) {
            lose(ring.by, listOf((ring.option as Option.OfCard).copy))
            tell(ring.by, "cancels the curse with a Wishing Ring")
            return true
        }
        others = others - said.by
    }
}

private suspend fun Doing.curses(curse: Card, victim: Seat) = withChickens {
    val player = table[victim]
    fun beings(areRaces: Boolean) = player.laid.map { it.copy }.filter { it.card.being?.isRace == areRaces }

    when (curse) {
        Card.CHANGE_CLASS, Card.CHANGE_RACE -> changes(victim, beings(areRaces = curse == Card.CHANGE_RACE))
        Card.CHANGE_SEX -> change(victim) { copy(sex = if (sex == Trait.MALE) Trait.FEMALE else Trait.MALE) }
        Card.DUCK_OF_DOOM -> lower(victim, 2)
        Card.INCOME_TAX -> taxes(victim)
        Card.LOSE_1_BIG_ITEM -> losesItem(victim, "Discard a Big item") { it.isBig }
        Card.LOSE_1_SMALL_ITEM -> losesItem(victim, "Discard a small item") { !it.isBig }
        Card.LOSE_A_LEVEL -> lower(victim)
        Card.LOSE_ARMOR -> losesWorn(victim, Slot.ARMOR)
        Card.LOSE_FOOTGEAR -> losesWorn(victim, Slot.FOOTGEAR)
        Card.LOSE_HEADGEAR -> losesWorn(victim, Slot.HEADGEAR)
        Card.LOSE_CLASS -> chooseCard(victim, "Lose which class?", "Lose", beings(areRaces = false))?.let { lose(victim, listOf(it)) } ?: lower(victim)
        Card.LOSE_RACE -> lose(victim, beings(areRaces = true))
        Card.LOSE_TWO_CARDS -> table.others(victim).let { listOf(it.first(), it.last()) }.forEach { drawsFrom(victim, by = it) }

        Card.TRULY_OBNOXIOUS_CURSE -> {
            val helping = player.used.filter { player.bonusOf(it.card) > 0 }
            val best = helping.maxOfOrNull { player.bonusOf(it.card) }
            chooseCard(victim, "Lose which?", "Lose", helping.filter { player.bonusOf(it.card) == best }.map { it.copy })?.let { lose(victim, listOf(it)) }
        }

        else -> Unit
    }
}

/** What they are gives way to the first such card in the discards, or to nothing. */
private fun Doing.changes(victim: Seat, now: List<Copy>) {
    val isRace = now.firstOrNull()?.card?.being?.isRace ?: return
    val next = table.doors.discard.lastOrNull { it.card.being?.isRace == isRace }

    if (next != null) {
        changeStock(areDoors = true) { copy(discard = discard - next) }
        lay(victim, next)
    }
    lose(victim, now)
}

/** Everyone else pays as much as [victim]'s item was worth, or all they have and a level. */
private suspend fun Doing.taxes(victim: Seat) {
    val had = table[victim].cards
    if (!losesItem(victim, "Discard an item, for the others to match") { true }) return
    val gold = (had - table[victim].cards.toSet()).sumOf { it.card.item?.gold ?: 0 }

    for (seat in table.others(victim)) if (!table[seat].isDead && !pays(seat, gold)) lower(seat)
}

// Bad Stuff

/** What a monster does to whoever it catches. */
suspend fun Doing.doesBadStuff(monster: Card, to: Seat) = withChickens {
    val player = table[to]
    val others = table.others(to)
    tell(to, "is caught by ${monster.called}", Sound.BUST)

    when (monster) {
        Card.LAME_GOBLIN, Card.MAUL_RAT, Card.LARGE_ANGRY_CHICKEN -> lower(to)
        Card.PIT_BULL, Card.FLYING_FROGS, Card.MR_BONES, Card.UNDEAD_HORSE, Card.HARPIES -> lower(to, 2)
        Card.GAZEBO, Card.FLOATING_NOSE, Card.WANNABE_VAMPIRE -> lower(to, 3)
        Card.TONGUE_DEMON -> lower(to, if (player.suffersAs(Trait.ELF)) 3 else 2)
        Card.WIGHT_BROTHERS -> lower(to, player.level)
        Card.GHOULFIENDS -> change(to) { copy(level = table.players.minOf { it.level }) }

        Card.CRABS -> lose(to, player.worn(Slot.ARMOR) + player.worn(Slot.FOOTGEAR) + player.used.map { it.copy }.filter { it.card in BELOW_THE_WAIST })
        Card.DROOLING_SLIME -> if (!losesWorn(to, Slot.FOOTGEAR)) lower(to)
        Card.BIGFOOT -> losesWorn(to, Slot.HEADGEAR)
        Card.FACE_SUCKER -> {
            losesWorn(to, Slot.HEADGEAR)
            lower(to)
        }

        Card.GELATINOUS_OCTAHEDRON -> lose(to, player.items { it.isBig })
        Card.INSURANCE_SALESMAN -> pays(to, gold = 1000)
        Card.LEPERCHAUN -> for (by in listOf(others.first(), others.last())) {
            chooseCard(by, "Choose an item for ${to.named} to lose", "Take", table[to].items())?.let { lose(to, listOf(it)) }
        }

        Card.NET_TROLL -> others.filter { !table[it].isDead }.let { living -> living.filter { table[it].level == living.maxOf { seat -> table[seat].level } } }.forEach { takesItem(to, by = it) }
        Card.HIPPOGRIFF -> others.asReversed().forEach { takesTreasure(to, by = it) }
        Card.LAWYERS -> {
            others.forEach { drawsFrom(to, by = it) }
            losesHand(to)
        }

        Card.PUKACHU -> losesHand(to)
        Card.PLATYCORE -> {
            val whole = Option.Word("Discard your hand")
            if (choose(to, "Discard your whole hand, or lose 2 levels?", listOf(Option.Word("Lose 2 levels"), whole)) == whole) losesHand(to) else lower(to, 2)
        }

        Card.KING_TUT -> lose(to, player.items() + player.hand)
        Card.SHRIEKING_GEEK -> lose(to, player.laid.map { it.copy }.filter { it.card.being != null || it.card.kind is Kind.Both })
        Card.SNAILS_ON_SPEED -> {
            val many = roll(to, "They steal as many things as you roll", "rolls for the Snails").coerceAtLeast(0)
            fun things() = table[to].items() + table[to].hand
            if (many >= things().size) lose(to, things()) else repeat(many) { chooseCard(to, "Lose what?", "Lose", things().cheapestFirst)?.let { lose(to, listOf(it)) } }
        }

        Card.ORCS -> roll(to, "Lose as many levels as you roll, or die on a 2 or less", "rolls for the Orcs").let { if (it <= 2) dies(to) else lower(to, it) }
        Card.UNSPEAKABLY_AWFUL_INDESCRIBABLE_HORROR -> {
            val wizard = player.laid.firstOrNull { it.card == Card.WIZARD }
            if (wizard == null) dies(to) else lose(to, listOf(wizard.copy))
        }

        Card.AMAZON -> player.laid.map { it.copy }.filter { it.card.being?.isRace == false }.let { if (it.isEmpty()) lower(to, 3) else lose(to, it) }
        Card.STONED_GOLEM, Card.SQUIDZILLA, Card.BULLROG, Card.PLUTONIUM_DRAGON -> dies(to)
        else -> Unit
    }
}

/** [by] may take a Treasure that lies before [from], or one from their hand without looking. */
private suspend fun Doing.takesTreasure(from: Seat, by: Seat) {
    if (table[by].isDead) return
    val hidden = table[from].hand.filter { !it.card.isDoor }
    val blind = Option.Word("From their hand")
    val seen = table[from].laid.map { it.copy }.filter { !it.card.isDoor && table.canTake(by, it) }
    val options = listOf(Option.Word("Nothing")) + listOf(blind).filter { hidden.isNotEmpty() } + seen.map { Option.OfCard(it, "Take") }

    when (val choice = choose(by, "Take a Treasure from ${from.named}", options)) {
        blind -> drawsFrom(from, by, hidden)
        is Option.OfCard -> lay(by, take(from, choice.copy))
        else -> Unit
    }
}

/** [seat] keeps only what they are and what they are cursed with. Each of the others, the highest Level first, takes one of the rest. */
suspend fun Doing.dies(seat: Seat) {
    val (kept, body) = table[seat].laid.partition { it.card.being != null || it.card.kind is Kind.Both || it.card.kind is Kind.Curse }
    show(*(table[seat].hand + body.map { it.copy }).toTypedArray())
    change(seat) { copy(hand = emptyList(), laid = kept, fresh = emptySet(), isDead = true, isReborn = true, desk = null) }
    changeFight { copy(chases = chases?.filter { it.seat != seat }) }
    tell(seat, "is dead", Sound.JEER)
    beat()

    // A die settles who is first of those of the same Level
    val looters = random { random -> table.others(seat).filter { !table[it].isDead }.shuffled(random) }.sortedByDescending { table[it].level }
    for (looter in looters) {
        val looted = chooseCard(looter, "Loot the body", "Take", table.shown) ?: break
        val rest = table.shown - looted
        show()
        receive(looter, listOf(looted))
        show(*rest.toTypedArray())
    }
    val rest = table.shown
    show()
    discard(rest)
}
