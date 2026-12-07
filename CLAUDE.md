# local-game-platform

Game Night (`com.sqftware.gamenight`): card games with friends in the same room, with no internet. It is a platform, not one game: each game is a rules module built on shared constructs (players, turns, piles, hands). Shithead and War come first. Native Kotlin + Jetpack Compose, built and tested entirely from the CLI.

## Decided so far

- **Rules are enforced.** The app deals, tracks turns, allows only legal moves and names the winner. The pile and move model stays general enough that a rule-free open table can later be just another game.
- **One phone hosts and is the authority.** It runs the rules and holds the whole state. Every other device is a thin client: it sends moves and gets back only the view its player may see. Hidden cards never leave the host, a reconnect is a resent view, and a client needs no game logic.
- **A move answers a snapshot.** It is refused as stale once its seat has moved, or what its seat may do has changed, since then. So a second tap never plays into a situation its player has not seen, while seats acting at once (every flip in War) do not make each other stale. The table screen adds the other half: a move newly offered to a seat, or offered again once it has been made, cannot be touched until it has been on screen a moment, so a tap already on its way lands on nothing. One that was on offer all along can be, so a slap does not wait on its own player's flip. Who may move is not who the game waits on (`Game.waitingOn`): anyone may slap, but the table waits only on the seat whose flip it is.
- **A table of players is a `Room` on the host, and each other device is a `Guest`.** The host's own player has seat 0. A guest asks to join, is told who is at the table, and from the deal is sent snapshots for its own seat only. A guest whose line drops mid-game keeps its seat and gets it back with the key it was given when seated. Everyone is told which seats' lines are down, and how the game is played under the house rules the table was opened with. A guest called the same as someone at the table is numbered ("Bea 2"). Messages are JSON, which a browser can speak; each game family supplies how its moves and views are written (`CardWire`), and `WireTest` and `CardWireTest` pin the format. A host and a guest sit at one table only if their apps agree on both versions: `PROTOCOL` for the platform's messages and `Wire.version` for the family's, each raised with any change an older app could not read.
- **Local Wi-Fi is the first transport.** The host serves the game on the local network: a shared Wi-Fi or one phone's hotspot, neither needing internet. It is the only transport a browser can join, and extra players can be driven from the Mac against the emulator. The transport is a port, so Nearby Connections (no network at all, but Android only and real phones only) can become a second adapter. `transport/lan` carries each line over a WebSocket, and each end takes the other for gone after a few seconds of silence, since a phone out of range says nothing. On Android a table is announced and found as a `_gamenight._tcp` service, and from Android 17 the player must allow the local network (`ACCESS_LOCAL_NETWORK`) before the app hosts or looks. A guest whose phone does not find a table types the address its host's lobby shows. The search and the host's lobby say when the phone is on no network that others could share (`Neighborhood.reachable`).
- **Anything without the app joins in its browser,** such as a laptop or an iPhone. The host serves a page at the address its lobby shows, in words and as a QR code, from the server that carries the lines, and the page is a guest like any other: no rules, no build step, nothing from the internet. It is told which versions to speak by the host that serves it, so the two cannot disagree. What a seat can do is worked out twice, in `Picking.kt` and in the page's `offer.js`: a change to one is a change to both, as is a new kind of move or view.
- **A game is a pure rules module:** state, legal moves, applying a move and a per-player view, with a seeded shuffle and no Android. Every game passes one shared contract test: the same seed gives the same game, the table always holds exactly the pack, a view shows no face its pile hides, a move never changes the state it was played on, play always finishes, the game's account of how it is played changes with each of its house rules, and seats see different cards only in a game that says it has hands. The contract plays at random unless a game's tests tell its player how to choose: Shithead's leans to its lowest rank, since a player with no sense can keep that game going past any bound. Which piles a game deals face down is the game's own rule, tested with the game.
- **One generic table UI.** A game describes its piles (what they are called, how and where they lie, who may see them), and one renderer draws any card game, so a new game is rules only. It offers moves from the legal moves alone: a player touches a pile to turn its card, or picks cards a play may hold and plays them, or takes a pile, by button or by touching the pile, or says a word by its button. What can go to several piles is picked up by one touch and goes to the pile touched next. What no pile shows (a score, a bid) is a line of small print by the seat it is of. The cards come first on a small screen: this seat's hand lies along the bottom, its cards at least 48dp wide down to a 360x640dp phone and packed toward the sides when there are too many, text among the cards follows the font scale only up to 1.3, and only squared-up piles show their names. A screen of a game's own is the escape hatch, not the norm. A game's words (pile names, rule labels, notices, how it is played) are plain English in the rules module; translating them would mean sending keys instead.
- **A screen reaches a game only through `SeatLink`,** one seat's snapshots and its moves, so the table is the same screen whether the match runs on this phone or on a host across the room.
- **A game is set up once and played either way:** opened to phones nearby, where the host's lobby fills as friends join and everyone plays on their own phone, or with every seat at the one phone. The second is offered only for a game with no hands (`CardGame.hasHands`) whose seats take turns (`CardGame.takesTurns`), as War is, and is not pass-and-play: a game with hands needs the phone handed over between turns.
- **A guest's seat is held while its game lasts.** The host keeps it through a dropped line or a Leave, and the guest's phone remembers the key to it per table for as long as the app runs (`Visits`), so coming back by any route gives the seat back. A guest whose line drops asks for its seat back by itself for 30 seconds before it parts, and meanwhile every table shows it as offline. A host can end a game and keep the table, which is the way out when a guest is gone for good, and is offered it when the game waits on one.
- **A table outlasts its app being out of sight.** Android stops an app once other apps are in front of it, which would drop every line. So while the app hosts or sits at a table, a `connectedDevice` foreground service keeps it running, behind the `Presence` port, and its notification says what the app is still doing, if the player allows notifications when asked on the way to a table. The service owns no table.
- **House rules are data.** A game declares its rule options, and a rule setup page edits them before play, starting from the choices the game was last played with on this phone (`HouseRules`). Shithead's are each on or off. On by default: choose which 3 of your 6 cards lie face up, a 2 goes on anything, a 10 or four of a kind burns the pile. Off: after a 7 the next play is 7 or lower, an 8 skips the next player, and when that is the only other seat, its own player goes again only if they can follow it. Fixed: 3 face down, 3 face up and 3 in hand; play equal or higher, several of one rank at once; a burn gives another turn; the pile is taken only by a seat that can play nothing. Jokers are not in yet. War's: how many cards a war lays face down. Fixed: it is played until one player has all the cards.
- **Layers, each a Gradle module so the compiler holds the boundary:** platform core (sessions, seats, turns, the protocol, ports), cards (deck, piles, visibility), one module per game, then adapters (transport, storage, Compose UI). A later family such as party games is a sibling of cards on the same core.
- **Players are friends on Android 14 or newer.** Older versions cannot stop a lookup of a table that never answers, and it then blocks every later one. No accounts: a player is a display name kept on the device, asked for on the way to the first game or table.
- **A night has a scoreboard, and a device its player's stats.** The host's `Room` counts each game that ends at its table (`Standing`) and sends everyone the finished board, which the lobby shows. The next table that phone hosts goes on from it, whatever its game, until the app is closed, the last game ended over six hours ago, or the host clears it. Each phone also keeps how its own player did at each game (`PlayerStats`), once per game however often it comes back to its end. Games with every seat at one phone are nobody's in particular, and are not counted.
- **Not yet:** pass-and-play on one phone (wanted, not urgent), bots, betting, and a second family of games: the app's screens are typed to card games, and a guest would have to learn a table's family from its host.
- **Naming:** the game is Shithead in the app and "Palace" in store listing text, where Play allows no profanity.

