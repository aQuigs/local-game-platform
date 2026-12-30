# local-game-platform

Game Night (`com.sqftware.gamenight`): card, dice, domino and board games with friends in the same room, with no internet, or elsewhere by invite. It is a platform, not one game: each game is a rules module on shared constructs.

This branch, `unbranded`, is the version for the App Store. It has none of the games, looks, sounds or words that others own, and no gambling, and nothing here may bring one back: not a name in a comment or a test either. The full app is on `main`. A change that both need is made there first, and merged here without what it says of a game that is not here. Native Kotlin + Jetpack Compose, built and tested entirely from the CLI.

How each part works is in its KDoc. A PR adds a line here only for a new invariant or product decision, never for a feature.

## Invariants

- **The host is the authority.** It runs the rules and builds every view, but for a toy in a player's hand, which their own device moves and the host checks (`Move.Hold`). A guest has no game logic: it sends moves, and is sent only what its seat may see.
- **A game is pure rules,** with a seeded shuffle: its state, each seat's choices and their effects, and its views. What players should see happen by itself is a step of its own (`Game.onward`).
- **The rules, the platform and the screens run on iOS too,** so nothing in `table`, `games`, `platform`, `transport` or `app/src/main` calls Java, nor any of Android but what `iphone/app` has by the same name. What a phone does, as sound or storage, is a port, and what a screen asks of one is a function in both `app/src/android` and `iphone/app`. An `expect` with an `actual` in `src/jvmMain` and `src/iosMain` is only for a plain function that Kotlin itself lacks, as zlib or accents. Sines, powers and the like come from the package `exact`, alike to the last bit everywhere, and `PlayedAlikeTest` fails a game that comes to anything else in Kotlin/Native, as on an iPhone, than on Java.
- **One table screen plays every game,** from its piles and legal moves alone, through `SeatLink`, whichever phone hosts. A screen of a game's own is the escape hatch, not the norm.
- **The page in the browser is a second table screen,** with no build step and nothing from the internet. What a seat can do is worked out in both `Picking.kt` and `offer.js`, what it hears in `TableCues.kt` and `heard.js`, and what its own move shows at once in `AtOnce.kt` and `atonce.js`: a change to one is a change to both, as is a new kind of move or view.
- **The page plays in Safari from 15.4 on,** as on an iPad that takes no newer iPadOS. What it uses that is newer, `old.js` lends to those browsers alone, so the others run the page as it is written. `PageTest` fails for a newer word that it knows of and nobody lends.
- **An older app is let in wherever it can show the game.** Declare anything new in what devices say in `wire-words.txt` under the next number, which raises `TABLE_WIRE`, and give the games that use it that number as their `wire`; `WireWordsTest`, the game contract and `check-wire-words.sh` fail until it is right. Raise `PROTOCOL` instead with a change that an older app could not bear in any game, which shuts every one of them out, and with one in how an app treats what it already knows.
- **A paused game outlives every update.** Its steps are kept for its history, and its last state (`Stand`) to go on from where new rules lead those elsewhere. So an older state is always read, as the KDoc of `Stand` says how. `SavesTest` holds that to `shapes.txt` and to saves of every game, which are only added to (`check-saves.sh`). Ending one, in `ended.txt`, is up to the owner.
- **A tap never plays into what its player has not seen.** A move answers a snapshot and goes stale (`Match.play`), and one newly offered cannot be touched for a moment (`Offered`), except where a seat has no choice, as in War, where a tap is easily taken back, as where a piece is turned in place, where the same moves stay offered and a repeat is meant, as a card turned onto a pile that seats race to slap, or for a premove its player set aside on purpose (`Game.premoves`), which their phone makes only once it is offered.
- **A guest's own move shows at once,** as the gesture alone leaves the table, and the host's next view stands, so a refused move goes back. Only what its seat sees moves, so a guest still has no rules. Where the host shows something else first, as a roll or a hop at a time, the game says so (`Game.showsAtOnce`), and the game contract fails a game that should have, or need not have. Nothing shows at once while seats race.
- **A race goes to whoever moved first on their own screen, and a seat's time runs out by its own screen too,** so hosting is no advantage (`HostedMatch`). A race holds up every move, so only while `Game.isContested`.
- **What happens by itself is seen at the pace it happened,** however unevenly a line brings it: outside a race, the host says when it made each view that came by itself (`Game.onward`) or that nobody can act on, and a guest shows them as far apart, a little late after a slow spell, but none once a race comes, and one it can act on no later than it was made after the one before (`Pacing.kt` and `pacing.js`, a change to one is a change to both). A game has nothing to do for it.
- **A guest on a slow line skips ahead to how things are.** The host asks each guest whether it has the views it was sent, and one that is behind is sent nothing more until it has (`Line.letCatchUp`), while everyone else's go on. Only a race waits for it, and no longer than 300 ms.
- **A shot is its player's own movement,** as a flick, a push, a throw or a stroke with a cue: as hard as their finger goes when it lets go or meets the piece, and only as true as it goes straight (`flicked`). It is never a strength set first that a button then fires. Aiming comes before, as slowly as they like.
- **What physics moves turns as it goes,** by the friction of whatever it touches (`Round`), never by how far a screen sees it go. The host says how it is turned and spins (`Spun`), and both screens turn it on alike between views (`Spin.kt` and `spin.js`, a change to one is a change to both). `TurnsTest` fails a kind of piece that moves by itself without it, unless nobody could see it turn.
- **No tie is broken in silence.** Only the ways of placing seats in `table` make a result, so seats that come to the same share a place, which the standings call tied, unless a `Tiebreaker` sets them apart, whose name the result shows. A team game places its sides, not its seats. The game contract also fails where two places show the same score without one.
- **A secret lies face down even on its own player's screen,** until they peek, where a game says so (`PileOf.peekers`). Nothing else there may tell of it: moves, sounds or whose turn it is.
- **Someone without a seat is shown only what every seat alike is shown** (`watched`), so nothing they see tells what some player does not know. The game contract looks for it a move or two ahead as it plays at random, and a game where it is found is not watched (`Game.isWatched`).
- **A hand that everyone sees its player handle** (`PileView.isHandled`) lies as they put it, with cards moved, lifted or closed up, and never sorted. The host keeps that beside the game and shows it with each view, and nothing says or sounds what was done. Each card goes by a number of its own, so those that stay lie as they did whatever comes and goes (`Handling.kt` and `Handled.kt`, and `handling.js` for both, a change to one is a change to both).
- **How to play shows the game being played,** never its deal, and has a round of it to watch with each move explained (`Recording`), but for Mao's, whose rules are never told, and an open table's, which has none. `CatalogTest` fails a new game without one.
- **What a picture tells at a glance is drawn in How to play,** as how each piece moves or what each hand is worth (`Lesson.shows`), and the text beside it says only what the picture can't. Its pieces are the game's own, and what they show comes from the game's own rules. `CatalogTest` fails a game without one, but for Mao.
- **The cards stay where they are as what can be done changes,** so buttons keep to one line. Nothing touchable waits for an animation.
- **A move is heard as it is made,** never after its piece is down, so a recording starts without silence. `RecordingsTest` lists the few that wait, and `HeardAlikeTest` has no piece that moves be heard only by those.
- **What physics moves is heard hit by hit,** each as it happens and as loud as it was hard, by a recording of one hit alone: a break, a fall or a rattle is never one recording of it all, since the physics makes each its own (`RecordingsTest`).
- **What the host's physics moves is heard for as long as it rolls or slides,** as loud and as quick as it goes (`rolling`), never by a recording with a length of its own. What nobody hears in person, as balls on a pool table's cloth, is silent.
- **The cards come first on a small screen:** a hand's are at least 48dp wide down to a 360x640dp phone (pieces that never overlap are as wide as fits), and text among them follows the font scale only up to 1.3.
- **Any website can link into the app,** so a link joins by itself only a table nearby.
- **The app holds each file once,** so the page is sent the app's own pictures, fonts and recordings (`Media`). CI fails an app that holds one twice, or that outgrows its limit besides its code (`CheckContents`), which only a PR that says why may raise. It fails one far below its limit too, so that what a PR saves lowers it.
- **Anyone can reach a port opened to the internet,** so a line that does not know the invite's secret never reaches the `Room` (`Seal`, and `seal.js` on the page).

