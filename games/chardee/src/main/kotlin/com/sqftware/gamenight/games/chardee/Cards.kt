package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.drawn
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The levels of the board, each with the cards that a team needs to get past it and what is drunk there. */
enum class Level(val cards: Int, val drink: String) {
    MIND(3, "wine"),
    BODY(2, "beer"),
    SPIRIT(2, "the hard stuff"),
    ;

    val word: String get() = capitalized(name)
}

/** What a card has its players do. */
enum class Task {
    /** Answer it aloud before the answer is shown. */
    TRIVIA,

    /** Do it before the time is up, as the others judge. */
    DARE,

    /** Get a teammate to guess what is on it, before the other teams' do. */
    CLUE,

    /** Outlast one from each other team, as the rest judge. */
    CONTEST,

    /** Take whatever name the others give the team. */
    RENAME,

    BOTTLE,
    GRAPES,
    DARTS,
    FINGERS,
    GLOBE,
    JAIL,
    SKIP,
    GAIN,
    LOSE,
    ;

    /** Whether one from every team takes it on at once, rather than the team that drew it. */
    val isForAll: Boolean get() = this in setOf(CLUE, CONTEST, GRAPES, FINGERS, GLOBE)
}

/** A card of the [category] that it is headed with, with the [answer] or the clue that only some may see, and how many [seconds] there are for it, if any. */
@Serializable
data class Card(val category: String, val task: Task, val text: String, val answer: String = "", val seconds: Int = 0) {
    /** What it is remembered by, so that a table sees it again only once it has seen the rest. */
    val key: String get() = if (task == Task.CLUE) "$text $answer" else text

    /** Whether it only says what becomes of whoever drew it. */
    val isChance: Boolean get() = task in setOf(Task.JAIL, Task.SKIP, Task.GAIN, Task.LOSE)
}

private const val PUZZLES = "Puzzles"
private const val PHYSICAL = "Physical challenge"
private const val PAIN = "Pain"
private const val ENDURANCE = "Endurance"
private const val HUMILIATION = "Public humiliation"

private fun trivia(text: String, answer: String) = Card("Trivia", Task.TRIVIA, text, answer)
private fun dare(category: String, seconds: Int, text: String, answer: String = "") = Card(category, Task.DARE, text, answer, seconds)
private fun battery(seconds: Int, text: String) = dare("Emotional battery", seconds, text)
private fun clues(text: String, vararg clues: String) = clues.map { Card("Artistry", Task.CLUE, text, it, seconds = 90) }
private fun contest(category: String, text: String) = Card(category, Task.CONTEST, text)

// The first two are from the show
private val trivia = listOf(
    trivia("What is the greatest band in the world?", "Chumbawamba"),
    trivia("Dennis is asshole. Why Charlie hate?", "Because Dennis is a bastard man"),
    trivia("There is a cat stuck in the wall. How do you get it out?", "Send in another cat"),
    trivia("How many rats is too many rats?", "Five. Four is a family."),
    trivia("Who in this room would be eaten first?", "Whoever drew this card"),
    trivia("Spell “rhythm” backward.", "M, H, T, Y, H, R"),
    trivia("What do you call a group of crows?", "A murder"),
    trivia("How many holes does a straw have?", "One. Arguing costs you the card."),
    trivia("What does the D in D-Day stand for?", "Day"),
    trivia("Who is in charge of bird law in this country?", "Nobody. It is not governed by reason."),
    trivia("What common word ends in the letters MT?", "Dreamt"),
    trivia("Which weighs more, a pound of feathers or a pound of bricks?", "They weigh the same"),
    trivia("What is the capital of Australia?", "Canberra"),
    trivia("How long is forever?", "Until the milk goes bad"),
    trivia("Which planet spins on its side?", "Uranus. Laughing is not an answer."),
    trivia("What does a wild card do?", "Cuts the brakes"),
    trivia("How many legs do three spiders and two dogs have between them?", "32"),
    trivia("How do you serve milk steak?", "Boiled over hard, with raw jelly beans"),
    trivia("Which is the only mammal that can truly fly?", "The bat"),
    trivia("How many months have 28 days?", "All of them"),
    trivia("What color is a giraffe’s tongue?", "So dark a purple that it looks black"),
    trivia("Who in this room owes the bar the most money?", "Whoever looked away first"),
    trivia("What was the first toy ever advertised on television?", "Mr. Potato Head"),
    trivia("Name the seven dwarfs.", "Bashful, Doc, Dopey, Grumpy, Happy, Sleepy and Sneezy"),
    trivia("How many cheesesteaks are in one serving?", "Two, if somebody is watching"),
    trivia("What word has four vowels in a row, and sounds just like its first letter?", "Queue"),
    trivia("In what year did the Titanic sink?", "1912"),
    trivia("What is the best thing that you can find in a dumpster?", "A baby. It has happened."),
)

private val puzzles = listOf(
    dare(PUZZLES, 40, "Say the 12 months in alphabetical order.", "April, August, December, February, January, July, June, March, May, November, October, September"),
    dare(PUZZLES, 25, "Say the days of the week in alphabetical order.", "Friday, Monday, Saturday, Sunday, Thursday, Tuesday, Wednesday"),
    dare(PUZZLES, 45, "Count backward from 100 by sevens, all the way down to 2.", "93, 86, 79, 72, 65, 58, 51, 44, 37, 30, 23, 16, 9, 2"),
    dare(PUZZLES, 30, "Say the alphabet backward from M.", "M, L, K, J, I, H, G, F, E, D, C, B, A"),
    dare(PUZZLES, 45, "Stack everyone’s empty cups into one tower. It has to stand for five seconds."),
    dare(PUZZLES, 60, "Line up everyone in the room by birthday, without a word."),
)

