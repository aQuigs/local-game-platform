package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a player does at the table, said the same way in every game, so that one table screen can offer any game's
 * moves. It is the player's gesture: the rules may move more pieces as a result, as Shithead deals a hand back up to three.
 */
@Serializable
sealed interface Move {
    /** Whether a seat offered this may make [move]. */
    fun covers(move: Move): Boolean = this == move

    /**
     * Whether its player goes on making it, as text still being typed, a board still being tilted, a toy still being carried or what they like among many: each says
     * where they are now and is no slip of a finger, so it never makes its seat's next one stale, and more may be on its way before the host answers.
     */
    val isOngoing: Boolean get() = this is Write || this is Fill || this is Tilt || this is Hold || this is Like

    /** Whether a button that says so makes it, by itself or for what is picked. */
    val isWorded: Boolean get() = this is Say || this is PointAt && word != null || this is Play && word != null

    /**
     * Turns a piece from the top of [from] onto [to], or where the two are the same pile, turns it over where it lies. It
     * names no piece, since nobody sees the top of a face-down pile. [word] is as for [Take].
     */
    @Serializable
    @SerialName("flip")
    data class Flip(val from: PileId, val to: PileId, val word: String? = null) : Move

    /**
     * [positions] count from the bottom, and rise, so that each choice of pieces is one move and not one for every order it
     * could be named in. Where any few of many pieces may be played, the choices are too many to list: one play with a [most]
     * is offered instead, and made with only the positions chosen, at most so many. One that takes [least] of them has a button all along, which waits for that many to be picked. [word] is as for [Take]. One that [isSpelled] is
     * of letters, two or more, and made with them in the order that they were chosen in, which its button spells.
     *
     * One with a [turn] lays its piece so many degrees clockwise from how it is held, and there is another, to the same place, for each way that it may lie.
     * Picked, that lies there for its own player alone, who turns it by touching it, and only the button for its [word] lays it.
     */
    @Serializable
    @SerialName("play")
    data class Play(val from: PileId, val positions: List<Int>, val to: PileId, val most: Int? = null, val word: String? = null, val isSpelled: Boolean = false, val turn: Int? = null, val least: Int? = null) : Move {
        /** Of the pieces that may be chosen for it. */
        internal val fewest get() = least ?: if (isSpelled) 2 else 1

        init {
            require(if (isSpelled) positions.distinct() == positions else positions.zipWithNext().all { (lower, higher) -> lower < higher }) { "$positions are not pieces in order" }
        }

        /** Whatever [most] and [least] that has: they say what else could have been played. */
        override fun covers(move: Move): Boolean = move is Play && from == move.from && to == move.to && word == move.word && isSpelled == move.isSpelled && turn == move.turn &&
            if (most == null) positions == move.positions else move.positions.size in fewest..most && positions.containsAll(move.positions)
    }

    /**
     * Moves any one of the [pieces] to another of the piles [to], as tiles laid out on a table are moved about: a [Play] for each would be
     * too many to send. It is offered, and made as one of the [plays] that it stands for. What others do may add pieces after those in a pile,
     * but never moves them, so a play is good whatever has been done since but by its own seat, and mostly one that can be taken back.
     */
    @Serializable
    @SerialName("arrange")
    data class Arrange(val pieces: List<PiecePlace>, val to: List<PileId>) : Move {
        val plays: List<Play> get() = pieces.flatMap { (from, position) -> (to - from).map { Play(from, listOf(position), it, most = 1) } }

        override fun covers(move: Move): Boolean = move is Play && move.most == 1 && move.word == null && move.to != move.from && move.to in to &&
            move.positions.singleOrNull()?.let { PiecePlace(move.from, it) in pieces } == true
    }

    /** Puts the piece at [position] in [from] where the one at [other] in [with] lies, and that one where it lay. */
    @Serializable
    @SerialName("swap")
    data class Swap(val from: PileId, val position: Int, val with: PileId, val other: Int) : Move

