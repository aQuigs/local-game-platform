package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.part
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.random.Random

/** What to do on an island alone. */
internal fun Alone.lessons(rules: Rules): List<Lesson> = ashore(
    aim("Settle the island of Catan.", rules),
    laidOut(rules) + if (rules[Catan.board] == Catan.BEGINNER) ", with everyone's first two settlements and roads on it and their starting cards dealt." else ". ${placing("a road")}",
    robber = robber(rules),
    paired = paired(rules, also = "With 5, the color nobody plays keeps its settlements on the island, where they get nothing.".takeIf { rules[Catan.board] == Catan.BEGINNER }),
)

/** What everyone is told who plays on the one island, with what this game has of its [own]. */
private fun ashore(aim: Lesson, setUp: String, own: List<Lesson> = emptyList(), robber: Lesson, cards: Lesson = CARDS, honors: Lesson = HONORS, paired: Lesson) =
    listOf(aim, Lesson(setUp, title = SETTING_UP), yielded(bareIsland)) + own + listOf(TRADING, building(), robber, cards, honors, paired)

/** Likewise across the sea. */
internal fun Seafarers.lessons(rules: Rules): List<Lesson> {
    val voyage = scenario(rules)
    val isRaided = voyage == Scenario.PIRATES

    return listOf(
        aim("Settle Catan and the islands around it, by road and by ship.", rules),
        Lesson(voyage.about, title = voyage.title, shows = voyage.picture),
        Lesson("${voyage.random?.takeIf { rules[varied] } ?: voyage.laid} ${placing(if (isRaided) "a road" else "a road or a ship", voyage.settlements)}", title = SETTING_UP),
        yielded(bareSea()),
        TRADING,
        building(),
    ) + (if (isRaided) raids else voyages(rules, voyage)) + paired(rules, build = if (isRaided) "build, attack their fortress" else "build, move a ship")
}

/** Likewise with cities to improve and knights to keep them. */
internal fun CitiesKnights.lessons(rules: Rules): List<Lesson> = listOf(
    aim("Settle the island of Catan, improve its cities and hold them against the barbarians.", rules),
    Lesson(
        "${laidOut(rules)}. $WITH_CITY",
        title = SETTING_UP,
    ),
    Lesson(
        "Roll all three dice. Every land with the number that the red and the yellow one come to gives a card to each settlement at its corners, and two to each city. Cloth, paper and coin are commodities, which only cities get.",
        title = "What the lands give",
        shows = cityYields,
    ),
    Lesson(TRADING.says + " Commodities trade like the rest, but have no harbors of their own.", title = "Trading"),
    building(),
    Lesson(
        "Before the lands give anything, the third die is seen to. A gate opens in its color: whoever has improved their cities in that color draws a progress card if the red die shows one of the numbers beside their level. A ship moves the barbarians a space closer.",
        title = "The third die",
        shows = gates,
    ),
    Lesson(
        "While you have a city, tap the marker of trade, politics or science to build its next level, which costs as many cloth, coin or paper. The third level of each has a use of its own. The Merchant Guild trades only commodities so, and the Aqueduct gives nothing on a 7.",
        title = "Improving your cities",
        shows = abilities,
    ),
    Lesson(
        "The first to the fourth level of an area makes one of their cities its metropolis. It moves to the first to the fifth level, for good. A city has one at most, and nobody goes past the third level without a city for it.",
        title = "Metropolises",
        shows = founding,
    ),
    Lesson(
        "Put a knight on any empty corner that your roads come to. Tap it to activate it for a grain, and from your next turn on it can do one thing before it needs another. " +
            "Put the next rank on a knight to promote it, once a turn. Nobody builds past another's knight.",
        title = "Knights",
        shows = knighthood,
    ),
    Lesson(
        "At their seventh ship the barbarians land, as strong as there are cities. If the active knights of everyone together are weaker, whoever gave the least loses a city, but never a metropolis. " +
            "Otherwise whoever gave the most is a Defender of Catan, worth a point, and if several did, each draws any progress card.",
        title = "The barbarians",
        shows = landing,
    ),
    Lesson(
        "$SEVEN A wall under a city lets you keep 2 more. Then the roller moves the robber. $ROBBER Nobody moves it before the barbarians have landed once.",
        title = "The robber",
    ),
    Lesson(
        "Play as many as you like after your roll, or the Alchemist before it. Each says what it does. You may keep 4 at the end of your turn, and on another's you put a fifth back at once. Printer and Constitution lie open and are worth a point each.",
        title = "Progress cards",
    ),
    Lesson("$LONGEST Another's knight breaks a road as a building does.", title = "Longest Road"),
    paired(rules, build = "build, act with their knights", cards = "progress cards", also = "They keep a fifth progress card until that is over.".takeIf { !rules[Catan.allBuild] }, between = "a card may build and activate knights"),
)

/** Likewise by the scenario of its book. */
internal fun TradersBarbarians.lessons(rules: Rules): List<Lesson> = when (val tale = scenario(rules)) {
    Scenario.FISHERMEN -> withFish(rules)
    Scenario.RIVERS -> alongRivers(rules)
    Scenario.CARAVANS -> withCaravans(rules)
    Scenario.ATTACK -> underAttack(rules)
    Scenario.WAGONS -> haulingGoods(rules)
    else -> error("Nothing says how ${tale.title} is played")
}