// Both of these are from the show
private val artistry =
    clues("Draw the clue on your teammate’s back. They must guess it by feel alone.", "a wheelbarrow", "a pirate", "a cheesesteak", "a bowling alley", "a haunted house", "an octopus", "a snowman", "a trash can", "a rocket", "a cat in a wall", "a sailboat", "the Liberty Bell") +
        clues("Sculpt the clue out of whatever is on the table.", "love", "betrayal", "a bridge", "a horse", "regret", "a volcano", "a wedding", "a rat", "a hangover", "victory", "a throne", "a sandwich")

private val body = listOf(
    contest(ENDURANCE, "Wall sit, one player from each team. First to slide down loses."),
    contest(PAIN, "Stare at each other. First to blink, laugh or look away loses."),
    contest(PHYSICAL, "Thumb war. No warm-ups, no excuses."),
    contest(ENDURANCE, "Hold both arms straight out to the sides. First to drop them loses."),
    contest(ENDURANCE, "Stand on one leg with your eyes shut. First foot down loses."),
    dare(PHYSICAL, 30, "Stand on one leg with your eyes shut and a full glass in your hand."),
    dare(PAIN, 30, "Hold an ice cube in your bare fist until the time is up."),
    dare(PHYSICAL, 40, "Do ten push-ups while your teammates insult you."),
    dare(PHYSICAL, 40, "Balance a spoon on your nose for ten seconds."),
)

private val spirit = listOf(
    battery(60, "Withstand one full minute of berating. No crying, smiling or answering back."),
    battery(45, "Apologize to a chair. The other team decides if you meant it."),
    battery(30, "Hear three true things about you from the other team. Say only “thank you.”"),
    battery(45, "Tell each player on the other team what you admire about them. No jokes."),
    battery(30, "Say which teammate you would trade away, and for whom."),
    battery(45, "Give a eulogy for your own team’s piece. It had it coming."),
    battery(45, "Break up with the nearest lamp. Let it down gently."),
    dare(HUMILIATION, 30, "Read out the last text you sent as if it were a wedding toast."),
    dare(HUMILIATION, 30, "Sing the greatest band’s greatest hit. All of you, standing."),
    dare(HUMILIATION, 30, "Dance with no music while everyone else watches in silence."),
    dare(HUMILIATION, 30, "Narrate what you are doing right now as if for a nature film."),
    dare(HUMILIATION, 45, "Impersonate one of your teammates until the other team can tell who."),
    dare(HUMILIATION, 30, "Brag about yourself, by your full name, until the time is up."),
    dare(HUMILIATION, 30, "Show everyone the last photo you took, and defend it."),
)

private val chance = listOf(
    Card("Chance", Task.JAIL, "Go to jail. Do not pass Go. Do not collect $200."),
    Card("Chance", Task.SKIP, "Skip ahead to the next level."),
    Card("Chance", Task.GAIN, "Nobody was looking. Take a card."),
    Card("Chance", Task.LOSE, "You left a card at the bar. Lose one."),
)

/** Those that every game has. */
private val bottle = Card(PUZZLES, Task.BOTTLE, "Put the broken beer bottle back together.", seconds = 45)
private val staged = listOf(
    Card(PHYSICAL, Task.GRAPES, "The Grape Gobble. Most grapes in your mouth wins."),
    Card(PAIN, Task.DARTS, "Keep a finger on the bullseye while the other team throws four darts at it. You flinch, you lose."),
    Card(ENDURANCE, Task.FINGERS, "One finger from each team. First to let go loses."),
    Card(PHYSICAL, Task.GLOBE, "Spin the globe. Speak in the accent of wherever it stops. First team to drop it loses."),
)
private val rename = Card(HUMILIATION, Task.RENAME, "The other team renames your team. The name stays.")

/** How many of the chance cards are shuffled in at each level. */
private const val CHANCES = 2

/** A deck for each level, its top card last and without a way to win by luck alone, with those that this device has [had] only where it has had them all. */
internal fun decks(random: Random, had: List<String>): Map<Level, List<Card>> {
    fun List<Card>.some(many: Int) = drawn(many, random, had) { it.key }

    return mapOf(
        Level.MIND to trivia.some(5) + puzzles.some(2) + artistry.some(3) + bottle,
        Level.BODY to body.some(4) + staged,
        Level.SPIRIT to spirit.some(7) + rename,
    ).mapValues { (level, cards) -> (cards + chance.filter { level != Level.SPIRIT || it.task != Task.SKIP && it.task != Task.GAIN }.shuffled(random).take(CHANCES)).shuffled(random) }
}

/** Where the globe may stop, by how far around it that is, in degrees east. */
internal val PLACES = mapOf(
    "Scotland" to -4, "Texas" to -99, "Boston" to -71, "Paris" to 2, "Liverpool" to -3, "Australia" to 134, "Minnesota" to -94, "Transylvania" to 24, "Philadelphia" to -75, "Italy" to 12,
)