## Product decisions

- The rules are enforced: the app deals, keeps the turns, allows only legal moves and names the winner. It never holds back one that the published rules allow because another is wiser, as rolling on in Pig with enough to win. Where they differ on it, it is a house rule. A table without rules is just another game (Open Table).
- Where seeing a move is part of the strategy, as in Reversi, dominoes or rummy, the table doesn't tell its players what they can do, unless its setup shows possible moves (off): a wrong try comes back, saying no more than why (`Game.tries`), and in a race only in a player's first game of it. A set can be picked from any cards even with that on, so that whoever took them for one is told why they are none. Everywhere else, as in Hearts, chess or backgammon, where the skill is in which move and not in seeing it, the table shows what can be played and where it can go, with no setting for it.
- Whatever a tap moves, a drag moves too, in the app and on the page, as the same two taps, so whether a move needs a button or is made at one tap is a choice of its own. Tabs and pages turn by a tap or a swipe alike. Only where the hand's movement decides what comes of it, as a shot or a stroke of a pen, is there no tap, and only where nothing moves is there no drag.
- Each category lists its games from A to Z. In Cards and Board alone, those that most people don't know by name come after the rest, under "Extra games for nerds" (`Game.isNiche`), the only heading there is. It goes by how well a game is known, never by its age or how hard it is, so Bridge is not niche.
- A game lists the most players it is meant for, as its box or the real table has it, with a star where more can play (`Game.usualMost`). Its host may then seat as many as its rules, pieces and board take, up to 40 (`MOST_SEATED`), with decks added as they are needed, so that no friend is left out by a number the app made up.
- A game looks as it does in person: its cards, board and pieces are drawn to match photos of the real ones, in the app and on the page, never to a design of our own. A board for more players has the look of the game's usual one all the same, even where the real ones differ, as in chess.
- Four in a Row is of wood, with red and white discs, since the blue board with red and yellow ones is one maker's own look.
- A game sounds as it does in person: each sound is a recording that the owner picked by ear.
- Every device at a table plays music, calm or intense, if its player wants it, and ticks with its timer, a browser too. The app's music gives way to anything else its phone plays, which a page cannot tell.
- Players are friends on Android 14 or newer. No accounts: a player is a name kept on the device.
- Play nearby is over a shared Wi-Fi or a hotspot, which a browser can join too. Nearby Connections, for Android alone, could be a second transport.
- A phone hears of a table opening nearby only while its app is open, and is offered it at home: Android wakes no closed app for what is on the Wi-Fi, and there is no server to push from.
- Anything without the app plays in its browser. The lobby's QR code opens the app, or the page without it.
- Friends elsewhere come straight to the host's home by an invite: one link, to open in a browser or paste in the app. Where the host's router cannot let them in, they come through a public relay, Pinggy, which cannot read what the app sends. An invite is remade whenever the host's phone changes networks.
- A player may turn on premoves, off by default: while others play, they set aside their next move, and their phone makes it when their turn comes if it still can. Only where that is nearly always still right, as the card for a trick or the roll that starts a turn. The page offers none.
- Four or more others across the table sit in one row, all one size, rather than shrink to fit, in every game. It goes to whoever's turn it is, who stays in view as it is swiped (`SeatRow.kt` and `seatrow.js`, a change to one is a change to both). What each plays to the middle, as in Hearts, War or Snap, stays in view over their names, under that row. Everyone is in view only where all that each has is there to compare at once, as in Kemps, and `InRowTest` fails a game that is another exception without a reason, or where one phone lies between its players.
- Anyone may see the last move again, with all that came of it by itself, on their own screen alone (`LastMove.kt` and `lastmove.js`, a change to one is a change to both). They see it whole, since once a line is calm the host sends what of it was missed there. It ends as soon as they are offered anything new. Not where seats play on without waiting for each other, nor where the game is to remember what was shown (`Game.isReplayed`).
- A player may resign where who wins is often plain long before the end (`Game.resigning`). With more than two, the game goes on until all but one have resigned, for nobody to lose theirs by another's giving up, and that one wins.
- Every seat at one phone is offered only where seats take turns. With hands or a score sheet, the phone is passed around and shows a hand only while its player looks.
- A table may open before its first game is picked, for friends to join meanwhile, and outlasts its games: its host picks the next, or has everyone vote, where each checks every game they would play and a tie is drawn at random.
- Everyone at a table shares one chat, which its host keeps until the table closes. What someone else says pops up at the top for a few seconds, without a sound. While a game has some seats confide in each other (`TableView.confides`), they share a private one too, gone with its game and kept in no log. What reaches the host once it has closed is dropped, never told to everyone.
- A guest's seat is held while its game lasts, even after a Leave, and a dropped guest asks for it back for 30 seconds. After that the home screen offers it, even if the app was killed, but gray while its table can't be reached. The app gets it back by any way in, as after leaving the Wi-Fi, and looks for the table nearby by itself when it came by an invite. Anyone else does by a link of their own from the host, as a browser keeps the key to a seat for one address alone. The host can pause, restart or end a game and keep the table.
- A game where how soon a seat moves matters, a race or a running clock, holds while the line of a seat it waits on is down, with its time standing still, and goes on after a 3-second countdown once they are back. Its host can go on without them.
- Every game a phone deals is kept until it is over, ended or deleted, whether it was paused or cut short. Home offers to resume it, at a table again with every seat held, and open to friends elsewhere again if they were invited. So does the lobby, where anyone without a seat in it watches. It knows its guests by name until each is back, since their keys may be to another table. An update that changed its rules plays on from its last state, and one that cannot leaves it for a later one unless its player deletes it.
- The app stays at its table while out of sight, and says so in a notification if its player allows. Another calls them back when it's their turn, and at each reminder.
- Everyone at a table sees the look its host likes.
- In a game with teams (`Game.teams`), each player picks theirs in the lobby, or leaves it to chance, or sits out, and may come back while there is a seat. The host can pick for anyone. Nothing is dealt until the teams work out, and partners who sit across from each other are seated so. The draw is made anew for each game.
- A scoreboard belongs to one table and the friends at it: it ends when the table closes, unless a game resumed from there brings it to a table that has none, and starts again once none of the guests there have played yet that night. The host can have it played for places (5, 3 and 1 points, but none for last place) or for wins alone, for as long as they like or until someone is first to a target, which counts the games already played. Each phone keeps its own player's stats. Games at one phone count for nobody.
- Every game says what there is to know of it once it is over (`Game.stats`), or that there is nothing, or it does not compile. It is worked out from its moves at the end, never kept in its state.
- An update is offered at home, never at a table.
- Cards won in a round or a trick lie on the table until their winner takes them.
- A setup starts from the house rules last played with on that phone.
- Shithead, on by default: swapping before play, a 2 on anything, a 10 or four of a kind burns. Off: jokers, a 5 or 7 to play under (which may go on anything), more decks (at least two past 5 players, three past 10, four past 13, and one more for every 4 past 17), an 8 skips (with two left, its player goes again only if they can follow it). Fixed: 3 down, 3 up and 3 in hand; equal or higher; several of a rank only from the hand; a burn plays again; the pile may be taken by choice; the first to play the lowest rank starts.
- A line of dominoes is laid as players lay it: a double across it with the next straight off its side, nothing beside a domino that it was not played on, and a turn only where there is no room to go on. For that, the last few may be laid anew as the next is played.
- War is played until one player has every card. Its rules: how many decks, how many cards a war lays face down, whether everyone fights in it (off), jokers that beat aces (off), and war execution (off, in Dice Jiu-Jitsu too): a war's winner may put the others' cards or dice from it out of the game rather than take them, which shortens a game without helping whoever executes.
- Solitaire is Klondike, alone or with the same deal for everyone: of those who finish, the fewest moves wins, then the least time. Players may look at each other's boards, where a card they have not turned up themselves lies face down.
- In Kemps, a signal is whatever two partners agree on in private before each hand, as lifting a card or closing the fan, and the app never knows it: no button, sound or word gives one away, not even once a hand comes to four of a kind.
- Naming: Shithead in the app, "Palace" in the store listing, where Play allows no profanity. Censored mode shows Poophead, Liar for BS and Oh Heck for Oh Hell, so a screen passes all of a game's words through `Wording`.
- A game's words are plain English in its module. Translating them would mean sending keys.
- In Doodle Bluff, nothing about a title tells whether the app or a player made it up: both are lowercase words alone, and the app's are as uneven as a player's. Its adult titles are a house rule, off unless chosen.
- In Mao, some of the app's features are part of the game, as the chat and the guide are.
- Not yet: bots.

