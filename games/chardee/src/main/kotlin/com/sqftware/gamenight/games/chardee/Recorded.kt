package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** How one team gets past Mind, by cards of three kinds, and then loses its nerve at the dartboard, for a newcomer to watch. */
internal val recorded = Recording(seats = 4, seed = 17930, still = 22, "Two teams race along a plank: the Geese, Ann and Cy, and the Thundermen, Bea and Dee.", listOf(
    moved(0, """{"type":"say","word":"Start the clock"}""", "They have 15 minutes. While the clock runs, nobody may ask a question."),
    moved(0, """{"type":"say","word":"Draw","at":[{"name":"pack"}]}""", "The Geese draw a card. Three cards get a team past the first level, Mind."),
    moved(1, """{"type":"say","word":"Show the answer"}""", "They answer out loud, and only then does Bea show the answer."),
    moved(1, """{"type":"pointat","pile":{"name":"team0"},"position":0}""", "The other team is always the judge. Bea says the Geese had it, so they win the card."),
    moved(1, """{"type":"say","word":"Draw","at":[{"name":"pack"}]}""", "The Thundermen have to stack everyone's empty cups. They do that in the room."),
    moved(1, """{"type":"say","word":"Start the 45 seconds"}""", ""),
    moved(0, """{"type":"say","word":"Failed"}""", "Their tower falls over, so Ann judges that they failed."),
    moved(0, """{"type":"say","word":"Steal it"}""", "Now the Geese may steal the card by doing better."),
    moved(0, """{"type":"say","word":"Start the 45 seconds"}""", ""),
    moved(3, """{"type":"say","word":"They did it"}""", "The Geese's tower stands for five seconds, so they win a second card."),
    moved(0, """{"type":"say","word":"Draw","at":[{"name":"pack"}]}""", "Some cards are played on the screen. This time it's a broken beer bottle."),
    moved(0, """{"type":"play","from":{"name":"shard0"},"positions":[0],"to":{"name":"gap0"}}""", "Ann and Cy have 45 seconds to put it back together."),
    moved(2, """{"type":"play","from":{"name":"shard1"},"positions":[0],"to":{"name":"gap1"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"shard2"},"positions":[0],"to":{"name":"gap2"}}""", ""),
    moved(2, """{"type":"play","from":{"name":"shard3"},"positions":[0],"to":{"name":"gap3"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"shard4"},"positions":[0],"to":{"name":"gap4"}}""", ""),
    moved(2, """{"type":"play","from":{"name":"shard5"},"positions":[0],"to":{"name":"gap5"}}""", "That's their third card. The Geese move up to the second level, Body."),
    moved(1, """{"type":"say","word":"Start the clock"}""", ""),
    moved(1, """{"type":"say","word":"Draw","at":[{"name":"pack"}]}""", "The Thundermen draw a chance card, which sends them straight to jail."),
    moved(1, """{"type":"say","word":"OK"}""", "To get out, they'll have to eat every ingredient of a cake, one by one."),
    moved(0, """{"type":"say","word":"Draw","at":[{"name":"pack"}]}""", "Body cards are about pain and endurance. This one has four darts and Cy's finger."),
    moved(2, """{"type":"touch","pile":{"name":"target"},"spot":0}""", "Cy holds a finger on the bullseye until each dart is in the air."),
    moved(1, """{"type":"say","word":"Throw"}""", ""),
    moved(2, """{"type":"touch","pile":{"name":"target"},"spot":0,"isDown":false}""", "Bea throws, and Cy lets go just in time. Letting go too soon would lose the card."),
    waited(1, ""),
    moved(2, """{"type":"touch","pile":{"name":"target"},"spot":0}""", "It takes four dodges to win the card, and each dart flies faster than the last."),
    moved(3, """{"type":"say","word":"Throw"}""", ""),
    waited(1, "Cy doesn't let go in time, and the dart hits the finger. The Geese fail this one."),
    moved(1, """{"type":"say","word":"Steal it"}""", "The Thundermen may steal it. The first team past the third level, Spirit, wins the game."),
))
