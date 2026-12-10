package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.Headshot
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Role

/**
 * What is asked, as it was printed in 1976, on so many [cards]: a [lead] up to the [words] that matter. The answer is yes for
 * a character with any of these [marks] on their card. [told] is what is written, in short, of a seat that said so.
 */
enum class Question(private val lead: String, private val words: String, val cards: Int, val told: String = words, private val marks: List<String> = listOf(words)) {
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
    SMOKE("Do you", "smoke", 2, told = "smokes", listOf("smoking")),
    HOLDING("Are you holding", "something", 3, told = "holding", listOf("holding")),
    JEWELRY("Are you wearing", "jewelry", 2),
    GLASSES("Are you wearing", "glasses", 2),
    TIE("Are you wearing a", "tie or scarf", 2, told = "tie", listOf("tie", "scarf")),
    HAT("Are you wearing a", "hat or helmet", 2, told = "hat", listOf("hat", "helmet")),
    ANY("Ask any", "question", 2),
    ;

    val phrase get() = Phrase(words, lead)

    fun isTrueOf(traits: String) = traits.split(" • ", "\n").any { trait -> marks.any { trait.startsWith(it, ignoreCase = true) } }
}

/** The questions that a card for [Question.ANY] can ask. */
internal val Questions = Question.entries - Question.ANY

/** What is printed on a character's card. */
internal val Role.traits: String get() = when (this) {
    Role.GANGSTER -> "White • Male\nAdult • Hat • Tie\nSmoking • Gold Room"
    Role.DANCER -> "Black • Female\nChild • Blue Room"
    Role.COWBOY -> "White • Male • Adult\nHat • Moustache • Scarf\nHolding Rope • Gold Room"
    Role.STARLET -> "White • Female • Adult\nHolding Cigarette\nSmoking • Red Room"
    Role.JUDGE -> "Black • Female\nAdult • Glasses\nGold Room"
    Role.CENSOR -> ""
    Role.DETECTIVE -> "Oriental • Male • Adult\nHat • Glasses • Moustache\nTie • Smoking • Gold Room"
    Role.SINGER -> "Black • Female • Adult\nJewelry • Scarf • Red Room\nHolding Microphone"
    Role.GENIUS -> "White • Male • Child\nGlasses • Tie\nGold Room"
    Role.VAMPIRE -> "White • Female\nAdult • Blue Room"
    Role.DIRECTOR -> "White • Male • Adult\nMoustache • Gold Room\nScarf • Holding Riding Crop"
    Role.STUNT_MAN -> "White • Male • Adult\nHelmet • Red Room"
    Role.FOOTBALL_PLAYER -> "Black • Male • Adult\nMoustache\nHolding Helmet • Gold Room"
    Role.MUSICAL_STAR -> "White • Female • Child\nHat • Holding Lollipop\nBlue Room"
    Role.WAITER -> "Oriental • Male • Adult\nTie • Holding Tray\nGold Room"
    Role.SPY -> "Oriental • Female • Adult\nHolding Cigarette • Hat\nSmoking • Glasses • Red Room"
    Role.HERO -> "Black • Male • Adult\nMoustache • Jewelry\nSmoking • Gold Room"
    Role.GEISHA_GIRL -> "Oriental • Female • Adult\nHolding Fan • Blue Room"
    Role.ROCK_STAR -> "Black • Male • Child\nHolding Guitar\nGold Room"
    Role.SUPER_WOMAN -> "White • Female\nAdult • Red Room"
}

/** What they may answer, which is true for yes. */
internal fun Role.answersTo(question: Question): Set<Boolean> = when (this) {
    Role.CENSOR -> setOf(false)
    Role.DIRECTOR -> setOf(true, false)
    Role.GANGSTER, Role.SPY -> setOf(!question.isTrueOf(traits))
    else -> setOf(question.isTrueOf(traits))
}

/** Their space on the board. */
internal val Role.space get() = Headshot(
    this,
    aside = when (this) {
        Role.GANGSTER, Role.SPY -> "Never Tells the Truth"
        Role.CENSOR -> "Always Answers No"
        Role.DIRECTOR -> "Answers Yes or No"
        else -> ""
    },
)

internal val Role.card get() = Headshot(
    this,
    aside = when (this) {
        Role.GANGSTER, Role.SPY -> "Always Lies"
        Role.CENSOR -> "Always says No"
        Role.DIRECTOR -> "Says Yes or No"
        else -> ""
    },
    traits,
)
