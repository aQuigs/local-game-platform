// As the app's Drawing: how many places a sheet has across and down, and what a pencil, a pen or a hand does besides go to one of them
export const SIDE = 1000;
export const [LIFT, UNDO, CLEAR] = [-1, -2, -3];

/** Far more than play any game. */
export const MOST_HANDS = 100;

const HAND = 2 * SIDE * SIDE;
const [LONGEST, LEFT] = [100_000, 5_000];

export const isFull = (drawing) => drawing.length > LONGEST - LEFT;

/** What a hand does among others, as an entry of the drawing that they do together. The other way around, whose hand did an entry, which is less than 0 for whoever draws alone, and what it did. */
export const byHand = (hand, each) => (hand + 1) * HAND + each;
export const handOf = (entry) => Math.floor(entry / HAND + .5) - 1;
export const doneBy = (entry) => entry - (handOf(entry) + 1) * HAND;
