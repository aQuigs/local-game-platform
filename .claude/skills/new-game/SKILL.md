---
name: new-game
description: How a game is added to Game Night, from looking up its rules to the PR. Use whenever asked to add, build or plan a new game, or a new medium such as dominoes or a board.
---

# A new game

**Build only the game that was asked for.** Never start another in its place, such as a lookalike with a name, art or cards of its own. Where it can't be the real game, for whatever reason, say why and what could be built instead, and wait for a human's yes before any work, halfway through too. Telling them is not asking, and no answer is not a yes.

Go in order. Keep the notes from steps 1 to 4 in one short file outside the repo, for the reviewers and the PR.

1. **Rules.** Look them up in at least two sources, never from memory; pagat.com is good for cards. Note where they differ.
   Where some part of the real game cannot be known for sure, as a slot machine's odds, a toy's physics, a show's questions or art that is nowhere to be found, tell the owner what and how near the app can come, and wait for their word before building.
2. **Real table.** List everything that people with real pieces do, see and hear in a game, from the deal to the last score: who shuffles, flips, reaches for what, takes the pile, says what. Each is something a player does in the app or watches happen. Leave one out only for a reason. Find photos of the real cards, board and pieces too, and look at them before drawing anything, mockups included.
   **Draw the art yourself where that can look nearly identical to the real thing,** put side by side, as flat colors, plain shapes, lettering and simple gradients can: Uno's cards. Use the real art, scanned or photographed, for the rest, as paintings, photos and textures. Draw in vectors, as `tools/mercycards.py` does, never as a picture of a drawing: pictures are most of the app's size. Keep art that repeats, as a background shared by many cards, once.
   Scanned cards that share a paper or a frame, however different their words and pictures, go through `tools/sharedpaper.py`, which keeps each paper once and every card's own ink. Plain paper, as Munchkin's, is shared too, and `tools/plainpaper.py` readies its scans. `ScannedFaceTest` fails a new set that does not, until it says there what a try on a dozen cards showed.
   **Nobody may be able to tell a redrawn piece from the real one.** Never set a card's words anew by eye or from a list, where one wrong apostrophe gives it away. Have a program compare all of each piece, as the app draws it, with its scan, faint marks too, and keep the scan of any that differs.
3. **Variants.** Choose the player counts, as below, the rules that are fixed and the few house rules groups really differ on, each with a default. Settle too whether seeing a move is part of the strategy, as in Kings in the Corner, Reversi or dominoes, and not only choosing one, as in chess or backgammon: then the game has `tries`. And whether a waiting player's next move is nearly always still right when their turn comes, as the card for a trick, the roll that starts a turn, or a choice that rests on cards of their own that others rarely change, as Hit or Stay in Flip 7: then it has `premoves`. And whether who wins is often plain long before the end, as in Backgammon, Risk or War: then it has `resigning`, wherever its button fits beside the others in one line. Not where the end soon follows, where luck may still turn the game around, or where a player who gives up leaves the others a game to play. And whether seats play on without waiting for each other, or the game is to remember what was shown: then its last move is not to be seen again, and it is not `isReplayed`. Elsewhere, a choice that only lets what others did go on, as Allow in Coup, is `isPassing`, for a replay to start from what they did. Post them to the owner and carry on without waiting.
   **Seat everyone who could really play,** not only as many as the box says, so that nobody has to raise the limit on the night. `players` goes up to what the rules, pieces and board take, 40 (`MOST_SEATED`) unless something stops it sooner, and `usualMost` is the box's number, which is listed with a star. A card game adds decks as they are needed (`decksOption`, `decksFor`). A game show, a party game, or any where all play at once or against the house hardly ever has to stop sooner. Where something breaks in a crowd, as words too small to read, change that for the crowd alone, as The Price Is Right has only four bid at a time, or else stop there and tell the owner why.
