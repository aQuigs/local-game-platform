package com.sqftware.gamenight.games.jewelersrow

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

data class JewelersRowState(
    val table: TableOf<Piece>,
    val rules: Rules,
    val players: Int,
    val turn: Seat = Seat(0),
    /** The stones taken in this turn, and then what was given back for having too many, until whoever has it is done with that. */
    val taken: List<Gem> = emptyList(),
    val given: List<Gem> = emptyList(),
    /** Whether whoever has the turn has done what it is for. */
    val hasActed: Boolean = false,
    val isOver: Boolean = false,
    val said: Notice? = null,
)

/** Jewelers' Row: gems buy jewelry, whose own gems make the next piece cheaper, and patrons come to whoever has what they like. */
object JewelersRow : DeckGame<JewelersRowState, Piece> {
    /** How many gems anyone may keep, and how many cards they may have reserved. */
    internal const val MOST_GEMS = 10
    internal const val MOST_RESERVED = 3

    /** How many cards each shop shows. */
    internal val places = 1..4

    /** How many different stones are taken at once, and how many there have to be of one to take two of it. */
    internal const val DIFFERENT = 3
    internal const val ENOUGH_FOR_TWO = 4

    internal const val SEALS = 5

    val targetOption = RuleOption.Pick("jewelersrow.target", "Points to win", choices = listOf(10, 15, 20), default = 15)

    override val name = "Jewelers' Row"
    override val players = 2..4
    override val playedWith = Deck.JEWELRY
    override val options = listOf(targetOption)
    override val hasHands = true
    override val deals = false
    // Made of moves that are not there yet while this is
    override val inPlay get() = recorded
    // Its cards, gems and patrons
    override val wire = 251

    override fun howToPlay(rules: Rules) = lessons(rules)

    fun deck(shop: Shop) = PileId("${shop.word} deck")
    fun shown(shop: Shop, place: Int) = PileId("${shop.word} $place")
    fun bank(gem: Gem) = PileId("${gem.word} bank")
    fun hand(seat: Seat) = PileId("hand", seat)
    fun bought(seat: Seat, gem: Gem) = PileId("${gem.word} jewelry", seat)
    fun gems(seat: Seat, gem: Gem) = PileId("${gem.word} gems", seat)
    fun patron(place: Int) = PileId("patron ${place + 1}")
    fun visitors(seat: Seat) = PileId("visitors", seat)

    fun take(seat: Seat, gem: Gem, of: Int) = Move.Play(bank(gem), listOf(of - 1), gems(seat, gem))
    fun give(seat: Seat, gem: Gem, of: Int) = Move.Play(gems(seat, gem), listOf(of - 1), bank(gem))

    // Each a button once the card is picked, as many can be both bought and reserved
    fun buy(pile: PileId, position: Int = 0) = Move.PointAt(pile, position, "Buy")
    fun reserve(pile: PileId, position: Int = 0) = Move.PointAt(pile, position, "Reserve")

    internal val done = Move.Say("Done")
    internal val pass = Move.Say("Pass")

    /** How many there are of each stone, so that they run short with any number of players. */
    internal fun stones(players: Int) = when (players) {
        2 -> 4
        3 -> 5
        else -> 7
    }

    internal fun stock(gem: Gem, players: Int): List<Piece> = List(if (gem == Gem.SEAL) SEALS else stones(players)) { gem.token }

    override fun start(players: Int, rules: Rules, seed: Long): JewelersRowState {
        val random = Random(seed)
        val come = Patron.entries.shuffled(random).take(players + 1)
        val decks = Shop.entries.associateWith { shop -> shop.jewels.shuffled(random) }

        return laidOut(players, decks, come, rules)
    }

