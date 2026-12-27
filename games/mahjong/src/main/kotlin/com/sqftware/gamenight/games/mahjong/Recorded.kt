package com.sqftware.gamenight.games.mahjong

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** A whole hand of Mahjong, won with a chow, a pung and the last tile called from others, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 187789, still = 28, "Whoever first collects four sets and a pair wins. But first, everyone draws a wind.", listOf(
    moved(0, """{"type":"say","word":"Draw a tile","at":[{"name":"middle"}]}""", "Ann draws the south wind. Whoever has the east wind goes first."),
    moved(1, """{"type":"say","word":"Draw a tile","at":[{"name":"middle"}]}""", ""),
    moved(2, """{"type":"say","word":"Draw a tile","at":[{"name":"middle"}]}""", ""),
    moved(3, """{"type":"say","word":"Draw a tile","at":[{"name":"middle"}]}""", "That's Dee."),
    moved(0, """{"type":"say","word":"Build your wall","at":[{"name":"middle"}]}""", "Together, they build a wall of all the tiles, shuffled and face down."),
    moved(1, """{"type":"say","word":"Build your wall","at":[{"name":"middle"}]}""", ""),
    moved(2, """{"type":"say","word":"Build your wall","at":[{"name":"middle"}]}""", ""),
    moved(3, """{"type":"say","word":"Build your wall","at":[{"name":"middle"}]}""", ""),
    moved(3, """{"type":"roll","pile":{"name":"dice"}}""", "Dee's roll decides where the wall is opened."),
    moved(3, """{"type":"say","word":"Take 14 tiles"}""", "Dee takes 14 tiles, and the others take 13."),
    moved(0, """{"type":"say","word":"Take 13 tiles"}""", "A set is three in a row or three alike. Ann has one: the 4, 5 and 6 of characters."),
    moved(1, """{"type":"say","word":"Take 13 tiles"}""", ""),
    moved(2, """{"type":"say","word":"Take 13 tiles"}""", ""),
    moved(3, """{"type":"say","word":"Lay flowers"}""", "Flowers and seasons are only a bonus. They're put aside, and new tiles replace them."),
    moved(1, """{"type":"say","word":"Lay flowers"}""", ""),
    moved(2, """{"type":"say","word":"Lay flowers"}""", ""),
    moved(3, """{"type":"play","from":{"name":"hand","seat":3},"positions":[4],"to":{"name":"middle"},"word":"Discard"}""", "Dee starts by discarding a tile that's no use, the 1 of bamboo."),
    moved(0, """{"type":"say","word":"Chow"}""", "Ann calls for it. With her 2 and 3 of bamboo, it makes a chow, which is three in a row."),
    waited(1, "A chow can only be called by whoever is next. Ann has to leave it open on the table."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[0],"to":{"name":"middle"},"word":"Discard"}""", "Then she discards a tile herself, an 8 of circles that fits nothing she has."),
    moved(1, """{"type":"say","word":"Draw","at":[{"name":"wall22"}]}""", "Nobody calls for it, so Bea draws a tile from the wall. That's how most turns start."),
    waited(1),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[8],"to":{"name":"middle"},"word":"Discard"}""", "She discards a south wind. Ann has two of those."),
    moved(0, """{"type":"say","word":"Pung"}""", "Ann calls, though Cy is next. Three alike are a pung, which anyone may call for."),
    waited(1),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[1],"to":{"name":"middle"},"word":"Discard"}""", "She discards the red dragon. Now she needs only one more tile."),
    moved(1, """{"type":"say","word":"Draw","at":[{"name":"wall23"}]}""", "Ann has a pair of 2s, and a 7 and an 8 of bamboo. A 6 or a 9 would make that a set."),
    waited(1),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[10],"to":{"name":"middle"},"word":"Discard"}""", "Bea discards the 9 of bamboo."),
    moved(0, """{"type":"say","word":"Mahjong"}""", "That's a tile Ann needs, so she calls mahjong. She has four sets and a pair, and wins."),
    waited(1, "Only the winner is paid, 16 points here. Bea pays half, since the last tile was hers."),
))
