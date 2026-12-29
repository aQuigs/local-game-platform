package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.shuffledTogether
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.games.fs.Fs.BURIED
import com.sqftware.gamenight.games.fs.Fs.PLAYERS_CHOOSE
import com.sqftware.gamenight.games.fs.Fs.PRIZE
import com.sqftware.gamenight.games.fs.Fs.RANDOM
import com.sqftware.gamenight.games.fs.Fs.REST_BURIED
import com.sqftware.gamenight.games.fs.Fs.SWAP
import com.sqftware.gamenight.games.fs.Fs.buriedCards
import com.sqftware.gamenight.games.fs.Fs.callAnswer
import com.sqftware.gamenight.games.fs.Fs.callAsk
import com.sqftware.gamenight.games.fs.Fs.callDraw
import com.sqftware.gamenight.games.fs.Fs.dummyHand
import com.sqftware.gamenight.games.fs.Fs.endsAfter
import com.sqftware.gamenight.games.fs.Fs.fishingScores
import com.sqftware.gamenight.games.fs.Fs.hiding
import com.sqftware.gamenight.games.fs.Fs.shortSets
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val pack = rules.pack
    val group = pack.group
    val calls = Calls(rules)
    val jokers = rules.cards.count { it.group == Rank.JOKER }
    val setsGoBack = rules[endsAfter] != endsAfter.default

    return listOfNotNull(
        Lesson("It's Go Fish, but you can lie. Score the most points by collecting sets.${shuffledTogether(rules[Fs.decks])}"),
        Lesson(
            "A set is ${pack.set}, and each card in it is a point.${if (rules[Fs.decks] > 1) " Two of the same card can be in one." else ""} At any time on your turn, even just after you go fish, you can lay a set down: pick its cards, then tap Lay down or your laid pile.",
            title = "Sets",
            shows = calls.set,
        ),
        when (rules[buriedCards]) {
            PLAYERS_CHOOSE -> "With two players, you're dealt $BURIED extra cards. Before anyone asks, bury $BURIED of your cards face down: pick them, then tap Bury. " +
                "Nobody sees what was buried, even their own, until the game is over, so a set may never be complete."
            RANDOM -> "With two players, ${pack.buried} random cards from the deck are buried face down before anyone asks. Nobody sees them until the game is over, so a set may never be complete."
            else -> null
        }?.let { Lesson(it) },
        if (rules[buriedCards] == buriedCards.default || !rules[shortSets]) null else Lesson(
            "Since a set may never be complete, you can lay down all you have of a $group even short of a set: pick them, then tap $REST_BURIED. It's right only if the other player${if (rules[dummyHand] == dummyHand.default) "" else ", the dummy hand"} and the deck have none. The pictures show their hand.",
            title = REST_BURIED,
            shows = calls.rest,
        ),
        if (jokers == 0) null else Lesson(
            "$jokers jokers are wild: they stand for any cards of a set that has a real one. " +
                (if (setsGoBack) "" else "On your turn, you can take a joker from any laid set for the real card: pick that, then tap $SWAP. ") +
                "In your hand, a joker is no $group: nobody can ask for one, and a hand of nothing else counts as empty.",
            title = "Jokers",
            shows = calls.joker,
        ),
        if (rules[dummyHand] == dummyHand.default) null else Lesson(
            "With two players, ${pack.handSize(2)} more cards lie face down as a dummy hand, which never takes a turn. You can ask it as you would a player, and it always gives all it has. " +
                "But if you have none of that $group yourself, the other player can call FS before it answers. Once it's empty, the game goes on.",
            title = "The dummy hand",
        ),
        Lesson(
            "On your turn, ask another player for a $group, even one you don't have: choose the $group, then tap the player. You can't ask the same player for the same $group twice in a row.",
            title = "Your turn",
        ),
        Lesson(
            "If you're asked, give all, some or none of your cards of that $group. If the player who asked is given any cards, they go again. " +
                "If not, they go fish: they draw a card, then say whether it's what they asked for. If they say it is, they go again.",
        ),
        Lesson("${pack.glimpse}, hide it before anyone peeks, or the first who does sees it. If someone peeks after you've hidden it, you draw another card.").takeIf { rules[hiding] },
        Lesson("When a player asks you for ${calls.asked}, say, and you think they have none themselves, call FS before you answer. The pictures show their hand.", title = "FS on the ask", shows = calls.ask),
        Lesson("When you've asked a player for ${calls.asked} and think they didn't give you all of theirs, call FS. The pictures show what they still hold.", title = "FS on the answer", shows = calls.answer),
        Lesson(
            "If you think a player who went fishing lied about the card they drew, shown here, call FS, whoever's turn it is. You can until the next player asks or, if the one who drew goes again, until they're answered.",
            title = "FS on the draw",
            shows = calls.draw,
        ),
        Lesson(
            "Once the deck runs out, each card you would have drawn is half a bonus point instead${if (rules[fishingScores]) "" else ", except when you go fish"}. " +
                (if (setsGoBack) "Each set you lay down scores, then goes back into the deck, which is shuffled. The game is over once players have laid ${rules[endsAfter]} sets in all. If you run out of cards before that, you draw a new hand, but if the deck is empty too, the game is over." else
                    "The game is over when any player's hand is empty. Any set you haven't laid down scores nothing, except one you complete by taking a player's last card: you lay that down first."),
            title = "The end",
        ),
    )
}

