#!/usr/bin/env python3
"""Pictures the game that a game has to watch in How to play, a step at a time with what is said under each, as one sheet.

It draws them as the page in the browser does, from a script of tools/recorder, so nothing is built in between. Needs a Python with
Playwright and its Chromium, and first: ./gradlew :tools:host:installDist :tools:recorder:installDist
    <python> scripts/round-sheet.py <script> <sheet.png> [<first> <last>]
Under each is which step it is. Of a table where time goes by, as while balls roll, it shows only where it comes to rest. Given the first
and last of the steps, it shows each of those instead.
"""

import base64
import contextlib
import importlib
import json
import pathlib
import subprocess
import sys

from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
RECORDER = ROOT / "tools/recorder/build/install/recorder/bin/recorder"
PHONE = {"width": 400, "height": 860}
ACROSS = 6

# Every step from the first to the last as one that stays a while, where those are given
WATCH = """async ([example, first, last]) => {
    const [{ tablesOf }, { watch }] = await Promise.all([import('example.js'), import('replay.js')]);
    const tables = tablesOf(example);

    if (last == null) return watch({ ...example, tables }, {}, example.rules ?? []);

    const steps = example.steps.slice(first, last).map((step) => ({ ...step, after: 1000 }));
    watch({ ...example, said: example.steps[first - 1]?.said ?? example.said, steps, tables: tables.slice(first, last + 1) }, {}, example.rules ?? []);
}"""


def main(script, sheet, first="0", last=None):
    example = json.loads(subprocess.run([RECORDER, "example", script], check=True, stdout=subprocess.PIPE).stdout)
    browsing = importlib.import_module("browser-night")
    first = int(first)
    pictures = []
    with browsing.hosting("war", 1) as (address, _), sync_playwright() as playwright, contextlib.closing(playwright.chromium.launch()) as browser:
        page = browsing.window(browser, PHONE)
        # Pieces are where they go at once
        page.emulate_media(reduced_motion="reduce")
        page.goto(address)
        # Once it has started, its scripts can be had by name
        page.get_by_role("button", name="Join the table").wait_for()
        page.evaluate(WATCH, [example, first, last and int(last)])
        # One step alone is over as it starts
        if first != int(last or -1):
            page.locator(".replay .pause").click()
        page.wait_for_timeout(1_000)

        rest = page.locator(".replay .step")
        while True:
            page.wait_for_timeout(200)
            pictures.append((first + int(page.locator(".replay progress").evaluate("bar => bar.value")), page.screenshot(type="jpeg", quality=80)))
            if not rest.is_enabled():
                break
            rest.click()

        frames = "".join(f'<figure><img src="data:image/jpeg;base64,{base64.b64encode(each).decode()}"><figcaption>{at}</figcaption></figure>' for at, each in pictures)
        page = browsing.window(browser, {"width": ACROSS * 230, "height": 800})
        page.set_content(f"<style>body{{margin:0;display:grid;grid-template-columns:repeat({ACROSS},1fr);gap:4px;font:16px sans-serif}}figure{{margin:0}}img{{width:100%}}</style>{frames}")
        page.screenshot(path=sheet, full_page=True)

    sys.exit("\n".join(browsing.errors) or 0)


if __name__ == "__main__":
    main(*sys.argv[1:])
