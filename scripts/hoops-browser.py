#!/usr/bin/env python3
"""Throwaway, on a scratch branch: two phone-sized browsers at a table of Hot Hoops hosted by tools/host, each playing a whole game by dragging its lever.

tools/host takes the first seat itself, so a two-player table has room for one browser: Bea plays the first game while Cy watches, then Bea
leaves and Cy plays the second. Each page is filmed, and pictured at the moments a reviewer looks for. Fails if a page logs a script error.
First: ./gradlew :tools:host:installDist
"""

import base64
import math
import pathlib
import socket
import subprocess
import sys
import time

from playwright.sync_api import expect, sync_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
HOST = ROOT / "tools/host/build/install/host/bin/host"
OUT = ROOT / "hoops-browser"
PHONE = {"width": 390, "height": 780}
SEED = 5

errors = []
log = []


def say(line):
    stamp = f"{time.monotonic() - BEGUN:7.2f} {line}"
    print(stamp, flush=True)
    log.append(stamp)


BEGUN = time.monotonic()


# The camera of hoops.js, in its view's pixels, to find the ball on the near lever and turn a drag into a pull
def minus(a, b):
    return [x - y for x, y in zip(a, b)]


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def unit(a):
    length = math.sqrt(dot(a, a))
    return [x / length for x in a]


EYE, TARGET, FOV, FRAME = [0, -800, 430], [0, -40, 70], 42, [720, 1280]
FORWARD = unit(minus(TARGET, EYE))
RIGHT = unit(cross(FORWARD, [0, 0, 1]))
UPWARD = cross(RIGHT, FORWARD)
FOCAL = FRAME[1] / 2 / math.tan(FOV / 2 * math.pi / 180)


def see(point):
    away = minus(point, EYE)
    depth = dot(away, FORWARD)
    return [FRAME[0] / 2 + FOCAL * dot(away, RIGHT) / depth, FRAME[1] / 2 - FOCAL * dot(away, UPWARD) / depth]


HINGE, PIVOT_HIGH, BLADE, CUP_IN, BLADE_REST, BALL = 278, 58, 92, 14, 16, 19
PICTURE = [50, 78, 620, 1116]
# The canvas reaches this far above the board, for a ball that flies high
ABOVE = 120
FINE = 1.5
FULL_PRESS = 110
REST = BLADE_REST * math.pi / 180
CUP = see([0, -HINGE - (BLADE - CUP_IN) * math.cos(REST), PIVOT_HIGH + (BLADE - CUP_IN) * math.sin(REST) + BALL])
REACH = math.dist(CUP, see([0, -HINGE, PIVOT_HIGH]))


def free_port():
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]


def window(browser, name):
    context = browser.new_context(viewport=PHONE, device_scale_factor=2, record_video_dir=OUT / f"video-{name}", record_video_size=PHONE)
    page = context.new_page()
    page.on("pageerror", lambda error: errors.append(f"{name}: {error}"))
    page.on("console", lambda message: message.type == "error" and errors.append(f"{name} console: {message.text}"))
    page.set_default_timeout(15_000)
    page.who = name
    page.shots = 0
    return page


def shot(page, label):
    page.shots += 1
    page.screenshot(path=OUT / f"{page.who}-{page.shots:03d}-{label}.png")


def join(page, address):
    page.goto(address)
    page.get_by_label("What should friends call you?").fill(page.who)
    page.get_by_role("button", name="Join the table").click()


def asked(page):
    return page.locator(".hint.asked").count() > 0


# Whether a ball is drawn on the near lever, as a lever may be pulled empty, which only snaps it
LOADED = """([x, y]) => {
    const canvas = document.querySelector('.hoops canvas');
    if (!canvas) return false;
    const data = canvas.getContext('2d').getImageData(Math.round(x) - 8, Math.round(y) - 8, 17, 17).data;
    let orange = 0;
    for (let at = 0; at < data.length; at += 4) if (data[at] > 170 && data[at + 1] > 70 && data[at + 1] < 170 && data[at + 2] < 110) orange++;
    return orange > 60;
}"""


def loaded(page):
    return page.evaluate(LOADED, [(CUP[0] - PICTURE[0]) * FINE, (CUP[1] - PICTURE[1] + ABOVE) * FINE])


def over(page):
    return page.locator(".places").count() > 0


def notice(page):
    shown = page.locator(".shared .notice")
    return shown.first.inner_text() if shown.count() else ""