4. **Constructs.** Write the game with what exists: its state, piles, moves, steps and words. Then name anything missing, the gameplay's first and then the medium's. Most games need nothing new.
   Order what a seat may say for its buttons, which lie from left to right: the one pressed most last, as Turn a card in War, and the one that a slip would cost most first, as Execute there, Cash out or Accuse. Look at which button comes up where another was just pressed, too, so that a second tap there does no harm.
   Choose its `stats` here as well: what friends would compare once it is over, such as hands won or the worst one, and a chart of its points where it has rounds. Few and telling, or `Stats.none()` where there is nothing to tell.
   Where less is better, as strokes in Golf, or a score does not tell a better game from a worse, say so in `meritOf`, which past games are sorted by.
   Rate its length and difficulty, `traits`, by what `Length` and `Difficulty` say, next to a few games like it. Ask the owner about one on the fence.
   Mark it `isNiche` only if it is listed in Cards or Board and most people would not know it by name.
   Then choose the round that a newcomer watches from How to play, its `Recording`, by "A round to watch" below. How to play opens with a picture of it at one moment, `still`, that tells at a glance what the game is about, as the first word crossing another, a king in check or a pile about to burn. The same moment plays on in the pop-up of whoever holds the game's tile, for about 7 seconds, beside its `overview`: a sentence or two that say what the game is to someone who has never heard of it, not its rules. Give it a `glimpse` of its own where the next few moves show nothing that anyone would know it by, as a table still waiting for bets, or where one seat shows it larger.
   Then plan the pictures among its rules, `howToPlay`, as in Chess, Shithead and Yahtzee:
   - Draw what a newcomer would otherwise have to work out or memorize: how a piece moves, what goes on what, what each hand or card does, what happens in which order. One picture for each such rule, of the fewest pieces that show it.
   - Keep the text for what a picture can't show, as exceptions and what a turn is. Don't say what the picture shows, but leave out no rule.
   - Write full, plain sentences for someone who has never heard of the game, and name each thing before saying "it" or "neither". Give a `title` to each part with a picture and to each rule that has a name or that someone would come back to look up, but not to a lone sentence: at most about six a game.
   - A printed board shows only the part that the rule is about, as Candy Land does. A toy or a game show shows itself before and after, as KerPlunk and Jeopardy! do, at most two abreast.
   - Get what a picture shows from the game's own code, as its legal moves or its scores, so that it can't be wrong or go out of date, with `later` where physics has to play it out.
   Where a player shoots, throws or pushes something, their finger does it as their hand would, with its own speed and aim, as `CLAUDE.md` says. Start from how Shuffleboard, Ringer and 8-Ball Pool catch it (`flicked`), and never add a power bar or a button that shoots.
   Settle which moves a guest's screen shows at once, before the host answers: every one where the piece lands where the gesture put it. Where the host shows something else first, as a roll, an attack or a hop at a time, `showsAtOnce` says no for just that move, so that a guest over a slow line still sees the rest at once.
5. **Design review,** by an agent that didn't write the design, given the notes and not your conclusions:
   - Correct: does it play as the sources say, with every item of the real table in it?
   - Simple: what could go, or be said with what exists?
   - Extensible: which other games would use each new construct as it is? One that only this game would use belongs in its module.
6. **Build** it by the recipes in `CLAUDE.md`. Its state is `@Serializable`, with nothing in it that the rest tells, nor a place in a list that may change (see `Stand`). It runs on iPhones too, so it calls no Java: `table` has `resource` and `stock` for files, `sortedByKey`, `twoDigits` and `Memo`, and `exact` has sines and powers. Once it is settled, run `./gradlew -q :tools:saves:run`. You cannot hear, so use the sounds there are. Where none fits, find CC0 recordings of the real thing, never synthesize one, and have the owner pick from a page that plays several before the PR.
7. **Code review:** the adversarial review and `/simplify`, before any playtest, since emulator time is the slow part.
8. **Playtest,** below. Fix what it finds, and play that part again.
9. **PR.** Its decisions include the variants and anything left out of the real table. Its media start with a film of the pop-up that holding the game's tile opens, one loop of it with its words in view, so that the owner sees both before merging.