## Commands

```bash
./gradlew testDebugUnitTest          # JVM unit tests (pre-commit runs them too)
NIGHTS=500 FIRST_NIGHT=1000 nice -n 19 ./gradlew --no-daemon :tools:nights:testDebugUnitTest  # more random game nights than the few every test run plays; change FIRST_NIGHT for new ones
./gradlew assembleDebug              # → app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug                  # Android lint → app/build/reports/lint-results-debug.html
scripts/emulator-lock.sh <command>   # device work: boots this repo's AVD, runs the command, stops it
scripts/emulator-lock.sh ./gradlew connectedDebugAndroidTest  # Compose UI tests on the emulator
scripts/emulator-lock.sh scripts/run.sh  # install the debug build and open it (VARIANT=Release for the minified build)
scripts/screenshot.sh [name]         # adb screencap → screenshots/<name>.png (gitignored)
scripts/emulator-lock.sh ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.shots=true  # the same tests, with a picture of every screen of play between phones
scripts/pr-media.sh <file> <caption>... # upload shots as GitHub attachments, print the PR body's media table
./gradlew -q :tools:guest:run --args="<host> <port> <name>"  # join a hosted table from the Mac as an extra player (4th argument: pause per move, ms)
./gradlew -q :tools:host:run --args="<name> [players] [port] [seed] [game]"  # host War, or any game by its name in lower case, from the Mac; the emulator joins by typing 10.0.2.2, a browser at http://localhost:29452
<python with playwright> scripts/browser-night.py  # two browsers play at a table hosted here, with pictures in screenshots/; build first: ./gradlew :tools:host:installDist
scripts/emulator-lock.sh scripts/hosted-night.sh          # the app hosts a real night for two players run from the Mac; build first:
                                                          #   ./gradlew assembleDebug assembleDebugAndroidTest :tools:guest:installDist :tools:host:installDist
scripts/emulator-lock.sh scripts/hosted-night.sh release  # the same by touch on the minified build; first: ./gradlew assembleRelease :tools:guest:installDist :tools:host:installDist
scripts/emulator-lock.sh scripts/hosted-night.sh debug away  # only the scenarios named: night, shithead and hearts (debug), smoke (release), silent, away, visit
PYTHON=<python with playwright> scripts/emulator-lock.sh scripts/hosted-night.sh release browser  # two browsers on the page the app serves
```