    /** Moves all of [from]. [word] is what a table's button for it reads where the game calls it something else, as a slap. */
    @Serializable
    @SerialName("take")
    data class Take(val from: PileId, val to: PileId, val word: String? = null) : Move

    /**
     * Says [word], for what no piece does: a bid, the suit named trump, a pass, the call to deal the next hand. A table
     * offers each as a button that reads [word], in the order the game gives them. A touch on any of the piles [at] says it too.
     * Those that make a [bid] are too many for that: a table offers them as one, by a count and what it is of to choose, from the
     * first of them. One that names a [color] is a button of that color, and one whose word is a letter is a key of a keyboard. One
     * that looks like a [token] has that in place of a button, and where it is said [at] a cell of a board, there alone.
     */
    @Serializable
    @SerialName("say")
    data class Say(val word: String, val at: List<PileId> = emptyList(), val bid: Bid? = null, val color: CardColor? = null, val token: Token? = null) : Move

    /** Rolls the dice of [pile] but for those [kept], whose positions rise. It is offered with every one that may be, and made with any of them. */
    @Serializable
    @SerialName("roll")
    data class Roll(val pile: PileId, val kept: List<Int> = emptyList()) : Move {
        init {
            require(kept.zipWithNext().all { (lower, higher) -> lower < higher }) { "$kept do not rise" }
        }

        override fun covers(move: Move): Boolean = move is Roll && pile == move.pile && kept.containsAll(move.kept)
    }

    /**
     * Flicks what lies on [pile] with a finger that goes so fast to the right and away from its player, in thousandths of how wide that is drawn for each
     * second. It is offered without either, and made with any of a finger that goes away from its player.
     */
    @Serializable
    @SerialName("flick")
    data class Flick(val pile: PileId, val aside: Int = 0, val ahead: Int = 0) : Move {
        override fun covers(move: Move): Boolean = move is Flick && pile == move.pile && move.aside in -FASTEST..FASTEST && move.ahead in SLOWEST..FASTEST

        companion object {
            /** Any slower is a touch, and no finger is faster. */
            const val SLOWEST = 120
            const val FASTEST = 20_000
        }
    }

    /**
     * Presses a button on [pile]: its seat's own, or of several there, the one numbered [button]. It is [isHard] or not, as where the finger
     * lands on it tells, and is offered hard and made either way. One that stops what runs there comes [after] so many milliseconds of that,
     * as its player's own screen showed it, so that no line, however slow, makes it another than they saw. It is offered without.
     */
    @Serializable
    @SerialName("press")
    data class Press(val pile: PileId, val isHard: Boolean = true, val button: Int = 0, val after: Int = 0) : Move {
        override fun covers(move: Move): Boolean = move is Press && pile == move.pile && button == move.button
    }

    /**
     * Sends a piece of [pile] off along the ground, as a marble, a ball or a bowl is shot: [toward] a way, in tenths of a degree clockwise from the
     * top of the pile, with a finger that goes so [fast] that way, in thousandths of how wide the pile is drawn for each second. Where its player
     * chooses where on the line that shots start from it is put down first, it is [from] so many thousandths of the way along that line, which the
     * pile says, and where they also choose how far short of it, [behind] so many thousandths of the way back from it to as far as the pile allows,
     * and otherwise it goes from where it lies. Its finger's way turned so fast as it let go, its [twist], in tenths of a degree a second clockwise. It is offered
     * without a way, a speed or a twist, and [from] and [behind] 0 where those are chosen, and made with any.
     */
    @Serializable
    @SerialName("shoot")
    data class Shoot(val pile: PileId, val toward: Int = 0, val fast: Int = 0, val from: Int? = null, val behind: Int? = null, val twist: Int = 0) : Move {
        override fun covers(move: Move): Boolean = move is Shoot && pile == move.pile && (from == null) == (move.from == null) &&
            (behind == null) == (move.behind == null) && move.toward in 0 until AROUND && move.fast in Flick.SLOWEST..Flick.FASTEST &&
            (move.from ?: 0) in 0 until ALONG && (move.behind ?: 0) in 0 until ALONG && move.twist in -MOST_TWIST..MOST_TWIST

