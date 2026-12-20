package com.sqftware.gamenight.games.coup

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Coin
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/**
 * What a seat can do in its turn, as a [button] for it reads and as everyone is [told] of it, and then of the [deed] once its claim
 * stands. It takes up to so many [coins] or has a [cost], may be done to whoever is asked for with [aim], may [claim] a card, and may be blocked by
 * a claim to any of [blockers].
 */
enum class Action(
    val button: String,
    val told: String,
    val coins: Int = 0,
    val cost: Int = 0,
    val aim: String? = null,
    val claim: Print? = null,
    val blockers: List<Print> = emptyList(),
    val deed: String = told,
) {
    INCOME("Income +1", "takes income", coins = 1),
    FOREIGN_AID("Foreign aid +2", "asks for 2 coins of foreign aid", coins = 2, blockers = listOf(Print.DUKE)),
    TAX("Duke +3", "claims the Duke, to take 3 coins", coins = 3, claim = Print.DUKE),
    STEAL("Captain +2", "claims the Captain, to steal from", coins = 2, aim = "Steal from whom?", claim = Print.CAPTAIN, blockers = listOf(Print.CAPTAIN, Print.AMBASSADOR), deed = "is stealing from"),
    EXCHANGE("Ambassador", "claims the Ambassador, to swap cards", claim = Print.AMBASSADOR),
    ASSASSINATE("Assassin −3", "claims the Assassin, to kill", cost = 3, aim = "Assassinate whom?", claim = Print.ASSASSIN, blockers = listOf(Print.CONTESSA), deed = "sends the Assassin after"),
    COUP("Coup −7", "launches a coup against", cost = 7, aim = "A coup against whom?"),
}

/** That [seat] has a [card]. */
data class Claim(val seat: Seat, val card: Print)

/** What becomes of the action once a card has been lost over it. */
enum class Upshot {
    MAY_BE_BLOCKED,
    HAPPENS,

    /** As if it had never been tried. */
    CALLED_OFF,
    OVER,
}

/** What the table waits for. */
sealed interface Stage {
    /** For the seat in turn to choose what it does. */
    data object Choosing : Stage

    data class Aiming(val action: Action) : Stage

    /** For all who may object to it, but for those who have [allowed] it. */
    data class Objecting(val allowed: Set<Seat> = emptySet()) : Stage

    /** For whoever made the claim to turn up a card: the one claimed, or else one to lose. */
    data class Proving(val challenger: Seat) : Stage

    /** For everyone to have seen that it was the one claimed. */
    data class Proven(val challenger: Seat) : Stage

    /** For everyone to have seen it go, or its replacement would seem to be the same card. */
    data class PutBack(val challenger: Seat) : Stage

    data class Losing(val seat: Seat, val upshot: Upshot) : Stage

    /** For everyone to have seen what was lost. */
    data class Lost(val upshot: Upshot) : Stage

    /** For the seat in turn to put back as many cards as it drew. */
    data object Swapping : Stage
}

data class CoupState(
    val table: TableOf<Piece>,
    val contenders: Contenders,
    val turn: Seat,
    /** Feeds the next shuffle. */
    val seed: Long,
    val stage: Stage = Stage.Choosing,
    val action: Action? = null,
    val target: Seat? = null,
    /** The last one made, for the action or to block it, unless it has been proven. */
    val claim: Claim? = null,
    val notice: Notice? = null,
)

/** Coup: be the last with a card left, by claiming to have whichever would help. */
object Coup : DeckGame<CoupState, Piece> {
    override val name = "Coup"
    override val players = 2..6
    override val category = GameCategory.SOCIAL
    override val inPlay = MidGame(18, deal = 1)
    override val playedWith = Deck.COURT
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true
    override val takesTurns = false

    private const val OF_EACH = 3
    private const val DEALT = 2
    private const val DRAWN = 2
    private const val COINS = 50
    private const val TOO_RICH = 10

    internal val court = Print.sheets.getValue(Deck.COURT).flatMap { print -> List(OF_EACH) { PrintedCard(print) } }

    override fun howToPlay(rules: Rules) = paragraphs(
        "Be the last player with a card left. You have two cards face down that only you may look at. When you lose one, it's turned up for good. Lose both, and you're out.",
        "On your turn, take 1 coin of income, or 2 of foreign aid. Or pay 7 for a coup, and a player of your choice loses a card. With 10 coins or more, you have to.",
        "Or claim to have a card, and do what it does. You can bluff! You can also claim one to block what someone else does.",
        "The Duke takes 3 coins, and blocks foreign aid.",
        "The Captain steals 2 coins from another player, and blocks stealing from you.",
        "The Assassin costs 3 coins, even if blocked, and a player of your choice loses a card.",
        "The Ambassador draws two cards from the court, the deck in the middle, and puts two back. It blocks stealing from you, too.",
        "The Contessa blocks an assassination of you.",
        "If you think a claim is a bluff, challenge it: anyone can. Whoever made it turns up a card. If it's the one they claimed, you lose a card of your choice, and they swap theirs for a new one. If it isn't, they lose it, and what they claimed it for doesn't happen.",
    )

