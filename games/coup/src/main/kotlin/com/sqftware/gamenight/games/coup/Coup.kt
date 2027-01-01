package com.sqftware.gamenight.games.coup

import com.sqftware.gamenight.cards.DeckGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.PileOf
import com.sqftware.gamenight.cards.TableOf
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Coin
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toggled
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/**
 * What a seat can do in its turn, as a [button] for it reads and as everyone is [told] of it, and then of the [deed] once its claim
 * stands. It takes up to so many [coins] or has a [cost], and [draws] so many cards to choose from. It may be done to whoever is asked for with [aim], or then to its
 * own seat [alone], may [claim] a card, and may be blocked by a claim to any of [blockers]. One that [isReform] comes with [Coup.reformation]: its cost goes to the
 * reserve and not to the treasury, and it may be done to one's own side.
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
    val draws: Int = 0,
    val alone: Action? = null,
    val isReform: Boolean = false,
) {
    INCOME("Income +1", "takes income", coins = 1),
    FOREIGN_AID("Foreign aid +2", "asks for 2 coins of foreign aid", coins = 2, blockers = listOf(Print.DUKE)),
    TAX("Duke +3", "claims the Duke, to take 3 coins", coins = 3, claim = Print.DUKE),
    STEAL("Captain +2", "claims the Captain, to steal from", coins = 2, aim = "Steal from whom?", claim = Print.CAPTAIN, blockers = listOf(Print.CAPTAIN, Print.AMBASSADOR, Print.INQUISITOR), deed = "is stealing from"),
    EXCHANGE("Ambassador", "claims the Ambassador, to swap cards", claim = Print.AMBASSADOR, draws = 2),
    SWAP("Swap a card", "claims the Inquisitor, to swap a card", claim = Print.INQUISITOR, draws = 1),
    EXAMINE("Inquisitor", "claims the Inquisitor, to look at a card of", aim = "Whose card?", claim = Print.INQUISITOR, alone = SWAP),
    ASSASSINATE("Assassin −3", "claims the Assassin, to kill", cost = 3, aim = "Assassinate whom?", claim = Print.ASSASSIN, blockers = listOf(Print.CONTESSA), deed = "sends the Assassin after"),
    SWITCH("Yourself −1", "switches sides", cost = 1, isReform = true),
    CONVERT("Convert", "converts", cost = 2, aim = "Others cost 2", alone = SWITCH, isReform = true),
    EMBEZZLE("Embezzle", "claims to have no Duke, to take the reserve", claim = Print.DUKE, isReform = true),
    COUP("Coup −7", "launches a coup against", cost = 7, aim = "A coup against whom?"),
}

/** That [seat] has a [card], or that it has none where that is to embezzle. */
@Serializable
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
@Serializable
sealed interface Stage {
    /** For the seat in turn to choose what it does. */
    @Serializable
    data object Choosing : Stage

    @Serializable
    data class Aiming(val action: Action) : Stage

    /** For all who may object to it, but for those who have [allowed] it. */
    @Serializable
    data class Objecting(val allowed: Set<Seat> = emptySet()) : Stage

    /** For whoever made the claim to turn up a card: the one claimed, or else one to lose. Or all they have, where they claimed to lack one. */
    @Serializable
    data class Proving(val challenger: Seat) : Stage

    /** For everyone to have seen that it was the one claimed, or that none of so many [cards] was. */
    @Serializable
    data class Proven(val challenger: Seat, val cards: Int = 1) : Stage

    /** For everyone to have seen those go, or their replacements would seem to be the same cards. */
    @Serializable
    data class PutBack(val challenger: Seat, val cards: Int = 1) : Stage

    @Serializable
    data class Losing(val seat: Seat, val upshot: Upshot) : Stage

    /** For everyone to have seen what was lost. */
    @Serializable
    data class Lost(val upshot: Upshot) : Stage

    /** For the seat in turn to put back as many cards as it drew. */
    @Serializable
    data object Swapping : Stage

    /** For the target to choose which card the Inquisitor sees. */
    @Serializable
    data object Showing : Stage

    /** For the Inquisitor to have seen it, and to say whether it is swapped. */
    @Serializable
    data object Examining : Stage
}

