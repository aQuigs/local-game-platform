package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** A piece by where it lies. */
@Serializable
data class PiecePlace(val pile: PileId, val position: Int)

/** Whether most of its cards, which have words on them, lie under others, so that a touch lays them out to be read. A hand has all the room there is already. */
val PileView.isToRead: Boolean get() = pieces.count { it is ScannedCard } > 1 && layout != PileLayout.SPREAD

val PileView.isHand: Boolean get() = layout == PileLayout.SPREAD && id.seat != null && place !is PilePlace.Cell

/** Whether a table shows what it is called. */
val PileView.isNamed: Boolean get() = layout in setOf(PileLayout.STACK, PileLayout.HEAP, PileLayout.LOOSE) && label.isNotEmpty() && place !is PilePlace.Cell

/** Pieces picked out of [from], in the order they were touched, for one of the moves [offered]. [among] is all it then held, since a position names a piece only while the pile stays the same, or is only added to where it is [arranged][Move.Arrange]. Those that nobody [touched][isTouched] were picked already. One that its player may lay as they like is [turned][Move.Play.turn] so far. */
data class Pick(val from: PileId, val positions: List<Int>, val among: List<Piece?>, val offered: List<Move> = emptyList(), val isTouched: Boolean = false, val turn: Int? = null)

/** A [piece] as it lies where [play] would take it. */
data class Preview(val play: Move.Play, val piece: Piece?) {
    /** Where it is held for now. */
    val from get() = PiecePlace(play.from, play.positions.single())
}

/** The [piles] of a view by what a touch on them may mean, the same for every [Offer] of it: each piece picked makes another. */
internal class SortedPiles(piles: List<PileView>) {
    val pieces = piles.associate { it.id to it.pieces }
    val spread = piles.filter { it.layout == PileLayout.SPREAD }.map { it.id }
    val cells = piles.filter { it.place is PilePlace.Cell }.mapTo(mutableSetOf()) { it.id }
    val atTouch = piles.filter { it.playsAtTouch }.mapTo(mutableSetOf()) { it.id }

    /** Those with always more of each piece. */
    val supplies = piles.filter { it.layout == PileLayout.SUPPLY && it.counts.isEmpty() }.mapTo(mutableSetOf()) { it.id }

    /** Those with no secrets, which are touched to look at them. */
    val open = piles.filter { it.secret.isEmpty() }.map { it.id }
    val named = piles.filter { it.isNamed }.associate { it.id to it.label }

    /** What each pile says is picked already. */
    val picked = piles.filter { it.picked.isNotEmpty() }.map { Pick(it.id, it.picked.toList(), it.pieces) }
}

/**
 * What one seat can do, worked out from its legal [moves] alone. [picked] may have been picked, and a bid or a score [chosen],
 * before they were what they are. Only those that are [live] can be made yet, but what a touch means follows from them all, and so
 * never from its timing. A pick may rest while its seat [isWaitedOn] with none. The browser's page works out the same in `offer.js`.
 */
class Offer(view: TableView, moves: List<Move>, picked: Pick? = null, live: Collection<Move> = moves, private val chosen: Move? = null, isWaitedOn: Boolean = false) {
    /** Whether it shows what can be touched, or leaves its player to find out. */
    val showsMoves = !view.hidesMoves

    private val sorted = view.sortedPiles
    private val piles = sorted.pieces
    private val cells = sorted.cells
    private val supplies = sorted.supplies

    private val live = live.toSet()
    private val playing = moves.butToResign
    private val plays = mutableListOf<Move.Play>()

    // One per pile, so far: two would need the table to ask which was meant
    private val turned = mutableMapOf<PileId, Move.Flip>()
    private val taken = mutableListOf<Move.Take>()
    private val said = mutableListOf<Move.Say>()
    private val swaps = mutableListOf<Move.Swap>()
    private val rolls = mutableListOf<Move.Roll>()
    private val scored = mutableListOf<Move.Score>()
    private val writes = mutableListOf<Move.Write>()
    private val flicks = mutableListOf<Move.Flick>()
    private val shots = mutableListOf<Move.Shoot>()
    private val tilts = mutableListOf<Move.Tilt>()
    private val holds = mutableListOf<Move.Hold>()
    private val pulls = mutableListOf<Move.Pull>()
    private val lays = mutableListOf<Move.Lay>()
    private val fills = mutableListOf<Move.Fill>()

