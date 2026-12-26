package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Questions
import com.sqftware.gamenight.table.finishes
import kotlin.coroutines.RestrictsSuspension
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** One answer to a question. */
@Serializable
sealed interface Pick {
    /** The card in play of that number. */
    @Serializable
    data class It(val number: Int) : Pick

    /** Turning it up, or scoring it, for what that takes, or what it can do. A player may do all three in their own turn unasked. */
    @Serializable
    data class Rezzes(val number: Int) : Pick, Action
    @Serializable
    data class Scores(val number: Int) : Pick, Action
    @Serializable
    data class Uses(val number: Int, val ability: Int) : Pick, Action

    /** One of the cards that are laid out for the question. */
    @Serializable
    data class Laid(val at: Int) : Pick
    @Serializable
    data class InHand(val card: Card) : Pick
    @Serializable
    data class Place(val spot: Spot) : Pick

    /** So many, which its button [says]. */
    @Serializable
    data class Many(val number: Int, val says: String) : Pick
    @Serializable
    data class Word(val word: String) : Pick

    /** Breaking that line of the ice, or all of them where it is null, with the card of number [with], which may be the ice itself. */
    @Serializable
    data class Breaks(val with: Int, val line: Int?) : Pick

    /** What everyone just saw, which goes on by itself. */
    @Serializable
    data object Seen : Pick
}

/**
 * What a side is asked. The [cards] are laid out for them alone, to pick from or to see, and what is asked [about] is the card in play of that number, which both know. Nobody is
 * asked where what happened is only to be seen for a moment.
 */
@Serializable
data class Question(val by: Side?, val says: String, val options: List<Pick>, val cards: List<Card> = emptyList(), val about: Int? = null)

/** That [deed] has got as far as [question], having begun [from] a table and heard what was [said] since. */
@Serializable
data class Asked(val question: Question, val deed: Deed, val from: Table, val said: List<Pick>)

