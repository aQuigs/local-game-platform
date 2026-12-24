package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

/** Each racer, in the order of their tokens, by its [title], with its [power]. */
enum class Racer(val title: String, internal val power: Power) {
    ALCHEMIST("Alchemist", Alchemist),
    BABA_YAGA("Baba Yaga", BabaYaga),
    BANANA("Banana", Banana),
    BLIMP("Blimp", Blimp),
    CENTAUR("Centaur", Centaur),
    CHEERLEADER("Cheerleader", Cheerleader),
    COACH("Coach", Coach),
    COPYCAT("Copy Cat", Copycat),
    DICEMONGER("Dicemonger", Dicemonger),
    DUELIST("Duelist", Duelist),
    EGG("Egg", Egg),
    FLIP_FLOP("Flip Flop", FlipFlop),
    GENIUS("Genius", Genius),
    GUNK("Gunk", Gunk),
    HARE("Hare", Hare),
    HECKLER("Heckler", Heckler),
    HUGE_BABY("Huge Baby", HugeBaby),
    HYPNOTIST("Hypnotist", Hypnotist),
    INCHWORM("Inchworm", Inchworm),
    LACKEY("Lackey", Lackey),
    LEAPTOAD("Leaptoad", Leaptoad),
    LEGS("Legs", Legs),
    LOVABLE_LOSER("Lovable Loser", LovableLoser),
    MAGICIAN("Magician", Magician),
    MASTERMIND("Mastermind", Mastermind),
    MOUTH("M.O.U.T.H.", Mouth),
    PARTY_ANIMAL("Party Animal", PartyAnimal),
    ROCKET_SCIENTIST("Rocket Scientist", RocketScientist),
    ROMANTIC("Romantic", Romantic),
    SCOOCHER("Scoocher", Scoocher),
    SISYPHUS("Sisyphus", Sisyphus),
    SKIPPER("Skipper", Skipper),
    STICKLER("Stickler", Stickler),
    SUCKERFISH("Suckerfish", Suckerfish),
    THIRD_WHEEL("Third Wheel", ThirdWheel),
    TWIN("Twin", Twin),
    ;

    /** Its token, which lies on its side while it is tripped. */
    fun token(isTripped: Boolean = false) = Token(TokenSheet.MAGICALATHLETES.picture(ordinal), title, turn = if (isTripped) 90 else 0)

    val card get() = ScannedCard(CardSet.MAGICAL_ATHLETE, name.lowercase(), title)

    override fun toString() = title
}