    /** The spots of a pile that a finger is put down on, or lifted from. */
    val spots = mutableListOf<Move.Touch>()

    /** The seats that can be pointed at. */
    val points = mutableMapOf<Seat, Move.Point>()

    private val pointed = mutableListOf<Move.PointAt>()

    /** The pieces that can be liked, or no longer be. */
    val likes = mutableListOf<Move.Like>()

    /** Every button that can be pressed. */
    val presses = mutableListOf<Move.Press>()

    /** One for each piece that can be hit. */
    val strikes = mutableListOf<Move.Strike>()

    private val resting = picked?.takeIf { isWaitedOn && piles[it.from] == it.among }?.run { offered.filter { it is Move.Play && this in it } }.orEmpty()

    init {
        for (move in playing.ifEmpty { resting }) {
            // Exhaustive, so a new kind of move does not compile until the table says how it is offered
            when (move) {
                is Move.Flip -> turned[move.from] = move
                is Move.Play -> plays += move
                is Move.Arrange -> plays += move.plays
                is Move.Take -> taken += move
                is Move.Say -> said += move
                // Using the feature makes it, so it has no button
                is Move.Use -> Unit
                is Move.Swap -> swaps += move
                is Move.Roll -> rolls += move
                is Move.Score -> scored += move
                is Move.Point -> points[move.seat] = move
                is Move.PointAt -> pointed += move
                is Move.Like -> likes += move
                is Move.Write -> writes += move
                is Move.Flick -> flicks += move
                is Move.Press -> presses += move
                is Move.Shoot -> shots += move
                is Move.Tilt -> tilts += move
                is Move.Strike -> strikes += move
                is Move.Touch -> spots += move
                is Move.Hold -> holds += move
                is Move.Pull -> pulls += move
                is Move.Lay -> lays += move
                is Move.Fill -> fills += move
            }
        }
    }

    private val playsFrom = plays.groupBy { it.from }

    // Those that a try covers, or is the same as, which are offered beside it only to be shown
    private val pointedOut: List<Move> by lazy {
        val times = playing.groupingBy { it }.eachCount()
        // Of hundreds, few go between the same two piles
        val tries = playing.filterIsInstance<Move.Play>().filter { it.most != null }.groupBy { it.from to it.to }

        if (showsMoves) emptyList() else times.filter { (move, count) -> count > 1 || move is Move.Play && tries[move.from to move.to].orEmpty().any { it != move && it.covers(move) } }.keys.toList()
    }

    private val keyed = if (view.hasKeyboard) Move.Write.keys(view.signs) else emptyList()

    /** What is said by a letter or a sign alone, which has a key if there are any. */
    val keys: Map<Char, Move.Say> = said.filter { it.word.singleOrNull() in keyed }.associateBy { it.word.single() }

    /** What looks like a token where it is said, and so has no button. */
    val inPlace: Map<PileId, Move.Say> = said.filter { it.token != null }.flatMap { say -> say.at.map { it to say } }.toMap()

    val write: Move.Write? = writes.firstOrNull()

    /** It with as much as has been typed yet. */
    val typed: Move.Write? = (chosen as? Move.Write)?.takeIf { it.copy(text = write?.text.orEmpty()) == write } ?: write

    val written: Move.Write? = typed?.run { copy(text = text.trimEnd()) }?.takeIf { write?.covers(it) == true }

    val flick: Move.Flick? = flicks.firstOrNull()
    val press: Move.Press? = presses.firstOrNull()

    val shoot: Move.Shoot? = shots.firstOrNull()
    val tilt: Move.Tilt? = tilts.firstOrNull()
    val hold: Move.Hold? = holds.firstOrNull()
    val pull: Move.Pull? = pulls.firstOrNull()