/** Likewise by the scenario of its book. */
internal fun ExplorersPirates.lessons(rules: Rules): List<Lesson> {
    val voyage = scenario(rules)
    val missions = voyage.missions
    val isFree = missions.isNotEmpty()
    val holds = "a settler" + when {
        Mission.SPICES in missions -> ", a fish haul, or 2 crews or spice sacks"
        Mission.FISH in missions -> ", a fish haul or 2 crews"
        isFree -> " or 2 crews"
        else -> ""
    }

    return listOf(
        Lesson("Explore the sea beyond your island and settle there. Settlements are worth 1 point and harbor settlements 2. ${voyage.goal(voyage.winning)}"),
        Lesson(
            if (isFree) {
                "Your island has its lands at random, and nobody sees what lies beyond the sea. Everyone places a harbor settlement on the coast, in turn, and a settlement back the other way. " +
                    "From the first player again, each places a road by the settlement and a ship with a settler by the harbor settlement. The settlement earns a card of each land around it, and everyone starts with 2 gold. " +
                    "With 2 players, each also places a harbor settlement and a settlement in a color that nobody plays, which only stand in the way."
            } else {
                "Your island lies as in the book, with everyone's pieces on it, and nobody sees what lies beyond the sea. You start with a harbor settlement, a ship with a settler, a settlement and a road, a card of each land around the settlement and 2 gold."
            },
            title = SETTING_UP,
        ),
        Lesson(
            "Start your turn by rolling the dice. Every land with the number rolled gives a card to each settlement and harbor settlement at its corners, whoever's turn it is. Whoever a roll brings nothing gets a gold, but not for a 7. $SEVEN",
            title = "What the lands give",
            shows = settledLands,
        ),
        Lesson(
            "$OFFERS Or trade 3 of a kind with the bank for any other card, or for a gold.",
            title = "Trading",
        ),
        GOLD,
        Lesson(
            "Build a road beside your own road or settlement, and a settlement where a road of yours reaches, but never right beside another or by a hidden hex. A harbor settlement replaces one of your settlements on the coast. Ships are built beside it, and settlers${if (isFree) " and crews" else ""} in it or in a ship beside it. " +
                "With all 3 of your ships out, move one there as a new one, for the same price. What it held is lost.",
            title = "Building",
            shows = outfitting,
        ),
        Lesson(
            "Then move your ships, one after another. Each goes along up to 4 sides of a hex, or 6 for a wool. Two can lie side by side, and they pass any others. After that your turn is over.",
            title = "Moving ships",
            shows = voyaging,
        ),
        Lesson(
            "A ship that comes to a corner of a hidden hex turns it over, and goes no farther this turn. A land gives you a card of its kind, and anything else 2 gold.",
            title = "Exploring",
            shows = discovering,
        ),
        Lesson(
            "Move a ship with a settler to a corner of land and put it on that corner, to settle there for nothing. It has to be as far from others as any settlement. The ship and the settler are yours to build again.",
            title = "Settling abroad",
            shows = settlingAbroad,
        ),
        Lesson(
            "Put a ship on your harbor settlement beside it to load it, unload it or change what they hold. Put it there again for another way. Each holds $holds. What is in the way of a new piece is lost if there is no room for it anywhere${if (missions.any { it != Mission.LAIRS }) ", but never fish or spices" else ""}.",
            title = "Loading ships",
            shows = stowing,
        ),
    ) + missions.flatMap { it.lessons } + listOfNotNull((missions - Mission.LAIRS).takeIf { it.isNotEmpty() }?.let(::council)) + if (isFree) listOf(goals(missions), RAIDER, paired(rules, build = "build, move ships", cards = null, between = "at least 2 cards may build", banned = "trade or move ships")) else emptyList()
}

private val Mission.lessons: List<Lesson> get() = when (this) {
    Mission.LAIRS -> listOf(LAIRS)
    Mission.FISH -> listOf(
        Lesson(
            "Each fish shoal you find has a number. Once a turn, before or after a ship moves, you may roll for fish, which come to the shoal with that number. Put an empty ship beside it on the fish to catch them. A pirate ship scares them off.",
            title = "Fish",
            shows = netting,
        ),
    )
    Mission.SPICES -> listOf(
        Lesson(
            "Each village has a spice sack for everyone. Put a ship with a crew beside it on the village to trade the crew for yours. The crew stays there for good, and from then on you may build beside that village, and it helps you.",
            title = "Spices",
            shows = bartering,
        ),
        Lesson(
            "Your ships go a side farther. You can sell the bank a card for a gold once a turn. A 5 drives the pirate ship off, as a 6 does, and by another village a 4. There are 2 of each kind, and both count.",
            title = "What villages do",
            shows = helping,
        ),
    )
}

private fun council(wants: List<Mission>) = Lesson(
    "The council's island has a dock at each corner with an anchor. Put a ship that is at one on the island to bring the council all the fish ${if (Mission.SPICES in wants) "and spices aboard, each for a step on its mission" else "aboard, for a step on the mission"}.",
    title = "The council",
    shows = delivering,
)

private val LAIRS get() = Lesson(
    "Pirates hold the gold fields, and nobody builds beside one until they are gone. Put a ship on the lair to land a crew, and again for another, up to 3 in all from anyone. Once whoever landed the third is done with their ships, the lair falls. " +
        "Everyone with a crew there gets 2 gold and a step on the mission. The hero gets another step and loses a crew: whoever took it alone, or else the most on a die with their crews added. In a tie it is whoever has more crews, or they roll again. " +
        "From then on the number of the gold field gives 2 gold to each settlement beside it. The other crews wait there for a ship.",
    title = "Pirate lairs",
    shows = storming,
)

private fun goals(missions: List<Mission>) = Lesson(
    "${if (missions.size == 1) "The card on the board" else "Each card on the board"} has everyone's marker, and says how many points you have in all for each step you have come. Whoever was first to come farthest has 1 more, until someone passes them.",
    title = if (missions.size == 1) "The mission" else "The missions",
    shows = missions.goals,
)