## A round to watch

Every game has a `Recording` for its `inPlay`: a few turns, a hand or a short game, played well, with a line under each move that says what happens and why. It is written as a script, which `tools/recorder` plays by the real rules, so nothing is built in between:

```bash
./gradlew :tools:recorder:installDist :tools:host:installDist  # once, and again after the rules change
R=tools/recorder/build/install/recorder/bin/recorder            # without arguments, it says how
$R deals "go fish" 3 1..40                                      # pick a deal that can show what matters
$R play script.txt                                              # what each line did, where it stands, and every move offered; add words to see only the moves with them
<python with playwright> scripts/round-sheet.py script.txt sheet.png   # each step as it is seen, with its line. Look at it
$R kotlin script.txt                                            # Recorded.kt for the game's module
```

**What it shows.** 10 to 30 moves that together show a turn, whatever players do most, the one thing the game is known for, and how a round is won or scored. A whole game or hand where that fits, else its first turns: a watcher gives up long before a minute and a half. Choose the deal and every move by hand. `find` plays at random with some sense, which hardly ever shows a game well. Everyone plays as a sensible person would, for a reason that can be said.

**What it says.** Whoever watches has never played:

- One plain sentence or two a move, at most 90 letters: what is done, then why, where a rule or a good reason decides it. "Hearts aren't broken yet, so Ann can't lead one."
- Each rule is told once, as it first comes up, by the names that the table shows. The line under the deal says what everyone starts with, or what they are after.
- Say what the table's own notice doesn't. Where one line covers several moves, as three cards drawn, leave the rest empty and it stays.
- Only what seat 0 may know: never what lies face down, nor what another holds. Seat 0 is Ann, then Bea, Cy, Dee, Eve and Finn. Ann and Bea are "she", and the others go by name.
- Every word is true. Check each card, number and score against what `play` prints, and each rule against the game's own code.

**Where time passes,** `wait 40` lets the game's clock run out 40 times: 40 ticks of balls that roll by a timer, or one deadline that nobody beats. What rolls by itself after a move needs none. A line stays for 2 seconds at least, so say nothing in the midst of a roll.

## Playtest

Play whole games yourself, move by move, against players run from the Mac, looking at each screen. Start in the browser at a table of `:tools:host`, which needs no emulator. Then host in the app, in one session, with `:tools:guest` in the other seats. Cover the fewest and the most players, every house rule, the table with every seat taken that it can have, on the smallest phone and in the browser, and one phone passed around where that is offered.

**Does it feel like playing it?** Hold it to the list from step 2, and ask:

- Does the app do something a player would want to do themselves, such as taking the cards they won or laying down a set?
- Where a player shoots, throws or pushes, do a quick and a slow finger, and a straight and a crooked one, make as much difference as they would in person?
- Does anything happen unseen, such as a first roll that is already rolled or cards that are never turned up?
- Side by side with the photos, does it look like the real game? Next to a film of one played, does all that rolls, flies or falls turn as it goes?
- Is anyone kept waiting or tapping for nothing, such as a delay with no choice to make or a hand that is already decided?
- Is it always plain whose turn it is, what just happened, who is with whom and where a score came from?

**Does it work, and as a player expects?**

- Could someone play who has read only its How to play? Does the picture it opens with show the game at its most typical, rather than a board that has hardly changed? With the text covered, do the pictures among its rules still make sense, both in the app and in the browser, which draws them with code of its own?
- Try the wrong piece, a double tap, and leaving and coming back mid-game.
- Reach the rare cases: a pile that runs out, a tie, a player who is out early, the last move, then a second game.

When the owner reports something a playtest should have caught, add its kind to these questions, or to the contract tests if a test can catch it.