    /** What can be laid of each set. */
    val lay: Map<Int, Move.Lay> = lays.associateBy { it.set }
    val fill: Move.Fill? = fills.firstOrNull()

    /**
     * What is held over a [LayingBoard] to be laid, for as long as it is still there to be, even while its seat waits: where to lay it may be thought out before its
     * turn. One turned past an edge shows on the board, but is back where it was as it is turned on.
     */
    val held: Move.Lay? = (chosen as? Move.Lay)?.let { lay ->
        val board = piles[lay.pile]?.singleOrNull() as? LayingBoard

        lay.laid?.let { board?.holding(it) }?.let(lay::with)
    }

    /** That, once it has [changed]. */
    fun holding(changed: Laid.() -> Laid): Move.Lay? = held?.let { (chosen as Move.Lay).run { laid?.let { with(it.changed()) } } }

    private val buttons = said.filter { it.bid == null && it !in keys.values && it !in inPlace.values }

    /** What there are buttons to say. While something is [held] there are none, as what turns it is tapped again and again, and a slip would lose a turn. */
    val says: List<Move.Say> = if (held == null) buttons else emptyList()

    /** What there would be if nothing were held. */
    val withheld: List<Move.Say> = buttons - says.toSet()

    /** That to resign, which has a button ahead of all others. */
    val resign: Move.Say? = EarlyEnd.RESIGNING.ask.takeIf { it in moves }

    /** What is said to make each bid, in the order the game gives them. They are chosen from, and only the one chosen has a button. */
    val bids: Map<Bid, Move.Say> = said.mapNotNull { say -> say.bid?.let { it to say } }.toMap()

    /** The one chosen, while it is still one of them. Until then it is the first there is, so each turn starts from the lowest. */
    val bid: Bid? = (chosen as? Move.Say)?.bid.takeIf { it in bids } ?: bids.keys.firstOrNull()

    /** The lines of the sheet that can be scored on. One is chosen first, and only then has a button: there is no taking it back. */
    val scores: Map<String, Move.Score> = scored.associateBy { it.line }

    val score: Move.Score? = scored.firstOrNull { it == chosen }

    private val roll = rolls.singleOrNull()

    /** Whether there are dice to keep from the next roll, by picking them. */
    val keeps: Boolean = roll?.kept?.isNotEmpty() == true

    private val swapsAt = swaps.flatMap { swap -> swap.ends.map { it to swap } }.groupBy({ it.first }, { it.second })

    private val pointedAt = pointed.groupBy { PiecePlace(it.pile, it.position) }

    /** The piles whose pieces are picked. One of a supply can be put down again even while there is nowhere to play it. */
    val sources: Set<PileId> = playsFrom.keys + swaps.flatMap { listOf(it.from, it.with) } + pointed.map { it.pile } + listOfNotNull(roll?.pile?.takeIf { keeps }, picked?.from?.takeIf { it in supplies })

    val picks: Boolean = sources.isNotEmpty()

    /** The cells of a board with a piece that goes to a pile off it, or trades places with one there. */
    val leaving: Set<PileId> = (plays.filter { it.to !in cells }.map { it.from } + swaps.filter { (it.from in cells) != (it.with in cells) }.flatMap { listOf(it.from, it.with) }).filterTo(mutableSetOf()) { it in cells }

    /** Whether the pile touched for this [move] shows that it can be. One to draw from always does, unless a hand is played from before it draws: whether that has what fits is for its player to see. */
    fun shows(move: Move): Boolean = showsMoves || move is Move.Flip && (move.to !in sources || move.to !in sorted.spread) || pointedOut.any { it.covers(move) }

    /** Whether the piece shows that it can be picked: while anything may be tried, only one that makes a play with all that is picked already does, where the table points those out. */
    fun shows(pile: PileId, position: Int): Boolean = showsMoves || pointedOut.any { it is Move.Play && it.from == pile && position in it.positions && (pick == null || pick in it) }

