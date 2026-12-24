// The step of history the page puts in at a table, and the one it marks below that, which only back comes to: another invite in the address is a step without either
const [AT_TABLE, BELOW_TABLE] = ['at table', 'below table'];

/**
 * Has the browser's back do as `back`, the last of which is the page's Leave, which asks first, while `isAtTable`. Its step is put in only once the page
 * has been touched, and after a Stay is gone forward to, never put in again: Chrome's back skips past a page that puts in a step untouched since it loaded or
 * last went back.
 */
export function holdBack(isAtTable, back) {
    // Until the page is forward again, what back closes draws it with no step put in
    let isBelow = false;

    const hold = () => {
        if (isBelow || !isAtTable() || history.state === AT_TABLE || navigator.userActivation?.hasBeenActive === false) return;

        history.replaceState(BELOW_TABLE, '');
        history.pushState(AT_TABLE, '');
    };

    addEventListener('drawn', hold);
    // For a table the page went back to by itself, before it was touched
    addEventListener('click', hold, true);
    addEventListener('popstate', () => {
        isBelow = false;
        if (history.state !== BELOW_TABLE) return;

        // Once the table is left, its step is only in the way of where the page came from
        if (!isAtTable()) {
            history.back();
            return;
        }

        isBelow = true;
        back();
        isBelow = isAtTable();
        if (isBelow) history.forward();
    });
}
