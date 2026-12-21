// Answers each line of RacedAlikeTest, a race and a time in it, with how far each horse has come by then, and then whether it is a photo finish, their order, how long it lasts and what so many thousandths of a length are called

import { createInterface } from 'node:readline';
import { MILLIS, isPhoto, lengths, margin, orderOf } from './track.js';

for await (const question of createInterface({ input: process.stdin })) {
    const [race, millis] = JSON.parse(question);
    console.log(JSON.stringify([lengths(race, millis).map(String), [`${isPhoto(race)}`, orderOf(race).join(', '), `${MILLIS}`, margin(millis / 1000)]]));
}