    /** A game with these [decks], whose cards come from the end first, and all the gems still in the bank. */
    internal fun laidOut(players: Int, decks: Map<Shop, List<Jewel>>, come: List<Patron>, rules: Rules = Rules.DEFAULT): JewelersRowState {
        val piles = buildMap<PileId, PileOf<Piece>> {
            come.forEachIndexed { place, each -> put(patron(place), PileOf(listOf(each.token), Faces.UP, "Patron", place = Ground.patron(place), kind = PieceKind.TOKEN)) }
            for (shop in Shop.entries) {
                put(deck(shop), PileOf(decks.getValue(shop).map { it.piece }, Faces.DOWN, "${shop.title} deck", place = Ground.deck(shop)))
                for (place in places) put(shown(shop, place), PileOf(emptyList(), Faces.UP, shop.title, place = Ground.shown(shop, place)))
            }
            for (gem in Gem.entries) put(bank(gem), PileOf(stock(gem, players), Faces.UP, gem.title, place = Ground.bank(gem), kind = PieceKind.TOKEN))
            for (seat in seats(players)) putAll(owned(seat))
        }
        val dealt = Shop.entries.fold(TableOf(piles)) { table, shop -> table.dealt(deck(shop), places.map { shown(shop, it) }, 1) }

        return JewelersRowState(dealt, rules, players)
    }

    private fun owned(seat: Seat) = buildMap<PileId, PileOf<Piece>> {
        put(hand(seat), PileOf(emptyList(), Faces.OWNER, "Reserved", PileLayout.SPREAD))
        for (gem in Gem.stones) put(bought(seat, gem), PileOf(emptyList(), Faces.UP, "${gem.title} jewelry", place = Ground.bought(seat, gem)))
        for (gem in Gem.entries) put(gems(seat, gem), PileOf(emptyList(), Faces.UP, gem.title, place = Ground.held(seat, gem), kind = PieceKind.TOKEN))
        put(visitors(seat), PileOf(emptyList(), Faces.UP, "Patrons", place = Ground.visitors(seat), kind = PieceKind.TOKEN))
    }

    override fun table(state: JewelersRowState) = state.table

    override fun view(state: JewelersRowState, seat: Seat): TableView = super.view(state, seat).let { it.copy(piles = state.arranged(it.piles), ask = state.ask) }

