import { h, row } from './dom.js';

// What a player gets some of, how, and how much of it wins, as the app's `Prize` has them
const PRIZES = {
    PLACES: { unit: 'Points', text: '1st place gets 5 points, 2nd gets 3 and 3rd gets 1, but last place gets none.', won: (target) => `First to ${target} points wins the night.` },
    WINS: { unit: 'Wins', text: 'Winner takes all: only winning a game counts.', won: (target) => `First to ${target} wins takes the night.` },
};

const prizeOf = ({ prize = 'PLACES' }) => PRIZES[prize];

/** What a night is played for. */
export const goalText = (goal) => h('p', {}, `${prizeOf(goal).text} ${goal.target ? prizeOf(goal).won(goal.target) : 'Play for as long as you like.'}`);

/** How everyone stands in a night that is played for `goal`, with what the last game gave them, and who has won it, as the app's `Goal.winner`. */
export function nightScores({ goal, standings = [] }) {
    const ahead = goal?.target ? standings.filter(({ score = 0 }) => score >= goal.target && score === standings[0].score) : [];

    return goal && standings.length > 0 && h('div', { class: 'night' },
        ahead.length === 1 && h('h2', {}, `${ahead[0].player} wins the night!`),
        h('table', { class: 'standings' },
            row('th', goal.target ? `First to ${goal.target}` : '', 'Last game', prizeOf(goal).unit),
            standings.map(({ player, score = 0, gained = 0 }) => row('td', player, gained > 0 ? `+${gained}` : '', score)),
        ),
    );
}
