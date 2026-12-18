const sent = new URLSearchParams(location.hash.slice(1));

/** The pass to a seat and the name of its player, where this page was opened with a player's own invite. */
export const [seat, player] = [sent.get('seat') ?? undefined, sent.get('name')];

/** The invite this page was opened with, where the table is not nearby. */
export const invite = location.hash.match(/gamenight:([\w-]+)/)?.[1];
