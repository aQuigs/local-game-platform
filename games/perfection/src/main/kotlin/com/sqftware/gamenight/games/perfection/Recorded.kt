package com.sqftware.gamenight.games.perfection

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved
import com.sqftware.gamenight.table.waited

/** A race that ends as time runs out and the trays pop, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 17, "Everyone has the same 25 shapes, and a tray with a hole for each of them.", listOf(
    moved(0, """{"type":"say","word":"Start"}""", "Nobody starts before everyone is ready. Ann is."),
    moved(1, """{"type":"say","word":"Start"}""", "So is Bea, and the timer runs. They have 60 seconds to fit every shape."),
    moved(0, """{"type":"play","from":{"name":"s12"},"positions":[0],"to":{"name":"h12"}}""", "Each shape fits only one hole. Ann starts with an easy one, the circle."),
    moved(0, """{"type":"play","from":{"name":"s13"},"positions":[0],"to":{"name":"h13"}}""", "The cross is next."),
    moved(1, """{"type":"play","from":{"name":"s1"},"positions":[0],"to":{"name":"h1"}}""", "Bea races at the same time, on a tray of her own. Ann only sees how many she has in."),
    moved(0, """{"type":"play","from":{"name":"s5"},"positions":[0],"to":{"name":"h5"}}""", "The star has five points. Another shape has six, so Ann has to look twice."),
    moved(0, """{"type":"play","from":{"name":"s17"},"positions":[0],"to":{"name":"h17"}}""", "She fits that one too."),
    moved(1, """{"type":"play","from":{"name":"s12"},"positions":[0],"to":{"name":"h12"}}""", "Whoever fits all 25 first wins. Bea has two in, and Ann has four."),
    moved(0, """{"type":"play","from":{"name":"s2"},"positions":[0],"to":{"name":"h2"}}""", "There are two shapes like an S."),
    moved(0, """{"type":"play","from":{"name":"s14"},"positions":[0],"to":{"name":"h14"}}""", "One of them is backward, so it has a hole of its own."),
    moved(1, """{"type":"play","from":{"name":"s13"},"positions":[0],"to":{"name":"h13"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"s0"},"positions":[0],"to":{"name":"h0"}}""", "Each shape turns to fit by itself. Ann only has to find the right hole."),
    moved(0, """{"type":"play","from":{"name":"s15"},"positions":[0],"to":{"name":"h15"}}""", ""),
    moved(1, """{"type":"play","from":{"name":"s5"},"positions":[0],"to":{"name":"h5"}}""", "Bea has fitted four, and not much time is left."),
    moved(0, """{"type":"play","from":{"name":"s24"},"positions":[0],"to":{"name":"h24"}}""", "Shapes that look alike cost the most time. This is one of two triangles."),
    moved(0, """{"type":"play","from":{"name":"s7"},"positions":[0],"to":{"name":"h7"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"s3"},"positions":[0],"to":{"name":"h3"}}""", "The hexagon has six sides, and the octagon eight."),
    moved(1, """{"type":"play","from":{"name":"s24"},"positions":[0],"to":{"name":"h24"}}""", ""),
    moved(0, """{"type":"play","from":{"name":"s19"},"positions":[0],"to":{"name":"h19"}}""", ""),
    waited(1, "Time is up. Pop! The trays throw out every shape. Ann fitted 12 and Bea 5, so she wins."),
))
