package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named

internal const val ESCAPES = 5
private const val MOST_FLIGHT = 3

suspend fun Doing.fights(me: Seat, monster: Copy) {
    table = table.copy(turn = table.turn.copy(phase = Phase.END, hasFought = true))

    if (monster.card == Card.TONGUE_DEMON) losesItem(me, "Discard an item before you fight") { true }
    table = table.copy(fight = Fight(me, emptyList()))
    joins(monster)
}

/** Has [monster] in the fight too. */
fun Doing.joins(monster: Copy) {
    changeFight { copy(foes = foes + Foe(table.born, monster)) }
    table = table.copy(born = table.born + 1)
}

/** Takes one of the monster of that [number] out of the fight, or of them, where its Treasure [stays][leaves]. */
fun Doing.vanishes(number: Int, leaves: Boolean, earns: Int = 0) {
    val now = checkNotNull(fight)
    val foe = now.foe(number)
    val rest = if (foe.mate == null) null else foe.copy(mate = null)
    // One less to run from for each who still has to
    val chases = now.chases?.partition { it.foe == number }?.let { (those, others) -> others + those.groupBy { it.seat }.values.flatMap { it.drop(1) } }

    discard(foe.mate?.let(::listOf) ?: foe.cards)
    changeFight { copy(foes = foes.mapNotNull { if (it.number == number) rest else it }, left = left + if (leaves) table.treasuresOf(foe, now) else 0, earned = earned + earns, chases = chases) }
}

/** What becomes of a fight as soon as its players or its monsters are others than they were. */
suspend fun Doing.standsOff() {
    val now = fight ?: return
    if (now.chases != null) return if (now.chases.isEmpty()) getsAway() else Unit

    if (now.helper != null && (now.isLonely || now.isCompelled && table.isForTheWin(now))) {
        tell(now.helper, "has to stand back")
        changeFight { copy(helper = null, price = null) }
    }
    makesPeace()

    if (fight?.foes?.isEmpty() == true) ends(isWon = true)
}

/** The monsters that won't fight some players leave. */
private suspend fun Doing.makesPeace() {
    while (true) {
        val now = fight ?: return
        val woman = now.fighters.any { table[it].isA(Trait.FEMALE) }
        val thief = now.fighters.firstOrNull { table[it].isA(Trait.THIEF) }
        val foe = now.foes.firstOrNull { it.card == Card.AMAZON && woman || it.card == Card.LAWYERS && thief != null } ?: return

        vanishes(foe.number, leaves = false)
        if (foe.card == Card.AMAZON) {
            // Hers is shared out with the rest, and only by whoever stays to win
            changeFight { copy(left = left + 1) }
            tell(now.fighter, "is given a Treasure by the Amazon")
        } else {
            tell(thief, "is left alone by the Lawyers")
            swapsTreasures(checkNotNull(thief))
        }
    }
}

/** A Thief may discard two Treasures for two new ones. */
private suspend fun Doing.swapsTreasures(thief: Seat) {
    fun treasures() = table[thief].cards.filter { !it.card.isDoor }
    if (treasures().size < 2) return
    val first = mayChooseCard(thief, "Discard two Treasures for two new ones?", "Discard", "Keep them all", treasures()) ?: return

    lose(thief, first)
    chooseCard(thief, "And which other?", "Discard", treasures())?.let { lose(thief, it) }
    receive(thief, draw(areDoors = false, many = 2))
}

// Help

fun Doing.asksForHelp(me: Seat) {
    val isAsking = fight?.isAsking == false
    changeFight { copy(isAsking = isAsking) }
    tell(me, if (isAsking) "asks for help" else "needs no help after all")
}

fun Doing.takesHelp(me: Seat, helper: Seat, isCompelled: Boolean) {
    changeFight { copy(helper = helper, price = if (isCompelled) null else prices[helper], isAsking = false) }
    tell(helper, if (isCompelled) "can't refuse to help" else "helps")
}

/** Who can not refuse [me], as those of a higher Level can't whoever wears the Kneepads of Allure, unless it is for the win. */
fun Table.compellable(me: Seat): List<Seat> {
    val now = fight ?: return emptyList()
    if (this[me].used.none { it.card == Card.KNEEPADS_OF_ALLURE } || !now.canHaveHelp || isForTheWin(now)) return emptyList()

    return rivals(me).filter { this[it].level > this[me].level }
}

fun Table.wouldWinWith(helper: Seat): Boolean = isWinning(checkNotNull(fight).copy(helper = helper))

// Winning

suspend fun Doing.claims(me: Seat) {
    changeFight { copy(claim = Claim(okayed = table.around().filter { it == me || !table.canRespond(it) }.toSet())) }
    tell(me, "is winning")
    winsIfAllAgree()
}

/** Once nobody holds any longer, whoever is left has their whole time again. */
suspend fun Doing.okays(me: Seat) {
    changeFight { copy(claim = claim?.run { Claim(okayed + me, holding - me, turns + if (holding == setOf(me)) 1 else 0) }) }
    winsIfAllAgree()
}

