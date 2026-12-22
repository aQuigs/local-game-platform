package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Questions
import com.sqftware.gamenight.table.finishes
import kotlin.coroutines.RestrictsSuspension

/** One answer to a question. */
sealed interface Pick {
    /** The card in play of that number. */
    data class It(val number: Int) : Pick

    /** Turning it up, or scoring it, for what that takes. */
    data class Rezzes(val number: Int) : Pick
    data class Scores(val number: Int) : Pick

    /** One of the cards that are laid out for the question. */
    data class Laid(val at: Int) : Pick
    data class InHand(val card: Card) : Pick
    data class Place(val spot: Spot) : Pick

    /** So many, which its button [says]. */
    data class Many(val number: Int, val says: String) : Pick
    data class Word(val word: String) : Pick

    /** Breaking that line of the ice, or all of them where it is null, with the card of number [with], which may be the ice itself. */
    data class Breaks(val with: Int, val line: Int?) : Pick
    data class Uses(val number: Int, val ability: Int) : Pick

    /** What everyone just saw, which goes on by itself. */
    data object Seen : Pick
}

/**
 * What a side is asked. The [cards] are laid out for them alone, to pick from or to see, and what is asked [about] is the card in play of that number, which both know. Nobody is
 * asked where what happened is only to be seen for a moment.
 */
data class Question(val by: Side?, val says: String, val options: List<Pick>, val cards: List<Card> = emptyList(), val about: Int? = null)

/** That [deed] has got as far as [question], having begun [from] a table and heard what was [said] since. */
data class Asked(val question: Question, val deed: Deed, val from: Table, val said: List<Pick>)

fun Table.does(deed: Deed, said: List<Pick> = emptyList()): Table {
    val doing = Doing(this, said)
    val isOver = doing.finishes { happens(deed) }

    return if (isOver || doing.table.end != null) doing.table else doing.table.copy(asked = Asked(checkNotNull(doing.question), deed, this, said))
}

fun Table.answered(with: Pick): Table = checkNotNull(asked).run { from.does(deed, said + with) }

/** The [table] while something happens to it, and all that a card can do. */
@RestrictsSuspension
class Doing(var table: Table, said: List<Pick>) {
    private val questions = Questions<Question, Pick>(said)
    val question: Question? get() = questions.open

    // Asking

    suspend fun ask(by: Side, says: String, options: List<Pick>, cards: List<Card> = emptyList(), about: Thing? = null): Pick = questions.ask { Question(by, says, options, cards, about?.number) }

    /** Lets what happened be seen before anything else does. */
    suspend fun beat() {
        questions.ask { Question(null, "", listOf(Pick.Seen)) }
    }

    suspend fun wants(by: Side, says: String, yes: String, no: String): Boolean = ask(by, says, listOf(yes, no).map(Pick::Word)) == Pick.Word(yes)

    /** One of [among], or null where they may decline and do, or there is none. */
    suspend fun chooseThing(by: Side, says: String, among: List<Thing>, not: String? = null): Thing? {
        if (among.isEmpty() || among.size == 1 && not == null) return among.firstOrNull()
        val answer = ask(by, says, among.map { Pick.It(it.number) } + listOfNotNull(not?.let(Pick::Word)))

        return (answer as? Pick.It)?.let { table[it.number] }
    }

    /** The place among [cards] of the one picked, of which only those that [can] be may. */
    suspend fun chooseCard(by: Side, says: String, cards: List<Card>, not: String? = null, can: (Card) -> Boolean = { true }): Int? {
        val options = cards.indices.filter { can(cards[it]) }.map(Pick::Laid)
        if (options.isEmpty() && not == null) return null

        return (ask(by, says, options + listOfNotNull(not?.let(Pick::Word)), cards) as? Pick.Laid)?.at
    }

    /** Which of the [spots] for [card], where there is more than one. */
    suspend fun chooseSpot(card: Card, spots: List<Spot>): Spot = spots.singleOrNull() ?: (ask(card.side, "Install ${card.name} where?", spots.map(Pick::Place)) as Pick.Place).spot