@Serializable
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
    val rules: Rules = Rules.DEFAULT,
    /** Those on the side of the government in a [Coup.reformation]. All others are for reform. */
    val loyalists: Set<Seat> = emptySet(),
)

/** Coup: be the last with a card left, by claiming to have whichever would help. */
object Coup : DeckGame<CoupState, Piece> {
    override val name = "Coup"
    override val overview = "Bluff your way through a corrupt court. Claim to be any character you like to take coins or lives, but if you're caught lying, you lose a card."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = CoupState.serializer()
    override val players = 2..MOST_SEATED
    override val usualMost = 10
    override val category = GameCategory.SOCIAL
    override val inPlay get() = recorded
    override val playedWith = Deck.COURT
    override val wire = 303
    override val hasHands = true
    override val takesTurns = false

    /** Its expansion, which sets two sides against each other. */
    val reformation = RuleOption.Switch("coup.reformation", "Reformation", default = false, before = Before.As(false))

    val inquisitor = RuleOption.Switch("coup.inquisitor", "Inquisitor", default = false, before = Before.As(false))

    override val options = listOf(reformation, inquisitor)

    private const val DEALT = 2
    internal const val TOO_RICH = 10

    internal fun characters(rules: Rules) = listOf(Print.DUKE, Print.ASSASSIN, Print.CAPTAIN, if (rules[inquisitor]) Print.INQUISITOR else Print.AMBASSADOR, Print.CONTESSA)

    /** Three of each card, or more for more [players], as its expansion has it: four for 7 or 8, and five for 9 or 10. */
    internal fun court(players: Int, rules: Rules) = characters(rules).flatMap { print -> List(maxOf(3, (players + 1) / 2)) { PrintedCard(print) } }

    /** Enough that the treasury is never empty while nobody can pay for a coup, unless much of it is in the [reserve]. */
    internal fun coinsFor(players: Int) = maxOf(50, players * TOO_RICH)

    override fun howToPlay(rules: Rules) = lessons(rules)

    val deck = PileId("deck")
    val treasury = PileId("treasury")

    /** What was paid to convert someone, for whoever embezzles it. */
    val reserve = PileId("reserve")

    fun hand(seat: Seat) = PileId("hand", seat)
    fun lost(seat: Seat) = PileId("lost", seat)
    fun purse(seat: Seat) = PileId("purse", seat)
    fun allegiance(seat: Seat) = PileId("allegiance", seat)

    /** Where [seat], as the Inquisitor, looks at another's card. */
    fun examined(seat: Seat) = PileId("examined", seat)

    override fun start(players: Int, rules: Rules, seed: Long): CoupState {
        val random = Random(seed)
        val cards = court(players, rules).shuffled(random)
        val first = seats(players).random(random)
        // Against only one other, going first is worth a coin
        val purses = seats(players).map { if (players == 2 && it == first) 1 else 2 }

        // Sides go by turns around the table from whoever starts
        fun loyalists() = (random.nextInt(2) until players step 2).map { first.after(players, steps = it) }.toSet()

        return deal(cards.chunked(DEALT).take(players), cards.drop(players * DEALT), purses, first, random.nextLong(), rules, if (rules[reformation]) loyalists() else emptySet())
    }

