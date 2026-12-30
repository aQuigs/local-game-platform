package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.GameHistory
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.Pace
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.SavedPremoves
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestPresence
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.platform.TestUpdates
import com.sqftware.gamenight.platform.Updates
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.UpnpRouter
import com.sqftware.gamenight.transport.lan.thisMachine
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.theme.SavedLook

/** The app's model on a device that remembers nothing but what is given here. */
internal fun testModel(playerName: TestStore = TestStore(), pace: Pace = Pace.UNHURRIED, updates: Updates = TestUpdates()) = GameNightModel(
    thisMachine(),
    DirectInternet(UpnpRouter({ null })),
    SavedPlayerName(playerName, device = "Pixel 8"),
    SavedFavorites(TestStore()),
    HouseRules(TestStore()),
    PlayerStats(TestStore()),
    GameHistory(TestJournals()["games"], Catalog),
    SavedLook(TestStore()),
    SavedWording(TestStore()),
    SavedCueSettings(TestStore()),
    SavedPremoves(TestStore()),
    Visits(TestStore()),
    TestPresence(),
    updates,
    HandOrders(TestStore()),
    pace = pace,
)
