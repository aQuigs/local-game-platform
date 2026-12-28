package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Questions
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.finishes
import kotlin.coroutines.RestrictsSuspension
import kotlin.random.Random

/** The table once [deed] is over, or as it is when that comes to something that none of the [answers] says. */
fun Table.does(deed: Deed, answers: List<Answer?> = emptyList()): Table {
    val doing = Doing(this, answers)
    val isDone = doing.finishes { happens(deed) }

    return if (isDone) doing.table else doing.table.copy(asked = Asked(checkNotNull(doing.question), deed, this, answers))
}

/** Once a seat has given its [answer], or everyone has seen what there was to see. */
fun Table.after(answer: Answer?): Table = checkNotNull(asked).run { from.does(deed, answers + answer) }

/** The [table] while something happens to it, and what everything that happens is made of. */
@RestrictsSuspension
class Doing(var table: Table, answers: List<Answer?>) {
    private val questions = Questions<Question, Answer?>(answers)
    private val stakes = table.stakes
    val question: Question? get() = questions.open

    val fight: Fight? get() = table.fight

    // Asking

    /** Lets what happened be seen before anything else does, unless one of those asked answers first. */
    suspend fun beat(asks: Map<Seat, Ask> = emptyMap()): Answer? = questions.ask { Question(asks) }

    /**
     * Lets what happened be seen for a moment in which any of these [seats] may say to wait, and then play one of its [options]. Each may, whatever it has, or who
     * can stop it would tell who holds what. Null where nobody did anything.
     */
    suspend fun moment(seats: List<Seat>, says: String, options: (Seat) -> List<Option>): Answer? {
        var left = seats

        while (true) {
            val said = beat(left.associateWith { Ask(says, listOf(WAIT) + options(it)) }) ?: return null
            if (said.option != WAIT) return said
            hears(said.by, says, options(said.by))?.let { return it }
            left = left - said.by
        }
    }

    /** What [seat], who said to wait, then plays of these [options], if anything. */
    suspend fun hears(seat: Seat, says: String, options: List<Option>): Answer? =
        ask(mapOf(seat to Ask(says, listOf(OKAY) + options)), silence = Answer(seat, OKAY), isLong = true).takeIf { it.option != OKAY }

    /** What the first of the seats [waited for][waitsFor], or of the others with something to say, answers. */
    suspend fun ask(asks: Map<Seat, Ask>, waitsFor: Set<Seat> = asks.keys, silence: Answer? = null, isLong: Boolean = false): Answer =
        checkNotNull(questions.ask { Question(asks, waitsFor, silence, isLong) })

    /** One of [options], for which nobody is asked where there is only one, or null where there is none. Out of their turn, whoever takes too long is given the first. */
    suspend fun choose(seat: Seat, says: String, options: List<Option>, laid: List<Copy> = options.cards): Option? =
        if (options.size < 2) options.firstOrNull() else ask(mapOf(seat to Ask(says, options, laid)), silence = options.first().takeIf { seat != table.active }?.let { Answer(seat, it) }, isLong = true).option

    /** One of these [copies], the only one there is without asking. */
    suspend fun chooseCard(seat: Seat, says: String, word: String, copies: List<Copy>): Copy? = (choose(seat, says, copies.map { Option.OfCard(it, word) }) as? Option.OfCard)?.copy

    /** One of them, or null where they would rather [not]. */
    suspend fun mayChooseCard(seat: Seat, says: String, word: String, not: String, copies: List<Copy>): Copy? =
        if (copies.isEmpty()) null else (choose(seat, says, listOf(Option.Word(not)) + copies.map { Option.OfCard(it, word) }) as? Option.OfCard)?.copy

    suspend fun choosePlayer(seat: Seat, says: String, of: List<Seat>): Seat? = (choose(seat, says, of.map(Option::OfPlayer)) as? Option.OfPlayer)?.seat

    // What is said and seen

    fun tell(seat: Seat?, text: String, sound: Sound? = null) {
        table = table.copy(told = Told(text, seat, sound))
    }

    fun show(vararg copies: Copy) {
        table = table.copy(shown = copies.toList())
    }

    // Cards

    fun change(seat: Seat, change: Player.() -> Player) {
        table = table.with(seat, change)
    }

    fun changeFight(change: Fight.() -> Fight) {
        table = table.copy(fight = table.fight?.change())
    }

    /** Ends what others offered or agreed to for a fight that is another than it was. */
    fun lapses() {
        if (table.stakes != stakes) changeFight { copy(claim = null, prices = emptyMap()) }
    }

    fun <T> random(what: (Random) -> T): T {
        val random = Random(table.seed)

        return what(random).also { table = table.copy(seed = random.nextLong()) }
    }

    fun changeStock(areDoors: Boolean, change: Stock.() -> Stock) {
        table = if (areDoors) table.copy(doors = table.doors.change()) else table.copy(treasures = table.treasures.change())
    }

    /** Puts them on the discards of their own decks. */
    fun discard(copies: List<Copy>) {
        for ((areDoors, those) in copies.groupBy { it.card.isDoor }) changeStock(areDoors) { copy(discard = discard + those) }
    }

