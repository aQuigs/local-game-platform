package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Questions
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.finishes
import com.sqftware.gamenight.table.named
import kotlin.coroutines.RestrictsSuspension
import kotlin.random.Random

/** How many escalators in a row win by the house rule for it. */
private const val IN_A_ROW = 3

/** The table once all that [act] sets off is over, or as far as the first question that none of the [answers] is to. */
internal fun EelsState.does(act: Answer, answers: List<Answer?> = emptyList()): EelsState {
    val doing = Doing(begun(), answers)
    val isDone = doing.finishes { begins(act) }

    return if (isDone) doing.table else doing.table.copy(asked = Asked(checkNotNull(doing.question), act, this, answers))
}

/** With the cards that have been used under their packs, which an act draws from no more than once. */
private fun EelsState.begun(): EelsState = copy(packs = packs.mapValues { (pack, cards) -> used.filter { it.card.pack == pack }.asReversed() + cards }, used = emptyList(), acts = acts + 1)

/** Once a seat has given its [answer], or what there was to see has been seen. */
internal fun EelsState.after(answer: Answer?): EelsState = checkNotNull(asked).run { from.does(act, answers + answer) }

/** The [table] while something happens on it, and what everything that happens is made of. */
@RestrictsSuspension
internal class Doing(var table: EelsState, answers: List<Answer?>) {
    private val questions = Questions<Question, Answer?>(answers)
    val question: Question? get() = questions.open

    // Asking

    /** Lets what happened be seen before anything else does. */
    suspend fun beat() {
        questions.ask { Question() }
        table = table.copy(gone = null)
    }

    /** What [seat] answers, even where there is only one thing to say. Nobody waits long for anyone out of their turn. */
    suspend fun ask(seat: Seat, says: String, acts: List<Act>, isLong: Boolean = false): Act =
        answer(Question(mapOf(seat to Ask(says, acts)), hurries = seat != table.active, isLong = isLong, alone = seat)).act

    /** What the first of those asked answers. */
    suspend fun askAny(asks: Map<Seat, Ask>): Answer = answer(Question(asks, hurries = true))

    private suspend fun answer(question: Question): Answer = checkNotNull(questions.ask { question })

    /**
     * Gives each of [seats] a moment in which to say to wait, and then to play one of its [cards] if it likes. All have it, whatever they hold, or who can do something
     * would tell. What comes back is what the first to play one did, or null where nobody does.
     */
    suspend fun moment(seats: List<Seat>, says: String, cards: (Seat) -> List<Act>): Answer? {
        var left = seats

        while (left.isNotEmpty()) {
            val said = questions.ask { Question(left.associateWith { Ask(says, listOf(WAIT) + cards(it)) }, waitsFor = emptySet()) } ?: return null
            val act = if (said.act == WAIT) ask(said.by, says, listOf(OKAY) + cards(said.by), isLong = true) else said.act
            if (act != OKAY) return Answer(said.by, act)
            left = left - said.by
        }

        return null
    }

    /** One of [acts], for which nobody is asked where there is only one, or null where there is none. */
    suspend fun choose(seat: Seat, says: String, acts: List<Act>, isLong: Boolean = false): Act? = if (acts.size < 2) acts.firstOrNull() else ask(seat, says, acts, isLong)

    suspend fun chooseRide(seat: Seat, says: String, rides: List<Ride>): Ride? = (choose(seat, says, rides.map(Act::Picks)) as? Act.Picks)?.ride

    // What is said and seen

    fun tell(seat: Seat?, text: String, sound: Sound? = null) {
        table = table.copy(told = Notice(text, seat, sound))
    }

    fun change(seat: Seat, change: Player.() -> Player) {
        table = table.with(seat, change)
    }

    fun changeTurn(change: Turn.() -> Turn) {
        table = table.copy(turn = table.turn.change())
    }

