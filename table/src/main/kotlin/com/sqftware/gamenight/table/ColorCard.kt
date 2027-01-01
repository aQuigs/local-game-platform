package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The cards on a table: [PLAYING] cards, as its host likes them to look, or [ColorCard]s, [PrintedCard]s or [ScannedCard]s as one deck of them is printed. */
enum class Deck(
    /** Whether what tells a card from others is not in its corners, so that another beside it must not lie on it. */
    val isAllFace: Boolean = false,

    /** What the back of a card is a picture of, in a deck that is scanned rather than drawn. */
    val back: ScannedCard? = null,

    /** Whether a hand of it is in the order its player puts it in, and can be shuffled, for what it could spell to be seen. */
    val isShuffled: Boolean = false,

    /** Whether the file of its pictures is an SVG. */
    val isDrawn: Boolean = false,

    /** How much of a card, from its top, is its name, which stays in view over what is to be read on its back. */
    val head: Float = 0f,
) {
    PLAYING,

    /** Each in a color, with an oval on it. */
    OVAL,

    /** As that, but in black and more brutal: Uno Show 'Em No Mercy. */
    MERCILESS,

    /** White, with a band of color across the top and the foot. */
    BANDED,

    /** White, with a large number across the middle, in one color for each four of them. */
    NUMERAL,

    /** In a frame, as posters were in the 1920s. */
    DECO(isAllFace = true),

    /** Painted, with whoever sits for it down to the waist. */
    COURT(isAllFace = true),

    /** Which side someone is secretly on. */
    LOYALTY(isAllFace = true),

    /** How a secret mission goes. */
    MISSION(isAllFace = true),

    /** Not cards but what lies among them: the missions there are, and the tokens that people are chosen and vote with. */
    TABLEAU(isAllFace = true),

    /** Who someone at King Arthur's court secretly is, how a quest goes, and as [TABLEAU], what lies among those. */
    CAMELOT(isAllFace = true),
    QUEST(isAllFace = true),
    REGALIA(isAllFace = true),

    /** Who someone in the Reichstag of 1932 secretly is, with the card of their party, and the policies it passes. */
    WEIMAR(isAllFace = true),
    ARTICLES(isAllFace = true),

    /** Not cards but slips: what it votes with, and the signs of the two in office. */
    BALLOTS(isAllFace = true),

    /** Who someone in a village secretly is. */
    VILLAGE(isAllFace = true, isDrawn = true),

    /** What someone does for a living, what they earn by it, where they live, and what they have stock in. */
    CAREER(isAllFace = true),
    SALARY(isAllFace = true),
    HOME(isAllFace = true),
    STOCK(isAllFace = true),

    /** Not cards but slips of paper, wider than they are tall: policies, and on the back the word LIFE. */
    PAPER(isAllFace = true),

    /** What makes a noise in the night. These are wider than they are tall too. */
    NOISE(isAllFace = true),

    /** How far a pawn goes. */
    PACE(isAllFace = true),

    /** A square of a color, or two, or a piece of candy. */
    CANDY(isAllFace = true),

    /** What a land yields, and what its cities make of it, on a card for each, with a map of an island on the back. */
    RESOURCE(isAllFace = true),

    /** Knights, buildings worth a point and works of progress, with a sun on the back, and the cards for the longest road, the largest army and the most harbors. */
    DEVELOPMENT(isAllFace = true),

    /** What scholars, statesmen and merchants of the Middle Ages can do for a city, each kind in a frame of its own color. */
    PROGRESS(isAllFace = true),

    /** What knights and traitors do about barbarians, with the sun on the back too. */
    INVASION(isAllFace = true),

    /** What those who trade across the island hold, with the sun on the back too, and the cards of their baggage trains, each with what it costs on its back. */
    TRADERS(isAllFace = true, isDrawn = true),

    /** What befalls the settlers of an island, each with a number to go by in place of a roll, and a castle by the sea at night on the back. */
    EVENT(isAllFace = true, isDrawn = true),

    /** Not printed but words to choose from, on white, each under a heading in an oval of its own color, with the name of the game in a speech balloon over them. */
    CLUES,

    /** What is played from a hand, bought from a shop and fought in Four Souls, and where. */
    LOOT(back = ScannedCard(CardSet.FOUR_SOULS, "loot/back", "Loot")),
    TREASURE(back = ScannedCard(CardSet.FOUR_SOULS, "treasure/back", "Treasure")),
    MONSTER(back = ScannedCard(CardSet.FOUR_SOULS, "monster/back", "Monster")),
    ROOM(back = ScannedCard(CardSet.FOUR_SOULS_REQUIEM, "room/back", "Room", isWide = true)),

    /** What a corporation keeps in its servers in Netrunner, and what those who break in use. */
    CORP(back = ScannedCard(CardSet.NETRUNNER, "back_corp", "Corp")),
    RUNNER(back = ScannedCard(CardSet.NETRUNNER, "back_runner", "Runner")),

    /** Fireworks over a Japanese roof by night, up to five of them, all of one color. */
    FIREWORKS(back = ScannedCard(CardSet.HANABI, "back", "Hanabi")),

    /** Who runs in Magical Athlete, over what each can do, with rays in every color around the name of the game on the back. */
    RACERS(isAllFace = true, back = ScannedCard(CardSet.MAGICAL_ATHLETE, "back", "Racer")),

    /** What befalls the leaders of the world as it ends, as a [Phrase] on each. */
    DOOM(isAllFace = true, back = ScannedCard(CardSet.WERE_DOOMED, "back", "Event")),

    /** A letter or two on each, drawn as monks did in their books. */
    ILLUMINATED(back = ScannedCard(CardSet.QUIDDLER, "back", "Quiddler"), isShuffled = true),

    /** Not printed but written on index cards by hand, with the name of CharDee MacDennis on their purple backs. */
    SCRAWLED(isAllFace = true),

    /** What a medieval realm is built of in Dominion, with the name of the game both ways on the back. */
    KINGDOM(back = ScannedCard(CardSet.DOMINION, "back", "Dominion")),

    /** Doors to kick open in Munchkin, and the treasures behind them, each with its own on the back. */
    DUNGEON_DOORS(back = ScannedCard(CardSet.MUNCHKIN, "door_back", "Door")),
    DUNGEON_TREASURES(back = ScannedCard(CardSet.MUNCHKIN, "treasure_back", "Treasure")),

    /** Cats of all kinds, some of which explode, and what helps against them. */
    KITTENS(back = ScannedCard(CardSet.EXPLODING_KITTENS, "back", "Card")),

    /** What sets of cards to finish, each by its name in poker over an example of it. */
    GOALS(isAllFace = true, isDrawn = true, head = 43 / 140f),

    /** What moves the eels, the escalators and whoever rides them, as a [Phrase] on each, and the characters who do. */
    BIKINI_BOTTOM(isAllFace = true, back = ScannedCard(CardSet.BIKINI_BOTTOMITES, "bikini_bottom", "Bikini Bottom", isWide = true)),
    ESCALATORS(isAllFace = true, back = ScannedCard(CardSet.BIKINI_BOTTOMITES, "escalators", "Escalators", isWide = true)),
    EELS(isAllFace = true, back = ScannedCard(CardSet.BIKINI_BOTTOMITES, "eels", "Eels", isWide = true)),
    BIKINI_BOTTOMITES(isAllFace = true, back = ScannedCard(CardSet.BIKINI_BOTTOMITES, "back", "Character")),
}