## Layout

```text
platform/                # any game: Game (the rules contract), Match (the one place a move is checked and applied), SeatLink, house-rule options,
                         #   and playing across devices: Room (host), Guest, the messages between them, Connection (the port a transport implements),
                         #   HostedTable and VisitedTable (a stay at a table, from either end), HouseRules, PlayerName, PlayerStats and CueSettings (what a device remembers), Scores (who has won what),
                         #   and the ports: Presence (staying at a table out of sight), KeyValueStore, Cues (what a player hears and feels of a game),
                         #   Neighborhood (the devices nearby: open a table, list the open ones, name the one at a typed address, visit one, and whether any device can be reached at all)
cards/                   # any card game: cards, Table (piles and who sees their faces), CardMove (what a table screen can offer)
games/<game>/            # one game's rules
games/catalog/           # Catalog: every game, for the app to offer and for the tests and tools that play them all
transport/lan/           # a Connection over a WebSocket on the local network: hostOverLan and visitOverLan, and LanAddress (what a guest types); a table opens on port 29452 unless it is taken.
                         #   LanNeighborhood is the Neighborhood over it, with the device behind two ports: TableDirectory (tables announced on the network) and LocalNetwork. No Android in it.
                         #   Its resources hold the browser's page: line.js (the line to the host), offer.js (what a seat can do), draw.js and table.js (the screens), main.js (ties them together)
device/                  # what only an Android device can do: NsdDirectory and DeviceNetwork (the LAN's two ports), Access (the permissions the player is asked for),
                         #   ServicePresence (Presence, by a foreground service), Preferences (KeyValueStore), DeviceCues (Cues, by sounds made in code and haptic feedback)
tools/guest/             # a player run from the Mac: joins a hosted card table over the network and plays it to the end, mostly by its lowest cards, with its choices seeded by its name
tools/host/              # a host run from the Mac: deals two games, then closes its table
tools/nights/            # tests only: whole nights between a host and guests played at random, with everything going wrong
app/                     # Android: the composition root (MainActivity), GameNightModel (which screen shows),
                         #   GameNightApp (draws that screen), TableCues (when a game gives its player a cue, and the turn reminder), TableNotice (what the device shows while the app is out of sight), TableWords (what a table and its host go by in a sentence)
app/.../ui/              # home (name, join, host a game), look (the felt and card back this phone's player likes, kept on it and never sent), sound (which cues to give), setup (house rules, then nearby or on this phone), lobby, stats, visit (find a table, joining, parted), HowToPlay (the guide to a game, from setup, a lobby or the table),
                         #   table (any card game, told whether this phone is the host, a guest or holds every seat; TablePlan works out which pile goes where, Picking what can be touched), access (asks for the local network permission), cards, qr (an address as a code to scan), theme
build-logic/             # the Gradle setup every plain Kotlin module applies (gamenight.kotlin-module), and every Android one (gamenight.android-module)
scripts/                 # emulator, run, screenshot helpers (zsh)
```

Dependencies point one way: `games/* → cards → platform` and `transport/* → platform`, and none of them knows Android; `device` implements their ports on it, and `app` wires the two together. `tools/*` are for development only: the app never depends on them. A game and a transport never know each other. They answer to `testDebugUnitTest` too, so the shared CI and pre-commit commands run their JVM tests.

A new card game is a module under `games/` that implements `CardGame` and whose tests extend `CardGameContract`, which plays it at random at every table size and house-rule choice. Rule tests deal known cards, written bottom first with `cards("7H KS")`. A move the table screen cannot yet offer is a new case of `CardMove`, in `cards`; `Offer` (in `ui/table/Picking.kt`, plain Kotlin tested on the JVM) then fails to compile until it says how that move is offered. The app and the tests over every game learn of a new one from `Catalog`. A new transport is a `Neighborhood` whose tests extend `NeighborhoodContract`.

## How we work

- Claude owns this app's design and upkeep; the user reviews, merges and plays it. Push back on a request that would hurt the design, and propose what keeps the app easy to maintain.
- The user merges every PR, except one that only refreshes shared files.
- One emulator cannot play a multiplayer game against itself. Networked play is tested with the emulator hosting and extra players driven from the Mac, and on real phones by the user. `scripts/hosted-night.sh` is that check: run it after a change to the transport, the adapter, the room or the screens between phones. The emulator does find its own table, so `LanNeighborhoodTest` plays host and guest on one device, and it reaches a table hosted on the Mac by its address, which is how the `visit` scenario plays the app as a guest. Screens between phones are tested on one device with two models on `TestNeighborhood` (`PhonesNearby`).

## Don't

- Give a platform, cards or game module an Android dependency.
- Build a player's view anywhere but on the host, or send a client state its player may not see.
- Put one game's rule in a shared module; shared modules hold only what more than one game uses.
- Trust what another device sends with this phone's screen: its text goes through `shown()`, the guide to the game included, and a `Neighborhood` fails only with an `IOException`.
- Add libraries (DI, navigation, Hilt) before a feature needs them.
