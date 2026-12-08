package com.sqftware.gamenight.cards

/** The pictures on face cards and jokers, as an SVG with a symbol named for each rank that has one, for whatever draws cards. */
val cardPictures: String by lazy { checkNotNull(Card::class.java.classLoader?.getResource("cards/pictures.svg")) { "The pictures are not in the app" }.readText() }
