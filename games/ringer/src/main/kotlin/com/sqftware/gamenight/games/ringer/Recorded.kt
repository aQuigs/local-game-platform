package com.sqftware.gamenight.games.ringer

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A whole game of ringer, from the flick that says who starts to the seventh marble, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 2, "Thirteen marbles lie in the ring. Whoever knocks the most out of it wins.", listOf(
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"fast":3200}""", "To see who starts, both flick a shooter at the far line. Whoever stops nearer it starts."),
    moved(1, """{"type":"shoot","pile":{"name":"ring"},"fast":2600}""", "Bea's stops short of the line. Ann's lies nearer, so Ann starts."),
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"toward":1857,"fast":8000,"from":30}""", "She may shoot from anywhere on the ring. She flicks hard, into the cross of marbles."),
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"toward":2960,"fast":18000}""", "Two are out, so she shoots again, from where her shooter stopped. But too hard."),
    moved(1, """{"type":"shoot","pile":{"name":"ring"},"toward":3303,"fast":5000,"from":440}""", "One more is out, but so is her shooter, and that ends her turn. Now Bea shoots."),
    moved(1, """{"type":"shoot","pile":{"name":"ring"},"toward":1355,"fast":1400}""", "Bea knocked one out, so she goes on. She aims at the next marble, but too softly."),
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"toward":3150,"fast":3500,"from":375}""", "It stopped just short of the edge. None went out, so it's Ann's turn again."),
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"toward":3407,"fast":6500}""", "That's 4 for Ann. Her shooter stopped by the others, which makes her next shot easy."),
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"toward":1704,"fast":2500}""", "That's 5. She goes on as long as a marble goes out and her shooter stays in."),
    moved(0, """{"type":"shoot","pile":{"name":"ring"},"toward":60,"fast":2500}""", "That's 6. With one more she has 7 of the 13, and Bea can't catch her."),
))