enum class CardColor {
    RED,
    YELLOW,
    GREEN,
    BLUE,
    ;

    /** As a player says it. */
    val word = capitalized(name)
}

/** What a [ColorCard] is, as a player [says] it. One that [counts] has a number after that. A hand is sorted in this order. */
enum class CardSign(val says: String, val counts: Boolean = false) {
    NUMBER("", counts = true),
    LUCKY("lucky ", counts = true),
    UNLUCKY("unlucky ", counts = true),
    PLUS("+", counts = true),
    TIMES("×", counts = true),
    MINUS("−", counts = true),
    DIVIDE("÷", counts = true),
    SKIP("skip"),
    SKIP_ALL("skip everyone"),
    REVERSE("reverse"),
    DISCARD_ALL("discard all"),
    WILD("wild"),
    WILD_REVERSE_DRAW("wild reverse +", counts = true),
    WILD_DRAW("wild +", counts = true),
    WILD_ROULETTE("wild color roulette"),
    FREEZE("freeze"),
    FLIP("flip ", counts = true),
    HEART("second chance"),
    ONE_MORE("just one more"),
    SWAP("swap"),
    STEAL("steal"),
    DISCARD("discard"),
}

/** A card of a deck made for one game, with no suits or ranks: a [sign], and a [number] where that counts, in a [color] or in none. */
@Serializable
@SerialName("colorcard")
data class ColorCard(val sign: CardSign, val number: Int = 0, val color: CardColor? = null) : Piece {
    init {
        require(if (sign.counts) number in numbers else number == 0) { "No card is $sign $number" }
    }

    /** As a player says it: "red 7", "wild", "+4". */
    override fun toString() = listOfNotNull(color?.word?.lowercase(), if (sign.counts) "${sign.says}$number" else sign.says).joinToString(" ")

    companion object {
        val numbers = 0..20
    }
}

val ColorCard.isWild: Boolean get() = sign.name.startsWith("WILD")