fun Table.does(deed: Deed, said: List<Pick> = emptyList()): Table {
    val doing = Doing(this, said)
    val isOver = doing.finishes { happens(deed) }

    return if (isOver || doing.table.end != null) doing.table else doing.table.copy(asked = Asked(checkNotNull(doing.question), deed, this, said))
}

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

    fun <T> random(what: (Random) -> T): T = Random(table.seed).let { random -> what(random).also { table = table.copy(seed = random.nextLong()) } }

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

    fun removeFromHand(card: Card) {
        table = table.with(card.side) { copy(hand = hand - card) }
    }

    fun toHand(card: Card) {
        table = table.with(card.side) { copy(hand = hand + card) }
    }

    /** Takes them a card that they pick out of their trash, if any of [what] is there. */
    suspend fun takesBack(side: Side, says: String, not: String? = null, what: (Card) -> Boolean = { true }): Card? {
        val trash = table[side].trash.map { it.card }
        if (trash.none(what)) return null
        val at = chooseCard(side, says, trash, not, what) ?: return null
        table = table.with(side) { copy(trash = this.trash.filterIndexed { index, _ -> index != at }) }

        return trash[at].also(::toHand)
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

    /** Installs [card], which has left wherever it was, and pays for it, lowered [by] so much. */
    suspend fun installs(card: Card, at: Spot, by: Int = 0) {
        val price = table.priceToInstall(card, by)
        table = table.copy(installing = card)
        if (!table.isOnDaemon(at)) fitsMemory(card.memory)
        table = table.copy(installing = null)
        // Where it was to go may have been trashed to make room
        if (at is Spot.On && table[at.number] == null) return toTrash(card)
        pay(Side.RUNNER, price, Spending.Installs(card))
        val thing = place(card, at, isUp = true)
        becomesActive(thing)
        if (card.kind != Kind.RESOURCE) mark(Mark.INSTALLED)

        card.does.onInstalled?.invoke(this, checkNotNull(thing.now))
        for (other in table.activeOf(Side.RUNNER)) other.does.onInstall?.invoke(this, thing.now ?: break)
        wither()
    }

    /** Before [side] installs a card, it trashes as many more as it likes of [those] in its way, or has to if it [canStop] only then. */
    suspend fun trashesMore(side: Side, says: String, canStop: Table.() -> Boolean = { true }, those: Table.() -> List<Thing>) {
        while (true) uninstall(chooseThing(side, says, table.those(), not = "No".takeIf { table.canStop() }) ?: return)
    }

    /** Installs a card of the Corp's face down, after trashing the one it goes [over], if any, and whatever else there it likes. */
    suspend fun installs(card: Card, at: Spot, over: Thing?, isFree: Boolean = false): Thing {
        over?.let(::uninstall)
        if (at is Spot.Root || over != null) {
            trashesMore(Side.CORP, "Trash ${if (over == null) "a card" else "another"} there first?", canStop = { at !is Spot.Ice || corp.credits >= ice(at.server).size }) { things.filter { it.at == at } }
        }
        if (at is Spot.Ice && !isFree) pay(Side.CORP, table.ice(at.server).size)
        val thing = place(card, at, isUp = false)

        table.activeOf(Side.CORP).forEach { it.does.onInstall?.invoke(this, thing) }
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

    /** Puts it in its owner's trash, with all that is hosted on it, and ice that it alone kept strong. It is face down there if the Runner has not seen it. */
    fun uninstall(thing: Thing, isSeen: Boolean = false) {
        val now = thing.now ?: return
        table = table.copy(things = table.things.filter { it.number != now.number })
        table.hostedOn(now).forEach { uninstall(it) }
        toTrash(now.card, isUp = now.isUp || isSeen)
        wither()
    }

    /** What a card says trashes these [things] of the Runner's, who may save any but a resource. */
    suspend fun trash(things: List<Thing>) {
        val doomed = things.toMutableList()
        while (true) {
            val saved = doomed.filter { it.card.kind != Kind.RESOURCE }
            val savers = if (saved.isEmpty()) emptyList() else table.savers(Harm.TRASH)
            val saver = chooseThing(Side.RUNNER, "Save ${doomed.singleOrNull()?.card?.name ?: "them"}?", savers, not = "Let it go") ?: break
            useUp(saver)
            doomed -= checkNotNull(chooseThing(Side.RUNNER, "Save which?", saved))
        }
        doomed.forEach { uninstall(it) }
        fitsMemory()
    }

    /** The Runner trashes programs until the rest fit with so much [more], as when a chip is gone. They may decline to begin, by saying [not] where there is that, and whether they did not. */
    suspend fun fitsMemory(more: Int = 0, not: String? = null): Boolean {
        var decline = not
        while (table.memoryUsed + more > table.memory) {
            uninstall(chooseThing(Side.RUNNER, "Trash which for memory?", table.programs.filterNot { table.isOnDaemon(it.at) }, decline) ?: return false)
            decline = null
        }
        // Once some had to go, more may
        if (decline != not) trashesMore(Side.RUNNER, "Trash another first?") { programs }

        return true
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
        val netLeft = prevented(Harm.NET, net)
        val meatLeft = prevented(Harm.MEAT, meat)
        if (net > 0) mark(Mark.NET_HURT)

        table = table.copy(tags = table.tags + tagsLeft)
        val damage = netLeft + meatLeft + brain
        val lost = random { table.runner.hand.shuffled(it) }.take(damage)
        lost.forEach { card ->
            removeFromHand(card)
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
            val saver = chooseThing(Side.RUNNER, harm.comes(left), table.savers(harm), not = "Take it") ?: break
            left = (left - checkNotNull(saver.does.prevents).many).coerceAtLeast(0)
            if (harm == Harm.NET) mark(Mark.NET_HURT)
            useUp(saver)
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

    private var isKept = false

    /** The Runner turns a face-down card up for both to see, unless the Corp [keeps] them from it. */
    suspend fun expose() {
        val thing = chooseThing(Side.RUNNER, "Expose which card?", table.faceDown) ?: return
        isKept = false
        corpActs(Moment.EXPOSE, thing) { isKept }
        if (isKept || thing.now?.isUp != false) return

        table = table.copy(exposed = thing.number)
        ask(Side.RUNNER, "This is ${thing.card.name}", listOf(Pick.Word("Go on")), listOf(thing.card))
        table = table.copy(exposed = null)
    }

    /** What is being exposed stays as it is. */
    fun keeps() {
        isKept = true
    }
}

private fun paying(credits: Int): String = if (credits == 0) "Pay nothing" else "Pay $credits¢"

private fun Harm.comes(many: Int): String = when (this) {
    Harm.NET -> "$many net damage"
    Harm.MEAT -> "$many meat damage"
    Harm.TAG -> counted(many, "tag")
    Harm.TRASH -> error("What is trashed has a name")
}

/** The Runner's cards that keep [harm] away, for which there is the money. */
private fun Table.savers(harm: Harm): List<Thing> = activeOf(Side.RUNNER).filter { saver ->
    saver.does.prevents?.let { it.harm == harm && funds(Side.RUNNER, Spending.Else) >= (it.price ?: 0) && !(it.isFirst && Mark.NET_HURT in turn.marks) } == true
}

/** What the Runner pays for [card], lowered [by] so much. */
fun Table.priceToInstall(card: Card, by: Int = 0): Int = maxOf((card.cost ?: 0) - by + active.sumOf { it.does.changesInstallCost?.invoke(this, card) ?: 0 }, 0)

/** Whether the Corp can turn it up now for its price. An agenda never is. */
fun Table.canRez(thing: Thing): Boolean = !thing.isUp && thing.card.kind != Kind.AGENDA && corp.credits >= priceToRez(thing) && (!thing.does.forfeits || scored(Side.CORP).isNotEmpty())
