import { CASH_HIGH, CASH_WIDE, drawCash } from './cashface.js';
import { GREEN_HIGH, GREEN_WIDE, drawGreen } from './greenface.js';
import { lasts, settled } from './money.js';
import { RED_HIGH, RED_WIDE, drawRedHot } from './redhotface.js';
import { isStillWanted, screens } from './screens.js';

// The reels of a slot machine that go as its rules time them, as the app's MoneyFace has them, and how those of each cabinet are drawn
const LOOKS = {
    CASH_MACHINE: { wide: CASH_WIDE, high: CASH_HIGH, fine: [.9, .36], face: drawCash, sheets: ['cashdigits', 'cashframes', 'cashframesred', 'cashmeters', 'cashnumbers'] },
    GREEN_MACHINE: { wide: GREEN_WIDE, high: GREEN_HIGH, fine: [.65, .25], face: drawGreen, sheets: ['greenscreen', 'greencell', 'greenbills'] },
    TRIPLE_RED_HOT: {
        wide: RED_WIDE, high: RED_HIGH, fine: [.625, .25], face: drawRedHot,
        sheets: ['glass', 'logo', 'symbols', 'panel', 'heads', 'turns', 'wild', 'bonus', 'blaze', 'ribbon', 'ring', 'fire', 'colors', 'burst', 'times', 'sign'].map((sheet) => `redhot${sheet}`),
    },
};
const lookOf = ({ cabinet }) => LOOKS[cabinet];

const { put, screen, going } = screens('.moneyReels canvas', {
    read: settled, lookOf, lasts,
    // Where nothing is to move, what is only said is said as it ends
    draw: (pen, reels, millis, canvas, now) => lookOf(reels).face(pen, put, reels, millis < Infinity && !reels.spins.length && isStillWanted(canvas) ? lasts(reels) : millis, now),
    // The fire of free games burns until those are over
    goesOn: ({ free, isAside }) => (free && !free.isOver && !isAside ? 33 : 0),
});

export { screen as reeled, going as reeling };