## Don't

- Give a platform, table or game module an Android dependency.
- Put one game's rule in a shared module. A game first says what it needs with what exists (a pile, a fact, a notice, a word). A shared type gains a field or a case only where that cannot say it, and it is named for what it is, never for the game.
- Have package `table` import anything from package `cards`.
- Trust what another device sends with this phone's screen: its text goes through `shown()`, the guide to the game included.
- Add libraries (DI, navigation, Hilt) before a feature needs them.

## Commands

```bash
./gradlew testDebugUnitTest testAcrossDevices  # all JVM tests, screen tests too; one class: :app:testDebugUnitTest --tests '*LobbyScreenTest'
./gradlew :games:<game>:testDebugUnitTest :games:<game>:testAcrossDevices  # all of one game's: its rules, then whole nights of it and the page beside the app
./gradlew testDebugUnitTest -Pquick  # only the rules' and modules' own tests, as the commit hook has it: the app's screens and games played at random are left to CI
./gradlew assembleDebug lintDebug
NIGHTS=20 FIRST_NIGHT=1000 nice -n 19 ./gradlew --no-daemon testAcrossDevices --continue  # more random nights of every game; change FIRST_NIGHT for new ones
scripts/emulator-lock.sh ./gradlew connectedDebugAndroidTest  # on the emulator; pictures too: -Pandroid.testInstrumentationRunnerArguments.shots=true
scripts/emulator-lock.sh scripts/run.sh  # install and open the app (VARIANT=Release for the minified build)
scripts/screenshot.sh [name]         # → screenshots/<name>.png
scripts/pr-media.sh <file> <caption>...  # upload shots, print the PR's media table
./gradlew -q :tools:guest:run --args="<host> <port> <name> [pause ms]"  # a player from the Mac
./gradlew -q :tools:host:run --args="<name> [players] [port] [seed] [game]"  # a host on the Mac: emulator types 10.0.2.2, browser opens http://localhost:29452 or the invite it prints
./gradlew -q :tools:recorder:run --args="find|script|play|kotlin ..."  # writes a game to watch in How to play, a script at a time; without args it says how
<python with playwright> scripts/round-sheet.py <script> <sheet.png>  # pictures each step of that with its line; first :tools:host:installDist :tools:recorder:installDist
./gradlew -q :tools:saves:run         # after a new game, or a change to what a state is made of: writes that down, with saves that have it
<python with playwright> scripts/browser-night.py  # two browsers play; first :tools:host:installDist
# The app and players on the Mac play a real night. First assembleDebug assembleDebugAndroidTest (or assembleRelease), :tools:guest:installDist :tools:host:installDist
scripts/emulator-lock.sh scripts/hosted-night.sh [debug|release] [scenario...]  # night shithead hearts dominoes train (debug), smoke (release), silent away visit link killed invited; browser needs PYTHON=<python with playwright>
./gradlew :iphone:app:compileKotlinIosSimulatorArm64  # whether it all still compiles for an iPhone, which takes no Mac
scripts/simulator-night.sh [game...]  # the app in the iPhone Simulator joins a table of each, or of every game: only on a Mac with Xcode, as CI has, whose run of ios-ci keeps the pictures as "simulator"
```

