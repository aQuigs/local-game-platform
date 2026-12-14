import { h, row } from './dom.js';

// What a player gets some of, and how, as the app's `Prize` has them
const PRIZES = {
    PLACES: ['Points', '1st place gets 5 points, 2nd gets 3 and 3rd gets 1, but last place gets none. The most points win the night.'],
    WINS: ['Wins', 'Winner takes all: only winning a game counts. The most wins take the night.'],
};

/** The games of a lineup in order, which are played and up next, and what they are played for. */
export function linedUp({ games, played = 0, prize = 'PLACES' }) {
    return [h('p', {}, PRIZES[prize][1]), h('ol', { class: 'lineup' }, games.map((game, index) => h('li', { class: index === played ? 'next' : '' },
        h('span', {}, `${index + 1}`),
        h('span', {}, game),
        h('small', {}, index < played ? 'Played' : index === played && 'Up next'),
    )))];
}

/** How everyone stands in a lineup, with what its last game gave them, and who won once it is over. */
export function lineupScores({ games, played = 0, scores = [], prize = 'PLACES' }) {
    const winners = played < games.length ? [] : scores.filter(({ total }) => total === scores[0].total).map(({ player }) => player);

    return scores.length > 0 && h('div', { class: 'standing' },
        winners.length > 0 && h('h2', {}, winners.length === 1 ? `${winners[0]} wins the night!` : `The night is a tie: ${winners.join(', ')}`),
        h('table', { class: 'standings' },
            row('th', `After game ${played} of ${games.length}`, '', PRIZES[prize][0]),
            scores.map(({ player, total, gained = 0 }) => row('td', player, gained > 0 ? `+${gained}` : '', total)),
        ),
    );
}