private val RAIDER get() = Lesson(
    "Whoever rolls a 7 puts their pirate ship on a hex at sea, away from your island, in place of any other's, and takes a card at random from someone with a ship there, or a gold from someone without cards. Everyone else pays a gold for each ship that moves along that hex, once a turn. " +
        "A ship beside it that hasn't moved can try to drive it off: tap the pirate ship to roll a die, and on a 6 you put yours down.",
    title = "The pirate ship",
    shows = prowling,
)

private fun withFish(rules: Rules) = ashore(
    aim("Settle the island of Catan, and catch the fish around it and in its lake.", rules),
    "The island is laid out at random, with its numbers in a spiral from a corner and a lake in place of each desert. ${placing("a road")} With fish by it, it earns a fish token too. The robber waits beside the board.",
    own = listOf(
        Lesson(
            "On the number of a fishing ground or a lake, each settlement at one of its corners catches a fish token, and each city two. You may have 7. With 7 already, you may swap one for the next instead. If there are too few tokens for everyone, nobody gets any.",
            title = "Fishing",
            shows = fishing,
        ),
        Lesson(
            "After your roll, tap what you want for your fish, as often as you can pay. You get no change for a token with too many. Nobody can take your fish or trade for them.",
            title = "What fish are good for",
            shows = favors,
        ),
        Lesson(
            "One of the tokens is an old boot. Whoever has it needs a point more to win. On your turn, after the roll, you may give it to anyone with at least as many points as you that everyone can see: pick the boot and then their cards.",
            title = "The old boot",
            shows = oldBoot,
        ),
    ),
    robber = robber(rules, also = " On a lake, it keeps everyone there from fishing.", waits = true),
    paired = paired(rules, build = "build, spend fish", also = "They can't spend fish then either.".takeIf { rules[Catan.allBuild] }),
)

private fun alongRivers(rules: Rules) = ashore(
    aim("Settle the island of Catan, and bridge the rivers that run through it.", rules),
    "The rivers always run the same way through an island that is otherwise laid out at random, with its numbers in a spiral from a corner. With up to 4 players, the land with the 12 has the 2 as well. " +
        "${placing("a road")} The robber starts on a swamp, which yields nothing.",
    own = listOf(
        Lesson(
            "A road or a settlement beside a river's lands earns 1 gold, those you start with too, but a city none. A bridge goes only on a dashed line, where no road can, and earns 3. It counts as a road.",
            title = "Rivers and bridges",
            shows = bridging,
        ),
        GOLD,
        Lesson(
            "Whoever has more gold than anyone else is the Wealthiest Settler. Everyone with the least is a Poor Settler. That changes as soon as anyone gets or pays gold, on another's turn too.",
            title = "Rich and poor",
            shows = standing,
        ),
    ),
    robber = robber(rules),
    paired = paired(rules),
)

private fun withCaravans(rules: Rules) = ashore(
    aim("Settle the island of Catan, and bring the camels of its caravans past what you build.", rules),
    "An oasis lies in the middle of the island, or with 5 or 6 players two in its middle. The rest is laid out at random, with its numbers in a spiral from a corner. ${placing("a road")} The robber waits beside the board.",
    own = listOf(
        Lesson(
            "As a turn ends in which its player built a settlement or a city, one camel comes. Caravans never branch, and two that meet go on as one. A path may have both a camel and a road, whichever came first.",
            title = "Caravans",
            shows = caravanning,
        ),
        Lesson(
            "Everyone votes on where the camel goes. In turn, from whoever built, each lays down any number of wool and grain, a vote each. Whoever has more than everyone else together places the camel. " +
                "Otherwise each voter in turn points at a path for all their votes, and the path with the most gets it. If that is a tie, whoever has the most votes places it. If they are tied too, or nobody votes, whoever built does. The cards go back to the bank.",
            title = "Voting",
        ),
        Lesson("Camels count for whoever has built there, on another's turn too.", title = "What camels are good for", shows = passing),
    ),
    robber = robber(rules, also = " It never goes to an oasis.", waits = true),
    paired = paired(rules, also = if (rules[Catan.allBuild]) "If any of them builds a settlement or a city, one more camel comes once they are all done. Then whoever rolled votes first, and places it where whoever built otherwise would." else "A camel comes after the part of each who built a settlement or a city."),
)

private fun underAttack(rules: Rules) = ashore(
    aim("Settle the island of Catan, and drive the barbarians off its coast.", rules),
    "The lands are laid out at random, but the numbers always lie the same around the castle. A barbarian starts on each 2 and 12 of the coast. $WITH_CITY",
    own = listOf(
        Lesson(
            "For every settlement and city you build, barbarians land at three different numbers of the coast. Nobody builds a road or a settlement beside a conquered land, and it gives nothing. " +
                "A building with no other land around it is worth no points and has no harbor until one of them is free again.",
            title = "The barbarians",
            shows = overrun,
        ),
        Lesson(
            "Once you have traded and built, you may move your knights, each up to 3 paths, or up to 5 for a grain. They pass anything on the way, but no two share a path, and none may stay at the castle.",
            title = "Your knights",
            shows = riding,
        ),
        Lesson(
            "As your turn ends, every land with more knights around it than barbarians on it is freed, whoever's knights they are. Everyone with a knight there takes a prisoner, and whoever has the most takes one left over. " +
                "The dice settle a tie, and pay whoever loses it 3 gold. Two prisoners are worth a point.",
            title = "Driving them off",
            shows = expelling,
        ),
        Lesson(
            "After each of those battles a die is rolled, and knights on two sides of that land fall, as the castle shows. Each brings its player 3 gold, and can be placed again.",
            title = "Fallen knights",
            shows = falling,
        ),
        GOLD,
    ),
    robber = NO_ROBBER,
    cards = Lesson(
        "A card is played as soon as you buy it, and you may buy as many as you can pay for. If nobody is there to be taken prisoner, you get the next card instead.",
        title = "Development cards",
        shows = pack(ORDERS),
    ),
    honors = Lesson(LONGEST, title = "Longest Road"),
    paired = paired(rules, build = "build, move their knights", banned = "trade", also = "Only knights placed then move, as they leave the castle at once.".takeIf { rules[Catan.allBuild] }),
)

