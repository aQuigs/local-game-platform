package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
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
    val foe = checkNotNull(now.foe(number))
    val rest = if (foe.mate == null) null else foe.copy(mate = null)
    // One less to run from for each who still has to
    val chases = now.chases?.partition { it.foe == number }?.let { (those, others) -> others + those.groupBy { it.seat }.values.flatMap { it.drop(1) } }

    discard(foe.mate?.let(::listOf) ?: foe.cards)
    changeFight { copy(foes = foes.mapNotNull { if (it.number == number) rest else it }, left = left + if (leaves) table.treasuresOf(foe, now) else 0, earned = earned + earns, chases = chases) }
}

// What goes by itself

/** Sets right whatever can not stay as it is, once something has happened. */
suspend fun Doing.tidy() {
    if (table.winners.isNotEmpty()) return

    for (seat in table.around()) {
        losesWhatNeedsAnother(seat)
        staysOneOfThem(seat)
        dropsTooBig(seat)
    }
    standsOff()
    lapses()
    clearsDesks()
}

private fun Doing.losesWhatNeedsAnother(seat: Seat) = table[seat].run {
    lose(seat, laid.map { it.copy }.filter { (card) -> card == Card.HALF_BREED && races.isEmpty() || card == Card.SUPER_MUNCHKIN && classes.isEmpty() })
}

/** Whoever no longer has the card that let them be of two races or classes stays one of them. */
private suspend fun Doing.staysOneOfThem(seat: Seat) {
    for ((areRaces, both) in listOf(true to Card.HALF_BREED, false to Card.SUPER_MUNCHKIN)) {
        val beings = table[seat].laid.map { it.copy }.filter { it.card.being?.isRace == areRaces }
        if (beings.size > 1 && !table[seat].has(both)) chooseCard(seat, "You can be only one of them", "Stay it", beings)?.let { lose(seat, beings - it) }
    }
}

/** Whoever has more Big items than they can carry keeps one, and the rest go to those of the lowest Level who can. */
private suspend fun Doing.dropsTooBig(seat: Seat) {
    if (!table[seat].hasTooManyBigItems) return
    if (seat == table.active && fight == null) sellsTooBig(seat)
    if (!table[seat].hasTooManyBigItems) return
    val kept = chooseCard(seat, "You can carry only one Big item", "Keep", table[seat].bigItems.map { it.copy })

    for (copy in table[seat].bigItems.map { it.copy } - setOfNotNull(kept)) {
        val takers = table.others(seat).filter { !table[it].isDead && table[it].canCarry(checkNotNull(copy.card.item)) }
        val to = choosePlayer(seat, "Who gets ${copy.card.called}?", takers.filter { taker -> table[taker].level == takers.minOf { table[it].level } })

        if (to == null) lose(seat, listOf(copy)) else lay(to, take(seat, copy))
    }
}

/** On their own turn, they may first sell some, with whatever else makes up the price of a level. */
private suspend fun Doing.sellsTooBig(seat: Seat) {
    val goods = mutableSetOf<Copy>()
    fun others() = table[seat].cards.filter { it.card.item != null && it !in goods }
    if (!table.canSell(seat) || choose(seat, "You can carry only one Big item", listOf(Option.Word("Keep one"), Option.Word("Sell some"))) == Option.Word("Keep one")) return

    while (others().isNotEmpty()) {
        val isEnough = table.worthOf(seat, goods) >= LEVEL_PRICE
        goods += (if (isEnough) mayChooseCard(seat, "Sell what else?", "Sell", "That's all", others()) else chooseCard(seat, "Sell what?", "Sell", others())) ?: break
    }
    sells(seat, goods)
}