def pull(page, far, turn, label, held=False, burst=False):
    """Drags the lever down from the ball on it, far thousandths of all the way, turned turn degrees clockwise, as a finger would over a quarter of a second."""
    box = page.locator(".hoops canvas").bounding_box()
    by = box["width"] / PICTURE[2]
    x, y = box["x"] + (CUP[0] - PICTURE[0]) * by, box["y"] + (CUP[1] - PICTURE[1] + ABOVE) * by
    down = far / 1000 * FULL_PRESS
    aside = -math.tan(math.radians(turn)) * (REACH + down / by) * by

    page.mouse.move(x, y)
    page.mouse.down()
    for step in range(1, 11):
        page.mouse.move(x + aside * min(1, step / 8), y + down * min(1, step / 8))
        page.wait_for_timeout(25)
    if held:
        shot(page, f"held-{label}")
    if burst:
        page.evaluate(FILMING)
    page.mouse.up()
    say(f"{page.who} pulled {far} turned {turn} ({label})")

    if burst:
        page.wait_for_timeout(1_800)
        frames = page.evaluate("filmed()")
        for at, (millis, picture) in enumerate(frames):
            if at % 2 == 0:
                (OUT / f"{page.who}-{page.shots:03d}-{label}-{millis:04d}ms.jpg").write_bytes(base64.b64decode(picture.split(",")[1]))
        say(f"{page.who} filmed {len(frames)} frames of its board")


# A picture of the board at each frame the page draws, as a screenshot takes too long to catch a ball in flight
FILMING = """() => {
    const canvas = document.querySelector('.hoops canvas');
    const frames = [];
    const start = performance.now();
    const film = () => {
        frames.push([Math.round(performance.now() - start), canvas.toDataURL('image/jpeg', .9)]);
        if (performance.now() - start < 1600) requestAnimationFrame(film);
    };
    requestAnimationFrame(film);
    window.filmed = () => frames;
}"""


def play_game(page, plan, watcher=None, most=240):
    """Pulls whenever a ball is on the lever, as `plan` says and then the pull that scores most, until the game is over."""
    deadline = time.monotonic() + most
    shots = 0
    seen = set()

    while not over(page):
        assert time.monotonic() < deadline, f"{page.who}'s game is taking too long"
        said = notice(page)
        if said and said not in seen:
            seen.add(said)
            say(f"{page.who} sees: {said}")
            if "off the toy" in said or "no balls left" in said:
                shot(page, "notice-" + ("off" if "off" in said else "won"))
                if watcher:
                    shot(watcher, "watching-" + ("off" if "off" in said else "won"))
        if not asked(page) or not loaded(page):
            page.wait_for_timeout(60)
            continue

        # As a player sees the ball on their lever before pulling it
        page.wait_for_timeout(700)
        if over(page) or not asked(page) or not loaded(page):
            continue
        far, turn, label = plan[shots] if shots < len(plan) else (775, 0, "good")
        pull(page, far, turn, f"shot{shots:02d}-{label}", held=shots == 0, burst=shots < len(plan))
        if watcher and shots == 1:
            shot(watcher, "watching-mid-game")
        shots += 1
        # Until the host shows the ball fly, the lever still holds it
        page.wait_for_timeout(600)

    say(f"{page.who}'s game is over after {shots} pulls")
    shot(page, "over")
    expect(page.get_by_text("Game over", exact=True).first).to_be_visible(timeout=8_000)
    page.wait_for_timeout(500)
    shot(page, "result")
    if watcher:
        shot(watcher, "watching-result")


def dismiss(page):
    for close in page.locator(".arrivals .close").all():
        close.click()


def main():
    OUT.mkdir(exist_ok=True)
    say(f"cup at {CUP}, reach {REACH:.1f}")
    port = free_port()
    hosted = open(OUT / "host.log", "w")
    host = subprocess.Popen([HOST, "Mac", "2", str(port), str(SEED), "hot hoops"], stdout=hosted, stderr=subprocess.STDOUT, text=True)
    address = f"http://127.0.0.1:{port}/"

    try:
        for _ in range(100):
            if "Hosting" in (OUT / "host.log").read_text():
                break
            time.sleep(0.2)
        else:
            raise AssertionError("the host did not open its table")

        with sync_playwright() as playwright:
            browser = playwright.chromium.launch()
            bea, cy = window(browser, "bea"), window(browser, "cy")

            join(bea, address)
            expect(bea.locator(".hoops canvas")).to_be_visible(timeout=20_000)
            shot(bea, "count")
            join(cy, address)
            expect(cy.locator(".hoops canvas")).to_be_visible(timeout=20_000)
            expect(bea.locator(".hint.asked")).to_be_visible(timeout=10_000)
            for page in (bea, cy):
                dismiss(page)
            shot(bea, "start")
            shot(cy, "watching-start")

            play_game(bea, [(775, 0, "good"), (600, 0, "short"), (775, 9, "aside-right"), (1000, 0, "full"), (775, 0, "good")], watcher=cy)

            # So that the second game is Cy's
            bea.once("dialog", lambda dialog: dialog.accept())
            bea.get_by_role("button", name="Leave").last.click()
            say("bea left")

            expect(cy.locator(".hint.asked")).to_be_visible(timeout=40_000)
            dismiss(cy)
            shot(cy, "start")
            play_game(cy, [(775, 0, "good"), (560, 0, "short"), (775, -9, "aside-left"), (1000, 0, "full"), (775, 0, "good")])
            cy.wait_for_timeout(2_000)

            for page in (bea, cy):
                page.context.close()
            browser.close()
    finally:
        host.kill()
        hosted.close()
        (OUT / "run.log").write_text("\n".join(log + ["errors:"] + errors) + "\n")

    sys.exit("\n".join(errors) or 0)


if __name__ == "__main__":
    main()