        /** Which way it goes, as long as one, across the pile to the right and up it. */
        val way: Vector get() = radians(toward).let { Vector(sin(it), cos(it)) }

        companion object {
            const val AROUND = 3600
            const val ALONG = 1000

            /** No finger's way turns faster than five turns a second as it lets go. */
            const val MOST_TWIST = 5 * AROUND

            /** The angle of a [toward], in radians clockwise from the top, and the [toward] of an angle. */
            fun radians(toward: Int): Double = toward * PI / (AROUND / 2)

            fun toward(radians: Double): Int = (radians / PI * (AROUND / 2)).roundToInt().mod(AROUND)

            /** The [twist] of a finger's way that turned so many radians a second clockwise, or as near as one can be. */
            fun twist(radiansPerSecond: Double): Int = (radiansPerSecond / PI * (AROUND / 2)).roundToInt().coerceIn(-MOST_TWIST, MOST_TWIST)
        }
    }

    /**
     * Tilts what lies on [pile] down to its player's right and away from them, in thousandths of as far as it goes, as a board is tilted to roll a ball
     * about on it. It is offered level, and made with any tilt. It is where its player's hand is now, so it is made again each time that moves.
     */
    @Serializable
    @SerialName("tilt")
    data class Tilt(val pile: PileId, val aside: Int = 0, val ahead: Int = 0) : Move {
        override fun covers(move: Move): Boolean = move is Tilt && pile == move.pile && move.aside in -MOST..MOST && move.ahead in -MOST..MOST

        companion object {
            const val MOST = 1000
        }
    }

    /**
     * Swings at the piece at [position] of [pile], and comes down where the finger ends: at [x] and [y], as the pile measures where its pieces are, as hard
     * as it went at its [fast]est, in thousandths of how wide the pile is drawn for each second. It is offered for each piece that may be swung at, without
     * a place or a speed, and made with any.
     */
    @Serializable
    @SerialName("strike")
    data class Strike(val pile: PileId, val position: Int, val x: Int = 0, val y: Int = 0, val fast: Int = 0) : Move {
        override fun covers(move: Move): Boolean = move is Strike && pile == move.pile && position == move.position &&
            move.x in 0..FARTHEST && move.y in 0..FARTHEST && move.fast in Flick.SLOWEST..Flick.FASTEST

        companion object {
            /** No pile measures a place beyond this. */
            const val FARTHEST = 100_000
        }
    }

    /** Puts a finger down on the [spot] of [pile] numbered so, to keep it there, or where not [isDown], lifts the one there. */
    @Serializable
    @SerialName("touch")
    data class Touch(val pile: PileId, val spot: Int, val isDown: Boolean = true) : Move

    /**
     * Holds what lies on [pile], which its holder's own screen moves: made again each time that has moved it, with the piece as it is [held] there
     * now, which the game has only to check.
     */
    @Serializable
    @SerialName("hold")
    data class Hold(val pile: PileId, val held: Piece? = null) : Move {
        override fun covers(move: Move): Boolean = move is Hold && pile == move.pile
    }

    /**
     * Pulls what is on [pile] back so [far] and lets it go, as a lever, a plunger or a catapult is, turned so far from straight ahead as its player
     * sees it: [turn] in tenths of a degree clockwise, [far] in thousandths of all the way. How far it turns and how hard a pull sends what it holds
     * are the game's. It is offered with neither, and made with any.
     */
    @Serializable
    @SerialName("pull")
    data class Pull(val pile: PileId, val turn: Int = 0, val far: Int = 0) : Move {
        override fun covers(move: Move): Boolean = move is Pull && pile == move.pile && move.turn in -HALF_TURN..HALF_TURN && move.far in 1..ALL