private suspend fun Doing.winsIfAllAgree() {
    val now = checkNotNull(fight)
    if (now.claim?.okayed?.size != table.players.size) return

    tell(now.fighter, "kills ${now.foes.map { it.card.called }.listed()}", Sound.CHEER)
    ends(isWon = true)
}

/** The fight is over with nobody having to run: [won][isWon] against all that are left, or only for what was dead or gone before. */
suspend fun Doing.ends(isWon: Boolean, hasTreasures: Boolean = true) {
    val now = checkNotNull(fight).let { if (isWon) it else it.copy(foes = emptyList()) }
    val levels = table.levelsFor(now)
    val treasures = if (hasTreasures) table.treasuresFor(now) else 0
    val over = closes()

    liftsForFight(over)
    raise(over.fighter, levels, canWin = true)
    if (over.helper != null && table[over.helper].isA(Trait.ELF)) raise(over.helper, now.earned + now.many, canWin = true)
    if (table.sharesWins && over.helper != null && over.fighter in table.winners) table = table.copy(winners = table.winners + over.helper)
    paysOwed(over)
    if (table.winners.isNotEmpty()) return

    if (over.helper == null) gains(over.fighter, treasures) else shares(over.fighter, over.helper, over.price ?: Price(), treasures)
}

/** Whoever began a fight that became another's has what was theirs by then, before the other draws any. */
private suspend fun Doing.paysOwed(over: Fight) {
    for (owed in over.owed) raise(owed.seat, owed.levels, canWin = true)
    if (table.winners.isEmpty()) for (owed in over.owed) gains(owed.seat, owed.treasures)
}

/** What was a curse for one fight alone is over with it, which it is as soon as they run. */
private fun Doing.liftsForFight(over: Fight) {
    for (seat in over.fighters) lose(seat, table[seat].laidCards.filter { (card) -> card == Card.CHANGE_SEX || card == Card.MALIGN_MIRROR })
}

/** Takes the fight off the table. */
private fun Doing.closes(): Fight {
    val over = checkNotNull(fight)

    table = table.copy(fight = null, thrown = null, turn = table.turn.run { if (over.lootsAfter) copy(phase = Phase.LOOTING) else this })
    discard(over.cards)

    return over
}

/** The Treasures are turned up for everyone to see, and shared out as was agreed. */
private suspend fun Doing.shares(fighter: Seat, helper: Seat, price: Price, treasures: Int) {
    for (item in price.items) if (item in table[fighter].cards && table[helper].canCarry(item)) lay(helper, take(fighter, item))
    if (treasures == 0) return

    val drawn = drawUp(fighter, treasures)
    show(drawn)
    beat()

    val theirs = minOf(price.treasures, drawn.size)
    val (first, last) = if (price.picksFirst) helper to fighter else fighter to helper
    val picks = if (price.picksFirst) theirs else drawn.size - theirs

    // Whoever takes them all has nothing to choose
    if (picks < drawn.size) repeat(picks) {
        val picked = chooseCard(first, "Pick a Treasure", "Take", table.shown) ?: return@repeat
        show(table.shown - picked)
        receive(first, listOf(picked))
    }
    val rest = table.shown
    show()
    receive(if (picks < drawn.size) last else first, rest)
}

/** So many Treasures turned up, of which a Cleric may take some from the discards. Another Hoard! among them is three more. */
private suspend fun Doing.drawUp(seat: Seat, many: Int): List<Copy> {
    val most = if (table[seat].isA(Trait.CLERIC)) minOf(many, table.treasures.discard.size, table[seat].hand.size) else 0
    val raised = if (most == 0) 0 else (choose(seat, "Take how many from the discards?", (0..most).map { Option.Word("$it") }, laid = table.treasures.discard.takeLast(most).asReversed()) as Option.Word).says.toInt()

    val cards = List(raised) { raised(areDoors = false) }.filterNotNull() + draw(areDoors = false, many - raised)
    discardForRaised(seat, raised)

    return withHoard(cards)
}

/** Gets rid of a monster by what its card says. */
fun Doing.dismisses(me: Seat, number: Int, paying: Copy?) {
    val dismissal = checkNotNull(checkNotNull(fight).foe(number).monster.dismissal)

    if (paying != null) lose(me, paying)
    vanishes(number, dismissal.leaves)
    tell(me, dismissal.told)
}

// Running away

fun Doing.flees(me: Seat) {
    changeFight { copy(chases = fighters.flatMap { seat -> foes.flatMap { foe -> List(foe.many) { Chase(seat, foe.number) } } }, isAsking = false) }
    fight?.let(::liftsForFight)
    tell(me, "runs away")
}