    /** A game from cards and coins as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<PrintedCard>>, deck: List<PrintedCard>, purses: List<Int> = hands.map { 2 }, turn: Seat = Seat(0), seed: Long = 0, rules: Rules = Rules.DEFAULT, loyalists: Set<Seat> = emptySet()): CoupState {
        fun coins(count: Int, label: String = "") = PileOf<Piece>(List(count) { Coin }, Faces.UP, label, PileLayout.LOOSE, kind = PieceKind.COIN)

        val piles = buildMap<PileId, PileOf<Piece>> {
            put(Coup.deck, PileOf(deck, Faces.DOWN, "Court"))
            put(treasury, coins(coinsFor(hands.size) - purses.sum(), "Treasury"))
            if (rules[reformation]) put(reserve, coins(0, "Reserve"))
            for (seat in seats(hands.size)) {
                put(lost(seat), PileOf(emptyList(), Faces.UP, "", PileLayout.ROW))
                put(hand(seat), PileOf(hands[seat.index], Faces.DOWN, "", PileLayout.SPREAD, peekers = setOf(seat)))
                put(purse(seat), coins(purses[seat.index]))
                if (rules[inquisitor]) put(examined(seat), PileOf(emptyList(), Faces.DOWN, "", PileLayout.ROW, peekers = setOf(seat)))
            }
        }

        return CoupState(TableOf(piles), Contenders(hands.size), turn, seed, rules = rules, loyalists = loyalists)
    }

    override fun table(state: CoupState) = state.table

    override fun notice(state: CoupState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    /** An empty place at a seat would take room from what lies at the others, but what is soon filled keeps its own. */
    override fun view(state: CoupState, seat: Seat): TableView {
        val view = super.view(state, seat)
        val kept = state.contenders.stillIn.flatMapTo(mutableSetOf(lost(seat))) { listOf(hand(it), purse(it)) } + listOfNotNull(examined(state.turn).takeIf { state.stage == Stage.Showing })

        val out = state.contenders.out.flatten().map(::lost)
        val piles = view.piles.filter { it.id.seat == null || it.pieces.isNotEmpty() || it.id in kept }

        return view.copy(piles = piles.map { if (it.id in out) it.copy(faded = it.pieces.indices.toSet()) else it } + state.allegiances, ask = state.ask(seat))
    }

    /** The two-sided card before each seat still in, which is no part of the court. */
    private val CoupState.allegiances get() = if (rules[reformation]) contenders.stillIn.map { PileView(allegiance(it), "", PileLayout.ROW, listOf(PrintedCard(side(it))), deck = playedWith) } else emptyList()

    private fun CoupState.ask(seat: Seat): String = when (stage) {
        Stage.Choosing if coins(turn) >= TOO_RICH -> "With $TOO_RICH coins, you must launch a coup"
        is Stage.Aiming -> stage.action.aim.orEmpty()
        is Stage.Objecting if claim != null -> "Believe ${claim.seat.named}?${if (!isBlocked && blocks(seat).isNotEmpty()) " You can still block" else ""}"
        is Stage.Objecting -> "Block it?"
        is Stage.Proving -> if (isDenial) "Lose a card, or show them all" else "Show the ${claim?.card?.word}, or lose a card"
        is Stage.Losing -> "Choose a card to lose"
        Stage.Swapping -> "Choose ${if (drawn == 1) "a card" else "$drawn cards"} to put back"
        Stage.Showing -> "Choose a card to show ${turn.named}"
        Stage.Examining -> "Peek at the card"
        else -> ""
    }

    override fun isStudied(state: CoupState) = false

    /** Once everyone has seen the last card lost. */
    override fun outcome(state: CoupState): Outcome? = state.contenders.outcome.takeUnless { state.stage is Stage.Lost }

    override val stats: Stats<CoupState> = Stats(
        count("Bluffs") { seat -> claimed(seat) != null && after.isBluff },
        count("Caught bluffing") { seat -> isUnproven && before.isBluff && before.claim?.seat == seat },
        count("Challenges won") { seat -> isUnproven && before.challenger == seat },
        count("Challenges lost") { seat -> after.stage is Stage.Proven && before.challenger == seat },
        count("Blocks") { seat -> claimed(seat) != null && after.isBlocked },
        gained("Coins stolen", Action.STEAL),
        gained("Coins embezzled", Action.EMBEZZLE),
        count("Conversions") { seat -> before.turn == seat && after.loyalists != before.loyalists },
        count("Cards knocked out") { seat -> before.turn == seat && before.isHit && after.stage is Stage.Lost },
        totals = listOf(Total("turn") { if (after.turn != before.turn || outcome(after) != null) 1 else 0 }),
    )

    private fun gained(label: String, by: Action): Stat<CoupState> = sum(label) { seat -> if (before.action == by && before.turn == seat) added { it.coins(seat) }.coerceAtLeast(0) else 0 }

    /** The card that [seat] says it has with this, if it does. */
    private fun Change<CoupState>.claimed(seat: Seat): Print? = after.claim?.takeIf { before.claim == null && it.seat == seat }?.card

    /** As it is for a bluff, and for whoever would sooner lose another card than show the one they claimed. */
    private val Change<CoupState>.isUnproven get() = before.stage is Stage.Proving && after.stage is Stage.Lost