/** What becomes of a fight as soon as its players or its monsters are others than they were. */
private suspend fun Doing.standsOff() {
    val now = fight ?: return
    if (now.chases != null) return if (now.chases.isEmpty()) getsAway() else Unit

    if (now.helper != null && (now.has(Card.GAZEBO) || now.isCompelled && table.isForTheWin(now))) {
        tell(now.helper, "has to stand back")
        changeFight { copy(helper = null, price = null) }
    }
    makesPeace()

    val left = fight ?: return
    if (left.foes.isEmpty()) ends(left.earned, slain = left.earned, treasures = left.left)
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

    lose(thief, listOf(first))
    chooseCard(thief, "And which other?", "Discard", treasures())?.let { lose(thief, listOf(it)) }
    receive(thief, draw(areDoors = false, many = 2))
}

/** What was set out for a sale or a trade that can no longer be is put back. */
private fun Doing.clearsDesks() {
    for (seat in table.around()) {
        val desk = table[seat].desk ?: continue
        // Whoever is asked whether a fight is won has to see it, unless they look for what would change that
        val isOff = table[seat].isDead || desk !is Desk.Browsing && fight?.claim?.run { seat !in okayed } == true || when (desk) {
            is Desk.Selling -> seat != table.active || table.isFighting(seat)
            is Desk.Trading -> table[desk.with].isDead || table.isFighting(seat) || table.isFighting(desk.with)
            Desk.Pointing -> table.isFighting(seat)
            is Desk.Pricing -> fight?.run { isAsking && seat !in prices && seat !in fighters } != true
            is Desk.Browsing -> table[seat].cards.none { it.card == Card.WAND_OF_DOWSING }
        }
        val whose = (desk as? Desk.Trading)?.with ?: (desk as? Desk.Pricing)?.let { fight?.fighter }
        val there = table[seat].cards + whose?.let { whom -> table[whom].laid.map { it.copy } }.orEmpty()

        if (isOff || !there.containsAll(desk.goods)) change(seat) { copy(desk = null) }
    }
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

    tell(now.fighter, "kills ${now.foes.joinToString(" and ") { it.card.title }}", Sound.CHEER)
    ends(table.levelsFor(now), slain = now.earned + now.foes.sumOf { it.many }, treasures = table.treasuresFor(now))
}

/** The fight is over with nobody having to run, for so many levels, [slain] monsters and [treasures]. */
suspend fun Doing.ends(levels: Int, slain: Int, treasures: Int) {
    val over = closes()

    liftsForFight(over)
    raise(over.fighter, levels, canWin = true)
    if (over.helper != null && table[over.helper].isA(Trait.ELF)) raise(over.helper, slain, canWin = true)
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
    for (seat in over.fighters) lose(seat, table[seat].laid.map { it.copy }.filter { (card) -> card == Card.CHANGE_SEX || card == Card.MALIGN_MIRROR })
}

/** Takes the fight off the table. */
private fun Doing.closes(): Fight {
    val over = checkNotNull(fight)

    table = table.copy(fight = null, thrown = null, turn = table.turn.run { if (over.lootsAfter) copy(phase = Phase.AFTER, onlyLoots = true) else this })
    discard(over.cards)

    return over
}