    fun <T> random(what: (Random) -> T): T {
        val random = Random(table.seed)

        return what(random).also { table = table.copy(seed = random.nextLong()) }
    }

    // Cards

    /** Holds [copy] up for everyone to read, in place of the card before it. */
    suspend fun reads(copy: Copy) {
        table = table.copy(used = table.used + listOfNotNull(table.shown), shown = copy, isRead = true, sponge = null)
        beat()
        table = table.copy(isRead = false)
    }

    /** Lays the card that was just read before [by], for as long as it is in force. */
    fun stays(by: Seat, ride: Ride? = null) {
        table = table.copy(shown = null, inForce = table.inForce + InForce(checkNotNull(table.shown), by, table.active, ride))
    }

    /** Takes what is no longer in force off the table. */
    fun lapses(gone: (InForce) -> Boolean) {
        val (past, left) = table.inForce.partition(gone)
        table = table.copy(inForce = left, used = table.used + past.map { it.copy })
    }

    /** Has [seat] draw a card for where they are, which is one from each pack for Mr. Krabs. */
    suspend fun drawsOne(seat: Seat, pack: Pack) {
        val packs = if (table[seat].drawsEach) Pack.entries else listOf(pack)
        change(seat) { copy(drawsEach = false) }
        for (each in packs) draws(seat, each)
    }

    suspend fun draws(seat: Seat, pack: Pack) {
        if (table[seat].isOut) return
        val cards = table.packs.getValue(pack)
        val copy = cards.lastOrNull() ?: return
        table = table.copy(packs = table.packs + (pack to cards.dropLast(1)))

        if (copy.card.isInstant) {
            tell(seat, "draws a card to play at once")
            reads(copy)
            happens(copy, seat, on = null)
        } else {
            change(seat) { copy(hand = hand + copy) }
            while (table[seat].hand.size > EelsState.HAND) {
                val gone = (ask(seat, "Discard a card: ${EelsState.HAND} is the most you may hold", table[seat].hand.map(Act::Discards)) as Act.Discards).copy
                change(seat) { copy(hand = hand - gone) }
                table = table.copy(used = table.used + gone)
            }
        }
    }

    suspend fun plays(by: Seat, copy: Copy, on: Seat?) {
        change(by) { copy(hand = hand - copy) }
        if (by == table.active) changeTurn { copy(hasPlayed = true) }
        tell(by, if (on == null || on == by) "plays a card" else "plays a card on ${on.named}")
        reads(copy)

        val struck = happens(copy, by, on)
        for (seat in struck - by) breaksHeart(seat)
        if (on != null && on != by && copy.card.pack == Pack.EELS) plots(by, on)
    }

    /** Has [seat] use up their character. */
    suspend fun uses(seat: Seat) {
        change(seat) { copy(hasUsed = true) }
        tell(seat, "uses ${checkNotNull(table[seat].sailor).title}")
        beat()
    }

    /**
     * Those of [seats] to whom what [by] did happens, once all whom it [harms] have let it, blocked it or sent it on to another. Each is asked, whatever they have to
     * answer with, or who is would tell it.
     */
    suspend fun faces(by: Seat, seats: List<Seat>, harms: (Seat) -> Boolean = { true }): List<Seat> {
        val asked = mutableListOf<Seat>()
        val struck = mutableListOf<Seat>()
        fun reaches(seat: Seat) { if (seat != by && harms(seat)) asked += seat else struck += seat }

        seats.forEach(::reaches)

        while (asked.isNotEmpty()) {
            val (seat, act) = askAny(asked.associateWith { Ask("${by.named} played this on you", listOf(OKAY) + table.answersOf(it, by)) })
            asked -= seat

            when (act) {
                is Act.Plays -> {
                    change(seat) { copy(hand = hand - act.copy) }
                    tell(seat, "blocks it")
                    reads(act.copy)
                }

                is Act.Uses -> checkNotNull(act.on).let { on ->
                    uses(seat)
                    tell(seat, "sends it on to ${on.named}")
                    beat()
                    if (on !in asked + struck) reaches(on)
                }

                else -> struck += seat
            }
        }

        return table.playing(by).filter { it in struck }
    }