/** Pictures of each call of yours, right and wrong, as the game takes it. */
private class Calls(private val rules: Rules) {
    private val you = Seat(0)
    private val other = Seat(1)

    private val pack = rules.pack
    private val groups = pack.cards.groupBy { it.group }.values.toList()

    /** What is asked for: 5s or orange properties. */
    private val wanted = groups[3]
    private val group = wanted.first().group
    val asked = group.plural

    private val without = listOf(groups[7][0], groups[1][1], groups[5][0])
    private val with = without.take(2) + wanted[1]

    val set = Illustration(listOf(Scene(row(wanted.take(pack.setSize(group))))), "A set of $asked.")

    val joker get() = Illustration(listOf(Scene(row(wanted.take(pack.setSize(group) - 1) + twoJokers.first()))), "A set of $asked with a joker.")

    val ask = called(
        scene(without, "The player who asked has no $asked: you draw $PRIZE cards, and their turn is over.", callAsk) { copy(turn = other, step = Step.Answering(Ask(Fs.hand(you), group))) },
        scene(with, "The player who asked does have $asked: they draw $PRIZE, and you still have to answer.", callAsk) { copy(turn = other, step = Step.Answering(Ask(Fs.hand(you), group))) },
    )

    val answer = called(
        scene(with, "The player you asked kept ${group.counted(1)} back: you get the rest, draw a card for each one, and go again.", callAnswer) { copy(step = Step.Weighing(Ask(Fs.hand(other), group), given = 0)) },
        scene(without, "The player you asked kept none back: you return what you got, they draw $PRIZE cards, and your turn is over.", callAnswer) { copy(step = Step.Weighing(Ask(Fs.hand(other), group), given = 0)) },
    )

    val draw = called(
        fished(without.first(), caught = true, "The player who drew said it was ${group.counted(1)}: you draw $PRIZE cards, and their turn is over."),
        fished(wanted[1], caught = false, "The player who drew said it wasn't ${group.counted(1)}: you take it."),
        fished(wanted[1], caught = true, "The player who drew said it was ${group.counted(1)}, and it is: they draw $PRIZE cards."),
    )

    val rest get() = called(claimed(without, "They have no $asked: yours are laid down, a point each."), claimed(with, "They have ${group.counted(1)}: they get yours."))

    /** What comes of saying that the rest of yours are buried when the other player holds this, and nothing of them is in the deck. */
    private fun claimed(held: List<Piece>, says: String): Scene {
        val yours = (wanted - wanted[1]).take(pack.setSize(group) - 1)
        val state = Fs.deal(hands = listOf(yours, held), rules = rules.with(buriedCards, RANDOM).with(shortSets, true))
        val claim = Fs.choices(state, you).single { (it.move as? Move.Play)?.word == REST_BURIED }

        return Scene(row(held), says, isAllowed = claim.effect(claim.move).table[Fs.sets(you)].isNotEmpty())
    }

    private fun fished(card: Piece, caught: Boolean, says: String) = scene(listOf(card), says, callDraw) { copy(claim = Claim(other, group, card, caught)) }

    /** What comes of a [call] of yours when the other player holds this, once the game [stands] so. */
    private fun scene(held: List<Piece>, says: String, call: Move, stands: FsState.() -> FsState): Scene {
        val state = Fs.deal(hands = listOf(without, held), deck = pack.cards - held.toSet(), rules.with(buriedCards, buriedCards.default)).stands()
        val called = Fs.choices(state, you).single { it.move == call }.effect(call)
        val due = checkNotNull(Fs.onward(called)).settling?.dues?.first()

        return Scene(row(held), says, isAllowed = if (due is Due.Giving) due.to == you else due?.seat == you)
    }

    private fun called(vararg scenes: Scene) = Illustration(scenes.toList(), scenes.joinToString(" ") { "${if (it.isAllowed == true) "Right" else "Wrong"}: ${it.caption}" })

    private fun row(cards: List<Piece>) = laid(cards, kind = pack.kind)
}