private fun haulingGoods(rules: Rules) = ashore(
    aim("Settle the island of Catan, and carry goods between its castle, quarry and glassworks.", rules),
    "The castle, the quarry, the glassworks and three barbarians always start in the same places, and the lands are laid out at random. With 5 or 6 players there are three quarries and three glassworks. " +
        "$WITH_CITY Your wagon starts at your city, and you have 5 gold.",
    own = listOf(
        Lesson(
            "Bring your wagon into a castle, quarry or glassworks, and it stops there and takes one of the two goods they have. Deliver that where it is wanted for a point and some gold, and your wagon takes the next from there.",
            title = "Goods",
            shows = goods,
        ),
        Lesson(
            "Once you have traded and built, tap Move wagon, and then where it goes. It may stop at any corner, and pass or join other wagons. A grain gives you 2 more points, once a turn. You can't use someone's road if you can't pay for it.",
            title = "Your wagon",
            shows = driving,
        ),
        Lesson(
            "After your roll, tap the next card of your baggage train to buy it for what its back shows. Each lets your wagon go farther, earns more gold for a delivery or drives off barbarians on more numbers. The last is worth a point.",
            title = "Your baggage train",
            shows = trains,
        ),
        Lesson(
            "While your wagon moves and stands beside a barbarian, tap it to roll a die, once a turn for each. On a number that your train shows, you put it on another path, and your wagon takes the path it was on.",
            title = "Driving off barbarians",
        ),
        GOLD,
    ),
    robber = Lesson(
        "$SEVEN Then the roller moves a barbarian to another path, and takes a card at random from whoever has a road there. There is no robber. With up to 4 players, a 2 or a 12 is rolled again.",
        title = "A 7",
    ),
    cards = Lesson(
        "$DEVELOPMENT A knight moves a barbarian just as a 7 does. Swift Journey moves your wagon again, after it has moved. Victory point cards stay hidden and count at once.",
        title = "Development cards",
        shows = pack(errands(FEWEST)),
    ),
    honors = ARMY,
    paired = paired(rules, build = "build, improve their baggage train, move their wagon", also = "They can improve their baggage train, but their wagon stays.".takeIf { rules[Catan.allBuild] }),
)

/** What two players do otherwise, where so few can play. */
internal fun forTwo(rules: Rules): List<Lesson> {
    val scenario = Catan.scenario(rules)
    val builds = listOf(Build.ROAD, Build.SHIP, Build.BRIDGE, Build.KNIGHT, Build.SETTLEMENT).filter(scenario.builds::contains).map { it.title.lowercase() }

    return if (scenario.least != null || !Catan.expansion(rules).hasVariants) emptyList() else listOfNotNull(
        Lesson(
            listOfNotNull(
                "Two more colors, which nobody plays, have a settlement each. When you build a ${builds.dropLast(1).joinToString(", a ")} or a ${builds.last()}, place one for either of them too, or a road where that can't go.",
                if (Print.LONGEST_ROAD in scenario.awards) "They get nothing, but may hold the Longest Road." else "They get nothing.",
                if (rules[Catan.events]) "You turn over two event cards a turn." else "You roll twice a turn, for two different numbers.",
                "You place your own first settlements here too.".takeIf { scenario == Scenario.CATAN && rules[Catan.board] == Catan.BEGINNER },
                scenario.forTwo.also,
            ).joinToString(" "),
            title = "With 2 players",
            shows = seconding,
        ),
        tokensForTwo(rules, scenario).takeIf { scenario != Scenario.FISHERMEN },
    )
}

/** What a scenario has otherwise for two: what [also] happens, what tokens do where there is no robber, what else [gets] any, and what else a settlement [earns] one by. */
private class ForTwo(val also: String? = null, val banishes: String? = null, val gets: String = "Once a turn, you may also give up a knight you have played to get 2.", val earns: String? = null)

private val Scenario.forTwo get() = when (this) {
    Scenario.KNIGHTS -> ForTwo(
        also = "As you make a knight strong, one of theirs gets strong too. Theirs are never active.",
        gets = "Resources alone change hands, unless you pay twice as many tokens. Once a turn, you may also give up a knight on the board to get as many tokens as its strength.",
    )
    Scenario.FISHERMEN -> ForTwo(also = "You each start with tokens for 9 fish, but get none for your second settlement. Whoever has fewer points pays a fish less for anything.")
    Scenario.CARAVANS -> ForTwo(also = "A vote brings two camels, for different caravans, or if it is a tie, one from each of you.")
    Scenario.ATTACK -> ForTwo(
        also = "Your first knight brings one that you both move, after your own, and that never falls. If another color gets a settlement too, barbarians land twice.",
        banishes = "to move a barbarian to another land that isn't conquered",
        gets = "A knight that falls, or a prisoner you miss, brings you 2 gold and a token.",
    )
    Scenario.WAGONS -> ForTwo(
        also = "Half of the gold for the use of their roads goes to your opponent, and the rest to the bank.",
        banishes = "to move a barbarian to a path without a road",
        earns = "by the castle, the quarry or the glassworks earns 1",
    )
    else -> ForTwo()
}

