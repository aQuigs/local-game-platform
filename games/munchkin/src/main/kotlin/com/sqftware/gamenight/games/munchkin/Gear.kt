package com.sqftware.gamenight.games.munchkin

private const val HANDS = 2

/** The race cards or the class cards before them. */
fun Player.beings(areRaces: Boolean): List<Copy> = laidCards.filter { it.card.being?.isRace == areRaces }

val Player.races: Set<Trait> get() = traits(areRaces = true)
val Player.classes: Set<Trait> get() = traits(areRaces = false)
private fun Player.traits(areRaces: Boolean) = beings(areRaces).mapNotNull { it.card.being?.trait }.toSet()

/** Whether a Half-Breed or a Super Munchkin card lets them be two of those. */
fun Player.canBeBoth(areRaces: Boolean): Boolean = laid.any { (it.card.kind as? Kind.Both)?.areRaces == areRaces }

/** Half of whoever is only half of one race is human, but not so that it would let them use anything. */
fun Player.isA(trait: Trait): Boolean = trait == sex || laid.any { it.card.being?.trait == trait } || trait == Trait.HUMAN && races.isEmpty()

/** Whether what is held against [trait] is held against them: not against the one class of a Super Munchkin, or the one race of a Half-Breed. */
fun Player.suffersAs(trait: Trait): Boolean = isA(trait) && !(races == setOf(trait) && canBeBoth(areRaces = true)) && !(classes == setOf(trait) && canBeBoth(areRaces = false))

// Items

/** The items before them that [are] so. */
fun Player.items(are: (Kind.Item) -> Boolean = { true }): List<Copy> = laidCards.filter { copy -> copy.card.item?.let(are) == true }

fun Player.mayUse(item: Kind.Item): Boolean = (item.onlyFor == null || isA(item.onlyFor)) && (item.notFor == null || !suffersAs(item.notFor))

/** Whether it does them any good now. */
fun Player.isInUse(laid: Laid): Boolean = laid.isUsed && laid.card.item?.let { !it.once && (laid.by != null || mayUse(it)) } == true

val Player.used: List<Laid> get() = laid.filter(::isInUse)

private val Laid.hands: Int get() = card.item?.hands ?: 0

/** Each choice of what they could set aside to use [item]: what they wear in its place, and what they hold, of which either will do for one hand. The last laid comes first. */
fun Player.waysToUse(item: Kind.Item): List<List<Laid>> {
    val others = laid.filter { it.isUsed && it.by == null && it.card.item?.once == false }
    val worn = others.filter { item.slot != null && it.card.item?.slot == item.slot }
    val held = others.filter { it.hands > 0 }.asReversed()
    val free = HANDS - held.sumOf { it.hands }

    return if (free >= item.hands) listOf(worn) else held.filter { free + it.hands >= item.hands }.map { worn + it }.ifEmpty { listOf(worn + held) }
}

fun Player.inTheWayOf(item: Kind.Item): List<Laid> = waysToUse(item).first()

/** Whether they could use it with nothing in its way. */
fun Player.fits(item: Kind.Item): Boolean = mayUse(item) && inTheWayOf(item).isEmpty()

/** The Big items that count, as those of a Hireling and of a Cheat! card do not. */
val Player.bigItems: List<Copy> get() = laid.filter { it.card.item?.isBig == true && it.by == null }.map { it.copy }

private val Player.mostBigItems: Int get() = if (isA(Trait.DWARF)) Int.MAX_VALUE else 1

val Player.hasTooManyBigItems: Boolean get() = bigItems.size > mostBigItems

fun Player.canCarry(copy: Copy): Boolean = copy.card.item?.isBig != true || bigItems.size < mostBigItems

/** Their Hireling, if he has nothing to carry yet. */
val Player.idleHireling: Copy? get() = laid.firstOrNull { it.card == Card.HIRELING }?.copy?.takeIf { hireling -> laid.none { it.by == hireling } }

val Player.mostInHand: Int get() = if (isA(Trait.DWARF)) 6 else 5
val Player.tooMany: Int get() = (hand.size - mostInHand).coerceAtLeast(0)

/** What an item adds for them. */
fun Player.bonusOf(item: Card): Int = if (item == Card.HORNY_HELMET && isA(Trait.ELF)) 3 else item.item?.bonus ?: 0

/** What all before them adds in a fight, besides their Level. */
val Player.bonus: Int get() {
    val mirrored = has(Card.MALIGN_MIRROR)
    val items = used.filter { !mirrored || it.card.item?.slot == Slot.ARMOR }.sumOf { bonusOf(it.card) }

    return items + (if (has(Card.HIRELING)) 1 else 0) + (if (has(Card.REALLY_IMPRESSIVE_TITLE)) 3 else 0) - if (has(Card.CHANGE_SEX)) 5 else 0
}

/** What they add to a roll to run away from anything. */
val Player.runBonus: Int get() = used.sumOf { it.card.item?.run ?: 0 } + if (isA(Trait.ELF)) 1 else 0