    /** Whether the claim there is is to have no such card. */
    private val CoupState.isDenial get() = action == Action.EMBEZZLE

    private val CoupState.isBluff get() = claim != null && (PrintedCard(claim.card) in table[hand(claim.seat)]) == isDenial

    private val CoupState.challenger get() = (stage as? Stage.Proving)?.challenger

    /** Whether a coup or an assassination is to cost its target a card, and not a wrong challenge of theirs, after which they may still block. */
    private val CoupState.isHit get() = stage is Stage.Losing && stage.seat == target && stage.upshot == Upshot.OVER

    override fun choices(state: CoupState, seat: Seat): List<Choice<CoupState>> = with(state) {
        when (stage) {
            is Stage.Objecting if seat in objectors - stage.allowed -> objections(seat, stage.allowed)
            is Stage.Proving if seat == claim?.seat -> if (isDenial) disproving(seat, stage.challenger) else giving(seat, "Turn up") { proved(listOf(it), stage.challenger) }
            is Stage.Losing if seat == stage.seat -> giving(seat, "Lose this card") { lost(seat, it, stage.upshot) }
            Stage.Choosing if seat == turn -> offered.map { action -> Move.Say(action.button).then { chosen(action) } }
            is Stage.Aiming if seat == turn -> aimed(stage.action)
            Stage.Swapping if seat == turn -> swaps()
            Stage.Showing if seat == target -> giving(seat, "Show this card", examined(turn)) { shown(seat, it) }
            Stage.Examining if seat == turn -> listOf(Move.Say("Have it swapped").then { examined(isSwapped = true) }, Move.Say("Hand it back").then { examined(isSwapped = false) })
            else -> emptyList()
        }
    }

    override fun onward(state: CoupState): CoupState? = with(state) {
        when (stage) {
            is Stage.Proven -> putBack(stage)
            is Stage.PutBack -> replaced(stage)
            // The winner shows what they had
            is Stage.Lost -> if (contenders.outcome == null) after(stage.upshot) else copy(table = table.turned(hand(contenders.stillIn.single()), Faces.UP), stage = Stage.Choosing)
            // With one card left there is nothing to choose
            is Stage.Losing if table[hand(stage.seat)].size == 1 -> lost(stage.seat, 0, stage.upshot)
            Stage.Showing if table[hand(checkNotNull(target))].size == 1 -> shown(target, 0)
            else -> null
        }
    }

    override fun pause(state: CoupState) = if (state.stage is Stage.Lost || state.stage is Stage.Proven) 2.seconds else 1.seconds

    private fun CoupState.coins(seat: Seat) = table[purse(seat)].size

    private fun CoupState.side(seat: Seat) = if (seat in loyalists) Print.LOYALIST else Print.REFORMIST

    /** Whether [one] may act against [other], as anyone may once only one side is left. */
    private fun CoupState.areRivals(one: Seat, other: Seat) = loyalists.isEmpty() || side(one) != side(other) || contenders.stillIn.all { side(it) == side(one) }

    /** What there is to choose from by these rules, but for what is done [alone][Action.alone] and offered only then. */
    private val CoupState.offered get() = (Action.entries - Action.entries.mapNotNull { it.alone }.toSet()).filter { isPlayed(it) && canAfford(it) }

    private fun CoupState.isPlayed(action: Action) =
        if (action.isReform) rules[reformation] && (action != Action.EMBEZZLE || table[reserve].isNotEmpty()) else action.claim == null || action.claim in characters(rules)

    private fun CoupState.targets(action: Action) = (contenders.stillIn - turn).filter {
        action.aim != null && coins(turn) >= action.cost && (action.isReform || areRivals(turn, it)) && (action != Action.STEAL || coins(it) > 0)
    }.inTurnAfter(turn)

    /** What is done [alone][Action.alone] costs no more, and needs nobody else. */
    private fun CoupState.canAfford(action: Action) = (action.alone ?: action).let { least ->
        coins(turn) >= least.cost && (action == Action.COUP || coins(turn) < TOO_RICH) && (least.aim == null || targets(action).isNotEmpty())
    }