/** What each of two players has to spend, but where that is fish. */
private fun tokensForTwo(rules: Rules, scenario: Scenario): Lesson {
    val its = scenario.forTwo
    val home = if (scenario == Scenario.RIVERS) "a swamp" else Catan.expansion(rules).island(crowd(2), rules, Random(0)).home?.let { "the desert" }
    val banishes = its.banishes ?: "to send the robber ${home?.let { "to $it" } ?: "off the board"}"
    val earns = listOfNotNull("on the coast earns 1 token", home?.let { "by $it earns 2" }, its.earns)

    return Lesson(
        "You start with 5, and earn more with settlements, the first ones too. Once a turn, tap them to spend 1, or 2 while you have more points than your opponent, on a forced trade or $banishes. " +
            "A forced trade takes 2 of their cards at random for any 2 of yours. ${its.gets}",
        title = "Trade tokens",
        shows = earning(rules, "A settlement ${earns.joinToString(", and one ")}."),
    )
}

/** What the variants that go with everything add to that. */
internal fun variants(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(
        "The first with 3 points at harbors gets the Harbormaster, worth 2 points until someone else has more there. It takes a point more to win.",
        title = "Harbormaster",
        shows = harboring,
    ).takeIf { rules.has(Catan.harbormaster) },
    Lesson(
        "Nobody rolls ${if (Catan.scenario(rules) == Scenario.KNIGHTS) "the yellow die" else "for the lands"}. Turn over an event card instead, do what it says, and then the lands go by its number. There are as many cards of each number as two dice have ways to roll it. " +
            "New Year comes with five cards left, and shuffles them all.",
        title = "Event cards",
        shows = happenings,
    ).takeIf { rules.has(Catan.events) },
    Lesson(
        "While a road of yours is damaged, you build no other, and no settlement where only it leads. Tap it to repair it for a brick and a lumber, or with Road Building. It still counts for the Longest Road.",
        title = "Damaged roads",
        shows = damaging,
    ).takeIf { rules.has(Catan.events) },
)

private fun laidOut(rules: Rules) = "The island is laid out " + when (rules[Catan.board]) {
    Catan.BEGINNER -> "as for a first game"
    Catan.RANDOM_NUMBERS -> "at random, and so are its numbers, but never a 6 or an 8 beside another"
    else -> "at random, with its numbers in a spiral from a corner"
}

/** What ships, the robber, the pirate and the cards do in most scenarios. */
private fun Seafarers.voyages(rules: Rules, voyage: Scenario): List<Lesson> {
    val hasPirate = voyage.waters(FEWEST).hasPirate

    return listOf(
        Lesson(
            "Ships lie at sea and along the coast, where each side takes a road or a ship. They go on from your buildings and other ships as roads do, but a road and a ship meet only at a building of yours. " +
                "Once a turn after the roll, you may move a ship from the open end of a route, unless you built it this turn.",
            title = "Ships",
            shows = crossing,
        ),
        if (hasPirate) {
            Lesson(
                "$SEVEN Then the roller moves the robber or the pirate. $ROBBER The pirate goes to another part of the sea and takes one from someone with a ship beside it. No ship is built or moved beside the pirate." +
                    friendliness(rules, "Neither ever goes"),
                title = "The robber and the pirate",
            )
        } else {
            robber(rules, also = " There is no pirate.")
        },
        Lesson("$DEVELOPMENT A knight moves the robber${if (hasPirate) " or the pirate" else ""}, and Road Building builds roads or ships. Victory point cards stay hidden and count at once.", title = "Development cards"),
        if (Print.LONGEST_ROAD in voyage.awards) {
            Lesson("The first with a route of 5 or more roads and ships in a row gets the Longest Road, $LARGEST", title = AWARDS)
        } else {
            ARMY
        },
    )
}

/** And in place of that where the pirates raid. */
private val raids: List<Lesson> get() = listOf(
    Lesson(
        "Before a roll gives anything, the pirates' fleet sails on clockwise, as many hexes as the lower die has. If it stops beside a building of yours, it attacks with the strength of that die. " +
            "With fewer warships you lose a card at random, and another for each of your cities. With more you take any card from the bank. It attacks nobody from the hex with the red mark, which only the map for 5 or 6 has. No ship is built beside the fleet, and it is gone once no fortress is left.",
        title = "The pirates' fleet",
        shows = patrol,
    ),
    NO_ROBBER,
    Lesson(
        "$DEVELOPMENT A knight turns your ship nearest its settlement on its side, as a warship, or else the next that isn't one yet. There are no victory point cards, no Longest Road and no Largest Army.",
        title = "Development cards",
    ),
)

private val Scenario.picture: Illustration? get() = when (this) {
    Scenario.FOG -> exploring
    Scenario.TRIBE -> gifts
    Scenario.CLOTH -> weaving
    Scenario.WONDERS -> wonders
    Scenario.PIRATES -> conquest
    else -> null
}

private const val SETTING_UP = "Setting up"
private const val AWARDS = "Longest Road and Largest Army"
private const val WITH_CITY = "Everyone places a settlement and a road beside it, in turn, and then back the other way a city and a road. The city earns a card of each land around it."
private const val SEVEN = "On a 7, anyone with more than 7 cards gives back half."
private const val ROBBER = "The robber goes to another land, which yields nothing while it is there, and takes a card at random from someone with a building beside it."
private const val DEVELOPMENT = "A development card can be played on your turn, one a turn and never the turn you bought it."
private const val LONGEST = "The first with a road of 5 or more in a row gets the Longest Road, worth 2 points until someone else has a longer one."
private const val LARGEST = "and the first to play 3 knights the Largest Army, each worth 2 points until someone else has more."

private const val OFFERS = "After the roll, trade and build as you like. Set out cards and tap the bank's stacks to ask for what you want. Tap a player to offer it to them, or wait for someone to accept and tap them."