    suspend fun chooseNumber(by: Side, says: String, among: IntRange, word: (Int) -> String = ::paying): Int = if (among.first == among.last) among.first else (ask(by, says, among.map { Pick.Many(it, word(it)) }) as Pick.Many).number

    /** Nothing happens after this. */
    suspend fun wins(side: Side, how: String) {
        table = table.copy(end = End(side, how))
        beat()
    }

    // Money and marks

    fun gain(side: Side, credits: Int) {
        table = table.with(side) { copy(credits = this.credits + credits) }
    }

    /** As much of it as they have, and how much that was. */
    fun lose(side: Side, credits: Int): Int = minOf(credits, table[side].credits).also { gain(side, -it) }

    /** What is gone soonest goes first: money for this run, then what comes back each turn, then their own. */
    fun pay(side: Side, credits: Int, what: Spending = Spending.Else) {
        check(table.funds(side, what) >= credits) { "$side has no $credits for $what" }
        var left = credits

        table.run?.takeIf { side == Side.RUNNER }?.let { run ->
            val spent = minOf(left, run.credits)
            table = table.copy(run = run.copy(credits = run.credits - spent))
            left -= spent
        }
        for (purse in table.purses(side, what)) {
            val spent = minOf(left, purse.credits)
            table = table.with(purse) { copy(credits = this.credits - spent) }
            left -= spent
        }
        gain(side, -left)
    }

    /** Puts what is on [thing] in its player's pool, and trashes it once that is all. */
    fun take(thing: Thing, credits: Int) {
        val taken = minOf(credits, thing.credits)
        gain(thing.card.side, taken)
        change(thing) { copy(credits = this.credits - taken) }
        if (taken == thing.credits) uninstall(thing)
    }

    fun mark(mark: Mark) {
        table = table.copy(turn = table.turn.copy(marks = table.turn.marks + mark))
    }

    fun click(many: Int) {
        table = table.copy(turn = table.turn.copy(clicks = (table.turn.clicks + many).coerceAtLeast(0)))
    }

    fun change(thing: Thing, change: Thing.() -> Thing) {
        table = table.with(thing, change)
    }

    fun changeRun(change: Run.() -> Run) {
        table = table.copy(run = table.run?.change())
    }

    fun changeEncounter(change: Encounter.() -> Encounter) = changeRun { copy(encounter = encounter?.change()) }
    fun endRun() = changeRun { copy(isOver = true) }

    // Cards in hands and decks

    fun <T> random(what: (kotlin.random.Random) -> T): T {
        val (made, next) = table.random(what)
        table = next

        return made
    }

    fun shuffle(side: Side) {
        val shuffled = random { table[side].deck.shuffled(it) }
        table = table.with(side) { copy(deck = shuffled) }
    }

    /** As many of them as there are. The Corp loses by drawing where there is none left. */
    suspend fun draw(side: Side, cards: Int) {
        val isShort = side == Side.CORP && table.corp.deck.size < cards
        table = table.with(side) { copy(hand = hand + deck.take(cards), deck = deck.drop(cards)) }
        if (isShort) wins(Side.RUNNER, "The Corp has no cards left to draw")
    }

    fun removeFromHand(side: Side, card: Card) {
        table = table.with(side) { copy(hand = hand - card) }
    }

    fun toTrash(card: Card, isUp: Boolean = true) {
        table = table.with(card.side) { copy(trash = trash + Trashed(card, isUp)) }
    }

    /** Finds them a card in their deck, which both see if it [isShown], and shuffles, whether there was any or not. */
    suspend fun search(side: Side, says: String, isShown: Boolean, what: (Card) -> Boolean): Card? {
        val fitting = table[side].deck.filter(what).sortedWith(compareBy({ it.kind }, { it.name }))
        val found = chooseCard(side, says, fitting)?.let { fitting[it] }

        if (found != null) table = table.with(side) { copy(deck = deck - found) }
        shuffle(side)
        if (found != null && isShown) shows(found)

        return found
    }

    /** Both see [card] for a moment. */
    private suspend fun shows(card: Card) {
        questions.ask { Question(null, "", listOf(Pick.Seen), listOf(card)) }
    }

