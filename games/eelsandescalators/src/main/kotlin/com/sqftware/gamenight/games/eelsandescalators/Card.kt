package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.cards.decksFor
import kotlinx.serialization.Serializable

/** One of the three packs that cards are drawn from, each [called] so. */
enum class Pack(val called: String) { BIKINI_BOTTOM("Bikini Bottom"), ESCALATORS("Escalators"), EELS("Eels") }

/** When a card comes into play and for how long, with the small print that says so. */
enum class Timing(val note: String) { KEPT(""), INSTANTLY("Play instantly"), FOR_A_ROUND("Active for one round") }

/**
 * A card with what is printed on it, of which its [pack] has so many [copies]. What each does is in [Doing.happens]. The box holds more of Bikini Bottom, Escalators
 * and Eels than are to be seen in any film or photo of it, so those that are fill the packs up: each as often as leaves the packs as large as its own are.
 */
enum class Card(val pack: Pack, val copies: Int, val words: String, val timing: Timing = Timing.KEPT) {
    DOLPHIN(Pack.BIKINI_BOTTOM, 2, "Slide down the nearest Eel. Make a dolphin noise."),
    LITTER_BOX(Pack.BIKINI_BOTTOM, 2, "You just told Gary that the world is his litter box! Reduce a specific player's total dice roll by three."),
    POOR_OLD_HEART(Pack.BIKINI_BOTTOM, 1, "Mrs. Krabs and her poor old heart! Whenever someone uses a card against another player, the affected player must draw two Bikini Bottom cards. Keep this card on the board until it is activated.", Timing.INSTANTLY),
    PLANKTONS_REVENGE(Pack.BIKINI_BOTTOM, 1, "Plankton's revenge! Instantly send every player back to the start."),
    COLLISION(Pack.BIKINI_BOTTOM, 2, "If you land on another player's space or another player lands on your space, roll the dice and move them backward or forward that many spaces."),
    EELS_FOR_THE_REST(Pack.BIKINI_BOTTOM, 1, "Every player not in first place may move one Eel anywhere on the board. If you move the Eel to another player's space, they slide down instantly.", Timing.INSTANTLY),
    EELS_TO_ESCALATORS(Pack.BIKINI_BOTTOM, 2, "If a player rolls two Eels, play this card to turn the dice into two Escalators before they move."),
    GAME_OVER(Pack.BIKINI_BOTTOM, 1, "Game over for everyone! Restart the game, and send everyone back to the start."),
    HIYA(Pack.BIKINI_BOTTOM, 2, "“HIYA!” Block any card or dice effect played on you."),
    LOST_EEL(Pack.BIKINI_BOTTOM, 2, "An Eel is separated from its family. Remove it from the board. After any player rolls two Eels, they return the Eel to any space."),
    RIDE_UP(Pack.BIKINI_BOTTOM, 2, "Ride up the nearest Escalator."),
    SCREECH(Pack.BIKINI_BOTTOM, 2, "Ooooo Eels! Slide down the nearest Eel. Time to yell your best eel screech for every player."),
    VISIT(Pack.BIKINI_BOTTOM, 2, "Move to another player's space."),
    TOUGH_LUCK(Pack.BIKINI_BOTTOM, 2, "Tough luck! You slide down the two nearest Eels in a row!"),
    TOO_BAD(Pack.BIKINI_BOTTOM, 2, "“Too bad.” If you pass another player, you may make them lose their next turn."),
    OUT_OF_ORDER(Pack.BIKINI_BOTTOM, 2, "Make an Escalator go out of service. Remove it from the board. After any player rolls two Escalators, they return the Escalator to any space."),
    RIDE_AND_DRAW(Pack.BIKINI_BOTTOM, 2, "Ride up the nearest Escalator, and draw an Escalator card!"),
    SWAP_PLACES(Pack.BIKINI_BOTTOM, 2, "Swap places with any player."),
    ONE_SPACE(Pack.BIKINI_BOTTOM, 2, "You may move one space backward or forward."),
    THIRTEEN_WORDS(Pack.BIKINI_BOTTOM, 1, "Time to shout out all 13 swear words because you're going back to the start, and you're taking any player with you.", Timing.INSTANTLY),
    BOATING_SCHOOL(Pack.BIKINI_BOTTOM, 2, "You graduated boating school. Move three extra spaces on your roll."),
    LAST_PLACE(Pack.BIKINI_BOTTOM, 2, "If you are in last place, play this card and draw another card from any deck."),
    ONE_OF_EACH(Pack.BIKINI_BOTTOM, 2, "Draw another Eel card and Escalator card."),
    GO_BACKWARD(Pack.BIKINI_BOTTOM, 1, "Go backward and ride the nearest Escalator.", Timing.INSTANTLY),
    JELLYFISH_JAM(Pack.BIKINI_BOTTOM, 2, "Jellyfish Jam! Take another turn."),
    BUBBLE_BUDDY(Pack.BIKINI_BOTTOM, 1, "Bubble Buddy! Whenever another player moves on the board, you move the same number of spaces in any direction.", Timing.FOR_A_ROUND),
    CHUM_BUCKET(Pack.BIKINI_BOTTOM, 2, "Force a player to eat lunch at the Chum Bucket. Reduce a specific player's total dice roll by one."),
    TWO_LESS(Pack.BIKINI_BOTTOM, 2, "Reduce a specific player's total dice roll by two."),
    SAME_ROW(Pack.BIKINI_BOTTOM, 1, "Anyone in the same row as you either slides down the nearest Eel or rides up the nearest Escalator, whichever is closest. You stay put."),
    ESCALATORS_TO_EELS(Pack.BIKINI_BOTTOM, 2, "If a player rolls two Escalators, play this card to turn the dice into two Eels before they move."),
    WOOOO(Pack.BIKINI_BOTTOM, 2, "“WOOOO ESCALATORS!” Ride up the nearest Escalator."),

