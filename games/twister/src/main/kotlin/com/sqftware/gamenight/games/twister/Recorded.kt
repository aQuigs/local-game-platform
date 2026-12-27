package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** A whole game, up to the finger that slips, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 3, still = 17, "A phone lies flat between Ann and Bea. Each plays with the fingers of one hand.", listOf(
    waited(0, "An arrow is spun. It calls a finger and a color: for Ann, the index finger and red."),
    waited(1),
    moved(0, """{"type":"touch","pile":{"name":"board"},"spot":4}""", "Ann's finger lands on a red dot, marked black. It has to stay there."),
    waited(1),
    moved(1, """{"type":"touch","pile":{"name":"board"},"spot":19}""", "Bea plays from the other end. Her ring finger, marked purple, lands on green."),
    waited(1),
    moved(0, """{"type":"touch","pile":{"name":"board"},"spot":8}""", "Ann's middle finger goes on red too. Only one finger fits on a dot."),
    waited(1),
    moved(1, """{"type":"touch","pile":{"name":"board"},"spot":16}""", "Bea's pinky has to go on red, all the way across from her ring finger."),
    waited(1),
    moved(0, """{"type":"touch","pile":{"name":"board"},"spot":9}""", "Ann's ring finger goes on blue, close to her others. She has 20 seconds each time."),
    waited(1),
    moved(1, """{"type":"touch","pile":{"name":"board"},"spot":14}""", "Bea's index finger has to reach past her other two for a yellow dot."),
    waited(1),
    moved(0, """{"type":"touch","pile":{"name":"board"},"spot":5}""", "Ann's pinky goes on blue. Now all four of her fingers are down."),
    waited(1),
    moved(1, """{"type":"touch","pile":{"name":"board"},"spot":18}""", "Bea's four are down too. From now on, each call moves a finger already down."),
    waited(1),
    moved(0, """{"type":"touch","pile":{"name":"board"},"spot":0}""", "Ann's index finger is on red, but it still has to go to another red dot."),
    waited(1),
    moved(1, """{"type":"touch","pile":{"name":"board"},"spot":23}""", "Bea's ring finger has to find another green dot, and her hand twists."),
    moved(1, """{"type":"touch","pile":{"name":"board"},"spot":16,"isDown":false}""", "Her pinky slips off its dot. Whoever lets go is out, so Ann wins!"),
))