private val TRADING = Lesson(
    "$OFFERS Or trade with the bank: 4 of a kind for 1, 3 for 1 with a settlement on a 3:1 harbor, and 2 for 1 on a harbor of that resource.",
    title = "Trading",
)

private val GOLD get() = Lesson(
    "Twice a turn, 2 gold buys any card from the bank: tap your gold twice to set it out, tap the card, and trade. For a gold, the bank takes as many cards as for another card, and players may trade it too. " +
        "It is no card, so nobody can steal it, and it doesn't count on a 7.",
    title = "What gold is good for",
    shows = Illustration(later { listOf(Scene(tokens(List(2) { coinToken }), "Any 1 of these", next = gained(Resource.RAW.map { it.card }))) }, "2 gold buys 1 brick, lumber, wool, grain or ore."),
)

private fun robber(rules: Rules, also: String = "", waits: Boolean = false) =
    Lesson("$SEVEN Then the roller moves the robber${if (waits) ", which comes in with the first 7 or knight" else ""}. $ROBBER$also${friendliness(rules)}", title = "The robber")

private val CARDS = Lesson("$DEVELOPMENT A knight moves the robber. Victory point cards stay hidden and count at once.", title = "Development cards")
private val NO_ROBBER = Lesson("$SEVEN Then the roller takes a card at random from any other player. There is no robber.", title = "A 7")
private val ARMY = Lesson("The first to play 3 knights gets the Largest Army, worth 2 points until someone else has played more. There is no Longest Road.", title = "Largest Army")

private val HONORS = Lesson("The first with a road of 5 or more in a row gets the Longest Road, $LARGEST", title = AWARDS)

private fun aim(what: String, rules: Rules) = Catan.scenario(rules).run { Lesson("$what Settlements are worth 1 point and cities 2. ${goal(winning(awards(rules)))}") }

private fun placing(route: String, settlements: Int = 2): String {
    val (order, last) = if (settlements == 2) "in turn and then back the other way" to "second" else "in turn, then back the other way, and then in turn once more" to "third"

    return "Everyone then places a settlement and $route beside it, $order. The $last settlement earns a card of each land around it."
}

private fun yielded(map: CatanState) = Lesson(
    "Start your turn by rolling the dice. Every land with the number rolled gives a card to each settlement at its corners, and two cards to each city, whoever's turn it is.",
    title = "What the lands give",
    shows = map.yields(),
)

private fun building() = Lesson(
    "Build a road beside your own road or building, and a settlement where a road of yours reaches, but never right beside another settlement. A city replaces one of your settlements. The building costs show what each takes.",
    title = "Building",
    shows = sites,
)

private fun friendliness(rules: Rules, who: String = "The robber never goes") = if (rules[Catan.friendly]) " $who beside anyone with 2 or fewer points that everyone can see." else ""

private fun paired(rules: Rules, build: String = "build", also: String? = null, cards: String? = "a development card", between: String = "at least 2 cards may build and buy development cards", banned: String = "trade or play a card") = Lesson(
    listOfNotNull(
        if (rules[Catan.allBuild]) {
            "Between turns, everyone else with $between, in turn. They can't $banned then, and nobody wins before their own turn."
        } else {
            "The stone with the 1 marks whoever's turn it is. The third player to their left gets the 2 and goes next, in the same turn. They don't roll, and trade only with the bank, but they can $build${if (cards == null) "" else ", play $cards"} and even win."
        },
        also,
    ).joinToString(" "),
    title = "With 5 or 6 players",
    shows = if (rules[Catan.allBuild]) null else pairs,
)

private val me = Seat(0)

/** The fewest players that the pictures have, since two have a game of their own. */
private const val FEWEST = 3

/** The game with this expansion, as it starts for so many. */
internal fun Expansion.first(rules: Rules = Rules.DEFAULT) = Catan.start(FEWEST, rules.with(Catan.expansion, EXPANSIONS.indexOf(this)), seed = 0)

internal fun Book.first(tale: Scenario) = first(Rules.DEFAULT.with(scenario, tale.number))

/** The first map with nothing built on it, once its first player has rolled. */
internal val bareIsland get() = Alone.first(Rules.DEFAULT.with(Catan.board, Catan.BEGINNER)).bare
private fun bareSea(voyage: Scenario = Scenario.NEW_SHORES) = sea(voyage).bare
private fun sea(voyage: Scenario) = Seafarers.first(voyage)

internal val CatanState.bare get() = copy(buildings = emptyMap(), routes = emptyMap(), hands = hands.map { emptyList() }, pirate = null, hasRolled = true, phase = Phase.Playing)

internal val LANDS = Terrain.entries.filter { it.resource != null }

internal fun Terrain.giving(cards: List<Resource>) = "$title ${if (title.endsWith("s")) "give" else "gives"} ${cards.counted}"

/** What each land gives a settlement, and one of them [a city][city], which gets [so much][gets]. */
internal fun CatanState.yields(city: String = "a city", gets: String = "two cards"): Illustration {
    val gold = listOfNotNull(Terrain.GOLD.takeIf { it in island.terrain.values })

    return Illustration(
        later { LANDS.map { yielding(it, it.title) } + gold.map { yielding(it, "Gold, any 1 of these") } + yielding(Terrain.MOUNTAINS, "To $city", isCity = true) },
        LANDS.joinToString("; ", postfix = ".") { it.giving(listOf(it.resource!!)) } + gold.joinToString("") { " Gold gives any card you like." } + " ${capitalized(city)} gets $gets.",
    )
}

