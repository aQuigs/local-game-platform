package com.sqftware.gamenight.games.kerplunk

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of KerPlunk for two, from the first free stick to the last marble, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 40, still = 19, "The sticks hold up 32 marbles. Whoever has the fewest marbles at the end wins.", listOf(
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[3],"to":{"name":"pulled"},"word":"Pull"}""", "Ann pulls out a stick with no marble on it, so nothing falls."),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[3],"to":{"name":"pulled"},"word":"Pull"}""", "Bea looks for another like it."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[4],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[6],"to":{"name":"pulled"},"word":"Pull"}""", "They take turns, and always have to pull one."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[9],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[10],"to":{"name":"pulled"},"word":"Pull"}""", "Only a few sticks are left with nothing on them."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[13],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[21],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[21],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[15],"to":{"name":"pulled"},"word":"Pull"}""", "Bea thought this one was free too, but it held up two marbles. They drop into her tray."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[4],"to":{"name":"pulled"},"word":"Pull"}""", "Whatever falls counts for whoever pulled the stick. Ann finds a free one again."),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[8],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[10],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[3],"to":{"name":"pulled"},"word":"Pull"}""", "Now there is a marble on every stick. Bea pulls one that holds a single marble."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[7],"to":{"name":"pulled"},"word":"Pull"}""", "Nothing fell, since other sticks caught it. Ann tries the same."),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[8],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[8],"to":{"name":"pulled"},"word":"Pull"}""", "With each stick the gaps grow wider."),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[9],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[11],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[5],"to":{"name":"pulled"},"word":"Pull"}""", "This one held up far more than it seemed to, and 9 marbles crash down."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[3],"to":{"name":"pulled"},"word":"Pull"}""", "Now almost every stick lets some go. Ann drops only 2."),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[2],"to":{"name":"pulled"},"word":"Pull"}""", "Both look for the stick that holds the fewest."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[1],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[7],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[2],"to":{"name":"pulled"},"word":"Pull"}""", "Ann finds one that lets nothing go. She has 5 marbles, and Bea has 16."),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[2],"to":{"name":"pulled"},"word":"Pull"}""", "From here on, every stick drops at least one."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[4],"to":{"name":"pulled"},"word":"Pull"}""", ""),
    moved(1, """{"type":"play","from":{"name":"tube"},"positions":[2],"to":{"name":"pulled"},"word":"Pull"}""", "Even the best stick left costs Bea 4."),
    moved(0, """{"type":"play","from":{"name":"tube"},"positions":[1],"to":{"name":"pulled"},"word":"Pull"}""", "The last 5 fall for Ann. She has 11 marbles to Bea's 21, so she wins."),
))
