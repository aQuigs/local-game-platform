package com.sqftware.gamenight.games.slots.oceanmagic

import com.sqftware.gamenight.games.slots.Weights
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.bare

/**
 * IGT's Ocean Magic Grand, by the pays on its own help pages, with its reels, lines and bubbles read off some 800 spins in films from casinos. IGT publishes none of
 * them, and the films leave how often a bubble stops on a logo open: with every logo seen on its reels, bubbles would burst over twice as often as in the films,
 * and pay back 122%. So its reels keep about three in four of those logos, for it to pay back as Ocean Magic does.
 */
internal data object OceanMagicGrand : Ocean(
    "Ocean Magic Grand",
    PrintedBoard.OCEAN_MAGIC_GRAND,
    bare(4, 72, 232, 203),
    Grid(reels = 5, rows = 6),
    Strips(
        // The symbol that the big stacks of all five share
        shared = Weights("13 30 11 13 2 29 16 8"),
        ring("XXXXXXHGGRRSSCJSSTFFFTTTRRRYYSXXXXXXFFLLTRRJJJRGGRRHHYYYRRTTRRY", fill),
        ring("XXXXXXYYYYJJRRRGHHHTTTGGGSGGHCYYRRRSXXXXXXJJJFFFGGRRRSSSSLHHTYYHHHFRGGGLG", fill),
        ring("XXXXXXFFFTTHHHJJJTYYJYYYGGYYGGYYYYYLYYYRRRRRRRRFFFFFRRRFFGGGLGTYYFFYFFLGGXXXXXXYYYFYYYYYHHRRRYYYRRSYYGGHHJJJTLLFFFJGJJSSGGFFCRRFFFJJJYYTTTSSSHH", fill),
        ring("XXXXXXRRYYSSSLLSRRSSYLLLYSSRRSSGGGGRRGGGJJJHFFFFLLFRRRRJJJRRGGYYCRRRRTTTTTTRRRXXXXXXRRHSSYHSSGGGHHYYYYYYLLYYYTTRRRYYJJLHFFFFHGGSSSRRSGGGGRRFFFYYFFHHH", fill),
        ring("XXXXXXYYLLYYYJJJYYYYTFFYYYYYYHHRRFRRLJJTLCRRRLRTSSFYYFFSLLSFFJJJLLJYYYRRJJFFHHJJJJHHYTTSSXXXXXXFFHHYYYYYYYYSSSGGGGRRFFGGYYGGFFJJTTRRRYYTTTYYSSSLSGFFRRJJTYYYYJJTTYYJJRRRRRJJRRLYYYYRRF", fill),
    ),
    grandLines,
    grandPays,
    // As counted in films, which always play with Bubble Boost, where the horn blew on 19% of spins and 47% of free games, a few times only for a big bubble: those
    // without it come a little more often, for what it pays back to be as with it
    tides = Tides(
        plain = Tide(0.066),
        boosted = Tide(0.055, blows = 0.184, mean = 1.75, big = 0.015),
        free = Tide(0.025),
        freeBoosted = Tide(0.025, blows = 0.455, mean = 1.75, big = 0.048),
    ),
    wagers = OceanMagic.wagers,
    inPlay = 63,
    freeStrips = OceanMagicGrandFree,
    freeBubbles = 2,
)

/** Where the big stacks are, which hold the symbol that all reels share for a spin. */
private val fill = Fill("X", "S J F T H Y R G")

/** A ring that stops at each place as often, in paid spins and free ones. */
private fun ring(letters: String, vararg fills: Fill) = Weights(List(letters.length) { 1 }).let { Strip(letters, it, it, *fills) }

/** The row of each reel that each of its 38 lines goes along, numbered as the machine has them. */
private val grandLines: List<String> = """
    11111 22222 33333 44444 00000 55555 12321 43234 23432 32123
    34543 21012 01210 54345 10001 45554 01110 54445 23332 32223
    01234 54321 12345 43210 00111 55444 11011 44544 01010 54545
    12121 43434 24203 31352 34343 21212 45455 10100
""".trim().split(Regex("\\s+"))

/** As its help shows them with Bubble Boost, which films of it never show without. */
private val grandPays = listOf(Pays(LOGO, 5, 15, 50, 350)) + "SJ".map { Pays(it, 10, 30, 100) } + "FTH".map { Pays(it, 10, 20, 75) } + "YRG".map { Pays(it, 15, 35) }

/** Its reels in free games, which have no big stacks that all share. */
internal val OceanMagicGrandFree = Strips(
    Weights("1"),
    ring("YRRRCJJRRHHHHTRLJJLFFJJGHRRGGRRTTHHTTYYYSTGYRRTTRTTJSSSSFFGGTRFFGGGR"),
    ring("CRGGLHHHHJJJYYGLGRRYYYGGJHHFTGLJJJGLFFFRRGGSSSSGGGTTTLRRGYGTTGGGRHHJGSTTFFLL"),
    ring("JJYYJJJJFTTRTTFCJRRYYHHHHFGGSSJJFTJJSSSSYYSSJLYYJJJJYYJSGYYSSLFFGGGFYYSSGGGSSLLSSSYYYYHHRRRLYYYHHYYHRYYHHYYFFYFFTTHHHRHHYYRRRSFFFRRLLLLFFSYYFF"),
    ring("TTJJLLLLLLLRRGGJJRYYYYFFLYYSSSRRHHYYGGGYYRRGGGRRRGGYYLFJJJRRRRHHLLYYRRRLLCSSSFFFLYYYGGSSSGGSSYYYYYYYYYYFFGGSSSHHFFFTTHHHYYYLGGSSSSSYYTTGGGGJJT"),
    ring("SSGGGCFFFFYYRRYYYYTTTTFFYYJLLJLLJJJJYYYYTYYYYYYJJYJJJJHHSSSSJJFFFFFSSSYYJJJJTTFYYJJJJYYYYSSSFFYYHHHLLLLLLLGGYYRRRRYYYYYYJJJJJHTTTTGGGYYJJYYYYJJJJJFJJJJYYTTJJFFLLLLJJJTTTTFFFFHHHHYYYYYTFFYYYYYY"),
)