    LAST_RIDES(Pack.ESCALATORS, 3, "The player in last place rides the nearest Escalator."),
    ALL_RIDE(Pack.ESCALATORS, 2, "All players ride up the nearest Escalator."),
    ESCALATORS_BY_ONE(Pack.ESCALATORS, 2, "Move all of the Escalators backward or forward one space."),
    ESCALATORS_BY_TWO(Pack.ESCALATORS, 2, "Move all of the Escalators backward or forward two spaces."),
    ESCALATORS_BY_THREE(Pack.ESCALATORS, 2, "Move all of the Escalators backward or forward three spaces."),
    ESCALATORS_BY_FOUR(Pack.ESCALATORS, 2, "Move all of the Escalators backward or forward four spaces."),
    EACH_ESCALATOR(Pack.ESCALATORS, 2, "Move each Escalator to any space."),
    PASSING_BY(Pack.ESCALATORS, 2, "Regardless if a player lands on an Escalator space, any player that simply passes by an Escalator on their turn, may ride up the Escalator to the next row!", Timing.FOR_A_ROUND),
    OUT_OF_SERVICE(Pack.ESCALATORS, 2, "All Escalators are out of service for one round. Landing on an Escalator or being sent to one has no effect.", Timing.FOR_A_ROUND),
    SWAP_RIDES(Pack.ESCALATORS, 2, "Swap one Escalator with one Eel."),
    REALLY_LOVE(Pack.ESCALATORS, 2, "Pick a player who you really love and let them ride up the Escalator closest to them."),
    RIDE_THE_NEAREST(Pack.ESCALATORS, 3, "Ride up the nearest Escalator."),

    EELS_BY_ONE(Pack.EELS, 3, "Move all of the Eels backward or forward one space."),
    EELS_BY_TWO(Pack.EELS, 3, "Move all of the Eels backward or forward two spaces."),
    EELS_BY_SIX(Pack.EELS, 3, "Move each of the Eels backward or forward six spaces."),
    ONE_EEL(Pack.EELS, 3, "Move one Eel to any space."),
    EVERY_EEL(Pack.EELS, 2, "Move all Eels to any space."),
    ANOTHER_ROW(Pack.EELS, 2, "Move all of the Eels to a different row."),
    DOWN_THE_NEAREST(Pack.EELS, 3, "Pick a player. They slide down the tail of the nearest Eel."),
    DOWN_ANY(Pack.EELS, 3, "Pick a player and place them on any Eel. They slide down the tail."),
    EEL_UNDER(Pack.EELS, 2, "Move any Eel to another player's space. They slide down it."),
    SWEET_VICTORY(Pack.EELS, 2, "You put a single Eel to sleep by singing Sweet Victory. No player can slide down the tail.", Timing.FOR_A_ROUND),
    ;

    /** Whether it is played as soon as it is drawn, for everyone to see, and never kept. */
    val isInstant: Boolean get() = timing == Timing.INSTANTLY

    companion object {
        /** A whole pack for so many [players], who need a second box of the game past [BOX]. */
        fun pack(pack: Pack, players: Int): List<Copy> = (0 until decksFor(players, BOX)).flatMap { box -> entries.filter { it.pack == pack }.flatMap { card -> List(card.copies) { Copy(card, box * card.copies + it) } } }
    }
}

/** How many players one box of the game is for. */
internal const val BOX = 6

/** One of those cards that are alike, by its [number] among them. */
@Serializable
data class Copy(val card: Card, val number: Int = 0)

/** A character, with what its player may do once in the game. */
enum class Sailor(val title: String, val says: String, val power: String) {
    SPONGEBOB("SpongeBob SquarePants", "“Gary needs a new pair of shoes!”", "Re-roll the dice until you get two Escalators!"),
    PATRICK("Patrick Star", "“The inner machinations of my mind are an enigma.”", "Redirect any card effect played on you to another player."),
    SQUIDWARD("Squidward Tentacles", "“Beautiful and talented! What more do they want?”", "Take another turn and roll a second time."),
    KRABS("Mr. Krabs", "“A 5 letter word for happiness: MONEY.”", "Instead of drawing a single card, draw one from each deck."),
    SANDY("Sandy Cheeks", "“Kah-rah-tay!”", "If you land on a space occupied by another player, kick them back to the start!"),
    PLANKTON("Plankton", "“And the Krabby Patty formula...will be mine!”", "After you play an Eel card on another player, you either make them ride down the tails of two Eels OR draw two Eel cards!"),
    GARY("Gary", "“Meow.”", "If you slide down the tail of an Eel, you may immediately ride up the next two nearest Escalators."),
    PEARL("Pearl", "“I mean Dad, you really shouldn't have!”", "You may re-roll the dice up to ten times. Pick your favorite outcome!"),
    LARRY("Larry", "“You guys wanna go lift some weights?”", "Take the nearest Escalator with you when you move on the board, placing it on the space you land on. Afterward, immediately ride it up."),
    PUFF("Mrs. Puff", "“You need six hundred to pass. You got six.”", "If you roll two Eels, you may slide up the tail of the nearest Eel, instead of down."),
    JELLYFISH("Jellyfish", "“Buzzzzzz.”", "If you pass another player, you may make them lose their next turn."),
}
