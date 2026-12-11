const KEPT = '&kept=';
const STORES = [localStorage, sessionStorage];

/** Takes this page to where its table is from now on, with all that the browser keeps for this address alone, such as the key to a seat. */
export function moveTo(link) {
    if (new URL(link).host === location.host) return;

    location.replace(link + KEPT + encodeURIComponent(JSON.stringify(STORES.map(entries))));
}

// Not Object.entries, which misses any named as something that every store has: "key"
function entries(store) {
    return Array.from(store, (_, index) => [store.key(index), store.getItem(store.key(index))]);
}

const [link, kept] = location.href.split(KEPT);

if (kept) {
    JSON.parse(decodeURIComponent(kept)).forEach((all, index) => all.forEach(([name, value]) => STORES[index].setItem(name, value)));
    history.replaceState(null, '', link);
}