        companion object {
            const val HALF_TURN = Shoot.AROUND / 2
            const val ALL = 1000
        }
    }

    /**
     * Lays a piece of the [set] numbered so on the [LayingBoard] of [pile]. It is offered with the [shapes] that can go somewhere and the [room] there is for them,
     * or where moves are hidden with every shape left and no room said, and made with one as it is [laid].
     */
    @Serializable
    @SerialName("lay")
    data class Lay(val pile: PileId, val set: Int, val shapes: List<Polyomino> = emptyList(), val room: List<String> = emptyList(), val laid: Laid? = null) : Move {
        override fun covers(move: Move): Boolean = move is Lay && pile == move.pile && set == move.set &&
            if (move.laid == null) room.isEmpty() && move.room.isNotEmpty() else move.laid.set == set && move.laid.shape in shapes && (room.isEmpty() || move.laid.fits(room))

        fun with(laid: Laid): Lay = Lay(pile, set, laid = laid)
    }

    /**
     * Writes [text] on the [line] of the [Form] on [pile], in place of what was there: capital letters and spaces, [most] at the most. It is offered for all of its [lines],
     * and made with any of them as it then stands, as often as its player likes: a screen keeps what is typed meanwhile as a [Draft].
     */
    @Serializable
    @SerialName("fill")
    data class Fill(val pile: PileId, val lines: Int, val most: Int, val line: Int = 0, val text: String = "") : Move {
        override fun covers(move: Move): Boolean = move is Fill && copy(line = move.line, text = move.text) == move &&
            move.line in 0 until lines && move.text.length <= most && move.text.all { it in Write.LETTERS || it == ' ' }
    }

    /** Writes [points] on the [line] of the table's [Sheet] with that label, in its seat's column. */
    @Serializable
    @SerialName("score")
    data class Score(val line: String, val points: Int) : Move

    /** Uses a [feature] of the table, in a game that makes that part of play: no button makes it, using the feature does. */
    @Serializable
    @SerialName("use")
    data class Use(val feature: Feature) : Move

    /** Points at a [seat], which is touched for it: at its name, or at any of its piles. */
    @Serializable
    @SerialName("point")
    data class Point(val seat: Seat) : Move

    /**
     * Points at the piece at [position] of [pile], which stays where it is, as at what is asked for. A touch on it does so at once, unless there is a
     * [word] for what its player wants of it: then a touch picks it, and each word that there is for it has a button.
     */
    @Serializable
    @SerialName("pointat")
    data class PointAt(val pile: PileId, val position: Int, val word: String? = null) : Move

    /**
     * Likes the piece at [position] of [pile], or where not [isLiked], no longer does, by a heart beside it. It is offered whether its seat does or not, as
     * [PileView.liked] says, and made either way.
     */
    @Serializable
    @SerialName("like")
    data class Like(val pile: PileId, val position: Int, val isLiked: Boolean = true) : Move {
        override fun covers(move: Move): Boolean = move is Like && pile == move.pile && position == move.position

        /** The positions that its seat likes once it is made, of those it [liked]. */
        fun after(liked: Set<Int>): Set<Int> = if (isLiked) liked + position else liked - position
    }

    /**
     * Writes [text] that its player thinks up: capital letters and any of the [signs], or if [spaced] words of them, [least] to [most] long with the spaces. It is offered
     * with none, or with some to start from, and made with any such text. Where that only fills in what is there, each `_` of the [blanks] is
     * for one letter of it. [word] is what a table's button for it reads. Without [letters] it is of signs alone, as a number is.
     * Touching one of the piles it is [at] types the sign in the same place, or if that has been, takes back all from there on: none of them is in it twice.
     */
    @Serializable
    @SerialName("write")
    data class Write(val word: String, val least: Int, val most: Int, val spaced: Boolean = false, val blanks: String = "", val signs: String = "", val letters: Boolean = true, val at: List<PileId> = emptyList(), val text: String = "") : Move {
        init {
            require(least in 1..most && maxOf(most, text.length, blanks.length) <= LONGEST && at.size <= signs.length) { "Nobody can write $this" }
        }