/** The Treasures are turned up for everyone to see, and shared out as was agreed. */
private suspend fun Doing.shares(fighter: Seat, helper: Seat, price: Price, treasures: Int) {
    for (item in price.items) if (item in table[fighter].cards && table[helper].canCarry(checkNotNull(item.card.item))) lay(helper, take(fighter, item))
    if (treasures == 0) return

    val drawn = drawUp(fighter, treasures)
    show(*drawn.toTypedArray())
    beat()

    val theirs = minOf(price.treasures, drawn.size)
    val (first, last) = if (price.picksFirst) helper to fighter else fighter to helper
    val picks = if (price.picksFirst) theirs else drawn.size - theirs

    // Whoever takes them all has nothing to choose
    if (picks < drawn.size) repeat(picks) {
        val picked = chooseCard(first, "Pick a Treasure", "Take", table.shown) ?: return@repeat
        show(*(table.shown - picked).toTypedArray())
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

    var left = cards
    val all = mutableListOf<Copy>()
    while (left.isNotEmpty()) {
        val (hoards, others) = left.partition { it.card == Card.HOARD }
        all += others
        left = draw(areDoors = false, many = hoards.size * 3)
        discard(hoards)
    }

    return all
}

/** Gets rid of a monster by what its card says: the Wannabe Vampire is chased away, the Stoned Golem walked past and the Floating Nose bribed. */
fun Doing.dismisses(me: Seat, number: Int, paying: Copy?) {
    val card = checkNotNull(fight?.foe(number)).card

    if (paying != null) lose(me, listOf(paying))
    vanishes(number, leaves = card == Card.WANNABE_VAMPIRE)
    tell(me, when (card) {
        Card.WANNABE_VAMPIRE -> "chases the Vampire away: booga booga!"
        Card.STONED_GOLEM -> "walks past the Stoned Golem"
        else -> "bribes ${card.called}"
    })
}

// Running away

fun Doing.flees(me: Seat) {
    changeFight { copy(chases = fighters.flatMap { seat -> foes.flatMap { foe -> List(foe.many) { Chase(seat, foe.number) } } }, isAsking = false) }
    fight?.let(::liftsForFight)
    tell(me, "runs away")
}

suspend fun Doing.runs(me: Seat, number: Int, leaving: Copy?) {
    val foe = checkNotNull(fight?.foe(number))
    val chase = checkNotNull(fight?.chases).first { it.seat == me && it.foe == number }
    changeFight { copy(chases = chases.orEmpty() - chase) }

    if (leaving != null) {
        lose(me, listOf(leaving))
        tell(me, "leaves ${leaving.card.called} behind")
        escapes(me, foe)
    } else if (foe.card.cannotBeFled) {
        tell(me, "can't get away from ${foe.card.called}")
        beat()
        isCaught(me, foe)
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
        val wayOut = waysOut(me, flight)
        val answer = ask(mapOf(me to Ask("You didn't get away from ${foe.card.called}", listOf(CAUGHT) + wayOut, laid = wayOut.cards.distinct())), silence = Answer(me, CAUGHT).takeIf { me != table.active }, isLong = true)
        val (copy, word) = answer.option as? Option.OfCard ?: return isCaught(me, foe)

        when (word) {
            FLY -> {
                lose(me, listOf(copy))
                flight++
            }

            AGAIN -> {
                lose(me, listOf(copy))
                changeFight { copy(retried = retried + me) }
                throwDie(me, "tries once more")
                flight = 0
            }

            else -> when (copy.card) {
                Card.LOADED_DIE -> load(me, answer)
                Card.MAGIC_LAMP -> {
                    lose(me, listOf(copy))
                    tell(me, "rubs the Magic Lamp")
                    // It goes with all that is yet to be run from
                    changeFight { copy(chases = chases.orEmpty() + Chase(me, foe.number)) }
                    vanishes(foe.number, leaves = fight?.foes?.sumOf { it.many } == 1)
                    return
                }

                else -> {
                    lose(me, listOf(copy))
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
    if (isGlued(me)) triesToEscape(me, foe) else paysForFleeing(me, foe)
}

/** Whether someone keeps [me] from getting away after all. */
suspend fun Doing.isGlued(me: Seat): Boolean {
    val glue = moment(table.others(me).filter { !table[it].isDead }, "Let ${me.named} get away?") { seat -> table[seat].cards.filter { it.card == Card.FLASK_OF_GLUE }.map { Option.OfCard(it, "Throw the Flask of Glue") } } ?: return false

    lose(glue.by, listOf((glue.option as Option.OfCard).copy))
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

private suspend fun Doing.isCaught(me: Seat, foe: Foe) {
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
        tell(seat, "snags ${Count(1, "Treasure", "Treasures")} on the way out")
        gains(seat, many = 1)
    }
    // The only monster left can vanish from under a roll, and leaves its Treasure then
    if (over.foes.isEmpty()) over.fighters.firstOrNull { !table[it].isDead }?.let { gains(it, over.left) }
}