    /** Asks whom where there is a choice. Also before anything is paid while several others are left, though only one be a target, for a tap that never said who not to cost it. */
    private fun CoupState.chosen(action: Action): CoupState {
        val targets = targets(action)
        val asks = targets.size > 1 || action.alone != null || action.cost > 0 && contenders.stillIn.size > 2

        return if (asks) copy(stage = Stage.Aiming(action), notice = null) else begun(action, targets.singleOrNull())
    }

    private fun CoupState.aimed(action: Action): List<Choice<CoupState>> =
        targets(action).map { target -> Move.Point(target).then { begun(action, target) } } +
            Move.Say("Never mind").then { copy(stage = Stage.Choosing) } +
            listOfNotNull(action.alone?.let { alone -> Move.Say(alone.button).then { begun(alone, target = null) } })

    private fun CoupState.begun(action: Action, target: Seat?): CoupState = copy(
        table = table.moveTop(purse(turn), action.cost, if (action.isReform) reserve else treasury),
        action = action,
        target = target,
        claim = action.claim?.let { Claim(turn, it) },
    ).facing()

    /** The action, once nobody is left who may object to it. */
    private fun CoupState.facing(): CoupState = if (objectors.isEmpty()) happened() else copy(stage = Stage.Objecting(), notice = told)

    /** Whether the claim there is was made to block the action. */
    private val CoupState.isBlocked get() = claim != null && claim.seat != turn

    private val CoupState.told get() = Notice(listOfNotNull(if (claim != null) action?.told else action?.deed, target?.named).joinToString(" "), turn)

    /** Whoever may challenge the claim there is, or else block the action. */
    private val CoupState.objectors: Set<Seat> get() = contenders.stillIn.filterTo(mutableSetOf()) { if (claim != null) it != claim.seat else blocks(it).isNotEmpty() }

    /** What [seat] may claim to have, to block the action. */
    private fun CoupState.blocks(seat: Seat): List<Print> = if (seat == turn || seat != (target ?: seat) || !areRivals(seat, turn)) emptyList() else action?.blockers.orEmpty().filter { it in characters(rules) }

    private fun CoupState.objections(seat: Seat, allowed: Set<Seat>): List<Choice<CoupState>> {
        val no = if (claim != null) {
            val what = if (isDenial) "${claim.seat.named} to show no ${claim.card.word}" else "${claim.seat.named}'s ${claim.card.word}"

            listOf(Move.Say("Challenge").then(claim) { copy(stage = Stage.Proving(seat), notice = Notice("challenges $what", seat)) })
        } else {
            blocks(seat).map { card ->
                Move.Say("Block as ${card.word}").then(action) { copy(stage = Stage.Objecting(), claim = Claim(seat, card), notice = Notice("claims the ${card.word}, to block ${turn.named}", seat)) }
            }
        }

        return no + Move.Say(if (claim != null) "Believe" else "Allow").then(isPassing = true) { allowedBy(allowed + seat) }
    }

    private fun CoupState.allowedBy(seats: Set<Seat>) = when {
        seats != objectors -> copy(stage = Stage.Objecting(seats))
        isBlocked -> over(Notice("is blocked", turn))
        claim != null -> copy(claim = null).facing()
        else -> happened()
    }

    /** To give up any one card of a hand. */
    private fun CoupState.giving(seat: Seat, word: String, to: PileId = lost(seat), given: (position: Int) -> CoupState) =
        table[hand(seat)].indices.map { position -> Move.Play(hand(seat), listOf(position), to, word = word).then { given(position) } }

    /** To show a whole hand without the card, or give in and lose one. What is offered is the same whether it is there, or it would tell anyone looking on. */
    private fun CoupState.disproving(seat: Seat, challenger: Seat): List<Choice<CoupState>> =
        giving(seat, "Lose this card") { lost(seat, it, Upshot.CALLED_OFF, "gives in, and loses") } + Move.Say("Show my cards").then { proved(table[hand(seat)].indices.toList(), challenger) }

    /** Whoever made the claim turns up the cards at [positions], which bear it out or not. */
    private fun CoupState.proved(positions: List<Int>, challenger: Seat): CoupState {
        val (seat, card) = checkNotNull(claim)
        val found = positions.find { table[hand(seat)][it] == PrintedCard(card) }

        return if ((found == null) == isDenial) {
            copy(table = table.move(hand(seat), positions, lost(seat)), stage = Stage.Proven(challenger, positions.size), notice = Notice("has ${if (isDenial) "no" else "the"} ${card.word}!", seat, Sound.CHEER))
        } else {
            lost(seat, found ?: positions.single(), if (isBlocked) Upshot.HAPPENS else Upshot.CALLED_OFF, "bluffed, and loses", Sound.BUST)
        }
    }