    // Moving

    /** Whether riding the nearest leaves [seat] farther behind than they are. */
    fun falls(seat: Seat, isEel: Boolean?): Boolean = table.nearest(table[seat].space, isEel)?.let { falls(seat, it) } == true

    fun falls(seat: Seat, laid: Laid): Boolean = laid.exit == null || laid.exit < table[seat].space

    /** Puts the pawn of [seat] on [space], or has it go there [space by space][walks], which wins at FINISH. */
    suspend fun goes(seat: Seat, space: Int, walks: Boolean = false) {
        val from = table[seat].space
        val between = between(from, space).let { if (from < space) it else it.reversed() }.toList()
        change(seat) { copy(space = space) }
        table = table.copy(gone = Gone(seat, if (walks) between else emptyList()))
        if (space == FINISH) wins(seat, "gets to FINISH!")
        beat()
    }

    /** Nothing happens after that, so it waits for an answer that never comes. */
    private suspend fun wins(seat: Seat, how: String) {
        tell(seat, how)
        table = table.copy(winner = seat)
        questions.ask { Question() }
    }

    /** What comes of [seat] having landed where they are: a ride, and then a card for where that ends. */
    suspend fun lands(seat: Seat) {
        table.enteredAt(table[seat].space)?.let { rides(seat, it) }
        rests(seat)
    }

    /** Has [seat] draw for what is printed where they have come to rest. */
    suspend fun rests(seat: Seat) {
        if (table.hasCards) packAt(table[seat].space)?.let { drawsOne(seat, it) }
    }

    /** Sends [seat] to the nearest eel or escalator, or to so many in a row, and has them ride each, and then draw for where that leaves them. */
    suspend fun rides(seat: Seat, isEel: Boolean, times: Int = 1) {
        if (ridesOn(seat, isEel, times)) rests(seat)
    }

    /** Sends [seat] to [laid] and has them ride it, and then draw for where that leaves them. */
    suspend fun isSentTo(seat: Seat, laid: Laid) {
        if (boards(seat, laid)) rests(seat)
    }

    /** Whether that took them anywhere, before they draw. */
    suspend fun ridesOn(seat: Seat, isEel: Boolean, times: Int): Boolean {
        val ridden = mutableSetOf<Ride>()
        var hasGone = false

        while (ridden.size < times && !table[seat].isOut) {
            val laid = table.nearest(table[seat].space, isEel, ridden) ?: break
            ridden += laid.ride
            hasGone = boards(seat, laid) || hasGone
        }

        return hasGone
    }

    /** Puts [seat] on [laid] and has them ride it, and says whether that took them anywhere. Nobody is sent to an escalator that is out of service. */
    private suspend fun boards(seat: Seat, laid: Laid): Boolean {
        val isThere = table[seat].space == laid.entry
        if (!laid.ride.isEel && !table.runs(laid)) {
            tell(null, "The Escalators are out of service")
            beat()
            return false
        }

        if (!isThere) goes(seat, laid.entry)
        rides(seat, laid)
        return !isThere || table.runs(laid)
    }

    /** Has [seat] ride [laid], which they are on. */
    private suspend fun rides(seat: Seat, laid: Laid) {
        if (!table.runs(laid)) {
            tell(seat, if (laid.ride.isEel) "lands on a sleeping Eel" else "lands on an Escalator that is out of service")
            return beat()
        }

        val exit = laid.exit ?: return isKnockedOut(seat)
        tell(seat, if (laid.ride.isEel) "slides down to $exit" else "rides up to $exit")
        if (laid.ride.isEel) change(seat) { copy(climbs = 0) } else change(seat) { copy(climbs = climbs + 1, hasClimbed = true) }
        if (table.rules[EelsAndEscalators.threes] && table[seat].climbs == IN_A_ROW) {
            change(seat) { copy(space = exit) }
            wins(seat, "rides three in a row. Es-Ca-La-Tors!")
        }
        goes(seat, exit)

        if (laid.ride.isEel) ridesBackUp(seat)
    }