    /** Piles that go whole to one of several others, so that a touch on one only picks it up. */
    val lifts: Set<PileId> = taken.groupBy { it.from }.filterValues { it.size > 1 }.keys - sources

    private val takes = taken.filter { it.from !in lifts }

    /** Those with a button, which must not name what the table does not. Any other pile is touched instead, unless a touch on it means something else. */
    val pressed: List<Move.Take> = takes.filter { it.from in sorted.named || it.from in sources || it.from in turned }

    /** Whether there are piles to move that only a touch moves. */
    val touchesPiles: Boolean = lifts.isNotEmpty() || pressed.size < takes.size

    /** What its pile says is picked already. */
    private val preset: Pick? = sorted.picked.firstOrNull { it.itsPlays.isNotEmpty() }

    /** The pieces that every play is of are picked already, on a board where a touch means nothing else, or where they lie in no hand and all there is to do is to say where they go. Not what a supply would sell for a word, which would then be bought by a slip. */
    private val inHand: Pick? = playsFrom.values.singleOrNull()?.run { first().takeIf { first -> all { it.positions == first.positions } } }?.takeIf { it.from !in supplies && (it.word == null || view.pile(it.from)?.layout != PileLayout.SUPPLY) }?.let { Pick(it.from, it.positions, piles[it.from].orEmpty()) }?.takeIf { pick ->
        val isOnBoard = pick.positions.size == 1 && swaps.isEmpty() && plays.all { play -> play.to in cells && play.to !in turned && pointed.none { it.pile == play.to } && view.pile(play.to)?.isToRead != true }
        val isForegone = view.piles.none { it.id == pick.from && it.isHand } && plays.size > 1 && plays.size == playing.size && plays.all { it.most == null }

        isOnBoard || isForegone
    }

    /** A pick is dropped with the moves it was made for, whatever it could be for now, but not while those are not yet live. */
    val pick: Pick? = (picked?.let(::kept) ?: picked?.takeIf { it.isThere() && (it.from in supplies || it.from in lifts || isFor(it) { move -> it.offered.isEmpty() || move in it.offered || it.offered.any { was -> was is Move.Arrange && was.covers(move) } }) } ?: preset ?: inHand)?.run { copy(offered = playing.ifEmpty { offered }, turn = ways.let { ways -> turn.takeIf { it in ways } ?: ways.firstOrNull() }) }

    /** Whether what is picked stays so however often it is played. */
    val staysPicked: Boolean = pick?.from in supplies

    /** What turns the piece picked where it lies, where a word says so: touching it again does, rather than putting it back, and so does a button while it is picked. */
    val turn: Move.Flip? = pick?.let { turned[it.from] }?.takeIf { it.isTurn }

    /** The moves the pick is the whole of, by the pile each takes it to. */
    val ready: Map<PileId, Move> = pick?.let { whole ->
        val played = playsFrom[whole.from].orEmpty().filter { it.turn == whole.turn }.mapNotNull { whole.making(it) }.associateBy { it.to }
        val laid = taken.filter { it.from == whole.from && it.from in lifts }.associateBy { it.to }

        played + laid
    }.orEmpty()

    /** The play to the one of several places called the same that there is a word for, as where a new set goes. Beside a place of another kind, as the discards, a button for one would look like all there is to do. */
    private val worded: Move? = ready.values.singleOrNull { it.isWorded }?.takeIf { view.piles.filter { it.id in ready }.distinctBy { it.label }.size == 1 }

    /** The play that has a button: a pick with several places to go is played by touching one of them, as is one that goes to a cell of a board, unless there is a word for it. Where the table points out what is legal, that is all that counts. */
    val played: Move.Play? = ((ready.values.singleOrNull(::shows) ?: ready.values.singleOrNull() ?: worded) as? Move.Play)?.takeIf { it.to !in cells || it.word != null }

