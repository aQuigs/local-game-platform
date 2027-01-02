#!/usr/bin/env python3
"""Plays the browser's page against a host run from this computer: a whole game of War and some of Shithead and two of dice, in two windows.

It clicks whatever the page offers, shows it made-up tables for what no game of them has, and fails if a page shows a
script error. Needs a Python with Playwright and its Chromium, and first: ./gradlew :tools:host:installDist
    <python> scripts/browser-night.py
Given the page of a table hosted elsewhere, it only plays there until its host closes it, as scripts/hosted-night.sh has it do.
    <python> scripts/browser-night.py http://127.0.0.1:29452/
Pictures go to screenshots/browser-*.png.
"""

import contextlib
import itertools
import json
import pathlib
import signal
import socket
import subprocess
import sys
import time

from playwright.sync_api import Error, expect, sync_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
HOST = ROOT / "tools/host/build/install/host/bin/host"
SHOTS = ROOT / "screenshots"

# A deal of three-player War that is over in some 76 moves, whoever turns a card first each time
SHORT_WAR = 19839
LAPTOP = {"width": 1280, "height": 720}
PHONE = {"width": 390, "height": 780}

# Has a page give the host a twentieth of the two minutes that it may take to answer
IMPATIENT = "(() => { const { timeout } = AbortSignal; AbortSignal.timeout = (wait) => timeout.call(AbortSignal, wait / 20); })()"

errors = []


def free_port():
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]


@contextlib.contextmanager
def hosting(game, seed):
    port = free_port()
    host = subprocess.Popen([HOST, "Mac", "3", str(port), str(seed), game], stdout=subprocess.PIPE, text=True)

    try:
        opened = host.stdout.readline()
        assert "Hosting" in opened, "the host did not open its table"
        host.invite = opened.split()[-1]
        yield f"http://127.0.0.1:{port}/", host
    finally:
        host.kill()


def window(browser, viewport=LAPTOP):
    # A context each, as two players' browsers know nothing of each other
    page = browser.new_context(viewport=viewport).new_page()
    page.on("pageerror", lambda error: errors.append(str(error)))
    page.set_default_timeout(10_000)
    return page


def join(page, address, name):
    page.goto(address)
    page.get_by_label("What should friends call you?").fill(name)
    page.get_by_role("button", name="Join the table").click()


def stays_on_back(page):
    """Goes back, as a swipe does by mistake, which asks first, as Leave does, and stays."""
    page.go_back(wait_until="commit")
    page.wait_for_function("history.state === 'at table'")
    asked = page.get_by_role("alertdialog")
    asked.locator(".main").click()
    expect(asked).to_have_count(0)


def record(text, sent):
    """Adds what a page sent to the rest, but for the nothing by which it only shows that it is there."""
    if text:
        sent.append(json.loads(text))


def settle(page):
    # What is newly offered takes no click for a moment
    page.wait_for_timeout(500)


def shot(page, name):
    # A card being lifted has come to rest
    page.wait_for_timeout(200)
    page.screenshot(path=SHOTS / f"browser-{name}.png")


def clicked(page, way):
    """Clicks what is found `way`, if anything is, and tells whether it was."""
    offered = page.locator(way)
    # The table may change under the pointer, as it may under a player's
    with contextlib.suppress(Error):
        if offered.count():
            # The one that no other lies on
            offered.last.click(timeout=1_000)
            return True
    return False


def move(page, *ways):
    """Clicks something the page offers, trying the `ways` in order, and tells whether there was one."""
    clicked(page, DISMISS)
    return any(clicked(page, way) for way in ways)


BUTTON, CARD, PILE, LINE = ".buttons button", "button.card.can:not(.whole)", "button.card.whole", ".scores .can"
PLAYING = f"{BUTTON}:visible:not(:text-is('Resign'))"
# What pops up, as what a newcomer is told of a game, which stays over the table until it is put away
DISMISS = ".arrivals .close"


def play(pages, done, seconds):
    """Has each page make what moves it can until all is done, and answers how many each made. The first likes to pick cards, and the second to press buttons."""
    deadline = time.monotonic() + seconds
    made = [0] * len(pages)

    while not done():
        assert time.monotonic() < deadline, "the game is taking too long"
        moved = [move(page, *ways) for page, ways in zip(pages, [(PILE, CARD, PLAYING, LINE), (PILE, PLAYING, CARD, LINE)])]
        made = [count + more for count, more in zip(made, moved)]
        if not any(moved):
            pages[0].wait_for_timeout(50)

    return made


def war(browser):
    with hosting("war", SHORT_WAR) as (address, host):
        bea, cy = window(browser), window(browser, PHONE)
        bea.goto(address)
        shot(bea, "name")
        join(bea, address, "Bea")
        expect(bea.get_by_text("Waiting for Mac to start")).to_be_visible()
        shot(bea, "lobby")
        join(cy, address, "Cy")

        expect(bea.locator(".table")).to_be_visible()
        play([bea, cy], lambda: bea.locator(".shared .notice").inner_text() != "", 30)
        shot(bea, "war")
        shot(cy, "war-phone")

        play([bea, cy], lambda: all(page.locator(".places").count() for page in (bea, cy)), 120)
        # So that the host waits in the lobby for a third player, in place of dealing again at once
        cy.get_by_role("button", name="Leave").last.click()
        cy.get_by_role("alertdialog").get_by_role("button", name="Leave").click()
        bea.wait_for_timeout(1_500)
        shot(bea, "war-over")

        bea.get_by_role("button", name="Stats").click()
        expect(bea.get_by_text("Battles won")).to_be_visible()
        shot(bea, "war-stats")
        bea.get_by_role("button", name="Close").click()

        # Anyone else would watch, but not by a name already at the table
        late = window(browser)
        join(late, address, "Bea")
        expect(late.get_by_text("A game is under way.")).to_be_visible()

        tonight = bea.locator(".standings tr")
        expect(tonight).to_have_count(4)
        rows = [row.locator("td").all_inner_texts() for row in tonight.all()[1:]]
        assert sorted(row[0] for row in rows) == ["Bea", "Cy", "Mac"] and all(row[1] == "1" for row in rows), rows
        assert rows[0][2:] == ["1", "0"] and rows[-1][2:] == ["0", "1"], rows
        shot(bea, "standings")

        host.kill()
        expect(bea.get_by_text("Reconnecting…").first).to_be_visible()
        expect(bea.get_by_text("Lost the connection to the table.")).to_be_visible(timeout=45_000)
        shot(bea, "lost")