    override fun notice(state: JewelersRowState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: state.said

    override fun facts(state: JewelersRowState, seat: Seat): List<Fact> = state.seats.map { Fact("Points", "${state.points(it)}", setOf(it)) }

    override fun choices(state: JewelersRowState, seat: Seat): List<Choice<JewelersRowState>> = with(state) {
        when {
            seat != turn || isOver -> emptyList()
            isGivingBack -> givesBack() + listOfNotNull(done.then { copy(given = emptyList()).settled() }.takeIf { !isOverfull })
            hasActed -> welcome.map { (pile, patron) -> Move.Play(pile, listOf(0), visitors(turn)).then { _ -> visited(pile, patron) } }
            taken.isNotEmpty() -> takes() + putsBack() + listOfNotNull(done.then { copy(hasActed = true).settled() }.takeIf { hasTakenEnough })
            else -> actions().ifEmpty { listOf(pass.then { copy(hasActed = true).settled() }) }
        }
    }

    /** All that a turn may be for. */
    private fun JewelersRowState.actions() = takes() + reserves() + buys()

    internal val JewelersRowState.canOnlyPass get() = actions().isEmpty()

    /** Whether everyone could only pass, and so would for good, as nothing would ever change. */
    private val JewelersRowState.isStuck get() = seats.all { copy(turn = it).canOnlyPass }

    private fun JewelersRowState.takes() = Gem.stones.filter(::canTake).map { gem -> fromBank(gem) { copy(taken = taken + gem) } }
    private fun JewelersRowState.putsBack() = taken.distinct().map { gem -> toBank(gem) { copy(taken = taken - gem) } }

    /** Any gem from more than anyone may keep, and those given back so far for others instead. */
    private fun JewelersRowState.givesBack() = Gem.entries.filter { isOverfull && held(gems(turn, it)) > 0 }.map { gem -> toBank(gem) { copy(given = given + gem) } } +
        given.distinct().map { gem -> fromBank(gem) { copy(given = given - gem) } }

    private fun JewelersRowState.fromBank(gem: Gem, noting: JewelersRowState.() -> JewelersRowState) =
        take(turn, gem, held(bank(gem))).then { _ -> moved(bank(gem), gems(turn, gem)).noting().telling() }

    private fun JewelersRowState.toBank(gem: Gem, noting: JewelersRowState.() -> JewelersRowState) =
        give(turn, gem, held(gems(turn, gem))).then { _ -> moved(gems(turn, gem), bank(gem)).noting().telling() }

    private fun JewelersRowState.reserves(): List<Choice<JewelersRowState>> = if (held(hand(turn)) == MOST_RESERVED) emptyList() else {
        val unseen = Shop.entries.filter { held(deck(it)) > 0 }.map { shop -> reserve(deck(shop), held(deck(shop)) - 1).then { reserved(deck(shop), "a card from the ${shop.title} deck") } }

        unseen + onShow.map { (pile, jewel) -> reserve(pile).then { reserved(pile, "the ${jewel.name}") } }
    }

    private fun JewelersRowState.buys(): List<Choice<JewelersRowState>> = (onShow.map { it.first } + hand(turn)).flatMap { pile ->
        table[pile].mapIndexedNotNull { position, piece ->
            val jewel = (piece as ScannedCard).jewel

            payment(jewel)?.let { paid -> buy(pile, position).then { buying(pile, position, jewel, paid) } }
        }
    }

    private fun JewelersRowState.reserved(from: PileId, what: String): JewelersRowState {
        val held = copy(table = table.moveTop(from, 1, hand(turn)), hasActed = true)
        val isSealed = held(bank(Gem.SEAL)) > 0

        return (if (isSealed) held.moved(bank(Gem.SEAL), gems(turn, Gem.SEAL)) else held).copy(said = Notice("reserves $what", turn)).settled()
    }

    private fun JewelersRowState.buying(from: PileId, position: Int, jewel: Jewel, paid: Price): JewelersRowState {
        val had = table.move(from, listOf(position), bought(turn, jewel.gem))
        val left = paid.entries.fold(had) { table, (gem, count) -> table.moveTop(gems(turn, gem), count, bank(gem)) }
        val price = if (paid.isEmpty()) "for nothing" else "for ${paid.words}"

        return copy(table = left, hasActed = true, said = Notice("buys the ${jewel.name} $price", turn)).settled()
    }

    private fun JewelersRowState.moved(from: PileId, to: PileId) = copy(table = table.moveTop(from, 1, to))

    private fun JewelersRowState.telling() = copy(said = if (taken.isEmpty() && given.isEmpty()) null else Notice(listOfNotNull(taken.told("takes"), given.told("gives back")).joinToString(" and "), turn, isPassing = true))

    private fun List<Gem>.told(does: String) = if (isEmpty()) null else "$does ${groupingBy { it }.eachCount().toSortedMap().words}"

    /** An empty place in a shop is filled, and then whoever likes what is there comes by. */
    override fun onward(state: JewelersRowState): JewelersRowState? = with(state) {
        val gap = gap

        when {
            isOver -> null
            gap != null -> gap.let { (shop, place) -> copy(table = table.moveTop(deck(shop), 1, shown(shop, place))) }.settled()
            hasActed && !isGivingBack && welcome.size == 1 -> welcome.single().let { (pile, patron) -> visited(pile, patron) }
            else -> null
        }
    }

    override fun pause(state: JewelersRowState): Duration = if (state.gap != null) 500.milliseconds else 1.seconds

    private fun JewelersRowState.visited(pile: PileId, patron: Patron) =
        copy(table = table.moveTop(pile, 1, visitors(turn)), said = Notice("is visited by ${patron.title}, for ${points(PATRON_POINTS)}", turn, Sound.CHEER)).ended()

    /** On to the next turn, once this one has nothing left to do or to show. */
    private fun JewelersRowState.settled() = if (!hasActed || isGivingBack || gap != null || welcome.isNotEmpty()) this else ended()

    private fun JewelersRowState.ended(): JewelersRowState {
        val isWon = turn == seats.last() && seats.any { points(it) >= rules[targetOption] }
        val next = copy(turn = turn.after(players), hasActed = false, taken = emptyList())

        return next.copy(isOver = isWon || next.isStuck)
    }

    override fun outcome(state: JewelersRowState): Outcome? =
        if (!state.isOver) null else placedByHighest(state.players, Tiebreaker("fewer cards bought") { -state.jewels(it).size }) { state.points(it) }

    override val stats: Stats<JewelersRowState> = Stats(
        atTheEnd("Jewelry bought") { seat -> jewels(seat).size },
        atTheEnd("Points from jewelry") { seat -> jewels(seat).sumOf { it.points } },
        atTheEnd("Patrons") { seat -> table[visitors(seat)].size },
        count("Cards reserved") { seat -> added { it.table[hand(seat)].size } > 0 },
        count("Turns taking gems") { seat -> moveOf(seat) == done && !before.hasActed },
    )
}
