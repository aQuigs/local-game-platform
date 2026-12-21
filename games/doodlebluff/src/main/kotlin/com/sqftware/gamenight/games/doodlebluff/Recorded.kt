package com.sqftware.gamenight.games.doodlebluff

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

private val potato = Drawing(listOf(
    -11, 636412, 659440, 678471, 699505, 715538, 726577, 732617, 734663, 732705, 720744, 700782, 679814, 653837, 623859, 592872, 562883, 533895, 500897,
    470900, 437898, 403887, 371872, 341848, 319816, 296783, 284743, 278701, 278658, 279618, 286579, 293543, 304506, 320468, 333434, 357403, -1, -9,
    476539, 470563, 455582, 437593, 413592, 389579, 379562, 373540, 380516, 394496, 416487, 440492, 460500, 472520, 478544, -1, 523547, 527525, 536503,
    555490, 581487, 601496, 618515, 625536, 625559, 612578, 588590, 563591, 543583, 530563, 521539, -1, 477536, 500526, 523536, -1, -4, 438544, 434554,
    425552, 422545, 426537, 435538, 440545, -1, 579544, 574554, 566554, 561545, 566537, 575537, 579545, -1, -5, 572634, 566643, 552658, 532662, 512666,
    491668, 467662, 451656, 437647, 426630, -1, -4, 503186, 773272, 507370, 238280, 503188, -1, 356321, 362400, 430425, 502429, 576424, 644397, 646319,
    -1, -7, 504280, 617294, 730316, 738389, 736454, -1, 734455, 716520, -1, 734455, 736526, -1, 734455, 756518, -1, -11, 283690, 219657, 162601, -1, -4,
    62560, 230502, 254553, 86616, 59562, -1, 79616, 67619, 59603, 58581, 65565, 76558, 83574, 85598, 79613, -1, -5, 140532, 166590, -1, 156526, 182584,
    -1, 168590, 150650, -1, 176588, 192648, -1, -11, 716683, 799722, 819791, 736801, -1, 429902, 428967, 379974, -1, 572901, 574963, 626969, -1, -10,
    483711, 518711, 513741, 537819, 502849, 470820, 490744, 481713, -1, -11, 374740, 366747, 354748, 347741, 354732, 367732, -1, 651645, 641649, 628644,
    629636, 640633, 651637, -1, 622800, 617807, 604807, 598801, 604794, 614792, -1, 406830, 400835, 389836, 385830, 390825, 400823, -1,
))

/** The first drawing of a game of Doodle Bluff, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 260, still = 10, "Everyone gets an odd title and draws it. Ann's is a potato with a law degree.", listOf(
    moved(0, """{"type":"say","word":"Start drawing"}""", "Everyone taps Start drawing, and they all draw at the same time."),
    moved(1, """{"type":"say","word":"Start drawing"}""", ""),
    moved(2, """{"type":"say","word":"Start drawing"}""", ""),
    moved(0, """{"type":"say","word":"I'm done"}""", "Ann puts her pen down.", mapOf(0 to potato)),
    moved(1, """{"type":"say","word":"I'm done"}""", "When everyone's done, they look at one drawing at a time. Ann's is first."),
    moved(2, """{"type":"say","word":"I'm done"}""", ""),
    moved(1, """{"type":"write","word":"Use it","least":1,"most":80,"spaced":true,"text":"THE EGG THAT GOT INTO COLLEGE"}""", "Bea makes up a title that the others might take for the real one."),
    moved(2, """{"type":"write","word":"Use it","least":1,"most":80,"spaced":true,"text":"MASHED BUT EDUCATED"}""", "So does Cy."),
    moved(1, """{"type":"play","from":{"name":"titles"},"positions":[2],"to":{"name":"pad","seat":0},"word":"Pick it"}""", "The app mixes in a few more. Bea picks the one that Cy made up: a point for Cy."),
    moved(2, """{"type":"play","from":{"name":"titles"},"positions":[0],"to":{"name":"pad","seat":0},"word":"Pick it"}""", "Cy finds the real one: 2 points for Cy, and 1 for Ann, who drew it."),
))