/** A land of this [terrain], and the cards that its number brings whoever has built on its first corner, or for gold each it may be. */
internal fun CatanState.yielding(terrain: Terrain, caption: String, isCity: Boolean = false): Scene {
    val hex = island.land.first { island.terrain[it] == terrain && it != robber }
    val built = copy(buildings = mapOf(hex.corners.first() to Building(me, isCity)))
    val cards = (if (terrain == Terrain.GOLD) Resource.RAW else built.copy(dice = listOf(island.numbers.getValue(hex))).produced().hand(me)).map { it.card }

    return Scene(built.part(setOf(Piles.tile(hex), Piles.number(hex), Piles.corner(hex.corners.first()))), caption, next = gained(cards))
}

/** These cards beside a scene that brings them. */
internal fun gained(cards: List<Piece>) =
    TableView(cards.mapIndexed { at, card -> PileView(PileId("gained $at"), "", PileLayout.STACK, listOf(card), bare(CARD_WIDE / 2 * at, 0, CARD_WIDE, CARD_WIDE)) }, deck = Deck.RESOURCE)

/** Each of these cards, and how many of it there are. */
internal fun pack(cards: List<Print>): Illustration {
    val each = cards.groupingBy { it }.eachCount()

    return Illustration(
        later { each.map { (card, count) -> Scene(gained(listOf(PrintedCard(card))), "$count of them") } },
        each.map { (card, count) -> "$count ${card.word}" }.joinToString(postfix = "."),
    )
}

/** So many of this, as one of them with how many there are. */
internal fun many(token: Token, count: Int) = TableView(listOf(beside("many", token).copy(counts = listOf(count))))

/** These tokens beside each other. */
internal fun tokens(tokens: List<Token>) = TableView(tokens.mapIndexed { at, token -> beside("token $at", token, column = at * TOKEN) })

private val sites: Illustration get() = Illustration(
    later { bareIsland.building },
    "From a settlement with two roads in a row, the next road can go on from any of their ends, a settlement can go only at the far end of the second road, and a city can go only where the settlement is.",
)

/** Three lands that meet, with a settlement and two roads from it to where they do. */
internal val CatanState.building: List<Scene> get() {
    val hexes = listOf(3, 4, 8).map(island.land.toList()::get)
    val around = hexes.flatMapTo(mutableSetOf()) { hex -> hex.corners.map(Piles::corner) + hex.sides.map(Piles::side) }
    val built = copy(buildings = mapOf(hexes[0].corners[0] to Building(me)), routes = hexes[0].sides.take(2).associateWith { Laid(me, Build.ROAD) })
    val standing = hexes.map(Piles::tile) + built.buildings.keys.map(Piles::corner) + built.routes.keys.map(Piles::side)

    return listOf(Build.ROAD, Build.SETTLEMENT, Build.CITY).map { build ->
        val goes = built.spots.filter { it.build == build && it.to in around }.mapTo(mutableSetOf()) { it.to }

        Scene(built.part(goes + standing), build.title, goes = goes)
    }
}

private val crossing: Illustration get() = Illustration(
    later { bareSea().sailing },
    "From a settlement with two ships in a row to another island, the next ship can go on from the settlement or from either end of the ships. The last ship can move to any of those places, and a settlement can go where it ends.",
)

/** Two lands across a strait, with a settlement on one and two ships from it to the other. */
private val CatanState.sailing: List<Scene> get() {
    val (far, near) = listOf(1, 11).map(island.terrain.keys.toList()::get)
    val strait = near.beside.filter { it in far.beside }
    val home = near.corners.single { corner -> strait.all(corner.hexes::contains) }
    val first = strait[0].sides.single { it in strait[1].sides }
    val last = far.sides.first { first.other(home) in it.ends }
    val sailed = copy(buildings = mapOf(home to Building(me)), routes = listOf(first, last).associateWith { Laid(me, Build.SHIP) })
    val hexes = strait + near + far
    val around = hexes.flatMapTo(mutableSetOf()) { hex -> hex.sides.map(Piles::ship) + hex.corners.map(Piles::corner) }
    val standing = hexes.map(Piles::tile) + Piles.corner(home) + sailed.routes.keys.map(Piles::ship)

    fun scene(caption: String, places: List<PileId>, takes: Set<PileId> = emptySet()) =
        places.filterTo(mutableSetOf(), around::contains).let { goes -> Scene(sailed.part(goes + standing), caption, goes = goes, takes = takes) }

    fun built(build: Build) = scene(build.title, sailed.spots.filter { it.build == build }.map { it.to })

    return listOf(built(Build.SHIP), scene("Moved ship", sailed.sailings.getValue(last).map(Piles::ship), takes = setOf(Piles.ship(last))), built(Build.SETTLEMENT))
}

private val exploring: Illustration get() = Illustration(
    later { listOf(bareSea(Scenario.FOG).finding) },
    "A ship from a settlement comes to a corner of a hex with a question mark, which turns up as mountains with a 9.",
)

/** A settlement a side away from one hex in the fog, before a ship goes there and after. */
private val CatanState.finding: Scene get() {
    val (way, home) = island.seaways.firstNotNullOf { side ->
        side.ends.firstOrNull { it.hexes.any(island.land::contains) && side.other(it).hexes.count(island.fog::contains) == 1 }?.let { side to it }
    }

    return copy(island = island.copy(hidden = island.fog.associateWith { Terrain.MOUNTAINS to 9 })).arriving(way, home)
}

/** A settlement at [home] with the lands around the [way] from it, and [more], before a ship goes there and after. */
private fun CatanState.arriving(way: Side, home: Corner, vararg more: PileId): Scene {
    val settled = copy(buildings = mapOf(home to Building(me)))
    val shown = (way.around.map(Piles::tile) + way.around.map(Piles::number) + Piles.corner(home) + Piles.ship(way) + more).toSet()

    return Scene(settled.part(shown), goes = setOf(Piles.ship(way)), next = settled.withRoute(way, Build.SHIP).run { own.reached(this, settled) }.part(shown))
}