def shithead(browser):
    with hosting("shithead", 1) as (address, host):
        bea, cy = window(browser), window(browser, PHONE)
        # Bea is elsewhere, where an old invite is no good, and a page given another asks for a seat by it
        join(bea, host.invite[:-40] + "A" * 40, "Bea")
        expect(bea.get_by_text("for a new invite")).to_be_visible(timeout=20_000)
        shot(bea, "invite-no-good")
        bea.goto(host.invite)
        join(cy, address, "Cy")

        expect(bea.locator(".hand .card")).to_have_count(3)
        # What a newcomer is told of the game, which would keep what is said from popping up
        for page in (bea, cy):
            page.locator(DISMISS).click()
        settle(bea)
        held, laid = bea.locator(".hand .card").first, bea.locator(".near .slot .card + .card").first
        swapped = [held.get_attribute("aria-label"), laid.get_attribute("aria-label")]
        held.click()
        shot(bea, "shithead-swapping")
        laid.click()
        expect(laid).to_have_attribute("aria-label", swapped[0])
        expect(bea.get_by_role("button", name=swapped[1])).to_be_visible()
        for page in (bea, cy):
            settle(page)
            page.get_by_role("button", name="Ready").click()
        chat(bea, cy)

        rounds = iter(range(60))
        play([bea, cy], lambda: next(rounds, None) is None, 90)
        bea.get_by_role("button", name="How to play").click()
        shot(bea, "how-to-play")
        bea.get_by_role("button", name="Close").click()
        shot(bea, "shithead")
        shot(cy, "shithead-phone")

        # A host that falls silent is noticed, and gives the seat back once it is heard from again
        bea.evaluate(IMPATIENT)
        host.send_signal(signal.SIGSTOP)
        expect(bea.get_by_text("Reconnecting…")).to_be_visible(timeout=20_000)
        host.send_signal(signal.SIGCONT)
        expect(bea.get_by_text("Reconnecting…")).to_have_count(0, timeout=20_000)

        # A page loaded again goes back to its seat, and another window takes it over
        held = bea.locator(".hand .card").count()
        bea.reload()
        expect(bea.locator(".hand .card")).to_have_count(held)
        again = bea.context.new_page()
        join(again, host.invite, "Bea")
        expect(bea.get_by_text("You are at this table in another window.")).to_be_visible()

        # A browser that knows nothing of the seat gets it by the player's own link, and takes it from the last
        own = next(line for line in host.stdout if line.startswith("Bea's own link: ")).split()[-1]
        refused, elsewhere = window(browser), window(browser, PHONE)
        join(refused, host.invite, "Bea")
        expect(refused.get_by_text("ask the host for your own link")).to_be_visible()
        refused.goto(own)
        expect(refused.locator(".hand .card")).to_have_count(held)
        expect(again.get_by_text("You are at this table in another window.")).to_be_visible()
        elsewhere.goto(own)
        expect(elsewhere.get_by_label("What should friends call you?")).to_have_value("Bea")
        shot(elsewhere, "own-link")
        elsewhere.get_by_role("button", name="Join the table").click()
        expect(elsewhere.locator(".hand .card")).to_have_count(held)
        elsewhere.reload()
        expect(elsewhere.locator(".hand .card")).to_have_count(held)


def chat(bea, cy):
    """They talk while a game is on, and what one is typing is left alone by what the other says."""
    bea.get_by_role("button", name="Chat").click()
    draft = bea.get_by_label("Message everyone")
    draft.fill("<b>Good luck</b>")
    draft.press("Enter")
    # As some phones' keyboards do, committing the last word late
    bea.keyboard.insert_text("luck</b>")
    expect(draft).to_have_value("")
    expect(bea.locator(".chat .mine")).to_contain_text("<b>Good luck</b>")

    arrival = cy.get_by_role("status").get_by_role("button").first
    expect(arrival).to_contain_text("<b>Good luck</b>")
    shot(cy, "chat-arrives-phone")
    expect(arrival).to_be_hidden()
    shot(cy, "chat-unread-phone")
    cy.get_by_role("button", name="Chat, 1 unread").click()
    expect(cy.locator(".chat li")).to_contain_text("Bea")

    draft.fill("Rules: www.pagat.com/beating/shithead.html.")
    draft.press("Enter")
    link = cy.get_by_role("link", name="www.pagat.com/beating/shithead.html", exact=True)
    expect(link).to_have_attribute("href", "https://www.pagat.com/beating/shithead.html")

    draft.fill("Still typ")
    cy.get_by_label("Message everyone").fill("You too")
    cy.get_by_role("button", name="Send").click()
    expect(bea.locator(".chat li")).to_have_count(3)
    expect(draft).to_have_value("Still typ")
    expect(draft).to_be_focused()
    draft.fill("")
    shot(bea, "chat")
    shot(cy, "chat-phone")

    # What was said before a page was loaded is not news to it
    cy.reload()
    cy.get_by_role("button", name="Chat, 2 unread").click(trial=True)
    expect(arrival).to_have_count(0)
    cy.get_by_role("button", name="Chat, 2 unread").click()

    # Words selected out past its edge leave it open, and a click beside it does not
    draft.fill("Still typ")
    box = draft.bounding_box()
    bea.mouse.move(box["x"] + 60, box["y"] + box["height"] / 2)
    bea.mouse.down()
    bea.mouse.move(20, box["y"], steps=5)
    bea.mouse.up()
    expect(draft).to_have_value("Still typ")
    bea.mouse.click(20, box["y"])
    cy.locator(".chat").get_by_role("button", name="Close").click()

    for page in (bea, cy):
        expect(page.locator(".chat")).to_have_count(0)
        expect(page.get_by_role("button", name="Chat", exact=True)).to_be_visible()


def yahtzee(browser):
    with hosting("yahtzee", 1) as (address, _):
        bea, cy = window(browser), window(browser, PHONE)
        join(bea, address, "Bea")
        join(cy, address, "Cy")
        expect(bea.locator(".scores")).to_be_visible()

        roll = bea.get_by_role("button", name="Roll", exact=True)
        play([cy], roll.count, 60)
        bea.locator(DISMISS).click()
        settle(bea)
        roll.click()
        settle(bea)

        die = bea.locator(".dice .card").nth(1)
        face = die.get_attribute("aria-label")
        die.click()
        shot(bea, "yahtzee-kept")
        roll.click()
        expect(bea.locator(".notice")).to_have_text("Bea has one roll left")
        expect(die).to_have_attribute("aria-pressed", "true")
        expect(die).to_have_attribute("aria-label", face)

        line = bea.locator(".scores tr", has_text="Chance")
        worth = line.locator("td").first.inner_text()
        settle(bea)
        line.click()
        shot(bea, "yahtzee-chosen")
        bea.get_by_role("button", name=f"Score {worth}").click()
        expect(roll).to_have_count(0)
        expect(line.locator("td").first).to_have_text(worth)
        expect(line.get_by_role("button")).to_have_count(0)

        rounds = iter(range(150))
        play([bea, cy], lambda: next(rounds, None) is None, 120)
        shot(cy, "yahtzee-phone")