    // Cards in play

    val Thing.now: Thing? get() = table[number]

    /** Puts [card] into play, which does nothing yet, and gives what it is there. */
    private fun place(card: Card, at: Spot, isUp: Boolean): Thing {
        val thing = Thing(table.born, card, at, isUp)
        table = table.copy(things = table.things + thing, born = table.born + 1)

        return thing
    }

    /** Takes what turned active its credits, and any other card there may be but one of. */
    private fun becomesActive(thing: Thing) {
        if (thing.card.isUnique) table.active.filter { it.card == thing.card && it.number != thing.number }.forEach(::uninstall)
        change(thing) { copy(credits = maxOf(does.stock, does.recurring?.many ?: 0)) }
    }

    /** What the Runner pays for [card], lowered [by] so much. */
    fun priceToInstall(card: Card, by: Int = 0): Int = table.priceToInstall(card, by)

    /** Installs [card], which has left wherever it was, and pays for it. */
    suspend fun installs(card: Card, at: Spot, by: Int = 0) {
        val price = priceToInstall(card, by)
        table = table.copy(installing = card)
        while (card.kind == Kind.PROGRAM && !table.isOnDaemon(at) && table.memoryUsed + card.memory > table.memory) {
            uninstall(checkNotNull(chooseThing(Side.RUNNER, "Trash which for memory?", table.rig.filter { it.card.kind == Kind.PROGRAM })))
        }

        table = table.copy(installing = null)
        // Where it was to go may have been trashed to make room
        if (at is Spot.On && table[at.number] == null) return toTrash(card)
        pay(Side.RUNNER, price, Spending.Installs(card))
        val thing = place(card, at, isUp = true)
        becomesActive(thing)
        if (card.kind != Kind.RESOURCE) mark(Mark.INSTALLED)

        card.does.onInstalled?.invoke(this, checkNotNull(thing.now))
        for (other in table.activeOf(Side.RUNNER)) other.does.onInstall?.invoke(this, other, thing.now ?: break)
        wither()
    }

    /** Installs a card of the Corp's face down, after trashing the one it goes [over], if any. */
    suspend fun installs(card: Card, at: Spot, over: Thing?, isFree: Boolean = false): Thing {
        val isFirst = Mark.INSTALLED !in table.turn.marks
        over?.let(::uninstall)
        if (at is Spot.Ice && !isFree) pay(Side.CORP, table.ice(at.server).size)
        val thing = place(card, at, isUp = false)

        if (isFirst) table.activeOf(Side.CORP).forEach { it.does.onInstall?.invoke(this, it, thing) }
        mark(Mark.INSTALLED)

        return thing
    }

    /** Turns it up, for its price unless it [isFree]. */
    suspend fun rez(thing: Thing, isFree: Boolean = false) {
        if (!isFree) {
            pay(Side.CORP, table.priceToRez(thing))
            if (thing.does.forfeits) forfeit(Side.CORP)
        }
        change(thing) { copy(isUp = true) }
        becomesActive(thing)
        beat()
    }

    /** They give up an agenda of theirs, if they have one. */
    suspend fun forfeit(side: Side) {
        val agenda = chooseThing(side, "Forfeit which agenda?", table.scored(side)) ?: return
        table = table.copy(things = table.things - agenda)
    }

    /** Puts it in its owner's trash, with all that is hosted on it. It is face down there if the Runner has not seen it. */
    fun uninstall(thing: Thing, isSeen: Boolean = false) {
        val now = thing.now ?: return
        table.hostedOn(now).forEach { uninstall(it) }
        table = table.copy(things = table.things.filter { it.number != now.number })
        toTrash(now.card, isUp = now.isUp || isSeen)
    }