private val gifts: Illustration get() = Illustration(
    later { listOf(bareSea(Scenario.TRIBE).gifts) },
    "Around a small island lie a token worth a point, a development card and a harbor. A ship beside the card can go on to it.",
)

/** The corner of the map where one of each kind of gift lies around a hex, with a ship that has come to it. */
private val CatanState.gifts: Scene get() {
    val hex = island.terrain.keys.first()
    val card = (own as Tribe).cards.keys.single { it in hex.sides }
    val way = card.ends.flatMap(island::sidesAt).first { it != card && it !in hex.sides }
    val shown = (hex.beside.filter(island.terrain::contains) + hex).map(Piles::tile) + hex.sides.flatMap { listOf(Piles.gift(it), Piles.harbor(it)) } + Piles.ship(way) + Piles.ship(card)

    return Scene(copy(routes = mapOf(way to Laid(me, Build.SHIP))).part(shown.toSet()), goes = setOf(Piles.ship(card)))
}

private val weaving: Illustration get() = Illustration(
    later { listOf(bareSea(Scenario.CLOTH).weaving) },
    "A ship joins a settlement to a village across the water, and one of the village's 5 cloth goes to its player.",
)

/** A settlement a ship away from a village, before that ship goes there and after. */
private val CatanState.weaving: Scene get() {
    val (way, village) = (own as Cloth).villages.keys.firstNotNullOf { village -> island.sidesAt(village).firstOrNull { it.other(village) in startCorners }?.let { it to village } }

    return arriving(way, way.other(village), Piles.village(village), Piles.cloth(village))
}

/** The map of the pirates for as few players as there may be, once its first has rolled. */
private val raided get() = sea(Scenario.PIRATES).copy(hasRolled = true, phase = Phase.Playing)

private val conquest: Illustration get() = Illustration(
    later { raided.conquest },
    "Nine ships in a row go from a settlement past a circle to a fortress. The first 3 are warships, on their sides. An attack with a 2 on the die leaves the fortress with 2 of its 3 pirate tokens.",
)

/** A line of ships as far as its fortress, and what comes of an attack there that is won. */
private val CatanState.conquest: List<Scene> get() {
    val there = generateSequence(this) { now -> own.course(now, me)!!.firstOrNull()?.let { now.withRoute(it, Build.SHIP) } }.last()
    val pirates = own as Pirates
    val quest = pirates.quests[me.index]
    val line = pirates.line(there, me)
    val storming = there.copy(own = pirates.copy(warships = line.take(3).toSet()), phase = Storming, dice = listOf(2))
    fun around(ships: List<Side>) = (ships.flatMap { it.around }.flatMap { listOf(Piles.tile(it), Piles.number(it)) } + ships.map(Piles::ship) + Piles.corner(quest.fortress) + Piles.chits(quest.fortress)).toSet()
    val end = around(line.takeLast(1))

    return listOf(
        Scene(storming.part(around(line) + Piles.mark(quest.landing) + Piles.corner(quest.port)), "3 warships"),
        Scene(storming.part(end), "They beat a 2", next = storming.run { own.unfolded(this) }.part(end)),
    )
}

private val patrol: Illustration get() = Illustration(later { listOf(raided.patrol) }, "The pirates' ship sails around the islands in the middle of the sea, between them and all the others.")

private val CatanState.patrol: Scene get() =
    Scene(part((island.terrain.keys.map(Piles::tile) + Piles.number(pirate!!)).toSet()), goes = ((own as Pirates).round - pirate).mapTo(mutableSetOf(), Piles::tile))

private val wonders: Illustration get() = Illustration(
    later { Wonder.entries.map { Scene(TableView(listOf(PileView(PileId("card"), "", PileLayout.STACK, listOf(card(it)), bare(0, 0, 40, 62), kind = PieceKind.SECTION)))) } },
    Wonder.entries.joinToString(". ", postfix = ".") { wonder -> "The ${wonder.title} takes ${wonder.needs}, and ${wonder.cost.joinToString { it.word.lowercase() }} for each of its 4 levels" },
)

/** Everyone around a table, whose turns go clockwise, with the stones before the first of them and whoever that pairs them with. */
private val pairs: Illustration get() = Illustration(
    later { listOf(5, 6).map { Scene(Catan.start(it, Rules.DEFAULT, seed = 0).around(), "$it players") } },
    "The player with the 2 is the third in turn after the player with the 1.",
)

/** How far the players sit from the middle of that table, in cells. */
private const val ROUND = 30

private fun CatanState.around() = TableView(
    seats.flatMap { seat ->
        fun place(away: Int) = Vector(0.0, away.toDouble()).spun(2 * PI * seat.index / seats.size)
            .let { (x, y) -> PilePlace.Cell((ROUND + x).roundToInt(), (ROUND + y).roundToInt(), Shade.SPACE, TOKEN, TOKEN) }

        listOfNotNull(
            PileView(PileId("player", seat), "", PileLayout.STACK, listOf(piece(color(seat), Build.SETTLEMENT)), place(ROUND), kind = PieceKind.TOKEN),
            stone(seat)?.let { PileView(Piles.stone(seat), "", PileLayout.STACK, listOf(it), place(ROUND / 2), kind = PieceKind.TOKEN) },
        )
    },
)

/** Only these [places] on the island, as a board of their own. */
internal fun CatanState.part(places: Set<PileId>): TableView {
    val view = seenBy(me).run { copy(piles = piles.filter { it.id in places }, board = null) }
    val cells = view.piles.map { it.place as PilePlace.Cell }

    return view.part(cells.minOf { it.column }..cells.maxOf { it.column }, cells.minOf { it.row }..cells.maxOf { it.row })
}
