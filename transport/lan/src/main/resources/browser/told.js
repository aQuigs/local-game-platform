const MOST = 30;

/** What has been said once a view is shown after one that said `before`, the last of it first, as the app's Told has it. */
export function hearing(told, before, { notice, hidesMoves }) {
    const [said, was, latest] = [notice, before, told[0]].map((each) => JSON.stringify(each));
    const isBack = was && said === latest;

    return !notice || said === was || isBack || (hidesMoves && notice.seat === undefined) ? told : [notice, ...told.slice(told[0]?.isPassing ? 1 : 0)].slice(0, MOST);
}