## Layout

Dependencies point one way, `games/* → table ← platform ← transport/*`, then `device` implements their ports on Android and `iphone` on an iPhone, and `app` and `iphone/app` wire it all together on each.

```text
table/               # what rules are written in: Game, Match, Move, pieces, views, Offer; package cards is for card games alone (Card is with the other pieces)
games/<game>/        # one game's rules; games/catalog lists them all
platform/            # sessions: Room (host), Guest, the messages between them, what a device remembers, and the ports
transport/socket/    # a line over a WebSocket, for both below
transport/lan/       # the local network, and the browser's page (in resources)
transport/internet/  # friends elsewhere: the router, the invite, the encryption
device/              # the ports on Android; sounds/ holds its recordings (CC0 or public domain, from Kenney's packs, Freesound, Wikimedia Commons and the Internet Archive, but for the glass marbles' hit and pickup, CC BY 3.0 by "lsprice" on Freesound; the two chimes are synthesized)
iphone/              # the ports on an iPhone
iphone/app/          # the app there: its start, and what the screens in app/src/main ask of an iPhone, in names/ by the names that Android has for it
app/                 # MainActivity, GameNightModel (which screen shows) and ui/ (the pages in tools/ draw its pictures, each as its first lines say)
app/src/sharedTest/  # screen tests, run on the JVM and on the emulator; androidTest/ has what needs a device
tools/               # for development only: alike (that the page works out what the app does) and nights (whole nights at random, with everything going wrong), which each game's testAcrossDevices plays of its own, guest, host, recorder (the games to watch in How to play), saves (what states are made of, and games that every version has to go on with), and music (the scores of what the app plays)
build-logic/         # the Gradle setup modules share: shared-module for what iOS runs too, kotlin-module for what only Java does
```