    /** Those that take so many pieces at [least][Move.Play.least], each as the pick makes it, or null until it can. The one that takes the most comes last, wherever a try is among them. */
    val counted: Map<Move.Play, Move.Play?> = plays.filter { it.least != null }.sortedBy { it.most }.associateWith { play -> pick?.takeIf { it.from == play.from }?.making(play) }

    /** The play that has a button of its own, where none of those stands for it. */
    val alone: Move.Play? = played?.takeIf { play -> counted.keys.none { it.covers(play) } }

    /** That, where its player may turn its piece, which lies there already, for them alone. */
    val tried: Preview? = played?.takeIf { it.turn != null }?.let { Preview(it, pick?.among?.getOrNull(it.positions.single())?.turned(it.turn)) }

    /** Whether what is picked stays so wherever it is dropped: it goes nowhere until more is picked with it, or is tried where it goes already. */
    val isPending: Boolean get() = tried != null || ready.isEmpty() && pick?.itsPlays.orEmpty().isNotEmpty()

    /** What there is a word for doing with the piece picked, each by a button. One picked already has none until it is touched, or a button could do what nobody asked for. */
    val wanted: List<Move.PointAt> = pick?.takeIf { it.isTouched }?.places?.singleOrNull()?.let(pointedAt::get).orEmpty().filter { it.word != null }

    /** The roll of all the dice that are not picked, unless that is none. */
    val rolling: Move.Roll? = roll?.copy(kept = pick?.takeIf { it.from == roll.pile }?.positions.orEmpty().sorted())?.takeIf { it.kept.size < piles[it.pile].orEmpty().size }

    val isEmpty: Boolean = playing.isEmpty()

    /** Whether all there is to do is turn a piece, whatever may be tried where the table points out what is legal. */
    val onlyTurns: Boolean = playing.all { it is Move.Flip } || turned.isNotEmpty() && playing.all { it is Move.Flip || it is Move.Play } && pointedOut.isNotEmpty() && pointedOut.all { it is Move.Flip }
    val onlyTurn: Move.Flip? = turned.values.singleOrNull()?.takeIf { onlyTurns }

    /** The piles to choose from where all there is to do is turn a piece of one: what the table calls each, if it does. */
    val turns: List<String?> = if (onlyTurns && turned.size > 1) turned.keys.map(sorted.named::get) else emptyList()

    /**
     * What touching a whole pile does, only where there is no doubt what was meant: nothing is taken while pieces are picked,
     * but off a board and unless that [staysPicked], and a pile that pieces are played to is touched for that alone if a button takes it. One that types leaves what is then [typed].
     */
    val touches: Map<PileId, Move> = (buildList<Pair<PileId, Move>> {
        addAll(turned.toList())
        said.forEach { say -> say.at.mapTo(this) { it to say } }
        typed?.touched?.toList()?.let(::addAll)
        if (points.isNotEmpty()) sorted.open.forEach { pile -> points[pile.seat]?.let { add(pile to it) } }
        takes.filterNot { take -> pick != null && (take.from !in cells || staysPicked) || take in pressed && plays.any { it.to == take.from } }.mapTo(this) { it.from to it }
    }.groupBy({ it.first }, { it.second }).filterValues { it.size == 1 }.mapValues { it.value.single() } - sources + ready.filterValues { it != tried?.play }).filterValues { isLive(if (it is Move.Write) checkNotNull(write) else it) }

    /** The piles whose pieces are touched one by one now. Where a pick can go is touched for that alone, even before it can go there. */
    val picking: Set<PileId> = sources - ready.keys

    /** The piles that a touch now lifts. */
    val lifting: Set<PileId> = lifts - ready.keys - touches.keys

    fun isLive(move: Move): Boolean = move in live || live.any { it.covers(move) }

    /** A bid of each face or suit there is to bid on, from low to high. */
    val bidKinds: List<Bid> get() = bids.keys.distinctBy { it.copy(count = 1) }.sortedBy { it.face ?: it.suit?.ordinal ?: Suit.entries.size }

