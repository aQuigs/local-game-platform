import { h, overAll } from './dom.js';
import { onHold } from './drag.js';
import { showExample, stillTable, traitsOf } from './draw.js';

// How long the last of a game's moves stays before they start over, and how long its table takes to go or come back, as style.css has it
const BETWEEN_ROUNDS = 1_500;
const FADES = 300;

const close = () => document.querySelector('.overview')?.parentNode.remove();

/** Plays a few moves of a game in the still table `phone` again and again, with the host's `look`. */
async function play(phone, { steps = [], tables, still = 0 }, look) {
    const show = (at) => showExample(phone.firstChild, tables[at], look, true);
    // Never over once the table is closed, so nothing more is shown there
    const wait = (millis) => new Promise((go) => { setTimeout(() => phone.isConnected && go(), millis); });

    show(still);
    while (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
        for (let at = still; at < steps.length; at += 1) {
            await wait(steps[at].after);
            show(at + 1);
        }
        await wait(BETWEEN_ROUNDS);

        // Unseen as it starts over, or everything played would be seen to go back
        phone.classList.add('unseen');
        await wait(FADES);
        show(still);
        await wait(FADES);
        phone.classList.remove('unseen');
    }
}

/** Has a game on the ballot pop up what it is where it is held, as the app's `Overview`. */
export function overviews(line) {
    let tell;

    onHold(({ target }) => {
        const name = target.closest?.('[data-game]')?.dataset.game;
        const { ballot, look } = line.state.place ?? {};
        const held = ballot?.find(({ game }) => game === name);
        if (!held) return false;

        const phone = stillTable('A few moves of the game');
        const words = h('p');

        close();
        document.body.append(overAll(name, [phone, words, h('p', { class: 'status' }, traitsOf(held))], close, 'overview'));

        tell = () => {
            const said = phone.isConnected && !words.textContent && line.overview(name);
            if (!said) return;

            words.textContent = said.words;
            if (said.glimpse) play(phone, said.glimpse, look);
        };
        tell();

        return true;
    });

    addEventListener('drawn', () => {
        if (line.state.parted || !line.state.place?.ballot) close();
        else tell?.();
    });
}
