package com.sqftware.gamenight.games.gofish

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of Go Fish, up to a book, for a newcomer to watch. */
internal val recorded = Recording(seats = 3, seed = 2535, still = 4, "Everyone has 7 cards. Collect books: four cards of the same rank.", listOf(
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[3],"to":{"name":"hand","seat":2}}""", "Ann asks Cy for 3s. She may only ask for a rank she holds herself."),
    moved(2, """{"type":"say","word":"Give a 3"}""", "Cy has one, and has to give it to her. So Ann goes again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"hand","seat":2}}""", "She asks Cy for 2s."),
    moved(2, """{"type":"say","word":"Go fish"}""", "Cy has none, and tells her to go fish."),
    moved(0, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":0}}""", "Ann draws a card from the deck. It's a 9, not a 2, so her turn is over."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[1],"to":{"name":"hand","seat":0}}""", "Bea heard Ann ask for 3s. She has one too, so she asks Ann for them."),
    moved(0, """{"type":"say","word":"Give two 3s"}""", "Ann has to give up both of her 3s."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[3],"to":{"name":"hand","seat":2}}""", "Bea goes again, and asks Cy for 4s."),
    moved(2, """{"type":"say","word":"Give a 4"}""", "Cy has one, so now Bea holds at least two."),
    moved(1, """{"type":"play","from":{"name":"hand","seat":1},"positions":[0],"to":{"name":"hand","seat":0}}""", "She asks Ann for kings."),
    moved(0, """{"type":"say","word":"Go fish"}""", "Ann has none."),
    moved(1, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":1}}""", "Bea draws a card. It isn't a king, so it's Cy's turn."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[1],"to":{"name":"hand","seat":1}}""", "Cy asks Bea for queens, so now everyone knows that Cy has one."),
    moved(1, """{"type":"say","word":"Go fish"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws a queen, the very card asked for! That means another turn."),
    moved(2, """{"type":"play","from":{"name":"hand","seat":2},"positions":[4],"to":{"name":"hand","seat":1}}""", "Cy asks Bea for 6s."),
    moved(1, """{"type":"say","word":"Go fish"}""", ""),
    moved(2, """{"type":"flip","from":{"name":"deck"},"to":{"name":"hand","seat":2}}""", "Cy draws a card, but not a 6."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[4],"to":{"name":"hand","seat":1}}""", "Ann has a 4 too, and knows that Bea holds some. So she asks Bea for them."),
    moved(1, """{"type":"say","word":"Give two 4s"}""", "Bea gives up two 4s. Ann has three of them now, and goes again."),
    moved(0, """{"type":"play","from":{"name":"hand","seat":0},"positions":[5],"to":{"name":"hand","seat":2}}""", "Ann also has a queen, and Cy has at least two."),
    moved(2, """{"type":"say","word":"Give three queens"}""", "Cy has three! Four queens make a book, and whoever has the most books in the end wins."),
))