    val deck = PileId("deck")
    val treasury = PileId("treasury")

    fun hand(seat: Seat) = PileId("hand", seat)
    fun lost(seat: Seat) = PileId("lost", seat)
    fun purse(seat: Seat) = PileId("purse", seat)

    override fun start(players: Int, rules: Rules, seed: Long): CoupState {
        val random = Random(seed)
        val cards = court.shuffled(random)
        val first = seats(players).random(random)
        // Against only one other, going first is worth a coin
        val purses = seats(players).map { if (players == 2 && it == first) 1 else 2 }

        return deal(cards.chunked(DEALT).take(players), cards.drop(players * DEALT), purses, first, random.nextLong())
    }

    /** A game from cards and coins as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<PrintedCard>>, deck: List<PrintedCard>, purses: List<Int> = hands.map { 2 }, turn: Seat = Seat(0), seed: Long = 0): CoupState {
        fun coins(count: Int, label: String = "") = PileOf<Piece>(List(count) { Coin }, Faces.UP, label, PileLayout.LOOSE, kind = PieceKind.COIN)

        val piles = buildMap<PileId, PileOf<Piece>> {
            put(Coup.deck, PileOf(deck, Faces.DOWN, "Court"))
            put(treasury, coins(COINS - purses.sum(), "Treasury"))
            for (seat in seats(hands.size)) {
                put(lost(seat), PileOf(emptyList(), Faces.UP, "", PileLayout.ROW))
                put(hand(seat), PileOf(hands[seat.index], Faces.DOWN, "", PileLayout.SPREAD, peekers = setOf(seat)))
                put(purse(seat), coins(purses[seat.index]))
            }
        }

        return CoupState(TableOf(piles), Contenders(hands.size), turn, seed)
    }

    override fun table(state: CoupState) = state.table

    override fun notice(state: CoupState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    /** An empty place at a seat would take room from what lies at the others, but what is soon filled keeps its own. */
    override fun view(state: CoupState, seat: Seat): TableView {
        val view = super.view(state, seat)
        val kept = state.contenders.stillIn.flatMap { listOf(hand(it), purse(it)) } + lost(seat)

        val out = state.contenders.out.flatten().map(::lost)
        val piles = view.piles.filter { it.id.seat == null || it.pieces.isNotEmpty() || it.id in kept }

        return view.copy(piles = piles.map { if (it.id in out) it.copy(faded = it.pieces.indices.toSet()) else it }, ask = state.ask(seat))
    }

    private fun CoupState.ask(seat: Seat): String = when (stage) {
        Stage.Choosing if coins(turn) >= TOO_RICH -> "With $TOO_RICH coins, you must launch a coup"
        is Stage.Aiming -> stage.action.aim.orEmpty()
        is Stage.Objecting if claim != null -> "Believe ${claim.seat.named}?${if (!isBlocked && blocks(seat).isNotEmpty()) " You can still block" else ""}"
        is Stage.Objecting -> "Block it?"
        is Stage.Proving -> "Show the ${claim?.card?.word}, or lose a card"
        is Stage.Losing -> "Choose a card to lose"
        Stage.Swapping -> "Choose $DRAWN cards to put back"
        else -> ""
    }

    /** Once everyone has seen the last card lost. */
    override fun outcome(state: CoupState): Outcome? = state.contenders.outcome.takeUnless { state.stage is Stage.Lost }

    override val stats: Stats<CoupState> = Stats(
        count("Bluffs") { seat -> claimed(seat) != null && after.isBluff },
        count("Caught bluffing") { seat -> isUnproven && before.isBluff && before.claim?.seat == seat },
        count("Challenges won") { seat -> isUnproven && before.challenger == seat },
        count("Challenges lost") { seat -> after.stage is Stage.Proven && before.challenger == seat },
        count("Blocks") { seat -> claimed(seat) != null && after.isBlocked },
        sum("Coins stolen") { seat -> if (before.action == Action.STEAL && before.turn == seat) added { it.coins(seat) }.coerceAtLeast(0) else 0 },
        count("Cards knocked out") { seat -> before.turn == seat && before.isHit && after.stage is Stage.Lost },
        totals = listOf(Total("turn") { if (after.turn != before.turn || outcome(after) != null) 1 else 0 }),
    )

    /** The card that [seat] says it has with this, if it does. */
    private fun Change<CoupState>.claimed(seat: Seat): Print? = after.claim?.takeIf { before.claim == null && it.seat == seat }?.card

