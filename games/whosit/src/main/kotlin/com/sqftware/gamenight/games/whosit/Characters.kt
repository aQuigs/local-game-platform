package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.games.whosit.Question.ADULT
import com.sqftware.gamenight.games.whosit.Question.BLACK
import com.sqftware.gamenight.games.whosit.Question.BLUE_ROOM
import com.sqftware.gamenight.games.whosit.Question.CHILD
import com.sqftware.gamenight.games.whosit.Question.FEMALE
import com.sqftware.gamenight.games.whosit.Question.GLASSES
import com.sqftware.gamenight.games.whosit.Question.GOLD_ROOM
import com.sqftware.gamenight.games.whosit.Question.HAT
import com.sqftware.gamenight.games.whosit.Question.HOLDING
import com.sqftware.gamenight.games.whosit.Question.JEWELRY
import com.sqftware.gamenight.games.whosit.Question.MALE
import com.sqftware.gamenight.games.whosit.Question.MOUSTACHE
import com.sqftware.gamenight.games.whosit.Question.ORIENTAL
import com.sqftware.gamenight.games.whosit.Question.RED_ROOM
import com.sqftware.gamenight.games.whosit.Question.SMOKE
import com.sqftware.gamenight.games.whosit.Question.TIE
import com.sqftware.gamenight.games.whosit.Question.WHITE
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Portrait

/** What is asked, as it was printed in 1976, on so many [cards]: a [lead] up to the [words] that matter. [told] is what is written, in short, of a seat that said yes. */
enum class Question(private val lead: String, private val words: String, val cards: Int, val told: String = words) {
    CHILD("Are you a", "child", 2),
    ADULT("Are you an", "adult", 2),
    MALE("Are you", "male", 4),
    FEMALE("Are you", "female", 4),
    RED_ROOM("Are you in a", "red room", 2, told = "red"),
    BLUE_ROOM("Are you in a", "blue room", 2, told = "blue"),
    GOLD_ROOM("Are you in a", "gold room", 4, told = "gold"),
    BLACK("Are you", "black", 3),
    WHITE("Are you", "white", 5),
    ORIENTAL("Are you", "oriental", 3),
    MOUSTACHE("Do you have a", "moustache", 2),
    SMOKE("Do you", "smoke", 2, told = "smokes"),
    HOLDING("Are you holding", "something", 3, told = "holding"),
    JEWELRY("Are you wearing", "jewelry", 2),
    GLASSES("Are you wearing", "glasses", 2),
    TIE("Are you wearing a", "tie or scarf", 2, told = "tie"),
    HAT("Are you wearing a", "hat or helmet", 2, told = "hat"),
    ANY("Ask any", "question", 2),
    ;

    val phrase get() = Phrase(words, lead)
}

/** The questions that a card for [Question.ANY] can ask. */
internal val Questions = Question.entries - Question.ANY

/** What is true of each of the characters, clockwise around the board from its far left corner. */
internal val Characters: Map<Person, Set<Question>> = mapOf(
    Person.GANGSTER to setOf(GOLD_ROOM, WHITE, MALE, ADULT, HAT, TIE, SMOKE),
    Person.DANCER to setOf(BLUE_ROOM, BLACK, FEMALE, CHILD),
    Person.COWBOY to setOf(GOLD_ROOM, WHITE, MALE, ADULT, HAT, MOUSTACHE, TIE, HOLDING),
    Person.STARLET to setOf(RED_ROOM, WHITE, FEMALE, ADULT, SMOKE, HOLDING),
    Person.JUDGE to setOf(GOLD_ROOM, BLACK, FEMALE, ADULT, GLASSES),
    Person.DETECTIVE to setOf(GOLD_ROOM, ORIENTAL, MALE, ADULT, HAT, GLASSES, MOUSTACHE, TIE, SMOKE),
    Person.SINGER to setOf(RED_ROOM, BLACK, FEMALE, ADULT, JEWELRY, TIE, HOLDING),
    Person.CENSOR to setOf(BLUE_ROOM),
    Person.GENIUS to setOf(GOLD_ROOM, WHITE, MALE, CHILD, GLASSES, TIE),
    Person.VAMPIRE to setOf(BLUE_ROOM, WHITE, FEMALE, ADULT),
    Person.DIRECTOR to setOf(GOLD_ROOM, WHITE, MALE, ADULT, MOUSTACHE, TIE, HOLDING),
    Person.STUNT_MAN to setOf(RED_ROOM, WHITE, MALE, ADULT, HAT),
    Person.FOOTBALL_PLAYER to setOf(GOLD_ROOM, BLACK, MALE, ADULT, MOUSTACHE, HOLDING),
    Person.MUSICAL_STAR to setOf(BLUE_ROOM, WHITE, FEMALE, CHILD, HAT, HOLDING),
    Person.WAITER to setOf(GOLD_ROOM, ORIENTAL, MALE, ADULT, TIE, HOLDING),
    Person.HERO to setOf(GOLD_ROOM, BLACK, MALE, ADULT, MOUSTACHE, SMOKE, JEWELRY),
    Person.GEISHA_GIRL to setOf(BLUE_ROOM, ORIENTAL, FEMALE, ADULT, HOLDING),
    Person.SPY to setOf(RED_ROOM, ORIENTAL, FEMALE, ADULT, HAT, GLASSES, SMOKE, HOLDING),
    Person.ROCK_STAR to setOf(GOLD_ROOM, BLACK, MALE, CHILD, HOLDING),
    Person.SUPER_WOMAN to setOf(RED_ROOM, WHITE, FEMALE, ADULT),
)

private val Person.traits get() = Characters.getValue(this)

/** What they may answer, which is true for yes. */
internal fun Person.answersTo(question: Question): Set<Boolean> = when (this) {
    Person.CENSOR -> setOf(false)
    Person.DIRECTOR -> setOf(true, false)
    Person.GANGSTER, Person.SPY -> setOf(question !in traits)
    else -> setOf(question in traits)
}

internal val Person.portrait get() = Portrait(
    this,
    backdrop = when {
        RED_ROOM in traits -> CardColor.RED
        BLUE_ROOM in traits -> CardColor.BLUE
        else -> CardColor.YELLOW
    },
)