    /** Puts back what proved a claim, now that everyone knows of it. */
    private fun CoupState.putBack(proven: Stage.Proven) = copy(table = table.moveTop(lost(checkNotNull(claim).seat), proven.cards, deck), stage = Stage.PutBack(proven.challenger, proven.cards)).shuffled()

    private fun CoupState.replaced(putBack: Stage.PutBack): CoupState {
        val challenger = putBack.challenger
        val table = table.moveTop(deck, putBack.cards, hand(checkNotNull(claim).seat))

        return copy(table = table, stage = Stage.Losing(challenger, if (isBlocked) Upshot.OVER else Upshot.MAY_BE_BLOCKED), claim = null, notice = Notice("was wrong, and loses a card", challenger))
    }

    private fun CoupState.shuffled() = table.shuffled(deck, seed).let { (table, seed) -> copy(table = table, seed = seed) }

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

        Action.EMBEZZLE -> paid(reserve, table[reserve].size, "embezzles")

        Action.EXCHANGE, Action.SWAP -> copy(table = table.moveTop(deck, drawn, hand(turn)), stage = Stage.Swapping, notice = Notice("draws ${if (drawn == 1) "a card" else "$drawn cards"} from the court", turn))

        Action.EXAMINE -> checkNotNull(target).let { if (it in contenders.stillIn) copy(stage = Stage.Showing, notice = Notice("has to show ${turn.named} a card", it)) else over(notice) }

        Action.SWITCH -> converted(turn)
        Action.CONVERT -> converted(checkNotNull(target))

        Action.ASSASSINATE, Action.COUP -> checkNotNull(target).let { if (it in contenders.stillIn) copy(stage = Stage.Losing(it, Upshot.OVER), notice = told) else over(notice) }
    }

    /** As many of [most] coins as there are. */
    private fun CoupState.paid(from: PileId, most: Int, how: String, whence: String = ""): CoupState {
        val count = minOf(most, table[from].size)

        return copy(table = table.moveTop(from, count, purse(turn))).over(Notice("$how $count ${if (count == 1) "coin" else "coins"}$whence", turn))
    }

    private fun CoupState.converted(seat: Seat): CoupState {
        val converted = copy(loyalists = loyalists.toggled(seat))
        val side = "the ${converted.side(seat).word}s"

        return converted.over(Notice(if (seat == turn) "joins $side" else "converts ${seat.named} to $side", turn))
    }

    private fun CoupState.shown(seat: Seat, position: Int) = copy(table = table.move(hand(seat), listOf(position), examined(turn)), stage = Stage.Examining, notice = Notice("shows ${turn.named} a card", seat))

    /** What the target gets, which is a new card before the one it showed is shuffled in. */
    private fun CoupState.examined(isSwapped: Boolean): CoupState {
        val seat = checkNotNull(target)

        return if (isSwapped) copy(table = table.moveTop(deck, 1, hand(seat)).moveTop(examined(turn), 1, deck)).shuffled().over(Notice("has ${seat.named} swap the card", turn))
        else copy(table = table.moveTop(examined(turn), 1, hand(seat))).over(Notice("hands ${seat.named} the card back", turn))
    }

    private val CoupState.drawn get() = action?.draws ?: 0

    private fun CoupState.swaps() = table[hand(turn)].indices.toList().choose(drawn).map { cards ->
        Move.Play(hand(turn), cards, deck, word = "Put back").then { copy(table = table.move(hand(turn), cards, deck)).shuffled().over(Notice("swaps cards with the court", turn)) }
    }

    /** Only now are the coins of whoever is out swept up, since it may have been to steal some that they went out. */
    private fun CoupState.over(notice: Notice?): CoupState {
        val swept = contenders.out.flatten().fold(table) { table, seat -> table.moveAll(purse(seat), treasury) }

        return CoupState(swept, contenders, contenders.stillIn.inTurnAfter(turn).first(), seed, notice = notice, rules = rules, loyalists = loyalists)
    }
}