    /** As it is for a bluff, and for whoever would sooner lose another card than show the one they claimed. */
    private val Change<CoupState>.isUnproven get() = before.stage is Stage.Proving && after.stage is Stage.Lost

    private val CoupState.isBluff get() = claim != null && PrintedCard(claim.card) !in table[hand(claim.seat)]

    private val CoupState.challenger get() = (stage as? Stage.Proving)?.challenger

    /** Whether a coup or an assassination is to cost its target a card, and not a wrong challenge of theirs, after which they may still block. */
    private val CoupState.isHit get() = stage is Stage.Losing && stage.seat == target && stage.upshot == Upshot.OVER

    override fun choices(state: CoupState, seat: Seat): List<Choice<CoupState>> = with(state) {
        when (stage) {
            is Stage.Objecting if seat in objectors - stage.allowed -> objections(seat, stage.allowed)
            is Stage.Proving if seat == claim?.seat -> giving(seat, "Turn up") { proved(it, stage.challenger) }
            is Stage.Losing if seat == stage.seat -> giving(seat, "Lose this card") { lost(seat, it, stage.upshot) }
            Stage.Choosing if seat == turn -> Action.entries.filter { canAfford(it) }.map { action -> Move.Say(action.button).then { chosen(action) } }
            is Stage.Aiming if seat == turn -> targets(stage.action).map { target -> Move.Point(target).then { begun(stage.action, target) } } + Move.Say("Never mind").then { copy(stage = Stage.Choosing) }
            Stage.Swapping if seat == turn -> swaps()
            else -> emptyList()
        }
    }

    override fun onward(state: CoupState): CoupState? = with(state) {
        when (stage) {
            is Stage.Proven -> putBack(stage.challenger)
            is Stage.PutBack -> replaced(stage.challenger)
            // The winner shows what they had
            is Stage.Lost -> if (contenders.outcome == null) after(stage.upshot) else copy(table = table.turned(hand(contenders.stillIn.single()), Faces.UP), stage = Stage.Choosing)
            // With one card left there is nothing to choose
            is Stage.Losing if table[hand(stage.seat)].size == 1 -> lost(stage.seat, 0, stage.upshot)
            else -> null
        }
    }

    override fun pause(state: CoupState) = if (state.stage is Stage.Lost || state.stage is Stage.Proven) 2.seconds else 1.seconds

    private fun CoupState.coins(seat: Seat) = table[purse(seat)].size

    private fun CoupState.targets(action: Action) = (contenders.stillIn - turn).filter { action.aim != null && (action != Action.STEAL || coins(it) > 0) }.inTurnAfter(turn)

    private fun CoupState.canAfford(action: Action) =
        coins(turn) >= action.cost && (action == Action.COUP || coins(turn) < TOO_RICH) && (action.aim == null || targets(action).isNotEmpty())

    private fun CoupState.chosen(action: Action): CoupState {
        val targets = targets(action)

        return if (targets.size > 1) copy(stage = Stage.Aiming(action), notice = null) else begun(action, targets.singleOrNull())
    }

    private fun CoupState.begun(action: Action, target: Seat?): CoupState =
        copy(table = table.moveTop(purse(turn), action.cost, treasury), action = action, target = target, claim = action.claim?.let { Claim(turn, it) }).facing()

    /** The action, once nobody is left who may object to it. */
    private fun CoupState.facing(): CoupState = if (objectors.isEmpty()) happened() else copy(stage = Stage.Objecting(), notice = told)

    /** Whether the claim there is was made to block the action. */
    private val CoupState.isBlocked get() = claim != null && claim.seat != turn

    private val CoupState.told get() = Notice(listOfNotNull(if (claim != null) action?.told else action?.deed, target?.named).joinToString(" "), turn)

    /** Whoever may challenge the claim there is, or else block the action. */
    private val CoupState.objectors: Set<Seat> get() = contenders.stillIn.filterTo(mutableSetOf()) { if (claim != null) it != claim.seat else blocks(it).isNotEmpty() }

    /** What [seat] may claim to have, to block the action. */
    private fun CoupState.blocks(seat: Seat): List<Print> = if (seat == turn || seat != (target ?: seat)) emptyList() else action?.blockers.orEmpty()

    private fun CoupState.objections(seat: Seat, allowed: Set<Seat>): List<Choice<CoupState>> {
        val no = if (claim != null) {
            listOf(Move.Say("Challenge").then(claim) { copy(stage = Stage.Proving(seat), notice = Notice("challenges ${claim.seat.named}'s ${claim.card.word}", seat)) })
        } else {
            blocks(seat).map { card ->
                Move.Say("Block as ${card.word}").then(action) { copy(stage = Stage.Objecting(), claim = Claim(seat, card), notice = Notice("claims the ${card.word}, to block ${turn.named}", seat)) }
            }
        }

        return no + Move.Say(if (claim != null) "Believe" else "Allow").then { allowedBy(allowed + seat) }
    }