    /** Takes a card off the top of a deck, made of its discards again where it has run out. Null where there are none of those either. */
    fun draw(areDoors: Boolean): Copy? {
        if (table.stock(areDoors).deck.isEmpty()) random { random -> changeStock(areDoors) { Stock(discard.shuffled(random)) } }

        return table.stock(areDoors).deck.lastOrNull()?.also { changeStock(areDoors) { copy(deck = deck.dropLast(1)) } }
    }

    fun draw(areDoors: Boolean, many: Int): List<Copy> = List(many) { draw(areDoors) }.filterNotNull()

    /** Takes [copy] from [seat], whose Hireling's item or Cheat! card, if either goes with it, is discarded. */
    fun take(seat: Seat, copy: Copy): Copy {
        val with = table[seat].goingWith(copy) - copy
        change(seat) { without(copy) }
        discard(with)

        return copy
    }

    /** Has [seat] discard them. */
    fun lose(seat: Seat, copies: List<Copy>) {
        for (copy in copies) if (copy in table[seat].cards) discard(listOf(take(seat, copy)))
    }

    /** Puts [copy] before [seat], where an item is used at once if nothing is in its way. */
    fun lay(seat: Seat, copy: Copy, by: Copy? = null) = change(seat) {
        val item = copy.card.item
        copy(laid = laid + Laid(copy, isUsed = by != null || item == null || item.once || mayUse(item) && inTheWayOf(item).isEmpty(), by = by))
    }

    /** Gives [seat] so [many] Treasures, unless they are dead. */
    suspend fun gains(seat: Seat, many: Int) {
        if (!table[seat].isDead) receive(seat, draw(areDoors = false, many))
    }

    /** Gives them to [seat], who plays at once what has to be. */
    suspend fun receive(seat: Seat, copies: List<Copy>) {
        change(seat) { copy(hand = hand + copies, fresh = fresh + copies) }

        for (copy in copies) when (copy.card) {
            Card.HOARD -> {
                show(take(seat, copy))
                tell(seat, "finds a Hoard!")
                beat()
                show()
                receive(seat, draw(areDoors = false, many = 3))
                discard(listOf(copy))
            }

            Card.DIVINE_INTERVENTION -> {
                show(take(seat, copy))
                intervene(copy)
            }

            else -> Unit
        }
    }

    /** All Clerics go up a level, which may be the last. */
    suspend fun intervene(copy: Copy) {
        val clerics = table.around().filter { table[it].isA(Trait.CLERIC) }
        tell(null, if (clerics.isEmpty()) "Divine Intervention, but nobody is a Cleric" else "Divine Intervention: all Clerics go up a level")
        beat()
        show()
        discard(listOf(copy))
        for (cleric in clerics) raise(cleric, canWin = true)
    }

    // Levels

    /** Has [seat] go up so [many] levels, the last of them only by what [can win][canWin]. */
    fun raise(seat: Seat, many: Int = 1, canWin: Boolean = false) {
        val most = if (canWin) Table.WINNING else Table.WINNING - 1
        if (table[seat].isDead || table[seat].level >= most) return

        change(seat) { copy(level = minOf(level + many, most)) }
        if (table[seat].level == Table.WINNING) table = table.copy(winners = table.winners + seat)
    }

    fun lower(seat: Seat, many: Int = 1) = change(seat) { copy(level = (level - many).coerceAtLeast(1)) }

    // Dice

    /** What [seat] throws, or turns it to with a Loaded Die, less one for the chicken on their head. */
    suspend fun roll(seat: Seat, says: String, whatFor: String): Int {
        val rolls = Option.Word("Roll the die")
        ask(mapOf(seat to Ask(says, listOf(rolls))), silence = Answer(seat, rolls).takeIf { seat != table.active })
        throwDie(seat, whatFor)
        moment(listOf(seat), "Leave the die as it is?", ::loadedDice)?.let { load(seat, it) }

        return counted(seat)
    }

    fun throwDie(seat: Seat, whatFor: String) {
        // Before the table is copied, since it moves the seed on
        val face = random { Die.faces.random(it) }
        table = table.copy(thrown = Thrown(seat, face, table.born), born = table.born + 1)
        tell(seat, whatFor)
    }

    fun loadedDice(seat: Seat): List<Option> = table[seat].cards.filter { it.card == Card.LOADED_DIE }.map { Option.OfCard(it, "Turn the die") }

    /** Has them turn the die that they threw to any number, for the Loaded Die they answered with. */
    suspend fun load(seat: Seat, with: Answer) {
        lose(seat, listOf((with.option as Option.OfCard).copy))
        val face = (choose(seat, "Turn it to what?", Die.faces.map { Option.Word("$it") }) as Option.Word).says.toInt()

        table = table.copy(thrown = table.thrown?.copy(face = face))
        tell(seat, "turns it to a $face")
        beat()
    }

    fun counted(seat: Seat): Int = checkNotNull(table.thrown).face - if (table[seat].has(Card.CHICKEN_ON_YOUR_HEAD)) 1 else 0
}

/** The cards among them. */
val List<Option>.cards: List<Copy> get() = filterIsInstance<Option.OfCard>().map { it.copy }