def pile(name, label, cards, layout="STACK", seat=None, **more):
    return {"id": {"name": name, **({} if seat is None else {"seat": seat})}, "label": label, "layout": layout, "pieces": cards, **more}


def scripted(browser):
    """A table made up here, for what no game of them has: a vote, many words to say, facts, several places to go, a pile moved whole, a column of two piles, a map, a board looked at closely, a tower over it all."""
    ranks = "TWO THREE FOUR FIVE SIX SEVEN EIGHT NINE TEN JACK QUEEN KING ACE".split()
    hand = [{"rank": rank, "suit": suit} for rank, suit in zip(ranks, ["HEARTS", "SPADES", "DIAMONDS", "CLUBS"] * 4)]
    piles = [pile("hand", "Hand", hand, "SPREAD", 1)]
    for seat in (0, 2, 3, 4):
        piles.append(pile("hand", "Hand", [None] * 13, "SPREAD", seat))
        piles.append(pile("trick", "Trick", [hand[seat]], "ROW", seat, place={"type": "middle"}))
    piles += [pile(f"row{row}", f"Row {row}", hand[row:row + 2]) for row in (1, 2, 3)]
    piles += [pile("lower", "", [None], seat=1), pile("upper", "", [hand[3]], seat=1, place={"type": "over", "pile": {"name": "lower", "seat": 1}})]
    piles.append(pile("jokers", "Jokers", [{"rank": "JOKER", "suit": suit} for suit in ("HEARTS", "SPADES")], "ROW"))
    piles.append(pile("out", "Out of play", [None] * 2, "ASIDE"))
    view = {
        "piles": piles,
        "notice": {"text": "bids 4", "seat": 0},
        "facts": [{"label": "Trump", "value": "♠"}, {"label": "Round", "value": "3"}, {"label": "Score", "value": "45", "seats": [0, 2]}, {"label": "Dealer", "seats": [1]}],
    }
    seated = {"type": "seated", "game": "Made up", "players": ["Ann", "Bea", "<b>Cy</b>", "Dee", "A very long name indeed!"], "host": "Ann", "seat": 1, "key": "k", "match": 1, "away": [3], "look": {"felt": "BLUE", "back": "DOTS", "faces": "TRADITIONAL"}}

    def showing(version, moves, to_act=1):
        return {"type": "showing", "match": 1, "version": version, "offeredSince": version, "toAct": [to_act], "places": None, "view": view, "moves": moves}

    says = [{"type": "say", "word": word} for word in ["Nil", *map(str, range(1, 14))]]
    ways = [{"name": "row1"}, {"name": "row2"}, {"name": "hand", "seat": 0}]
    plays = [{"type": "play", "from": {"name": "hand", "seat": 1}, "positions": [0], "to": to} for to in ways]
    lifts = [{"type": "take", "from": {"name": "row1"}, "to": to} for to in ({"name": "row2"}, {"name": "row3"})]
    slap = {"type": "take", "from": {"name": "row1"}, "to": {"name": "hand", "seat": 1}, "word": "Slap"}
    few = {"type": "play", "from": {"name": "hand", "seat": 1}, "positions": [*range(13)], "to": {"name": "row1"}, "most": 2, "word": "Play as 6s"}
    turns = [{"type": "flip", "from": {"name": name, "seat": 1}, "to": {"name": name, "seat": 1}} for name in ("lower", "upper")]

    cells = {"mine": (8, 12), "theirs": (8, 7), "apart": (4, 4)}
    country = [pile(name, name, [{"type": "token", "picture": 22, "name": "Red"}], "SPREAD", place={"type": "cell", "column": column, "row": row, "shade": "BARE", "columns": 4, "rows": 4}, kind="TOKEN") for name, (column, row) in cells.items()]
    attack = {"type": "play", "from": {"name": "mine"}, "positions": [0], "to": {"name": "theirs"}}

    spaces = [pile(name, name, pieces, "SPREAD", place={"type": "cell", "column": column, "row": row, "shade": "OUTLINED", "columns": size, "rows": size}, kind="TOKEN") for name, pieces, column, row, size in (("a19", [{"type": "token", "picture": 6000, "name": "Warrior"}], 44, 166, 26), ("a18", [], 60, 188, 10), ("a17", [], 75, 199, 10))]
    step = {"type": "play", "from": {"name": "a19"}, "positions": [0], "to": {"name": "a18"}}
    closely = {"type": "cell", "column": 18, "row": 131, "shade": "BARE", "columns": 80, "rows": 85}

    shores = [{"type": "cell", "column": column, "row": 0, "shade": "BARE", "columns": 48, "rows": 48} for column in (0, 48, 96)]
    island = [pile(f"shore{at}", "", [{"type": "token", "picture": 9_000 + at, "name": f"Shore {at}"}], place=place, kind="SECTION") for at, place in enumerate(shores)]
    camps = [pile(f"camp{at}", "", pieces, "SPREAD", place={"type": "cell", "column": column, "row": 19, "shade": "SPACE", "columns": 10, "rows": 10}, kind="TOKEN") for at, (column, pieces) in enumerate(((12, [{"type": "token", "picture": 22, "name": "Red"}]), (28, [])))]
    explore = {"type": "play", "from": {"name": "camp0"}, "positions": [0], "to": {"name": "camp1"}}

    tower = [pile("tower", "Tower", [{"type": "tower", "isOut": True}], place={"type": "looming"}, kind="PROP")]
    keys = [pile(f"key{at}", "", [], place={"type": "cell", "column": at % 3 * 52, "row": at // 3 * 50, "shade": "BARE", "columns": 52, "rows": 50}, kind="PANEL") for at in range(12)]
    buy = {"type": "say", "word": "Buy", "at": [{"name": "key0"}], "token": {"picture": 7000, "name": "Yes/Buy"}}

    with hosting("war", 1) as (address, _):
        for size, viewport in {"laptop": LAPTOP, "phone": PHONE}.items():
            page = window(browser, viewport)
            sent = []
            lines = []

            def opened(line):
                lines.append(line)
                line.on_message(lambda text: record(text, sent))

            page.route_web_socket("**/table", opened)
            join(page, address, "Bea")
            page.wait_for_timeout(500)
            (line,) = lines
            # The other tabs' games lie beside those of the open one, to be swiped to
            games = page.locator(".shelf:not([inert])").get_by_role("checkbox")

            line.send(json.dumps(seated | {"match": None, "away": [], "ballot": [{"game": "Kings in the Corner", "votes": [0, 1, 2, 3, 4]}, {"game": "War", "length": "LONG", "difficulty": "EASY"}, {"game": "Speed", "fewest": 2, "most": 2}, {"game": "Golf", "votes": [0, 2], "fewest": 3}, {"game": "Yahtzee", "medium": "DIE"}]}))
            expect(games.filter(has_text="Kings")).to_be_checked()
            expect(page.get_by_role("button", name="Take off 5 players")).to_be_visible()
            expect(games.filter(has_text="Speed")).to_have_count(0)
            shot(page, f"vote-{size}")
            page.get_by_role("button", name="Filters").click()
            page.get_by_role("button", name="2", exact=True).click()
            expect(games.filter(has_text="Speed")).to_be_visible()
            shot(page, f"vote-two-{size}")
            page.get_by_role("tab", name="Dice").click()
            expect(games).to_have_text(["Yahtzee"])
            shot(page, f"vote-dice-{size}")
            page.get_by_role("tab", name="Voted").click()
            expect(games).to_have_count(2)
            shot(page, f"vote-voted-{size}")
            page.get_by_role("tab", name="Cards").click()
            games.filter(has_text="War").click()
            page.wait_for_timeout(50)
            assert sent.pop() == {"type": "vote", "game": "War", "isFor": True}, sent

            # A game that is held pops up what it is, and gets no vote as it is let go
            sent.clear()
            games.filter(has_text="War").hover()
            page.mouse.down()
            expect(page.get_by_text("Length: Long · Difficulty: Easy")).to_be_visible()
            page.mouse.up()
            taken = {"view": {"piles": [pile("row1", "Row 1", hand[:1])]}, "after": 100}
            line.send(json.dumps({"type": "overviewOf", "game": "War", "overview": "The highest card takes all.", "glimpse": {"view": view, "players": seated["players"], "steps": [taken]}}))
            expect(page.get_by_text("The highest card takes all.")).to_be_visible()
            expect(page.frame_locator(".overview iframe").locator('.card[data-pile^="row1"]')).to_have_count(1)
            shot(page, f"vote-held-{size}")
            page.go_back(wait_until="commit")
            expect(page.locator(".overview")).to_have_count(0)
            assert sent == [{"type": "askOverview", "game": "War"}], sent
            stays_on_back(page)
            expect(games.filter(has_text="Kings")).to_be_checked()

            for message in (seated, showing(1, says)):
                line.send(json.dumps(message))
            settle(page)
            stays_on_back(page)
            # Back closes what is open first, and puts in no step as it does, which Chrome's own back would skip
            page.evaluate("void (history.pushState = () => { throw Error('back put in a step') })")
            page.get_by_role("button", name="Settings").click()
            page.go_back(wait_until="commit")
            expect(page.get_by_role("heading", name="Settings")).to_have_count(0)
            stays_on_back(page)
            assert page.evaluate("getComputedStyle(document.body).getPropertyValue('--felt')") == "#14304f", "the felt is not the host's"
            page.get_by_role("button", name="13", exact=True).click()
            shot(page, f"bid-{size}")

            line.send(json.dumps(showing(2, plays)))
            settle(page)
            page.locator(CARD).click()
            expect(page.get_by_text("Click where it goes")).to_be_visible()
            shot(page, f"several-piles-{size}")
            page.locator(".far .seat", has_text="Ann").locator(PILE).last.click()

            line.send(json.dumps(showing(3, lifts)))
            settle(page)
            page.locator(PILE).click()
            expect(page.locator(PILE)).to_have_count(3)
            shot(page, f"lifted-{size}")
            page.locator(".shared").locator(PILE).nth(2).click()

            line.send(json.dumps(showing(4, [slap], to_act=0)))
            settle(page)
            expect(page.get_by_text("Waiting on Ann")).to_be_visible()
            page.get_by_role("button", name="Slap").click()

            line.send(json.dumps(showing(5, [few])))
            settle(page)
            for index in (4, 2):
                page.locator(".hand .card").nth(index).click()
            expect(page.locator(".hand button.card")).to_have_count(2)
            shot(page, f"few-{size}")
            page.get_by_role("button", name="Play as 6s").click()

            line.send(json.dumps(showing(6, turns)))
            settle(page)
            expect(page.locator(PILE)).to_have_count(2)
            shot(page, f"column-{size}")
            page.locator(PILE).nth(0).click(position={"x": 10, "y": 8})
            page.locator(PILE).nth(1).click()

            # Of what is offered next, the word is new and the upper pile was just turned: a click on either is too soon, and on the lower is not
            line.send(json.dumps(showing(7, [*turns, says[0]])))
            page.wait_for_function(f"document.querySelector('{BUTTON}')", timeout=350)
            page.evaluate(f"document.querySelectorAll('{BUTTON}, {PILE}').forEach((offered) => offered.click())")
            settle(page)
            page.locator(BUTTON).click()

            assert [message["move"] for message in sent if "move" in message] == [says[-1], plays[2], lifts[1], slap, {**few, "positions": [2, 4]}, *turns, turns[0], says[0]], sent

            # What is done on one piece on a map is never for one beside it
            line.send(json.dumps(showing(7.5, [attack]) | {"view": {"piles": country, "board": "WORLD"}}))
            settle(page)
            mine, theirs, apart = (page.locator(f".cell[aria-label^={name}]").bounding_box() for name in cells)
            at = [(box["x"] + box["width"] / 2, box["y"] + box["height"] / 2) for box in (mine, theirs)] + [(apart["x"] + apart["width"] - 2, apart["y"] + apart["height"] - 2)]
            made = len(sent)
            for x, y in (at[0], at[2], at[0]):
                page.mouse.click(x, y)
            page.mouse.move(*at[0])
            page.mouse.down()
            page.mouse.move(*at[2], steps=5)
            page.mouse.up()
            page.wait_for_timeout(100)
            assert not any("move" in message for message in sent[made:]), sent[made:]
            shot(page, f"map-{size}")
            page.mouse.move(*at[0])
            page.mouse.down()
            page.mouse.move(*at[1], steps=5)
            page.mouse.up()
            page.wait_for_timeout(50)
            assert sent[-1]["move"] == attack, sent[-1]

            # A space is clicked anywhere in its outline, here beside its cell, and a key shows all of a board that is looked at closely
            line.send(json.dumps(showing(7.6, [step]) | {"view": {"piles": spaces, "board": "DARKTOWER", "closely": closely}}))
            settle(page)
            near = page.locator(".board").bounding_box()
            shot(page, f"closely-{size}")

            def slide(*points):
                (x, y), *others = [(near["x"] + near["width"] * across, near["y"] + near["height"] - near["width"] * (1 - down)) for across, down in points]
                page.mouse.move(x, y)
                page.mouse.down()
                for point in others:
                    page.mouse.move(*point)
                page.mouse.up()
                page.wait_for_timeout(50)

            # A pawn put down in its own space or where it was stays there, and a click that slides in a space behind it goes there, but one in the space beside that goes nowhere
            made = len(sent)
            slide((.374, .921), (.374, .921))
            slide((.205, .85), (.275, .88))
            slide((.3, .875), (.2, .7), (.3, .875))
            assert not any("move" in message for message in sent[made:]), sent[made:]
            slide((.3, .875), (.31, .88))
            assert sent[-1]["move"] == step, sent[-1]
            line.send(json.dumps(showing(7.61, [step]) | {"view": {"piles": spaces, "board": "DARKTOWER", "closely": closely}}))
            settle(page)
            made = len(sent)
            slide((.285, .905), (.285, .905))
            assert [message["move"] for message in sent[made:] if "move" in message] == [step], sent[made:]
            page.get_by_role("button", name="See all of the board").click()
            # It zooms there
            settle(page)
            assert page.locator(".board").bounding_box()["width"] < near["width"] / 2
            expect(page.get_by_role("button", name="Look closely")).to_be_visible()

            # An island is moved by hand and brought nearer by a wheel, to nothing past its edges, which plays nothing, and a key goes back to where play is
            line.send(json.dumps(showing(7.62, [explore]) | {"view": {"piles": island + camps, "closely": shores[0]}}))
            settle(page)
            board, sight = page.locator(".map > .board"), page.locator(".map").bounding_box()
            was = board.bounding_box()
            centers = [(box["x"] + box["width"] / 2, box["y"] + box["height"] / 2) for box in (page.locator(f'.map [data-at="{at}"]').bounding_box() for at in ("camp0", "camp1"))]
            made = len(sent)
            middle = (sight["x"] + sight["width"] / 2, sight["y"] + sight["height"] / 2)
            page.mouse.move(*middle)
            page.mouse.wheel(0, -200)
            page.wait_for_timeout(300)
            nearer = board.bounding_box()
            assert nearer["width"] > was["width"] * 1.1, (was, nearer)
            page.mouse.down()
            page.mouse.move(middle[0] + 2_000, middle[1], steps=5)
            page.mouse.up()
            page.wait_for_timeout(100)
            moved = board.bounding_box()
            assert abs(moved["x"] - sight["x"]) < 1 and abs(moved["width"] - nearer["width"]) < 1, (sight, nearer, moved)
            assert not any("move" in message for message in sent[made:]), sent[made:]
            shot(page, f"island-{size}")
            page.get_by_role("button", name="Back to where play is").click()
            settle(page)
            assert abs(board.bounding_box()["width"] - was["width"]) < 1, (was, board.bounding_box())
            # A piece still goes by itself where it is dragged
            page.mouse.move(*centers[0])
            page.mouse.down()
            page.mouse.move(*centers[1], steps=5)
            page.mouse.up()
            page.wait_for_timeout(50)
            assert sent[-1].get("move") == explore, sent[-1]

            # A move that players race to make is held only until it could have been seen
            grab = {"type": "say", "word": "Grab"}
            line.send(json.dumps(showing(6.5, [grab]) | {"promptedSince": [6.5]}))
            page.wait_for_timeout(300)
            page.evaluate(f"document.querySelector('{BUTTON}').click()")
            page.wait_for_timeout(50)
            assert sent[-1]["move"] == grab, sent[-1]

            # A pile touched whole takes a click once anywhere along its row: as a piece goes, where it was, on another, and between two
            take = {"type": "take", "from": {"name": "row"}, "to": {"name": "hand", "seat": 1}}

            def left(count):
                row = pile("row", "", hand[:count], "ROW", gaps=[*range(count, 3)])
                line.send(json.dumps(showing(6.9 - count / 10, [take]) | {"view": {"piles": [piles[0], row]}}))
                expect(page.locator(PILE)).to_have_count(count)

            left(3)
            settle(page)
            first, _, last = (each.bounding_box() for each in page.locator(PILE).all())
            made = len(sent)
            y = first["y"] + first["height"] / 2
            page.mouse.move(last["x"] + last["width"] / 2, y)
            page.mouse.down()
            left(2)
            page.mouse.up()
            for x in (last["x"] + last["width"] / 2, first["x"] + 9, first["x"] + first["width"] + 3):
                page.mouse.click(x, y)
            page.wait_for_timeout(50)
            assert [message["move"] for message in sent[made:] if "move" in message] == [take] * 4, sent[made:]

            # Of what is under a tower that is out, only a key that is lit can be clicked, and nothing else of the table is in sight
            line.send(json.dumps(showing(7.8, [buy, says[0]]) | {"view": view | {"piles": tower + keys, "board": "TOWERPAD"}}))
            settle(page)
            expect(page.get_by_text("Ann", exact=True)).to_have_count(0)
            expect(page.get_by_role("button", name="Nil")).to_be_visible()
            shot(page, f"tower-{size}")
            lit = page.get_by_role("button", name="Buy").bounding_box()
            made = len(sent)
            for down in (1.5, .5):
                page.mouse.click(lit["x"] + lit["width"] / 2, lit["y"] + lit["height"] * down)
                page.wait_for_timeout(50)
            assert [message["move"] for message in sent[made:] if "move" in message] == [buy], sent[made:]

            # A slap is timed from the version that prompted it, and a call is answered once the page is past its moment
            for version in (7, 8):
                line.send(json.dumps(showing(version, [slap], to_act=0) | {"promptedSince": [7]}))
                settle(page)
            line.send(json.dumps({"type": "call", "match": 1, "call": 5, "upTo": {"since": 8, "after": 1_000}}))
            page.get_by_role("button", name="Slap").click()
            page.wait_for_timeout(700)
            slapped = [message for message in sent if message.get("move") == slap][-1]
            assert slapped["after"] >= 1_000, slapped
            assert {"type": "heard", "call": 5} in sent, sent
            assert page.evaluate("document.querySelector('#page b')") is None, "a name was read as markup"

            # A page that follows its table to another address asks there for the seat it had
            there = address.replace("127.0.0.1", "localhost")
            line.send(json.dumps(seated | {"moved": f"{there}#"}))
            page.wait_for_url(f"{there}?stayed#")
            page.wait_for_timeout(500)
            assert (sent[-1]["type"], sent[-1]["name"], sent[-1]["key"]) == ("join", "Bea", "k"), sent[-1]

            lines[-1].send(json.dumps({"type": "parted", "why": "FULL"}))
            expect(page.get_by_text("The table is full.")).to_be_visible()


# Counts the sounds a page makes and the dice it has tumble
COUNTING = """
localStorage.settings = JSON.stringify({ music: false, turnSound: false });
window.heard = window.tumbled = 0;
const { start } = AudioBufferSourceNode.prototype;
AudioBufferSourceNode.prototype.start = function (...given) { heard += 1; return start.apply(this, given); };
const { animate } = Element.prototype;
Element.prototype.animate = function (...given) { tumbled += this.matches('.die'); return animate.apply(this, given); };
"""


def form(browser):
    """A form made up here, of which its host hears the first key at once and the rest within a second, on a page loaded again and on a new line too, every key as the time runs out, and all of it ahead of being done."""
    fill = {"type": "fill", "pile": {"name": "sheet", "seat": 1}, "lines": 12, "most": 26}
    done = {"type": "say", "word": "I'm done"}
    seated = {"type": "seated", "game": "Made up", "players": ["Ann", "Bea"], "seat": 1, "key": "k", "match": 1}
    texts = [""] * 12
    lines, made = [], []

    def opened(line):
        lines.append(line)
        line.on_message(heard)

    def heard(text):
        if not text:
            return
        message = json.loads(text)
        if message["type"] == "join":
            shown()
        elif message["type"] == "play":
            made.append(message["move"])

    def shown(left=60_000):
        """Shows the page what its host has heard so far, which it says only when this is called, as over a slow line."""
        for move in made:
            texts[move.get("line", 0)] = move.get("text", "")
        sheet = {"type": "form", "start": "R", "lines": [{"asks": f"Something in room {at}", "text": text} for at, text in enumerate(texts)]}
        view = {"piles": [pile("sheet", "Your answers", [sheet], seat=1, kind="FORM")], "hasKeyboard": True}
        for message in (seated, {"type": "showing", "match": 1, "version": len(made), "offeredSince": 0, "toAct": [0, 1], "places": None, "view": view, "moves": [fill, done], "timer": {"lasts": 60_000, "left": left}}):
            lines[-1].send(json.dumps(message))
        made.clear()
        page.wait_for_timeout(100)

    def hears(*moves, within=1_100, left=60_000):
        """Whether these are all that came, but for what was sent again before the page was shown it."""
        page.wait_for_timeout(within)
        came = [move for move, _ in itertools.groupby(made) if move["type"] != "fill" or texts[move["line"]] != move["text"]]
        assert came == [fill | {"line": at, "text": text} if isinstance(at, int) else at for at, text in moves], came
        shown(left)

    def rests():
        page.wait_for_timeout(1_100)

    with hosting("war", 1) as (address, _):
        page = window(browser, PHONE)
        page.route_web_socket("**/table", opened)
        join(page, address, "Bea")
        line = page.locator(".form .line")
        expect(line).to_have_count(12)
        settle(page)

        page.keyboard.type("RUG", delay=50)
        hears((0, "R"), within=0)
        hears((0, "RUG"))
        rests()

        page.keyboard.press("Enter")
        page.keyboard.type("RAKE", delay=50)
        hears((1, "R"), within=0)
        expect(line.nth(1).locator("input")).to_have_value("RAKE")
        line.nth(6).click()
        hears((1, "RAKE"))
        rests()

        page.keyboard.type("ROPE")
        page.reload()
        expect(line.nth(6).locator("input")).to_have_value("ROPE")
        shot(page, "form")
        hears((6, "ROPE"))

        page.keyboard.type("S")
        # Which went down with the line
        made.clear()
        lines[-1].close()
        page.wait_for_timeout(3_000)
        hears((6, "ROPES"), within=0, left=1_800)

        for text, key in (("ROPE", "Backspace"), ("ROP", "Backspace"), ("ROPY", "Y")):
            page.keyboard.press(key)
            hears((6, text), within=50, left=1_500)

        shown(left=100)
        page.wait_for_timeout(150)
        page.keyboard.type("S")
        hears(within=50)

        page.keyboard.type("ROW")
        page.get_by_role("button", name="I'm done").click()
        *_, last, said = made
        assert (last["text"], said) == ("ROPYROW", done), made


def confiding(browser):
    """A game made up here that has Bea and Cy talk in private for a while: what she types for him is never sent to everyone, even as it closes."""
    seated = {"type": "seated", "game": "Made up", "players": ["Ann", "Bea", "Cy"], "seat": 1, "key": "k", "match": 1}
    versions = itertools.count()
    lines, sent = [], []

    def opened(line):
        lines.append(line)
        line.on_message(lambda text: record(text, sent))

    def tell(**message):
        lines[-1].send(json.dumps(message))

    def confides(*seats):
        view = {"piles": [pile("hand", "Hand", [None] * 3, seat=1)], "confides": seats}
        tell(type="showing", match=1, version=next(versions), offeredSince=0, toAct=[0], places=None, view=view, moves=[])

    def said():
        page.wait_for_timeout(100)
        return [(message["type"], message["text"]) for message in sent if message["type"] in ("say", "confide")]

    with hosting("war", 1) as (address, _):
        page = window(browser, PHONE)
        page.route_web_socket("**/table", opened)
        join(page, address, "Bea")
        page.wait_for_timeout(500)
        tell(**seated)
        tell(type="said", remarks=[])
        talk, only, everyone = page.get_by_role("button", name="Talk to Cy"), page.get_by_label("Message Cy only"), page.get_by_label("Message everyone")
        confides()
        expect(talk).to_have_count(0)

        confides(2)
        tell(type="confided", confidences=[])
        tell(type="confided", confidences=[{"number": 1, "by": 2, "text": "Psst"}])
        arrival = page.get_by_role("status").get_by_role("button").first
        expect(arrival).to_contain_text("Cy, to you only")
        expect(page.get_by_role("button", name="Talk to Cy, 1 unread")).to_be_visible()
        shot(page, "confided")
        arrival.click()
        expect(only).to_be_visible()
        expect(everyone).to_be_hidden()

        only.fill("What?")
        only.press("Enter")
        only.fill("Just for you")
        page.get_by_role("tab", name="Everyone").click()
        expect(everyone).to_have_value("")
        everyone.fill("Hi all")
        shot(page, "confiding-everyone")
        page.get_by_role("tab", name="Cy only").click()
        expect(only).to_have_value("Just for you")
        shot(page, "confiding")
        assert said() == [("confide", "What?")], sent

        only.focus()
        confides()
        expect(page.locator(".chat")).to_have_count(0)
        expect(talk).to_have_count(0)
        page.keyboard.type("!")
        page.keyboard.press("Enter")
        page.get_by_role("button", name="Chat").click()
        expect(everyone).to_have_value("")
        expect(page.get_by_role("tab")).to_have_count(0)

        confides(2)
        everyone.fill("Hi all")
        expect(page.get_by_role("tab", name="Cy only")).to_be_visible()
        everyone.press("Enter")
        assert said() == [("confide", "What?"), ("say", "Hi all")], sent
        page.get_by_role("button", name="Close").click()
        talk.click()
        expect(page.locator(".chat li:visible")).to_have_text(["CyPsst"])


def still(browser):
    """What moves by itself, where motion is to be reduced: it stays where it was until its time is up, and only then shows where it came to."""
    seated = {"type": "seated", "game": "Made up", "players": ["Ann", "Bea"], "seat": 1, "key": "k", "match": 1}
    props = [
        ({"type": "chipDrop", "path": [8, 9, 10, 11, 12, 11, 10, 11, 12, 13, 14, 13, 14]}, 4_200),
        ({"type": "climb", "to": 10}, 2_200),
        ({"type": "roulette", "stop": 5, "pocket": "5"}, 5_100),
    ]
    lines = []

    with hosting("war", 1) as (address, _):
        page = window(browser)
        page.emulate_media(reduced_motion="reduce")
        page.route_web_socket("**/table", lambda line: lines.append(line))
        join(page, address, "Bea")
        page.wait_for_timeout(500)
        lines[-1].send(json.dumps(seated))

        for version, (prop, lasts) in enumerate(props):
            for rolls in (0, 1):
                view = {"piles": [pile(prop["type"], "Set", [prop], kind="PROP", rolls=[rolls], place={"type": "cell", "column": 0, "row": 0, "shade": "BARE", "columns": 84, "rows": 78})]}
                lines[-1].send(json.dumps({"type": "showing", "match": 1, "version": 2 * version + rolls, "offeredSince": 0, "toAct": [0], "places": None, "view": view, "moves": []}))
                page.wait_for_timeout(300)

            moves = page.locator(f".{prop['type']} i").last
            start = moves.bounding_box()
            page.wait_for_timeout(lasts - 1_000)
            assert moves.bounding_box() == start, f"{prop['type']} was seen to move"
            page.wait_for_timeout(1_000)
            assert moves.bounding_box() != start, f"{prop['type']} never came to where it goes"


def held(browser):
    """A contest made up here of who keeps a finger down the longest: this one stays on its spot as the time starts, and lets go only once it is lifted."""
    seated = {"type": "seated", "game": "Made up", "players": ["Ann", "Bea"], "seat": 1, "key": "k", "match": 1}
    lines, sent = [], []

    def opened(line):
        lines.append(line)
        line.on_message(lambda text: record(text, sent))

    def show(version, is_down, **time):
        spots = [{"seat": 0, "isDown": is_down, "dye": "YELLOW", "y": 740}, {"seat": 1, "isDown": is_down, "dye": "BLUE", "y": 260}]
        view = {"piles": [pile("fingers", "Fingers", [{"type": "fingerSpots", "spots": spots, **time}], kind="FINGER_SPOTS")]}
        touch = {"type": "touch", "pile": {"name": "fingers"}, "spot": 1, "isDown": not is_down}
        lines[-1].send(json.dumps({"type": "showing", "match": 1, "version": version, "offeredSince": version, "toAct": [1], "places": None, "view": view, "moves": [touch]}))
        settle(page)

    def touches():
        return [message["move"].get("isDown", True) for message in sent if "move" in message]

    with hosting("war", 1) as (address, _):
        page = window(browser, PHONE)
        page.route_web_socket("**/table", opened)
        join(page, address, "Bea")
        page.wait_for_timeout(500)
        lines[-1].send(json.dumps(seated))
        show(1, False)

        board = page.locator(".finger-spots canvas").bounding_box()
        # Its own is always the nearer
        x, y = board["x"] + board["width"] / 2, board["y"] + board["width"] * 0.74
        page.mouse.move(x, y)
        page.mouse.down()
        page.wait_for_timeout(100)
        show(2, True, seconds=0)
        page.mouse.move(x + 3, y, steps=3)
        page.wait_for_timeout(300)
        assert touches() == [True], touches()

        page.mouse.up()
        page.wait_for_timeout(100)
        assert touches() == [True, False], touches()


def handled(browser):
    """Two hands made up here that everyone sees their players handle: this one lies as it is put, whatever its host has yet to hear of that, and the other goes to where it is put, with every lift seen."""
    seated = {"type": "seated", "game": "Made up", "players": ["Ann", "Bea"], "seat": 1, "key": "k", "match": 1}
    hand = [{"rank": rank, "suit": "SPADES"} for rank in ("NINE", "TWO", "KING", "FIVE", "SIX")]
    plays = [{"type": "play", "from": {"name": "hand", "seat": 1}, "positions": [0], "to": {"name": name}} for name in ("left", "right")]
    lines, sent = [], []

    def opened(line):
        lines.append(line)
        line.on_message(lambda text: record(text, sent))

    def show(version, held, mine, theirs, moves=()):
        piles = [pile("hand", "Hand", held, "SPREAD", 1, isHandled=True), pile("hand", "Hand", [None] * 4, "SPREAD", 0, isHandled=True), *(pile(name, name, [hand[0]]) for name in ("left", "right"))]
        lines[-1].send(json.dumps({"type": "showing", "match": 1, "version": version, "offeredSince": version, "toAct": [1], "places": None, "view": {"piles": piles}, "moves": [*moves], "handled": {0: theirs, 1: mine}}))
        settle(page)

    def lies(order, up=()):
        page.wait_for_timeout(400)
        cards = page.locator(".hand .slot").evaluate_all("(slots) => slots.map((slot) => [Number(slot.dataset.number), slot.matches('.up')])")
        assert cards == [[card, card in up] for card in order], cards

    def puts(order, up=(), isClosed=False):
        """Whether that is how the hand here lies now, and what was last said of it."""
        lies(order, up)
        said = [message for message in sent if message["type"] == "handle"][-1]
        assert said == {"type": "handle", "match": 1, "handling": {"order": order, "up": [*up], "isClosed": isClosed}}, said

    def drag(card, by_x, by_y, meanwhile=lambda: None):
        box = page.locator(f".hand .slot[data-number='{card}'] .card").bounding_box()
        x, y = box["x"] + 12, box["y"] + 30
        page.mouse.move(x, y)
        page.mouse.down()
        page.mouse.move(x + by_x, y + by_y, steps=4)
        meanwhile()
        page.mouse.up()

    with hosting("war", 1) as (address, _):
        page = window(browser, PHONE)
        page.route_web_socket("**/table", opened)
        join(page, address, "Bea")
        page.wait_for_timeout(500)
        lines[-1].send(json.dumps(seated))
        mine, theirs = {"order": [7, 8, 9, 10]}, {"order": [3, 4, 5, 6]}
        show(1, hand[:4], mine, theirs)

        card = page.locator(".hand .slot[data-number='8'] .card")
        card.click()
        puts([7, 8, 9, 10], up=[8])
        card.click()
        puts([7, 8, 9, 10])
        drag(8, 0, -40)
        puts([7, 8, 9, 10], up=[8])
        drag(7, 110, 0)
        puts([8, 9, 7, 10], up=[8])
        page.get_by_role("button", name="Close fan").click()
        puts([8, 9, 7, 10], up=[8], isClosed=True)
        shot(page, "handled")

        # One card has gone and another come since, as the host has it, which had not heard of the rest
        show(2, [hand[0], *hand[2:]], {"order": [7, 9, 10, 11]}, theirs, plays)
        puts([9, 7, 10, 11], isClosed=True)
        page.get_by_role("button", name="Open fan").click()
        page.locator(".hand .slot[data-number='7'] .card").click()
        puts([9, 7, 10, 11], up=[7])
        page.locator(".hand .slot[data-number='7'] .card").click()
        puts([9, 7, 10, 11])

        other = page.locator(".far .slot")
        [first, _, _, last] = [slot.bounding_box() for slot in other.all()]
        show(2, [hand[0], *hand[2:]], {"order": [7, 9, 10, 11]}, {"order": [6, 4, 5, 3], "up": [6]}, plays)
        assert other.first.get_attribute("data-number") == "6" and other.first.bounding_box()["y"] < first["y"] and other.last.bounding_box()["x"] == last["x"]
        shot(page, "handled-far")

        page.evaluate("""() => {
            const card = document.querySelector('.far .slot:last-child .card');
            const down = card.getBoundingClientRect().y;
            window.most = 0;
            window.watching = setInterval(() => window.most = Math.max(window.most, down - document.querySelector('.far .slot:last-child .card').getBoundingClientRect().y), 10);
        }""")
        for up in ([3], []):
            lines[-1].send(json.dumps({"type": "showing", "match": 1, "version": 2, "offeredSince": 2, "toAct": [1], "places": None, "view": {"piles": [pile("hand", "Hand", [None] * 4, "SPREAD", 0, isHandled=True)]}, "moves": [], "handled": {0: {"order": [6, 4, 5, 3], "up": up}}}))
            page.wait_for_timeout(60)
        page.wait_for_timeout(900)
        most = page.evaluate("(clearInterval(watching), most)")
        assert most > .3 * last["width"], most
        shown = other.last.bounding_box()
        assert abs(shown["y"] - other.nth(1).bounding_box()["y"]) < 1, "a card that was put down is still up"

        # A card is dragged on as another goes, and only until it goes itself
        show(3, [hand[0], *hand[2:]], {"order": [7, 9, 10, 11]}, theirs)
        drag(10, 0, -40, lambda: show(4, hand[2:], {"order": [9, 10, 11]}, theirs))
        puts([9, 10, 11], up=[10])
        drag(9, 0, -40, lambda: show(5, hand[3:], {"order": [10, 11], "up": [10]}, theirs))
        lies([10, 11], up=[10])

        # A new one may go by the number of one that has gone, but not lie as that did
        drag(11, 0, -40)
        puts([10, 11], up=[10, 11])
        show(6, hand[3:4], {"order": [10], "up": [10]}, theirs)
        show(7, [hand[3], hand[0]], {"order": [10, 11], "up": [10]}, theirs)
        lies([10, 11], up=[10])


def dice(browser):
    """The first round of Liar's Dice and the roll of the second."""
    with hosting("liar's dice", 1) as (address, _):
        bea, cy = window(browser), window(browser, PHONE)
        for page, name in ((bea, "Bea"), (cy, "Cy")):
            page.add_init_script(COUNTING)
            join(page, address, name)
        expect(cy.locator(".near .die.back").first).to_be_visible()
        shot(cy, "unrolled")

        def rolled(times):
            for page in (bea, cy):
                page.wait_for_function(f"heard === {times} && tumbled >= {4 * times}")
            shot(cy, f"roll-{times}")
            bea.wait_for_timeout(1_500)
            for page in (bea, cy):
                lie = page.evaluate("[...document.querySelectorAll('[data-die][data-face]')].map((die) => [Number(die.dataset.face), die.querySelectorAll('circle').length])")
                assert all(face == spots for face, spots in lie), f"dice show other faces than they were rolled to: {lie}"

        rolled(1)
        play([bea, cy], lambda: bea.evaluate("heard") > 1, 60)
        rolled(2)


def unlucky(browser):
    """Every file the page asks for is lost the first time, by the line or by the host, but Catan comes whole, and its How to play."""
    lost, come = set(), set()

    def lose(route):
        file = route.request.url.split("/")[-1]
        if not file or file in lost or route.request.resource_type == "websocket":
            return route.continue_()

        lost.add(file)
        return route.abort() if len(file) % 2 else route.fulfill(status=500, body="lost")

    with hosting("catan", 1) as (address, _):
        page, lucky = window(browser, PHONE), window(browser)
        page.set_default_timeout(30_000)
        # The rest of the recordings come as this one does, some 300, each with a wait
        page.route(lambda url: not url.endswith(".ogg") or url.endswith("/tick_1.ogg"), lose)
        page.on("response", lambda response: response.ok and come.add(response.url.split("/")[-1]))
        join(page, address, "Bea")
        join(lucky, address, "Cy")
        page.get_by_text("First time playing Catan?").click()
        expect(page.frame_locator("iframe").first.locator(".table, .near").first).to_be_visible()

        deadline = time.monotonic() + 30
        while lost - come and time.monotonic() < deadline:
            page.wait_for_timeout(500)
        assert not lost - come, f"never asked for again: {lost - come}"
        expect(page.locator("#coming")).to_be_hidden()
        assert {"scripts", "style.css", "jost.ttf", "tick_1.ogg", "catantiles.webp"} <= lost, f"only these were lost: {lost}"
        shot(page, "unlucky")


def outdated(browser):
    """A browser that cannot run the page is told so, and has a log to copy that does not say where the table is."""
    with hosting("war", SHORT_WAR) as (address, _):
        page = window(browser, PHONE)
        page.add_init_script("HTMLScriptElement.supports = CSS.supports = () => false")
        page.goto(address)
        expect(page.get_by_role("heading", name="This browser is too old")).to_be_visible()

        page.get_by_role("button", name="Log").click()
        log = page.get_by_label("Log", exact=True).input_value()
        assert "style.css came" in log and "too old" in log and "127.0.0.1" not in log, log
        page.get_by_role("button", name="Copy").click()
        expect(page.get_by_role("button", name="Copied")).to_be_visible()
        shot(page, "outdated")


def visit(browser, address):
    """Two guests at a table of War somebody else hosts, who deals, plays along and then closes it."""
    bea, cy = window(browser), window(browser, PHONE)
    join(bea, address, "Bea")
    join(cy, address, "Cy")
    expect(cy.locator(".table")).to_be_visible(timeout=60_000)

    play([bea, cy], lambda: bea.locator(".shared .notice").inner_text() != "", 60)
    shot(bea, "visit")
    made = play([bea, cy], lambda: all(page.get_by_text("closed the table.").count() for page in (bea, cy)), 240)
    assert min(made) >= 5, f"the guests made only {made} moves"


def main(*address):
    SHOTS.mkdir(exist_ok=True)

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch()
        for scenario in (visit,) if address else (scripted, form, confiding, still, held, handled, unlucky, outdated, dice, yahtzee, shithead, war):
            scenario(browser, *address)
            print(f"{scenario.__name__}: passed")
        browser.close()

    sys.exit("\n".join(errors) or 0)


if __name__ == "__main__":
    main(*sys.argv[1:])