    private suspend fun isKnockedOut(seat: Seat) {
        change(seat) { Player(hand = hand, sailor = sailor, hasUsed = true, isOut = true) }
        tell(seat, "is out!", Sound.BUST)
        beat()

        // Only without cards is there no way back
        if (!table.hasCards) table.playing().singleOrNull()?.let { wins(it, "is the last one left") }
    }

    /** Sends all of [seats] back to START at once. */
    suspend fun goBack(seats: List<Seat>) {
        for (seat in seats) change(seat) { copy(space = START, climbs = 0) }
        beat()
    }

    /** Back in the game, at START and with another character. */
    fun returns(seat: Seat) {
        val (next, left) = table.sailors.first() to table.sailors.drop(1)
        table = table.copy(sailors = left + listOfNotNull(table[seat].sailor))
        change(seat) { Player(hand = hand, sailor = next) }
    }

    // Eels and escalators

    fun put(laid: Laid) {
        table = table.copy(laid = (table.laid.filter { it.ride != laid.ride } + laid).sortedBy { it.ride })
    }

    /** Has [seat] move one of [rides] to a square [where] it may be, and turn it as they like, unless they [may] leave them all. */
    suspend fun lays(seat: Seat, says: String, rides: List<Ride>, may: Act? = null, where: (Int) -> Boolean = { true }): Ride? {
        while (true) {
            val movable = rides.filter { ride -> table.squaresFor(ride).any(where) }
            val ride = (choose(seat, says, listOfNotNull(may) + movable.map(Act::Picks)) as? Act.Picks)?.ride ?: return null
            val before = table.laid
            // As it lies now comes first, or going back where they may leave it, since that is what their silence comes to
            val squares = table.squaresFor(ride).filter(where).sortedByDescending { square -> before.any { it.ride == ride && it.entry == square } }.map { Act.Lays(ride, it) }
            val acts = if (may != null) listOf(BACK) + squares else squares + listOf(BACK).filter { movable.size > 1 }
            if (laysAt(seat, ride, acts, mayMove = squares.size > 1)) return ride
            table = table.copy(laid = before)
        }
    }

    /** Has [seat] lay [ride] by one of these [acts] and turn it, as often as they like until it is right. False where they would rather go back. */
    private suspend fun laysAt(seat: Seat, ride: Ride, acts: List<Act>, mayMove: Boolean): Boolean {
        do {
            val act = choose(seat, "Where does its ${ride.entrance} go?", acts, isLong = true) as? Act.Lays ?: return false
            put(table.laid.firstOrNull { it.ride == ride }?.at(act.square) ?: Laid.of(ride, act.square))
        } while (!turns(seat, ride, mayMove))

        return true
    }

    /** Has [seat] turn [ride] to where else it can lead, from where it is entered now. False where they would rather move it again. */
    suspend fun turns(seat: Seat, ride: Ride, mayMove: Boolean = false): Boolean {
        while (true) {
            val laid = table.laid.first { it.ride == ride }
            val exits = ride.exits(laid.entry).filter { it != laid.exit }.map { Act.Lays(ride, it) }
            val moving = listOf(BACK).filter { mayMove }

            when (val act = choose(seat, if (exits.isEmpty()) "Is that right?" else if (ride.isEel) "Where does its tail go?" else "Where does its top go?", listOf(DONE) + moving + exits, isLong = true)) {
                is Act.Lays -> put(Laid(ride, laid.entry, act.square))
                BACK -> return false
                else -> return true
            }
        }
    }

    fun remove(ride: Ride) {
        table = table.copy(laid = table.laid.filter { it.ride != ride })
    }
}
