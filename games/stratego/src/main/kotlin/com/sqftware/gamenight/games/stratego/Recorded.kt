package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game of Stratego from arranging the armies to a captured flag, with a marshal that a spy beats, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 27347, still = 11, "Ann can't see which of Bea's pieces is which. Whoever captures the other's flag wins.", listOf(
    moved(0, """{"type":"swap","from":{"name":"i3"},"position":0,"with":{"name":"c1"},"other":0}""", "First, Ann can swap her own pieces around. She puts her spy behind a scout."),
    moved(0, """{"type":"swap","from":{"name":"a4"},"position":0,"with":{"name":"f3"},"other":0}""", "Her strongest piece is the marshal, a 10. That one goes in front."),
    moved(0, """{"type":"say","word":"Ready"}""", "Her flag stays in the back row, beside two bombs. Flags and bombs never move."),
    moved(1, """{"type":"say","word":"Ready"}""", "Bea's flag could be any of her pieces."),
    moved(0, """{"type":"play","from":{"name":"i4"},"positions":[0],"to":{"name":"i7"}}""", "A scout can go any distance. It attacks, but Bea's marshal has the higher number and wins."),
    moved(1, """{"type":"play","from":{"name":"i7"},"positions":[0],"to":{"name":"i6"}}""", "Now Ann knows which one that is. Bea sends it forward anyway, as few can beat it."),
    moved(0, """{"type":"play","from":{"name":"a4"},"positions":[0],"to":{"name":"a5"}}""", "On the other side, Ann sends her own marshal forward."),
    moved(1, """{"type":"play","from":{"name":"i6"},"positions":[0],"to":{"name":"i5"}}""", "All pieces but scouts go one square a turn."),
    moved(0, """{"type":"play","from":{"name":"a5"},"positions":[0],"to":{"name":"a6"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"i5"},"positions":[0],"to":{"name":"i4"}}""", "Bea's marshal has come up to Ann's army, ready to attack."),
    moved(0, """{"type":"play","from":{"name":"i3"},"positions":[0],"to":{"name":"i4"}}""", "But the spy attacks first, and that's how it beats a marshal. Bea's best piece is out."),
    moved(1, """{"type":"play","from":{"name":"a7"},"positions":[0],"to":{"name":"a6"}}""", "Bea attacks with a scout to see what's coming. It's lost, but now she knows."),
    moved(0, """{"type":"play","from":{"name":"a6"},"positions":[0],"to":{"name":"a7"}}""", "Only a bomb or Bea's spy can beat Ann's marshal now."),
    moved(1, """{"type":"play","from":{"name":"i8"},"positions":[0],"to":{"name":"i7"}}""", "Bea can't get her spy there, so she goes after Ann's, which any attacker beats."),
    moved(0, """{"type":"play","from":{"name":"a7"},"positions":[0],"to":{"name":"a8"}}""", "The marshal takes another scout, and moves into its place."),
    moved(1, """{"type":"play","from":{"name":"i7"},"positions":[0],"to":{"name":"i6"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"a8"},"positions":[0],"to":{"name":"a9"}}""", "It takes a lieutenant too."),
    moved(1, """{"type":"play","from":{"name":"i6"},"positions":[0],"to":{"name":"i5"}}""", "Bea is next to Ann's spy now."),
    moved(0, """{"type":"play","from":{"name":"a9"},"positions":[0],"to":{"name":"a10"}}""", "The piece in the corner never moved. It could be a bomb, but it's the flag! Ann wins."),
))