suspend fun Doing.runs(me: Seat, number: Int, leaving: Copy?) {
    val foe = checkNotNull(fight).foe(number)
    val chase = checkNotNull(fight?.chases).first { it.seat == me && it.foe == number }
    changeFight { copy(chases = chases.orEmpty() - chase) }

    if (leaving != null) {
        lose(me, leaving)
        tell(me, "leaves ${leaving.card.called} behind")
        escapes(me, foe)
    } else if (foe.card.cannotBeFled) {
        tell(me, "can't get away from ${foe.card.called}")
        beat()
        catches(me, foe)
    } else if (table.isLetGo(me, foe) && !chase.mustRoll) {
        tell(me, "is let go by ${foe.card.called}")
        escapes(me, foe)
    } else {
        triesToEscape(me, foe)
    }
}

private suspend fun Doing.triesToEscape(me: Seat, foe: Foe) {
    throwDie(me, "runs from ${foe.card.called}")
    var flight = 0

    while (counted(me) + table[me].runBonus + foe.monster.run + flight < ESCAPES) {
        val (copy, word) = askOne(me, "You didn't get away from ${foe.card.called}", listOf(CAUGHT) + waysOut(me, flight)) as? Option.OfCard ?: return catches(me, foe)

        when (word) {
            FLY -> {
                lose(me, copy)
                flight++
            }

            AGAIN -> {
                lose(me, copy)
                changeFight { copy(retried = retried + me) }
                throwDie(me, "tries once more")
                flight = 0
            }

            else -> when (copy.card) {
                Card.LOADED_DIE -> load(me, copy)
                Card.MAGIC_LAMP -> {
                    lose(me, copy)
                    tell(me, "rubs the Magic Lamp")
                    // It goes with all that is yet to be run from
                    changeFight { copy(chases = chases.orEmpty() + Chase(me, foe.number)) }
                    vanishes(foe.number, leaves = fight?.many == 1)
                    return
                }

                else -> {
                    lose(me, copy)
                    tell(me, "turns invisible")
                    return escapes(me, foe)
                }
            }
        }
    }

    escapes(me, foe)
}

private val CAUGHT = Option.Word("Take the Bad Stuff", isPassing = true)
private const val FLY = "Fly, +1"
private const val AGAIN = "Roll again"

/** What [seat] can still do about a roll that failed, having discarded so many cards to fly. */
private fun Doing.waysOut(seat: Seat, flight: Int): List<Option> {
    val player = table[seat]
    val saving = setOf(Card.LOADED_DIE, Card.INVISIBILITY_POTION) + if (seat == table.active) setOf(Card.MAGIC_LAMP) else emptySet()

    return player.cards.filter { it.card in saving }.map { Option.OfCard(it, "Use ${it.card.title}") } +
        (if (player.isA(Trait.WIZARD) && flight < MOST_FLIGHT) table.fuel(seat, Trait.WIZARD).map { Option.OfCard(it, FLY) } else emptyList()) +
        if (player.isA(Trait.HALFLING) && seat !in checkNotNull(fight).retried) table.fuel(seat, Trait.HALFLING).map { Option.OfCard(it, AGAIN) } else emptyList()
}

/** [me] is away from [foe], unless someone has a Flask of Glue for them. */
private suspend fun Doing.escapes(me: Seat, foe: Foe) {
    tell(me, "gets away from ${foe.card.called}")
    if (glues(me)) triesToEscape(me, foe) else paysForFleeing(me, foe)
}

/** Has someone keep [me] from getting away after all, if anyone does. Whether they did. */
suspend fun Doing.glues(me: Seat): Boolean {
    val glue = moment(table.rivals(me), "Let ${me.named} get away?") { usable(it, Card.FLASK_OF_GLUE, "Throw the Flask of Glue") } ?: return false

    lose(glue.by, glue.card)
    tell(glue.by, "throws a Flask of Glue")
    beat()
    return true
}

/** What some monsters take from whoever has to run from them, even if they get away. */
fun Doing.paysForFleeing(me: Seat, foe: Foe) {
    when (foe.card) {
        Card.KING_TUT, Card.WIGHT_BROTHERS -> if (table[me].level > foe.monster.spares) lower(me, 2)
        Card.MR_BONES -> lower(me)
        else -> Unit
    }
}

private suspend fun Doing.catches(me: Seat, foe: Foe) {
    changeFight { copy(caught = caught + me) }
    paysForFleeing(me, foe)
    doesBadStuff(foe.card, me)
}

/** Everyone has run from everything. */
private suspend fun Doing.getsAway() {
    val over = closes()
    paysOwed(over)
    if (table.winners.isNotEmpty()) return

    for (seat in over.fighters) {
        if (seat in over.caught || table[seat].isDead || table[seat].used.none { it.card == Card.TUBA_OF_CHARM }) continue
        tell(seat, "snags 1 Treasure on the way out")
        gains(seat, many = 1)
    }
    // The only monster left can vanish from under a roll, and leaves its Treasure then
    if (over.foes.isEmpty()) over.fighters.firstOrNull { !table[it].isDead }?.let { gains(it, over.left) }
}
