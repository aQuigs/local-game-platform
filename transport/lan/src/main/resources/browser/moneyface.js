import { CASH_HIGH, CASH_WIDE, drawCash } from './cashface.js';
import { GREEN_HIGH, GREEN_WIDE, drawGreen } from './greenface.js';
import { lasts, settled } from './money.js';
import { screens } from './screens.js';

// The reels of a slot machine with nothing on them but money, as the app's MoneyFace has them, and how those of each cabinet are drawn
const LOOKS = {
    CASH_MACHINE: { wide: CASH_WIDE, high: CASH_HIGH, fine: [.9, .36], face: drawCash, sheets: ['cashdigits', 'cashframes', 'cashframesred', 'cashmeters', 'cashnumbers'] },
    GREEN_MACHINE: { wide: GREEN_WIDE, high: GREEN_HIGH, fine: [.65, .25], face: drawGreen, sheets: ['greenscreen', 'greencell', 'greenbills'] },
};
const lookOf = ({ cabinet }) => LOOKS[cabinet];

const { put, screen, going } = screens('.moneyReels canvas', { read: settled, lookOf, lasts, draw: (pen, reels, millis) => lookOf(reels).face(pen, put, reels, millis) });

export { screen as reeled, going as reeling };
