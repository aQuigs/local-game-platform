import { h } from './dom.js';
import { showExample, stillTable } from './draw.js';
import { keyOf } from './offer.js';

/**
 * Plays the game of the host's `example` over the page from its deal, a step at a time, each after as long as it says, and pauses at the end, as
 * the app's replay does. Each table is drawn in a still table, with the host's `look`, and under it a bar says what each move does, and that it is
 * played by the usual house rules where the table's `rules` are others, and pauses, steps or closes it. Nothing on it is clicked, sent or set.
 */
export function watch(example, look, rules) {
    const steps = example.steps;
    const views = steps.reduce((all, step) => [...all, then(all.at(-1), step)], [example.view]);
    const dealt = views.map((view) => ({ view, players: example.players }));
    const lines = [example.said ?? '', ...steps.map((step) => step.said ?? '')];
    let shown = 0;
    let playing = true;
    let timer;

    const phone = stillTable('The example being played');
    const frame = phone.querySelector('iframe');
    const progress = h('progress', { max: steps.length, value: 0 });
    const said = h('p', { 'aria-live': 'polite' });
    const toggle = h('button', { onclick: () => {
        const isOver = shown === steps.length;

        if (isOver) shown = 0;
        playing = isOver || !playing;
        go();
    } });
    const step = h('button', { class: 'step', 'aria-label': 'Step', onclick: () => {
        playing = false;
        shown += 1;
        go();
    } });
    const isUsual = JSON.stringify(example.rules ?? []) === JSON.stringify(rules);
    const bar = h('div', { class: 'bar' },
        progress,
        // Every line lies unseen under the one shown, for the bar to have room for the longest at any width, and the table never to move
        h('div', { class: 'said' }, lines.map((line) => h('span', { 'aria-hidden': 'true' }, line)), said),
        h('small', {}, isUsual ? '' : 'Played with the usual house rules'),
        toggle,
        step,
        h('button', { class: 'close', 'aria-label': 'Close', onclick: () => close() }),
    );
    const over = h('div', { class: 'replay' }, phone, bar);

    const fit = () => showExample(frame, dealt[shown], look);

    function close() {
        clearTimeout(timer);
        removeEventListener('resize', fit);
        over.remove();
    }

    function go() {
        const isOver = shown === steps.length;
        const [icon, label] = isOver ? ['again', 'Replay'] : playing ? ['pause', 'Pause'] : ['play', 'Play'];

        clearTimeout(timer);
        fit();
        said.textContent = lines[shown];
        progress.value = shown;
        toggle.className = icon;
        toggle.setAttribute('aria-label', label);
        step.disabled = isOver;
        if (playing && !isOver) {
            timer = setTimeout(() => {
                shown += 1;
                go();
            }, steps[shown].after);
        }
    }

    addEventListener('resize', fit);
    document.body.append(over);
    go();
}

/** The table after `step`, from the one before it, as the app's `Example.views` has it: its piles that changed take the place of those with their ids, and those gone go. */
function then(table, step) {
    const changed = new Map(step.view.piles.map((pile) => [keyOf(pile.id), pile]));
    const gone = new Set((step.gone ?? []).map(keyOf));
    const kept = table.piles.filter((pile) => !gone.has(keyOf(pile.id))).map((pile) => changed.get(keyOf(pile.id)) ?? pile);
    const there = new Set(kept.map((pile) => keyOf(pile.id)));

    return { ...step.view, piles: [...kept, ...step.view.piles.filter((pile) => !there.has(keyOf(pile.id)))] };
}
