import { h, row } from './dom.js';
import { marked, written } from './stats.js';

// What a player gets some of, how, and how much of it wins, as the app's `Prize` has them
const PRIZES = {
    PLACES: { unit: 'Points', text: '1st place gets 5 points, 2nd gets 3 and 3rd gets 1, but last place gets none.', won: (target) => `First to ${target} points wins the night.` },
    WINS: { unit: 'Wins', text: 'Winner takes all: only winning a game counts.', won: (target) => `First to ${target} wins takes the night.` },
    MONEY: {
        unit: 'Money',
        measure: 'DOLLARS',
        text: "Everyone starts with $100,000. A game costs $20,000 to play, and its winners split the pot. Game shows are free, and you keep what you win. In gambling games, the $20,000 buys your chips, and you cash in what's left.",
        won: (target) => `First to ${target} wins the night.`,
    },
};

const prizeOf = ({ prize = 'PLACES' }) => PRIZES[prize];

/** What a night is played for. */
export const goalText = (goal) => h('p', {}, `${prizeOf(goal).text} ${goal.target ? prizeOf(goal).won(written(goal.target, prizeOf(goal).measure)) : 'Play for as long as you like.'}`);

/** How everyone stands in a night that is played for `goal`, with what the last game gave them, and who has won it, as the app's `Goal.winner`. */
export function nightScores({ goal, standings = [] }) {
    if (!goal || !standings.length) return false;

    const { unit, measure } = prizeOf(goal);
    const ahead = goal.target ? standings.filter(({ score = 0 }) => score >= goal.target && score === standings[0].score) : [];

    return h('div', { class: 'night' },
        ahead.length === 1 && h('h2', {}, `${ahead[0].player} wins the night!`),
        h('table', { class: 'standings' },
            row('th', goal.target ? `First to ${marked(goal.target, measure)}` : '', 'Last game', unit),
            standings.map(({ player, score = 0, gained = 0 }) => row('td', player, gained ? `${gained > 0 ? '+' : ''}${written(gained, measure)}` : '', written(score, measure))),
        ),
    );
}