    /** Of the bids there are like [kind], the one whose count is nearest to [count]. */
    fun nearest(count: Int, kind: Bid): Bid? = bids.keys.filter(kind::isLike).minByOrNull { abs(it.count - count) }

    /** The next bid like the one chosen that is [higher], or else lower, past any between them that can't be made. */
    fun nextBid(higher: Boolean): Bid? = bid?.let { from -> bids.keys.filter { it.isLike(from) && it != from && (it.count > from.count) == higher }.minByOrNull { abs(it.count - from.count) } }

    fun isPicked(pile: PileId, position: Int): Boolean = pick?.from == pile && position in pick.positions

    /** Whatever is picked now. */
    fun canPlay(pile: PileId, position: Int): Boolean = staysPicked && isPicked(pile, position) || canKeep(pile, position) || canMove(pile, position) || pointsAt(pile, position).isNotEmpty()

    /** Whether it can go somewhere, or trade places, rather than only be pointed at or kept. */
    fun canMove(pile: PileId, position: Int): Boolean = playsOf(pile, position).isNotEmpty() || swapsOf(pile, position).isNotEmpty()

    /** Whether those of a pile that no touch picks are shown apart from the others, as cards that can't be played are. Where pieces are only pointed at, the rest are there to be read. */
    fun dims(pile: PileId): Boolean = pointed.none { it.pile == pile }

    fun canTouch(pile: PileId, position: Int): Boolean = swap(pile, position) != null || isPicked(pile, position) || touch(pile, position) != pick

    /** The move that touching the piece picked makes, if it [turn]s it: which keeps it picked while it is not yet [isLive], rather than putting it back. */
    fun turning(pile: PileId, position: Int): Move.Flip? = turn?.takeIf { isPicked(pile, position) }

    /** The move that touching a piece makes at once, as pointing at it does where there is no word for that, and playing it where its pile [playsAtTouch][PileView.playsAtTouch]. */
    fun playing(pile: PileId, position: Int): Move? =
        pointsAt(pile, position).firstOrNull { it.word == null } ?: if (pile in sorted.atTouch) playsOf(pile, position).singleOrNull()?.takeIf { it.positions.size == 1 } else null

    /** The move that touching a piece makes, where the one picked may be swapped for it. */
    fun swap(pile: PileId, position: Int): Move.Swap? {
        val both = pick?.places.orEmpty() + PiecePlace(pile, position)

        return swapsOf(pile, position).firstOrNull { it.ends == both && !isPicked(pile, position) && isLive(it) }
    }

    /**
     * What is picked once a piece has been touched. One that no play holds with any of the pick starts a new one: its
     * player has thought again. One that goes with some of it but not all, as a card too many, must not cost them the pick.
     */
    fun touch(pile: PileId, position: Int): Pick? = touched(pile, position)?.run { copy(isTouched = isTouched || from == pile && position in positions) }

    private fun touched(pile: PileId, position: Int): Pick? {
        val plays = playsOf(pile, position)

        return when {
            isPicked(pile, position) && pick?.turn != null -> pick.run { copy(turn = ways[(ways.indexOf(turn) + 1) % ways.size]) }
            isPicked(pile, position) -> pick?.run { copy(positions = positions - position) }?.takeIf { it.positions.isNotEmpty() } ?: pick?.takeIf { pile == preset?.from || !it.isTouched && pointsAt(pile, position).any { point -> point.word != null } }
            canKeep(pile, position) -> Pick(pile, pick?.takeIf { it.from == pile }?.positions.orEmpty() + position, piles[pile].orEmpty())
            (plays + swapsOf(pile, position) + pointsAt(pile, position)).none(::isLive) -> pick
            plays.any { play -> play.most != 1 && play.positions.any { isPicked(pile, it) } } -> joined(pile, position) ?: pick
            else -> Pick(pile, listOf(position), piles[pile].orEmpty())
        }
    }