    /** The Corp trashes [things] of the Runner's, who may save them. */
    suspend fun trash(things: List<Thing>) {
        val doomed = things.toMutableList()
        while (true) {
            val savers = table.savers(Harm.TRASH).filter { doomed.any { it.card.kind == Kind.PROGRAM || it.card.kind == Kind.HARDWARE } }
            if (savers.isEmpty()) break
            val saver = chooseThing(Side.RUNNER, "Save ${doomed.singleOrNull()?.card?.name ?: "them"}?", savers, not = "Let it go") ?: break
            useUp(saver)
            doomed -= checkNotNull(if (doomed.size == 1) doomed.single() else chooseThing(Side.RUNNER, "Save which?", doomed.filter { it.card.kind != Kind.RESOURCE }))
        }
        doomed.forEach { uninstall(it) }
        fitsMemory()
    }

    /** The Runner trashes programs until the rest fit, as when a chip is gone. */
    suspend fun fitsMemory() {
        while (table.memoryUsed > table.memory) uninstall(checkNotNull(chooseThing(Side.RUNNER, "Trash which for memory?", table.rig.filter { it.card.kind == Kind.PROGRAM })))
    }

    /** A piece of ice whose strength Parasite has eaten up is trashed. */
    fun wither() {
        table.things.filter { ice -> ice.isIce && table.hostedOn(ice).any { it.does.eatsHost } && table.strength(ice) <= 0 }.forEach { uninstall(it) }
    }

    fun advance(thing: Thing, by: Int = 1) = change(thing) { copy(advanced = advanced + by) }

    suspend fun score(agenda: Thing) {
        change(agenda) { copy(at = Spot.Scored(Side.CORP), isUp = true, advanced = 0, scoredIn = table.turn.number) }
        mark(Mark.SCORED)
        if (table.points(Side.CORP) >= Table.WINS_AT) wins(Side.CORP, "The Corp has ${table.points(Side.CORP)} points")
        tellsOf(agenda.number)
        table[agenda.number]?.let { it.does.onScored?.invoke(this, it) }
        agendaWon()
    }

    /** Lets both see that the agenda of this [number] was scored or stolen. */
    private suspend fun tellsOf(number: Int) {
        table = table.copy(won = number)
        beat()
        table = table.copy(won = null)
    }

    private suspend fun agendaWon() = table.activeOf(Side.CORP).forEach { it.does.onAgenda?.invoke(this) }

    /** Takes [card], which has left wherever it was. */
    suspend fun steal(card: Card) {
        val agenda = place(card, Spot.Scored(Side.RUNNER), isUp = true)
        if (table.points(Side.RUNNER) >= Table.WINS_AT) wins(Side.RUNNER, "The Runner has ${table.points(Side.RUNNER)} points")
        tellsOf(agenda.number)
        agendaWon()
    }

    // What comes to the Runner

    /** All of it at once, less what the Runner prevents, as they cannot with brain damage. */
    suspend fun hurts(net: Int = 0, meat: Int = 0, brain: Int = 0, tags: Int = 0) {
        val tagsLeft = prevented(Harm.TAG, tags)
        val netLeft = if (net > 0 && Mark.NET_HURT !in table.turn.marks) prevented(Harm.NET, net) else net
        val meatLeft = prevented(Harm.MEAT, meat)
        if (net > 0) mark(Mark.NET_HURT)

        table = table.copy(tags = table.tags + tagsLeft)
        val damage = netLeft + meatLeft + brain
        val lost = random { table.runner.hand.shuffled(it) }.take(damage)
        lost.forEach { card ->
            removeFromHand(Side.RUNNER, card)
            toTrash(card)
        }
        table = table.copy(brain = table.brain + brain)
        if (damage > lost.size) wins(Side.CORP, "The Runner is flatlined")
        if (damage > 0) beat()
    }

    /** What is left of so [many] once the Runner has used what they would. */
    private suspend fun prevented(harm: Harm, many: Int): Int {
        var left = many
        while (left > 0) {
            val savers = table.savers(harm)
            if (savers.isEmpty()) break
            val saver = chooseThing(Side.RUNNER, harm.comes(left), savers, not = "Take it") ?: break
            left = (left - checkNotNull(saver.does.prevents).many).coerceAtLeast(0)
            useUp(saver)
            // It keeps off only the first of a turn
            if (harm == Harm.NET) break
        }

        return left
    }