        override fun covers(move: Move): Boolean = move is Write && copy(text = move.text) == move && move.text.length in least..most &&
            (if (spaced) move.text.split(' ') else listOf(move.text)).all { word -> word.isNotEmpty() && word.all(::takes) }

        /** Whether [key] can be part of a word. */
        fun takes(key: Char): Boolean = letters && key in LETTERS || key in signs

        /** With [key] after the rest, where it fits: a letter, a sign, or a space after either. */
        operator fun plus(key: Char): Write = if (at.isNotEmpty() && key in text) this else copy(text = text.typed(key, most, spaced, ::takes))

        /** With all that fits of what a device's own keyboard has [typed]. */
        fun retyped(typed: String): Write = typed.keyed().fold(copy(text = ""), Write::plus)

        /** Whether a device's own keyboard can type it: no such keyboard has any sign but a digit, or fills in blanks. */
        val isPlain: Boolean get() = blanks.isEmpty() && at.isEmpty() && signs.all(Char::isDigit)

        /** With what touching each of the piles that it is [at] leaves typed. */
        val touched: Map<PileId, Write> get() = at.zip(signs.toList()) { pile, sign -> pile to copy(text = if (sign in text) text.substringBefore(sign) else (text + sign).take(most)) }.toMap()

        /** How it reads so far, with a `_` wherever there is more to come, and commas in a number. */
        val line: String
            get() = when {
                blanks.isNotEmpty() -> text.fold(blanks) { line, letter -> line.replaceFirst('_', letter) }
                letters -> "${text}_".take(most)
                else -> read + if (text.length < most) "_" else ""
            }

        /** What is typed of it as it reads, a number with its commas. */
        val read: String get() = if (letters) text else text.replace(Thousands, ",")

        companion object {
            val LETTERS = 'A'..'Z'

            /** Stands for the Batman symbol, which is no character. */
            const val BAT = '^'
            const val LONGEST = 100

            /** Before every three digits that end a number, but at its start. */
            private val Thousands = Regex("""\B(?=(\d{3})+$)""")

            /** All that a keyboard with these [signs] has, besides a space. */
            fun keys(signs: String): List<Char> = LETTERS + signs.toList()

            /** [text] as it reads where it is not drawn. */
            fun readable(text: String): String = text.replace("$BAT", "🦇")
        }
    }
}

/** What a table has besides the game, which using is a move in a game that makes it part of play, as Mao penalizes it. */
enum class Feature {
    /** Saying anything to the table. */
    CHAT,

    /** Opening how the game is played, which a game offers every seat until it is over, or never. */
    GUIDE,
}

/** What a seat sets aside for its next turn: a move, or a few that are made one after another, each as it is offered, as a shot aimed and then fired. */
@Serializable
data class Premove(val moves: List<Move>) {
    constructor(move: Move) : this(listOf(move))

    init {
        require(moves.isNotEmpty()) { "A premove of nothing" }
    }

    /** What is touched to set it aside, and what a turn has to offer for any of it to be made. */
    val first: Move get() = moves.first()

    /** With [move] first, as a seat makes that of what [first] offers. */
    fun startingWith(move: Move): Premove = Premove(listOf(move) + moves.drop(1))

    /** Whether a seat that is listed this may set [other] aside. */
    fun covers(other: Premove): Boolean = first.covers(other.first) && startingWith(other.first) == other
}

/** That at least [count] dice show [face], or that so many tricks will be taken, with any [suit] it names as trump. */
@Serializable
data class Bid(val count: Int, val face: Int? = null, val suit: Suit? = null) {
    init {
        require(count > 0 && (face == null || suit == null && face in Die.faces)) { "Nobody bids $this" }
    }

    /** Whether only their counts differ. */
    fun isLike(other: Bid): Boolean = copy(count = other.count) == other
}
