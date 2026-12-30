package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.GameHistory
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.Internet
import com.sqftware.gamenight.platform.Journals
import com.sqftware.gamenight.platform.KeyValueStore
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.Presence
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.SavedPremoves
import com.sqftware.gamenight.platform.ShownOnce
import com.sqftware.gamenight.platform.Stock
import com.sqftware.gamenight.platform.Updates
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.theme.SavedLook

/** The model as every phone has it, out of what each has of its own, with a [store] and [journals] for each name that it keeps something under. */
fun gameNight(
    neighborhood: Neighborhood,
    internet: Internet,
    phoneName: String,
    presence: Presence,
    updates: Updates,
    store: (String) -> KeyValueStore,
    journals: (String) -> Journals,
) = GameNightModel(
    neighborhood,
    internet,
    SavedPlayerName(store("player"), phoneName),
    SavedFavorites(store("favorites")),
    HouseRules(store("rules")),
    PlayerStats(store("stats")),
    GameHistory(journals("history")["games"], Catalog),
    SavedLook(store("look")),
    SavedWording(store("wording")),
    SavedCueSettings(store("cues")),
    SavedPremoves(store("play")),
    Visits(store("seat")),
    presence,
    updates,
    HandOrders(store("hands")),
    stock = Stock(store("stock")),
    saved = SavedGames(journals("games"), Catalog, stands = journals("states")),
    shownOnce = ShownOnce(store("shown")),
)
