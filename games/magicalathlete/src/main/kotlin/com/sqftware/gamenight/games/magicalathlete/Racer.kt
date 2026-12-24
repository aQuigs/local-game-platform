package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

/** Each racer, in the order of their tokens: its [title], its [power], and what its card says of that in its own [words]. */
enum class Racer(val title: String, internal val power: Power, val words: String) {
    ALCHEMIST("Alchemist", Alchemist, "When I roll a 1 or 2 for my main move, I can move 4 instead."),
    BABA_YAGA("Baba Yaga", BabaYaga, "Trip any racer that stops on my space, or when I stop on theirs."),
    BANANA("Banana", Banana, "I trip any racer that passes me."),
    BLIMP("Blimp", Blimp, "When I start my turn before the second corner of the track, I get +3 to my main move. On or after that corner, I get -1."),
    CENTAUR("Centaur", Centaur, "When I pass a racer, they move -2."),
    CHEERLEADER("Cheerleader", Cheerleader, "Before my main move, I can make the racer(s) in last place move 2. If I do, I move 1."),
    COACH("Coach", Coach, "Everyone on my space gets +1 to their main move, including me."),
    COPYCAT("Copy Cat", Copycat, "I have the power of the racer currently in the lead. If there's a tie, I pick."),
    DICEMONGER("Dicemonger", Dicemonger, "Anyone can reroll their main move once per turn. When another racer does it, I move 1."),
    DUELIST("Duelist", Duelist, "Whenever a racer shares my space, I can shout DUEL! We roll our dice and whoever rolls highest moves 2. I win ties."),
    EGG("Egg", Egg, "Before my race, draw 3 new racers from the deck and pick one. I have its powers."),
    FLIP_FLOP("Flip Flop", FlipFlop, "I can skip rolling for my main move and swap spaces with another racer instead."),
    GENIUS("Genius", Genius, "I can predict what number I'll roll for my main move. If I'm right, I take another turn after this one."),
    GUNK("Gunk", Gunk, "Other racers get -1 to their main move."),
    HARE("Hare", Hare, "I get +2 to my main move. When I start my turn alone in the lead, I skip my main move."),
    HECKLER("Heckler", Heckler, "When a racer ends their turn within 1 space of where they started, I move 2."),
    HUGE_BABY("Huge Baby", HugeBaby, "No one can ever be on my space, besides the Start. Whenever that would happen, put the racer on the space behind me instead."),
    HYPNOTIST("Hypnotist", Hypnotist, "Before my main move, I can warp a racer to my space."),
    INCHWORM("Inchworm", Inchworm, "When another racer rolls a 1 for their main move, they skip that move and I move 1."),
    LACKEY("Lackey", Lackey, "When another racer rolls a 6 for their main move, I move 2 before they move."),
    LEAPTOAD("Leaptoad", Leaptoad, "While moving, I skip spaces with other racers on them."),
    LEGS("Legs", Legs, "I can skip rolling for my main move and move 5 instead."),
    LOVABLE_LOSER("Lovable Loser", LovableLoser, "Before my main move, I get 1 point chip if I'm alone in last place."),
    MAGICIAN("Magician", Magician, "I can reroll my main move up to two times."),
    MASTERMIND("Mastermind", Mastermind, "At the start of my first turn, I predict which racer will win. If I'm right, the race ends immediately and I finish 2nd."),
    MOUTH("M.O.U.T.H.", Mouth, "When I stop on a space with exactly one other racer, they're eliminated from the race."),
    PARTY_ANIMAL("Party Animal", PartyAnimal, "Before my main move, all racers move 1 space towards me. Each other racer on my space gives me +1 to my main move."),
    ROCKET_SCIENTIST("Rocket Scientist", RocketScientist, "When I roll for my main move, I can move double that number. If I do, I trip."),
    ROMANTIC("Romantic", Romantic, "When anyone stops on a space with exactly one other racer, I move 2."),
    SCOOCHER("Scoocher", Scoocher, "When another racer's power happens, I move 1."),
    SISYPHUS("Sisyphus", Sisyphus, "Before my race, I take 4 point chips. When I roll a 6 for my main move, instead of moving, I warp to the Start and lose 1 point chip."),
    SKIPPER("Skipper", Skipper, "When anyone rolls a 1 for their main move, I go next in turn order."),
    STICKLER("Stickler", Stickler, "Other racers can only cross the finish line by moving the exact amount they need. If they overshoot, they don't move."),
    SUCKERFISH("Suckerfish", Suckerfish, "When a racer on my space moves, I can move to their new space."),
    THIRD_WHEEL("Third Wheel", ThirdWheel, "Before my main move, I can warp to any space with exactly 2 racers on it."),
    TWIN("Twin", Twin, "Before my race, I can pick a racer who won a previous race and race with their powers."),
    ;

    /** Its token, which lies on its side while it is tripped. */
    fun token(isTripped: Boolean = false) = Token(TokenSheet.MAGICALATHLETES.picture(ordinal), title, turn = if (isTripped) 90 else 0)

    val card get() = ScannedCard(CardSet.MAGICAL_ATHLETE, name.lowercase(), title)

    override fun toString() = title
}