## Recipes

- **A new game** is made on `main`, and comes here only if nobody owns it. In code it is a folder under `games/` with the one-line build file, a line in `Catalog`, a picture in `pictures.svg` beside it, and its place in `CatalogTest` and `SomeSenseTest`. A card game is a `CardGame` whose tests extend `CardGameContract`, or with a deck of its own a `DeckGame` and `DeckGameContract`; any other is a `Game` that makes its own views and extends `GameContract`. Rule tests deal known cards, bottom first: `cards("7H KS")`.
- **A new medium,** as dominoes were: a `Piece` and its `PieceKind`, its look in the app (`PieceLook`) and on the page (`pieces.js`), its sounds (`Cue`, `DeviceCues`, `TableSounds.kt`, the page), then its games. Declare it in `wire-words.txt`. A square of a board is a pile of its own, at a `PilePlace.Cell`.
- **A new kind of move:** a case of `Move`. `Offer`, `TableView.atOnce` and the contract then fail to compile until they know of it, and `PageWordsTest` fails until `offer.js` names it; nothing tells you of `table.js` and `SensibleMove`. Declare it in `wire-words.txt`.
- **A new transport:** a `Neighborhood`, which fails only with an `IOException`, and whose tests extend `NeighborhoodContract`.

## How we work

- **A test that goes through every game belongs to each game,** in its contract or its `testAcrossDevices` (`gamesHere`), never in one that takes the whole catalog: CI then runs it for a game that changed, and not for the others. What needs the app's own screens goes over them all at once (`ofEveryGame`). A push plays each game until enough is seen (`ENOUGH`), and `thorough.yaml` plays all of it each night.
- Claude owns this app's design and upkeep; the user reviews, merges and plays it. Push back on a request that would hurt the design, and propose what keeps the app easy to maintain.
- The user merges every PR, except one that only refreshes shared files.
- **Every PR is up as soon as it can be, whatever its size.** The Mac answers sooner but takes few builds at a time, and CI takes many at once but runs the whole suite. So with a build slot free, run the tests that the change could break, once, and let the commit hook run. With none free, don't wait: commit with `SKIP=gradle-checks`, push, and let CI check it. Nothing else holds up a PR: pictures and its other extras come while its checks run. The full suites run on CI alone.
- Take in `main` and settle the number in `wire-words.txt` once, when the PR is ready to merge, not each time `main` moves: every push runs CI anew.
- A screen test must be right both on the JVM and on a device. On the JVM it runs on the main thread, so it waits with `await` or `waitUntil`, never by blocking, and presses back with `compose.back()`.
- One emulator cannot play against itself. Run `scripts/hosted-night.sh` after a change to a transport, `device`, the room or the screens between phones; `PhonesNearby` tests those screens with two models on one device. Real phones are the user's to test.