    private fun CoupState.allowedBy(seats: Set<Seat>) = when {
        seats != objectors -> copy(stage = Stage.Objecting(seats))
        isBlocked -> over(Notice("is blocked", turn))
        claim != null -> copy(claim = null).facing()
        else -> happened()
    }

    /** To turn up any one card of a hand. */
    private fun CoupState.giving(seat: Seat, word: String, given: (position: Int) -> CoupState) =
        table[hand(seat)].indices.map { position -> Move.Play(hand(seat), listOf(position), lost(seat), word = word).then { given(position) } }

    private fun CoupState.proved(position: Int, challenger: Seat): CoupState {
        val (seat, card) = checkNotNull(claim)

        return if (table[hand(seat)][position] == PrintedCard(card)) {
            copy(table = table.move(hand(seat), listOf(position), lost(seat)), stage = Stage.Proven(challenger), notice = Notice("has the ${card.word}!", seat, Sound.CHEER))
        } else {
            lost(seat, position, if (isBlocked) Upshot.HAPPENS else Upshot.CALLED_OFF, "bluffed, and loses", Sound.BUST)
        }
    }

    /** Puts back the card that proved a claim, now that everyone knows of it. */
    private fun CoupState.putBack(challenger: Seat) = copy(table = table.moveTop(lost(checkNotNull(claim).seat), 1, deck), stage = Stage.PutBack(challenger)).shuffled()

    private fun CoupState.replaced(challenger: Seat): CoupState {
        val table = table.moveTop(deck, 1, hand(checkNotNull(claim).seat))

        return copy(table = table, stage = Stage.Losing(challenger, if (isBlocked) Upshot.OVER else Upshot.MAY_BE_BLOCKED), claim = null, notice = Notice("was wrong, and loses a card", challenger))
    }

    private fun CoupState.shuffled(): CoupState {
        val random = Random(seed)

        return copy(table = table.shuffle(deck, random), seed = random.nextLong())
    }

    private fun CoupState.lost(seat: Seat, position: Int, upshot: Upshot, how: String = "loses", sound: Sound? = null): CoupState {
        val card = table[hand(seat)][position] as PrintedCard
        val isOut = table[hand(seat)].size == 1
        val left = contenders.without(if (isOut) setOf(seat) else emptySet())

        return copy(
            table = table.move(hand(seat), listOf(position), lost(seat)),
            contenders = left,
            stage = Stage.Lost(upshot),
            claim = null,
            notice = Notice("$how the ${card.print.word}${if (isOut) " and is out" else ""}", seat, sound),
        )
    }

    private fun CoupState.after(upshot: Upshot): CoupState = when (upshot) {
        Upshot.MAY_BE_BLOCKED -> facing()
        Upshot.HAPPENS -> happened()
        Upshot.CALLED_OFF -> copy(table = table.moveTop(treasury, checkNotNull(action).cost, purse(turn))).over(notice)
        Upshot.OVER -> over(notice)
    }

    private fun CoupState.happened(): CoupState = when (checkNotNull(action)) {
        Action.INCOME, Action.FOREIGN_AID, Action.TAX -> paid(treasury, action.coins, "takes")

        Action.STEAL -> checkNotNull(target).let { paid(purse(it), action.coins, "steals", " from ${it.named}") }

        Action.EXCHANGE -> copy(table = table.moveTop(deck, DRAWN, hand(turn)), stage = Stage.Swapping, notice = Notice("draws $DRAWN cards from the court", turn))

        Action.ASSASSINATE, Action.COUP -> checkNotNull(target).let { if (it in contenders.stillIn) copy(stage = Stage.Losing(it, Upshot.OVER), notice = told) else over(notice) }
    }

    /** As many of [most] coins as there are. */
    private fun CoupState.paid(from: PileId, most: Int, how: String, whence: String = ""): CoupState {
        val count = minOf(most, table[from].size)

        return copy(table = table.moveTop(from, count, purse(turn))).over(Notice("$how $count ${if (count == 1) "coin" else "coins"}$whence", turn))
    }

    private fun CoupState.swaps() = table[hand(turn)].indices.toList().choose(DRAWN).map { cards ->
        Move.Play(hand(turn), cards, deck, word = "Put back").then { copy(table = table.move(hand(turn), cards, deck)).shuffled().over(Notice("swaps cards with the court", turn)) }
    }

    /** Only now are the coins of whoever is out swept up, since it may have been to steal some that they went out. */
    private fun CoupState.over(notice: Notice?): CoupState {
        val swept = contenders.out.flatten().fold(table) { table, seat -> table.moveAll(purse(seat), treasury) }

        return CoupState(swept, contenders, contenders.stillIn.inTurnAfter(turn).first(), seed, notice = notice)
    }
}
