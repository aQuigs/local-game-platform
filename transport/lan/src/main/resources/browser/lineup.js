import { h, row } from './dom.js';

/** The games of a lineup in order, and which are played and up next. */
export function linedUp({ games, played = 0 }) {
    return h('ol', { class: 'lineup' }, games.map((game, index) => h('li', { class: index === played ? 'next' : '' },
        h('span', {}, `${index + 1}`),
        h('span', {}, game),
        h('small', {}, index < played ? 'Played' : index === played && 'Up next'),
    )));
}

/** How everyone stands in a lineup, with what its last game gave them, and who won once it is over. */
export function lineupScores({ games, played = 0, scores = [] }) {
    const winners = played < games.length ? [] : scores.filter(({ total }) => total === scores[0].total).map(({ player }) => player);

    return scores.length > 0 && h('div', { class: 'standing' },
        winners.length > 0 && h('h2', {}, winners.length === 1 ? `${winners[0]} wins the night!` : `The night is a tie: ${winners.join(', ')}`),
        h('table', { class: 'standings' },
            row('th', `After game ${played} of ${games.length}`, '', 'Points'),
            scores.map(({ player, total, gained = 0 }) => row('td', player, gained > 0 ? `+${gained}` : '', total)),
        ),
    );
}