    private fun useUp(saver: Thing) = saver.does.prevents?.price?.let { pay(Side.RUNNER, it) } ?: uninstall(saver)

    /** Both pay in the open, the Corp first, and whether the Corp comes to more. */
    suspend fun trace(base: Int): Boolean {
        val by = chooseNumber(Side.CORP, "Trace $base: add how much?", 0..table.funds(Side.CORP, Spending.Trace))
        pay(Side.CORP, by, Spending.Trace)
        val link = table.link
        table = table.copy(trace = base + by)
        val against = chooseNumber(Side.RUNNER, "Add how much link?", 0..table.funds(Side.RUNNER, Spending.Trace))
        table = table.copy(trace = null)
        pay(Side.RUNNER, against, Spending.Trace)

        return base + by > link + against
    }

    /** The Runner turns a face-down card up for both to see, unless the Corp keeps them from it. */
    suspend fun expose() {
        val thing = chooseThing(Side.RUNNER, "Expose which card?", table.faceDown.filter { it.isInstalled }) ?: return
        if (hides(thing)) return

        table = table.copy(exposed = thing.number)
        ask(Side.RUNNER, "This is ${thing.card.name}", listOf(Pick.Word("Go on")), listOf(thing.card))
        table = table.copy(exposed = null)
    }

    /** Whether the Corp keeps [thing] from being exposed. It is asked as long as a card that does so could lie face down somewhere, for the Runner to learn nothing from its not being asked. */
    private suspend fun hides(thing: Thing): Boolean {
        while (true) {
            val up = table.activeOf(Side.CORP).filter { it.does.hidesFor != null }
            val couldBe = table.corpMayHave { it.does.hidesFor != null } && table.faceDown.any { it.at is Spot.Root }
            if (up.isEmpty() && !couldBe) return false

            val options = up.flatMap { it.waysToHide } + table.faceDown.filter { it.does.hidesFor != null && table.canRez(it) }.map { Pick.Rezzes(it.number) }
            when (val answer = ask(Side.CORP, "The Runner exposes this", options + Pick.Word("Let them"), about = thing)) {
                is Pick.Rezzes -> rez(checkNotNull(table[answer.number]))

                is Pick.Uses -> {
                    val hider = checkNotNull(table[answer.number])
                    if (answer.ability == 0) pay(Side.CORP, checkNotNull(hider.does.hidesFor)) else uninstall(hider)
                    return true
                }

                else -> return false
            }
        }
    }

    /** For its price, or by trashing it. */
    private val Thing.waysToHide: List<Pick> get() = listOf(0, 1).filter { it == 1 || table.corp.credits >= checkNotNull(does.hidesFor) }.map { Pick.Uses(number, it) }
}

private fun paying(credits: Int): String = if (credits == 0) "Pay nothing" else "Pay $credits¢"

private fun Harm.comes(many: Int): String = when (this) {
    Harm.NET -> "$many net damage"
    Harm.MEAT -> "$many meat damage"
    Harm.TAG -> if (many == 1) "1 tag" else "$many tags"
    Harm.TRASH -> error("What is trashed has a name")
}

/** The Runner's cards that keep [harm] away, for which there is the money. */
private fun Table.savers(harm: Harm): List<Thing> = activeOf(Side.RUNNER).filter { saver -> saver.does.prevents?.let { it.harm == harm && funds(Side.RUNNER, Spending.Else) >= (it.price ?: 0) } == true }

fun Table.isOnDaemon(spot: Spot): Boolean = spot is Spot.On && this[spot.number]?.does?.hosts != null

fun Table.priceToInstall(card: Card, by: Int = 0): Int = maxOf((card.cost ?: 0) - by + active.sumOf { it.does.changesInstallCost?.invoke(this, card) ?: 0 }, 0)

/** Whether the Corp can turn it up now for its price. An agenda never is. */
fun Table.canRez(thing: Thing): Boolean = !thing.isUp && thing.card.kind != Kind.AGENDA && corp.credits >= priceToRez(thing) && (!thing.does.forfeits || scored(Side.CORP).isNotEmpty())