    /** What is typed once [key] has been: a letter, a sign, a space, or [BACK] for the last of them to go. */
    fun type(key: Char): Move.Write? = typed?.run {
        val fits = text.length < most && (at.isEmpty() || key !in text) && (takes(key) || key == ' ' && spaced && (text.lastOrNull() ?: ' ') != ' ')

        copy(text = if (key == BACK) text.dropLast(1) else if (fits) text + key else text)
    }

    /** What is picked once a pile that [lifts] has been touched: all of it, or nothing if it was picked already. */
    fun lift(pile: PileId): Pick? = piles.getValue(pile).let { Pick(pile, it.indices.toList(), it) }.takeIf { pick?.from != pile }

    /** Whether its pile is as it was, or only added to where its pieces are arranged, or as many where they [turn]. */
    private fun Pick.isThere() = piles[from].orEmpty().run {
        when {
            offered.any { it is Move.Arrange } -> take(among.size) == among
            offered.any { it is Move.Flip && it.from == from && it.isTurn } -> size == among.size
            else -> this == among
        }
    }

    /** Those that it is all or some of. */
    private val Pick.itsPlays get() = playsFrom[from].orEmpty().filter { this in it }

    /** Each way that its piece can be laid, in turn. */
    private val Pick.ways get() = itsPlays.mapNotNull { it.turn }.distinct().sorted()

    /** What is picked, played as this [play] has it, if it can be. */
    private fun Pick.making(play: Move.Play): Move.Play? = play.copy(positions = if (play.isSpelled) positions else positions.sorted()).takeIf(play::covers)

    /** A piece that turns where it lies, which a word names. */
    private val Move.Flip.isTurn get() = to == from && word != null

    private fun canKeep(pile: PileId, position: Int) = roll?.pile == pile && position in roll.kept

    /** Dice that were [picked] stay so from roll to roll, but for any that has been rolled after all. */
    private fun kept(picked: Pick): Pick? {
        val now = piles[picked.from].orEmpty()
        val still = picked.positions.filter { canKeep(picked.from, it) && now.getOrNull(it) == picked.among.getOrNull(it) }

        return Pick(picked.from, still, now).takeIf { still.isNotEmpty() }
    }

    private fun playsOf(pile: PileId, position: Int) = playsFrom[pile].orEmpty().filter { position in it.positions }

    private fun swapsOf(pile: PileId, position: Int) = swapsAt[PiecePlace(pile, position)].orEmpty()

    private fun pointsAt(pile: PileId, position: Int) = pointedAt[PiecePlace(pile, position)].orEmpty()

    private fun joined(pile: PileId, position: Int): Pick? =
        pick?.takeIf { it.from == pile }?.run { copy(positions = positions + position) }?.takeIf(::isLive)

    private fun isLive(pick: Pick) = isFor(pick, ::isLive)

    private fun isFor(pick: Pick, can: (Move) -> Boolean) = playsFrom[pick.from].orEmpty().any { pick in it && can(it) } || swaps.any { pick in it && can(it) } || pointed.any { pick in it && can(it) }

    companion object {
        const val BACK = '\b'
    }
}

private operator fun Move.Play.contains(pick: Pick) = from == pick.from && positions.containsAll(pick.positions) && pick.positions.size <= (most ?: positions.size)

private operator fun Move.Swap.contains(pick: Pick) = ends.containsAll(pick.places)

private operator fun Move.PointAt.contains(pick: Pick) = word != null && pick.places == setOf(PiecePlace(pile, position))

private val Move.Swap.ends get() = setOf(PiecePlace(from, position), PiecePlace(with, other))

/** The pieces it names, where they lie before it is made. The page's `piecesOf` has it the same. */
val Move.pieces: Set<PiecePlace> get() = when (this) {
    is Move.Play -> positions.mapTo(mutableSetOf()) { PiecePlace(from, it) }
    is Move.Swap -> ends
    is Move.PointAt -> setOf(PiecePlace(pile, position))
    is Move.Like -> setOf(PiecePlace(pile, position))
    else -> emptySet()
}

private val Pick.places get() = positions.mapTo(mutableSetOf()) { PiecePlace(from, it) }
