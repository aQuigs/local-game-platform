package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** Three elections of Secret Hitler as a Liberal sees them, with a policy that gives a Fascist away, for a newcomer to watch. */
internal val recorded = Recording(seats = 5, seed = 243, still = 23, "Three of the five are Liberals, and Ann is one. The others are a Fascist and Hitler.", listOf(
    moved(0, """{"type":"point","seat":1}""", "Ann runs for President first. She picks Bea to run with her, as Chancellor."),
    moved(0, """{"type":"say","word":"Call the vote"}""", "Everyone votes on the two of them. More than half have to say Ja, which is yes."),
    moved(0, """{"type":"say","word":"Ja!"}""", ""),
    moved(1, """{"type":"say","word":"Ja!"}""", "The Liberals win if five Liberal policies pass, and the Fascists if six of theirs do."),
    moved(2, """{"type":"say","word":"Ja!"}""", ""),
    moved(3, """{"type":"say","word":"Nein"}""", ""),
    moved(4, """{"type":"say","word":"Ja!"}""", "They're elected, 4 to 1. Ann draws three policies, which only she sees."),
    moved(0, """{"type":"play","from":{"name":"tiles","seat":0},"positions":[0],"to":{"name":"discard"},"word":"Discard"}""", "One is Liberal and two are Fascist. She discards a Fascist one, and Bea gets the rest."),
    moved(1, """{"type":"play","from":{"name":"tiles","seat":1},"positions":[0],"to":{"name":"Fascist 1"},"word":"Enact"}""", "Bea passes the Fascist one, though she had a choice. So she can't be a Liberal."),
    moved(1, """{"type":"point","seat":4}""", "Bea runs for President next, and picks Eve as her Chancellor."),
    moved(1, """{"type":"say","word":"Call the vote"}""", "Ann can tell the others what Bea did, but Bea can say that she had no choice."),
    moved(0, """{"type":"say","word":"Nein"}""", "Ann votes against them, of course: Nein."),
    moved(1, """{"type":"say","word":"Ja!"}""", ""),
    moved(2, """{"type":"say","word":"Nein"}""", "If three votes in a row fail, the top policy of the pile passes by itself."),
    moved(4, """{"type":"say","word":"Ja!"}""", ""),
    moved(3, """{"type":"say","word":"Nein"}""", "Cy and Dee are against them too, so this one fails."),
    moved(2, """{"type":"point","seat":0}""", "Cy is next, and picks Ann to be Chancellor."),
    moved(2, """{"type":"say","word":"Call the vote"}""", "After three Fascist policies, the Fascists also win if Hitler is elected Chancellor."),
    moved(0, """{"type":"say","word":"Ja!"}""", ""),
    moved(1, """{"type":"say","word":"Nein"}""", ""),
    moved(2, """{"type":"say","word":"Ja!"}""", ""),
    moved(4, """{"type":"say","word":"Nein"}""", ""),
    moved(3, """{"type":"say","word":"Ja!"}""", "It's 3 to 2. Bea and Eve are the two against, so Ann suspects Eve as well now."),
    moved(2, """{"type":"play","from":{"name":"tiles","seat":2},"positions":[0],"to":{"name":"discard"},"word":"Discard"}""", "Cy draws three policies, discards one in secret, and hands Ann the other two."),
    moved(0, """{"type":"play","from":{"name":"tiles","seat":0},"positions":[0],"to":{"name":"Liberal 1"},"word":"Enact"}""", "One is Liberal, so Ann passes it. Cy could have kept it from her, but didn't."),
))
