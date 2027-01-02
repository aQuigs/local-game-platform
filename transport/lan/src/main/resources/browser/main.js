import './drag.js';
import './move.js';
import { holdBack } from './back.js';
import { lookClosely, tipHold } from './closeup.js';
import { me } from './chat.js';
import { listed, sayWhy } from './dom.js';
import { retyped, telling, typedOnForm, unsent } from './draft.js';
import { draw, goalIn } from './draw.js';
import { showCombed } from './filings.js';
import { FRESH, again, fading, marking, seeing } from './fresh.js';
import { handledBy, numbersOf, put } from './handling.js';
import { addings, comparable, gains, heard, later, rolling, ticking, wins } from './heard.js';
import { stayed } from './launch.js';
import { LastMove } from './lastmove.js';
import { Line } from './line.js';
import { wantMusic } from './music.js';
import { keep } from './kept.js';
import { settleFields } from './keyboard.js';
import { Offer, covers, isSame, isWorded, keyOf, piecesOf } from './offer.js';
import { overviews } from './overview.js';
import { bringPictures } from './pictures.js';
import { deckOf, deckOfPrint, keepPictures, pageLooks, usualOrder } from './pieces.js';
import { PRINTS, SHEETS } from './prints.js';
import { arrange, shuffle } from './rack.js';
import { ROLL_CUES, SLOT_CUES, jolt, roll, rolled, shake } from './roll.js';
import { set } from './settings.js';
import { countLines, showDrawings } from './sketch.js';
import { hurry, kept, keptGoing, sound } from './sound.js';
import { swing, turnBoard } from './swung.js';
import { isOpen, isWide, paysToRead, spoken } from './table.js';
import { answers, hearing, isRefused, tellsWhy, triedAt } from './told.js';
import { typedOn } from './tray.js';
import { YOUR_TURN, callTo, nudged } from './turn.js';
import { versions } from './versions.js';
import { wanted } from './wanted.js';

// A move newly offered, or made again, can be clicked once it has been on screen a moment, so that a click already on its
// way lands on nothing, or at once on a table that holds none back
const SETTLE = 400;

// For a move that seats race to make: less than anyone takes to see it and click
const GLIMPSE = 150;

// How long what someone says pops up for, as in the app
const POP_UP = 4_000;

// How long a move shown at once waits on the host before its pieces fade, as in the app's Unsure.kt
const UNSURE_AFTER = 300;

// What a click on a place in a notebook writes there, after what is there now, as the app's Notebook has it
const MARKS = ['', '✗', '✓'];

// What is heard with what the game says. The owner found the cheer too loud here, though not in the app, so here it is only as loud as the chime when a game is over
const SAID = { KNOCK: sound('knock', 1), BUST: sound('bust', 1), JEER: sound('jeer', 4), BLAST: sound('blast', 1), CHEER: sound('cheer', 1, { volume: .5 }), TIME_UP: sound('time_up', 1), BUZZER: sound('buzzer', 1), CLICK: sound('click', 1), TWANG: sound('twang', 1), PULL: sound('pull', 1), DROP: sound('drop', 1), POUR: sound('pour', 1), FLICK: sound('flick', 1), SLIDE: sound('slide', 1), LAND: sound('land', 1), SHOT: sound('shot', 1), NIGHTFALL: sound('nightfall', 1), DAWN: sound('dawn', 1) };

// And with what becomes of the pieces
const CUES = {
    ...SAID,
    ...SLOT_CUES,
    CARD_MOVED: sound('card', 5),
    TILE_MOVED: sound('tile', 4),
    CHECKER_MOVED: sound('checker', 3),
    FLAP_MOVED: sound('flap', 3),
    BAG_USED: sound('bag', 2),
    COIN_MOVED: sound('coin', 1),
    GEM_MOVED: sound('gem', 1),
    PIN_MOVED: sound('pin', 1),
    STONE_MOVED: sound('stone', 1),
    MARBLE_MOVED: sound('marble', 1),
    PEN_USED: sound('pen', 3),
    CHIPS_MOVED: sound('chips', 6),
    HANDFUL_TAKEN: sound('handful', 1),
    PIECE_TAKEN: sound('taken', 3),
    PIECE_TURNED: sound('turned', 3),
    PIECE_DROPPED: sound('dropped', 3),
    MARBLE_STRUCK: sound('clack', 6),
    HEAD_SENT: sound('chomp', 4),
    MARBLES_MET: sound('balls', 6),
    GLASS_CLICKED: sound('glass', 1),
    BORDER_KNOCKED: sound('border', 1),
    MARBLES_PICKED_UP: sound('pickup', 1),
    WALL_HIT: sound('wall_tick', 1),
    WEIGHTS_MET: sound('weights', 1),
    WEIGHT_FELL: sound('gutter', 1),
    DISCS_MET: sound('disc_hit', 1),
    DISC_FELL: sound('alley_drop', 1),
    HOLE_DROP: sound('hole_drop', 1),
    CUE_STRUCK: sound('cue_strike', 1),
    RACK_SCATTERED: sound('pool_break', 1),
    BALLS_CLICKED: sound('pool_click', 4),
    CUSHION_HIT: sound('cushion', 3),
    BALL_POCKETED: sound('pocket', 2),
    RING_STRUCK: sound('ring_strike', 1),
    RINGS_MET: sound('ring_click', 4),
    RIM_KNOCKED: sound('ring_rim', 3),
    RING_POCKETED: sound('ring_pocket', 2),
    HOOK_CAUGHT: sound('hook', 1),
    MONKEY_LANDED: sound('clatter', 1),
    MONKEYS_POURED: sound('spill', 1),
    LOOSE_ONE_TAKEN: sound('loose', 1),
    HELD_ONE_TAKEN: sound('held', 1),
    BAR_JUMPED: sound('sprung', 1),
    TICK: sound('tick', 1),
    CLOCKWORK: sound('clockwork', 1),
    PROP_HIT: sound('claves', 1),
    PRESS: sound('press', 1),
    FLIP: sound('flip', 1),
    RAZZ: sound('razz', 1),
    ICE_STRUCK: sound('tap', 1),
    ICE_LANDED: sound('cube', 1),
    FIGURE_FELL: sound('crash', 1),
    TWEEZERS_GRIPPED: sound('grip', 1),
    TISSUE_TORE: sound('tear', 5),
    MARBLE_LANDED: sound('base', 5),
    BLOCK_STUCK: sound('stuck', 1),
    // No two blocks sound quite alike, and a fall has a hundred of them
    BLOCK_KNOCKED: sound('block', 1, { varies: .08 }),
    LEVER_SNAPPED: sound('snap', 1),
    RIM_HIT: sound('rim', 2),
    CAGE_HIT: sound('cage', 1),
    // Of the same bounce, 5 dB under a ball's knock into a tray, as on the toy
    BALL_BOUNCED: sound('bounce_soft', 1),
    TRAY_KNOCKED: sound('bounce', 1),
    SIGN_SNAPPED: sound('trap_snap', 1),
    BUCKET_KICKED: sound('trap_kick', 1),
    BUCKET_TIPPED: sound('trap_tip', 1),
    STAIR_KNOCKED: sound('trap_step', 4),
    BATHTUB_HIT: sound('trap_tub', 1),
    BOARD_SLAPPED: sound('trap_board', 1),
    DIVER_LANDED: sound('trap_diver', 1),
    TOOTH_CAUGHT: sound('trap_tooth', 3),
    CAGE_LANDED: sound('trap_cage', 1),
    PART_SET: sound('trap_part', 1),
    PART_FELL: sound('trap_fall', 1),
    FILINGS_SHAKEN: sound('filings_shake', 1),
};

// What is kept going for as long as something rolls or slides on a board, by what it is heard as. A slide starts as its flick or push, and a puck as it always has
const KEPT = {
    PUCK_ROLLING: keptGoing('puck_roll', false),
    CHUTE_ROLLING: keptGoing('chute_roll'),
    MARBLE_ROLLING: keptGoing('roll'),
    ROLLING: keptGoing('steel_roll'),
    PAPER_SLIDING: keptGoing('paper_slide', false),
    WEIGHT_SLIDING: keptGoing('weight_slide', false),
    DISC_SLIDING: keptGoing('disc_slide', false),
    RING_SLIDING: keptGoing('ring_slide', false),
    BLOCK_SLIDING: keptGoing('block_slide'),
    CRANK_TURNING: keptGoing('trap_crank'),
    GUTTER_ROLLING: keptGoing('trap_gutter'),
    FILINGS_DRAGGED: keptGoing('filings_drag'),
};

const OVER = sound('game_over', undefined, { isCall: true });

// What each lens is heard with while it is lit, as the app's `LensTone`
const TONES = { GREEN: kept('lens_green'), RED: kept('lens_red'), YELLOW: kept('lens_yellow'), BLUE: kept('lens_blue') };

// Every sound of a table, by what the app calls it
const HEARD = { ...ROLL_CUES, ...CUES, ...KEPT, ...TONES };

// Whether seats race to make a move
const isRace = () => offered.raced?.size > 0;

const pileOf = (key) => line.state.showing?.view.piles.find(({ id }) => keyOf(id) === key);

// What there is to read on the back of a card, if anything, as the app's `noteOn`
const noteOn = ({ dataset }) => line.state.place?.guide?.notes?.[dataset.print];

// Whether a move of one's own shows that the host has not answered yet
const isAhead = () => Boolean(line.state.showing?.unsure);

lookClosely(isRace, isAhead, pileOf, noteOn);

const line = new Line(changed, drawn, (match, missed) => lastMove.fillIn(match, missed));

overviews(line);
const lastMove = new LastMove(changed);

/** What the host has the table show, or else the last move as it is played again, which is only for this page to see. */
const onTable = () => lastMove.over(line.state.showing, line.shown);

let picked = null;
// Whether that has been played. Where there are always more of it, as of a color of peg, it would otherwise stay picked
let spent = false;
// What is picked of the hand that is handled here, by number
let raised = [];
let chosen = null;
// What is read over the table, if anything: the guide, or what has been told
let reading = null;
let noting = false;
// Whether its player is asked if they mean to leave
let isLeaving = false;
// Whether the result has been put aside, once it has been or been brought back
let isAside;
// The pile whose cards are laid out over the middle to be read, and whether what lies there was clicked when it was
let opened = null;
let wasAsked = false;
// What its player sees of the board in place of the part of it to look at closely, as map.js has it: all of it, or where a hand moved a map, until that part is another
let looked;
// What everyone says at the table, and what this seat and the `only` ones it now confides in, if any, do: the number of the last of its remarks that has been read, and
// that of the `newest` there was, once what was said before has been told
const everyone = { only: [], read: 0, say: (text) => act.say(text) };
const confiding = { only: [], read: 0, say: (text) => line.confide(text) };
// The one of them that is open
let chatting = null;
// Those watching who have been told of, once the table has said who watches
let watched;
// What pops up, and the timer for as long as it does
let popped = null;
let popping = null;
// The match that what was first shown of it in play has said whether to pop up the goal of, and that pop-up while it waits for the chat to close
let goalMatch = null;
let goalDue = null;
// Who has nudged this seat, to pop up once nothing is in its way
let nudgeDue = null;
// Whether that match is the first of its game that this browser plays
let isFirstGame = false;
// Whether this seat looks at what it keeps from whoever else may see the screen
let peeking = false;
// Which games are looked through in a vote: those of a medium, for so many players, of these lengths and difficulties, with those words in their names. The number is null for any, and undefined for as many as are seated.
const UNFILTERED = { difficulty: [], length: [], isFiltering: false, words: '' };
let browsing = { medium: 'CARD', ...UNFILTERED };
let offered = {};
let made = null;
// The pieces that was made with, until it is seen: not what is picked by then, which may be the next already
let played = [];
// From when each move offered can be clicked, by how it is written
let live = new Map();
// What the host showed last
let last = null;
// Since when what is shown has been ahead of the host
let aheadSince;
// What the game has said, the last of it first, and what it said last
let told = [];
let said;
// What has come to this seat's hand since its last move, and what waits to mark it no longer
let fresh = {};
let toFade = null;
// How the table's timer ticks, written, and what has it heard for as long as it does
let ticked;
let ticker;
// A try made here, by the key of the pile it was made at and what it was made on, until the host answers it
let tried = null;

const act = {
    show: () => show(),

    set(change) {
        set(change);
        // To hear how loud that is
        if ('soundVolume' in change) CUES.CARD_MOVED();
        show();
    },

    join(name) {
        localStorage.setItem('name', name);
        sessionStorage.setItem('joined', name);
        line.join(name);
    },

    rejoin: () => act.join(sessionStorage.getItem('joined')),

    leave() {
        if (!isAtTable()) {
            act.leaveNow();
            return;
        }

        isLeaving = true;
        show();
    },

    stay() {
        isLeaving = false;
        show();
    },

    leaveNow() {
        sessionStorage.removeItem('joined');
        line.leave();
    },

    /** From when `move` may be made: never while one shows ahead of the host. */
    liveFrom(move) {
        const { showing } = line.state;
        const from = showing.moves.find((offer) => covers(offer, move));

        return showing.unsure ? Infinity : live.get(JSON.stringify(from)) ?? Infinity;
    },

    isLive: (move) => act.liveFrom(move) <= performance.now(),

    /** Sends `move` where it is live, and says so with true, never false, which would cancel the click it is the onclick of. */
    play(move) {
        const { showing } = line.state;
        // Kept back here and not from the offer, where the moves left would mean other things: a pile with two places to go, one
        if (!act.isLive(move)) return;

        made = move;
        played = piecesOf(move);
        if (peeking) act.peek();
        // A score was chosen for the dice as they lay
        if (['roll', 'write'].includes(move.type)) chosen = null;
        spent = !offer()?.staysPicked && (move.type === 'play' && move.turn === undefined || (move.type === 'pointat' && move.word) || (move.type === 'take' && picked?.from === keyOf(move.from)));
        fresh = { ...fresh, hasMoved: true };
        const at = triedAt(move);
        tried = at ? { at: keyOf(at), on: showing } : null;
        // Ahead of a move that may end the writing
        sendWritten();
        line.play(move);
        return true;
    },

    // What this phone alone hears of a move made here, before the host's view of it comes back
    hear: (cue, percent) => CUES[cue](percent),

    // And of a lens while it is lit, until what it gives stops it
    tone(lens) {
        const tone = Object.values(TONES)[lens];
        tone(1, 1);
        return () => tone(0);
    },

    // And of what goes on and on, as wood that slides on wood, as loud and as quick as its board has it now
    keep: (cue, volume, pace) => KEPT[cue](volume, pace),

    // Only where it is offered, which a host that knows no such move never does
    use(feature) {
        if (offer()?.uses.has(feature)) line.use(feature);
    },

    nudge: () => line.nudge(),

    draw: (sketch, more) => line.draw(sketch, more),

    drawings: () => line.drawings,

    vote: (game, isFor) => line.vote(game, isFor),

    pick: (game, pick) => line.pick(game, pick),

    list(change) {
        browsing = { ...browsing, ...change };
        show();
    },

    touch(pile, position) {
        putDown();
        const now = offer();
        const made = now.swap(pile, position) ?? now.turning(pile, position) ?? now.playing(pile, position);

        // One that is dragged is only picked: where it is dropped says whether it goes
        if (made && !(made.type === 'play' && document.querySelector('.dragged'))) act.play(made);
        else picked = now.touch(pile, position);
        show();
    },

    lift(pile) {
        putDown();
        picked = offer().lift(pile);
        show();
    },

    choose(move) {
        chosen = move;
        show();
    },

    key(key) {
        const now = offer();

        if (now?.fill) writeOn(now.fill, (draft) => typedOnForm(formOn(now.fill.pile), draft, key, now.fill.most));
        else if (now?.keys.has(key)) act.play(now.keys.get(key));
        else if (key === 'Enter' && now?.written) act.play(now.written);
        else if (key !== 'Enter' && now?.typed) {
            const tray = line.state.showing.view.piles.find(({ kind }) => kind === 'LETTER_DIE');

            act.choose(tray ? typedOn(tray, now.typed, key) : now.type(key));
        }
    },

    /** Has all that the device's own keyboard typed in a field be what is typed, or all that fits, on the `line` of a form that the field is for. */
    retype(text, line) {
        const now = offer();

        if (now?.fill) writeOn(now.fill, (draft) => retyped(draft, line, text, now.fill.most));
        else if (now?.typed) act.choose(now.retype(text));
    },

    line(at) {
        keepDraft({ ...drafted(offer().fill.pile), at });
    },

    /** Writes down what has been typed, or if it is not enough, has it all typed anew. */
    write() {
        const { written } = offer();

        if (written) act.play(written);
        act.choose(null);
    },

    sort() {
        localStorage.setItem(`order:${line.state.place.game}`, order() === 'suit' ? 'rank' : 'suit');
        show();
    },

    shuffle() {
        shuffle();
        show();
    },

    handle: (change) => line.handle(change),

    /** Plays the last move again, or ends that. */
    replay() {
        if (onTable().isReplay) lastMove.stop();
        else lastMove.play();
    },

    peek() {
        peeking = !peeking;
        show();
    },

    read(what) {
        // Where reading the guide is part of the game, as in Mao, it is a move as it closes, which comes with the table back in view
        if (reading === 'guide') act.use('GUIDE');
        reading = reading ? null : what;
        show();
    },

    open(pile) {
        opened = opened === pile ? null : pile;
        show();
    },

    note() {
        noting = !noting;
        show();
    },

    setAside(to) {
        isAside = to;
        show();
    },

    turnBoard(way) {
        turnBoard(way);
        show();
    },

    see(look) {
        looked = look;
        show();
    },

    mark(label, seat) {
        const { of, marks } = notes();
        const at = `${label}:${seat}`;

        localStorage.setItem('notes', JSON.stringify({ of, marks: { ...marks, [at]: MARKS[(MARKS.indexOf(marks[at] ?? '') + 1) % MARKS.length] } }));
        show();
    },

    /** Opens the chat at `to`, or with none closes it. */
    talk(to) {
        chatting = to;
        popped = null;
        show();
    },

    // At what is said in private, where that is open, as in the app
    chat: () => act.talk(chatting ? null : confiding.only.length ? confiding : everyone),

    putAway() {
        if (!popped) return;
        popped = null;
        show();
    },

    // Where saying anything is part of the game, as in Mao, a remark closes the chat, so that what comes of it shows
    say(text) {
        line.say(text);
        if (offer()?.uses.has('CHAT')) {
            chatting = null;
            show();
        }
    },
};

// How many lines the pencils have drawn
let lines = 0;

function drawn(drawings) {
    const now = countLines(drawings);

    if (now > lines) CUES.PEN_USED();
    lines = now;
    showDrawings(drawings);
    showCombed(drawings);
}

function putDown() {
    if (spent) picked = null;
    spent = false;
}

function changed() {
    const { showing: now, returning } = line.state;
    const showing = onTable();
    // While the game holds, as with no line, nothing is offered, and what is offered after is offered afresh
    const { match, offeredSince, moves, promptedSince = [], view } = showing && !returning && !showing.hold ? showing : { moves: [] };

    if (match !== offered.match || offeredSince !== offered.offeredSince) {
        const before = match === offered.match ? live : new Map();
        const now = performance.now();
        const [settle, glimpse] = view?.hasChoices === false ? [0, 0] : [SETTLE, GLIMPSE];
        const written = moves.map((move) => JSON.stringify(move));
        // The buttons beside a word that has gone may now be where it was, with a click meant for it on its way
        const areMoved = [...before.keys()].some((move) => JSON.parse(move).type === 'say' && !written.includes(move));

        // Since when each has been prompted
        const raced = new Map(written.map((text, index) => [text, promptedSince[index]]).filter(([, since]) => since != null));
        const isPrompted = (text) => (offered.raced?.get(text) ?? raced.get(text)) !== raced.get(text);
        // A piece that lay under another may now be where that was, with a click meant for that on its way, and a word may now answer something else
        const isNew = (move, text) => raced.has(text) && (isWorded(move) ? isPrompted(text) : !offered.raced?.has(text));

        // A card to turn onto a pile that seats race to take is never held back, as in the app
        const isTurnedInRace = ({ type, to }) => type === 'flip' && moves.some((other, index) => other.type === 'take' && keyOf(other.from) === keyOf(to) && raced.has(written[index]));

        // What there is to arrange changes with every play, and is the same to its player
        const arranged = [...before].find(([text]) => JSON.parse(text).type === 'arrange')?.[1];

        live = new Map(moves.map((move, index) => {
            const text = written[index];
            if (move.type === 'arrange') return [text, arranged ?? now + settle];
            if (isTurnedInRace(move)) return [text, now];

            // What was written is no longer typed, for a second click to write it again
            const held = (made && made.type !== 'write' && covers(move, made)) || (move.type === 'say' && (areMoved || (made?.type === 'play' && before.has(text) && !raced.has(text))));
            const since = isNew(move, text) ? undefined : before.get(text);

            return [text, held ? now + settle : (since ?? now + (raced.has(text) ? glimpse : settle))];
        }));
        offered = { match, offeredSince, raced };
        made = null;
        putDown();
    }

    // As a last move starts to be played again, nothing is seen or heard to go back to where it was
    const isCut = showing?.match === last?.match && showing?.replays !== last?.replays;
    const dice = isCut ? [] : rolled(last, showing);
    // A notebook is of one game
    if (!showing || showing.places || showing.match !== last?.match) noting = false;
    if (!showing?.places) isAside = undefined;
    // Something that lies under it is to be clicked, or it would open again by itself with the next cards that lie there
    const isAsked = moves.some(({ type, pile, word }) => type === 'pointat' && !word && view.piles.some(({ id, place }) => keyOf(id) === keyOf(pile) && place?.type === 'cell'));
    if (isAsked !== wasAsked || !isOpen(view?.piles ?? [], opened)) opened = null;
    wasAsked = isAsked;
    if (showing?.match !== last?.match || JSON.stringify(showing?.view.closely) !== JSON.stringify(last?.view.closely)) looked = undefined;
    let [won, added] = [[], []];
    if (showing && last?.match === showing.match && !isCut) {
        won = [
            ...wins(last.view, showing.view, line.state.place.seat),
            ...gains(last.view, showing.view).map(({ seat, more }) => ({ seat, bets: [], words: `${more > 0 ? '+' : '−'}${Math.abs(more)}¢` })),
        ];
        added = addings(...comparable(last.view, showing.view));
        for (const cue of heard(last.view, showing.view, line.state.place.seat)) CUES[cue]();
        // Not once the game is gone from the page
        for (const [cue, after, percent] of later(last.view, showing.view, last.moves, line.state.place.seat)) setTimeout(() => last?.match === showing.match && last.replays === showing.replays && CUES[cue](percent), after);
        if (showing.places && !last.places) OVER();
        if (JSON.stringify(last.view.notice) !== JSON.stringify(showing.view.notice)) SAID[showing.view.notice?.sound]?.();
    }
    const before = last?.match === showing?.match ? last : null;
    // The line changes as it is waited on, or as someone speaks, with the same view
    if (showing !== last && before && showing && !isCut) {
        for (const [cue, [volume, pace]] of Object.entries(rolling(before.view, showing.view, line.state.place.seat, before.moves))) KEPT[cue](volume, pace);
    }
    if (!before) {
        said = undefined;
        told = [];
        if (!['guide', 'settings'].includes(reading)) reading = null;
        // What stays up of a game goes with it, as the app's goes with its table
        if (popped?.stays) popped = null;
        chosen = null;
    }
    callTo(line.state.place?.seat, now, returning);
    const by = line.nudges?.[line.state.place?.seat];
    if (nudged(by)) nudgeDue = { text: `${line.state.place.players[by]} nudged you`, open: act.putAway };
    if (by == null) nudgeDue = null;
    if (now) {
        told = hearing(told, said, now.view);
        said = now.view.notice;
    }
    // Nobody has asked to see what is dealt next, or what another pile hides
    if (!showing || last?.match !== showing.match || secrets(last.view) !== secrets(showing.view)) peeking = false;
    if (showing && last?.match !== showing.match) fresh = {};
    // While it holds, or once it is over, no game offers anything
    if (showing && !showing.hold && !showing.places && goalMatch !== showing.match) {
        goalMatch = showing.match;
        goalDue = firstGame(showing.moves);
        isFirstGame = goalDue !== null;
    }
    if (showing?.unsure && !last?.unsure) aheadSince = performance.now();
    const wasReplay = last?.isReplay;
    last = showing;
    // What shows ahead of the host is no news, and what was picked for it is spent
    if (now?.unsure) putDown();
    else if (now) {
        const were = JSON.stringify(fresh.pieces);
        fresh = seeing(fresh, now.view, line.state.place.seat);
        if (showing.isReplay) fresh = again(fresh, showing.view, line.state.place.seat);
        if (JSON.stringify(fresh.pieces) !== were || showing.isReplay !== wasReplay) fade();
    }
    show({ won, added, rolled: dice, isCut });
    // Once its light is drawn, which starts again with it
    tick(view);
    answered(now);
    if (!made) played = [];
    roll(document.getElementById('page'), dice);
    if (before && showing && !isCut) jolt(document.getElementById('page'), before.view, showing.view);
}

/** `view` without why a try was refused where seats race, who have no time to read it, but in the first game of it played here. As the app's `hushed`. */
const hushed = (view) => (!isFirstGame && isRace() && tellsWhy(view) ? { ...view, notice: undefined } : view);

/** Says why the host refused the try made here, if `showing` is its answer and says so, for a while at the pile it was made at, as the app's `RefusalTip`. Its answer is the first version after the one it was made on. */
function answered(showing) {
    const isSameGame = showing?.match === tried?.on.match;
    if (!tried || (isSameGame && !answers(showing, tried.on))) return;

    const why = isSameGame && isRefused(showing.view, tried.on.view) && tellsWhy(showing.view) && hushed(showing.view).notice;
    const key = CSS.escape(tried.at);
    const at = why && document.querySelector(`#page :is([data-at="${key}"], [data-pile="${key}"]):not(.preview *)`);

    tried = null;
    if (!at) return;
    sayWhy(at.getBoundingClientRect(), spoken(line.state.place.players, why));
}

/** Has the table's timer heard as it ticks from now on, if it does, as the app's `TableCues` does. */
function tick(view) {
    const now = view ? ticking(view) : null;
    if (now?.join() === ticked) return;

    ticked = now?.join();
    clearInterval(ticker);
    if (!now) return;

    const [cue, every] = now;
    for (const light of document.getAnimations()) if (light.animationName === 'tick') light.currentTime = 0;
    CUES[cue]();
    ticker = setInterval(CUES[cue], every);
}

/** Marks what has come to the hand no longer, once it has been seen for a while. What a last move brings may be long in coming as it is played again. */
function fade() {
    clearTimeout(toFade);
    if (!fresh.pieces?.length || document.hidden || last?.isReplay) return;

    toFade = setTimeout(() => {
        fresh = fading(fresh);
        show();
    }, FRESH);
}

// All that comes into sight at once as a tower gets up from its board, or lies down on it again
const TOWERS = ['DARKTOWER', 'TOWERPAD', 'TOWERBASE', 'TOWERDRUM', 'TOWEROUT', 'TOWERRISE', 'TOWERTOP'];

const secrets = (view) => view.piles.filter(({ secret }) => secret).map(({ id }) => keyOf(id)).join();

/** As the app's `peeked`. */
const peekedFacts = ({ facts = [] }) => facts.filter(({ isSecret, seats }) => isSecret || !facts.some((fact) => fact.isSecret && fact.seats?.some((seat) => seats?.includes(seat))));

/** What the table shows, as this seat sees it while it peeks, or else without the moves that would tell of what it would see. If it has secrets, `isHidden` says whether they are. */
function seen() {
    const showing = onTable();
    if (!showing) return showing;

    const { moves } = showing;
    const view = marking(hushed(showing.view), fresh, line.state.place.seat);
    const isSecret = ({ type, from, pile }) => (type === 'play' || type === 'pointat') && view.piles.some(({ id, secret }) => secret && keyOf(id) === keyOf(from ?? pile));

    const isHidden = secrets(view) ? !peeking : undefined;

    return peeking
        ? { ...showing, isHidden, view: { ...view, facts: peekedFacts(view), piles: view.piles.map((pile) => ({ ...pile, pieces: pile.secret ?? pile.pieces })) } }
        : { ...showing, isHidden, view: { ...view, facts: view.facts?.filter((fact) => !isHidden || !fact.isSecret) }, moves: moves.filter((move) => !isSecret(move)) };
}

function offer() {
    const showing = seen();
    const { returning, place } = line.state;

    return showing && new Offer(showing.view, returning ? [] : showing.moves, picked, showing.isReplay ? null : chosen, !returning && showing.toAct.includes(place.seat));
}

const isAtTable = () => Boolean(line.state.place && !line.state.parted);

const isTyped = () => line.state.showing?.view.hasKeyboard || offer()?.typed;

/** Counts what is unread of a `talk`, once the host has told what was said in it, and pops up the last of it as it comes, to be opened at by a click. */
function follow(talk, mine) {
    const { only, remarks } = talk;
    const last = remarks?.at(-1)?.number ?? 0;

    // Another table begins again at 1
    if (remarks) talk.read = chatting === talk ? last : Math.min(talk.read, last);

    const unread = (remarks ?? []).filter(({ number, by }) => number > talk.read && by !== mine);
    const { by, text } = unread.find(({ number }) => number === last) ?? {};

    if (by && !chatting && talk.newest !== undefined && talk.newest !== last) {
        popUp({ by: only.length ? `${by}, to ${listed(['you', ...only.filter((name) => name !== by)])} only` : by, text, talk, open: () => act.talk(talk) });
    }
    talk.newest = remarks && last;
    talk.unread = unread.length;
}

function chat() {
    const { remarks, confidences, state: { place, showing } } = line;
    const mine = place && me(place);
    const named = (seat) => place?.players[seat];

    everyone.remarks = remarks;
    confiding.remarks = confidences?.map((said) => ({ ...said, by: named(said.by) }));
    confiding.only = (showing?.view.confides ?? []).map(named);
    const talks = confiding.only.length ? [confiding, everyone] : [everyone];

    // The chat closes with what is said in private where it is open at that, rather than go on to what everyone hears, as the app's `ChatState.confide`
    if (!talks.includes(chatting)) chatting = null;
    if (popped?.talk && !talks.includes(popped.talk)) popped = null;
    talks.forEach((talk) => follow(talk, mine));

    const comers = watched ? (place?.watchers ?? []).filter((name) => !watched.includes(name) && name !== mine) : [];

    if (comers.length) popUp({ text: `${listed(comers)} ${comers.length > 1 ? 'are' : 'is'} watching` });
    // Not under the chat, where it would go unseen
    if (goalDue && !chatting) {
        localStorage.setItem(goalDue.key, 'shown');
        popUp(goalDue);
        goalDue = null;
    }
    if (nudgeDue && !chatting && !popped?.stays) {
        popUp(nudgeDue);
        nudgeDue = null;
    }
    watched = place && [...new Set([...watched ?? [], ...place.watchers ?? []])];

    return { everyone, confiding: talks.find((talk) => talk === confiding), unread: talks.reduce((sum, { unread }) => sum + unread, 0), watchers: place?.match ? place.watchers ?? [] : [], arrival: !chatting && popped };
}

/** Pops up `what` for a moment, or until it is put away if it `stays`. Nothing takes the place of that, and what is said meanwhile is left to the chat's count of what is unread, where the app's waits its turn. */
function popUp(what) {
    if (popped?.stays) return;
    popped = what;
    clearTimeout(popping);
    if (!what.stays) popping = setTimeout(act.putAway, POP_UP);
}

/** What the game is all for, to pop up with a way to read how to play the first time this browser has it to tell, unless reading that is among these `moves`, as in Mao. */
function firstGame(moves) {
    const { game, seat, guide } = line.state.place;
    const goal = goalIn(guide);
    const key = `goal:${game}`;
    if (seat === undefined || !goal || paysToRead(moves) || localStorage.getItem(key)) return null;

    const open = () => {
        popped = null;
        reading = null;
        act.read('guide');
    };

    return { key, by: `First time playing ${game}?`, text: goal, lines: 3, action: 'How to play', open, stays: true };
}

const order = () => localStorage.getItem(`order:${line.state.place?.game}`) ?? usualOrder(line.state.showing?.view);

const formOn = (pile) => pileOf(keyOf(pile)).pieces[0];

/** What this page has written on the form on a pile, kept in case it is loaded again before the host has heard of it all. */
function drafted(pile) {
    const { place, showing } = line.state;
    const of = `${place.key}:${showing.match}:${keyOf(pile)}`;
    const kept = JSON.parse(sessionStorage.getItem('draft'));

    return kept?.of === of ? kept : { of, at: 0, written: {} };
}

/** Whether something else is open over the table, which is not to be typed at then. */
const isCovered = () => Boolean(reading || isLeaving || chatting);

/** Writes on the form that `fill` is of, as `change` has its draft, unless the time is up. */
function writeOn(fill, change) {
    const left = (line.state.showing.timer?.end ?? Infinity) - performance.now();

    if (left > 0 && act.isLive(fill)) keepDraft(change(drafted(fill.pile)), left);
    else show();
}

/** Keeps a `draft` written with so much time `left`, if any runs. */
function keepDraft(draft, left) {
    sessionStorage.setItem('draft', JSON.stringify(draft));
    tell(left);
    show();
}

/** Sends what the host has yet to show of what is written here, if there is any. */
function sendWritten() {
    const fill = offer()?.fill;
    const lines = fill ? unsent(formOn(fill.pile), drafted(fill.pile)) : [];
    for (const [at, text] of lines) line.play({ ...fill, line: at, text });

    return lines.length > 0;
}

const tell = telling(sendWritten);

/** What this seat has marked in its notebook in this game. */
function notes() {
    const { place, showing } = line.state;
    const of = `${place?.key}:${showing?.match}`;
    const kept = JSON.parse(localStorage.getItem('notes'));

    return kept?.of === of ? kept : { of, marks: {} };
}

/** Draws the page as it now is, and what is `news`: who has just `won`, what is `added` to dice and which are `rolled`, if any. */
function show(news = { won: [] }) {
    const { place } = line.state;
    const showing = seen();
    const now = offer();

    // The next vote starts from as many as are seated then
    if (!place?.ballot) browsing = { medium: browsing.medium, ...UNFILTERED };
    isLeaving &&= isAtTable();
    // One that was turned lies as it did if the host refuses it
    if (!showing?.unsure || picked?.turn === undefined) picked = now?.pick ?? null;
    // What is held over a board is kept as it waits for its turn, and until the host says that it lies there
    if (!showing?.isReplay) chosen = now?.score ?? now?.bid ?? now?.typed ?? (chosen?.type === 'lay' && (now?.held || showing?.unsure) ? chosen : null);
    Object.assign(document.documentElement.dataset, pageLooks(place?.look, showing?.view, place?.seat));
    const piles = showing?.view.piles ?? [];
    const form = piles.find(({ kind }) => kind === 'FORM');
    // Fetched before the first card of a deck is in play, or pig is thrown
    const decks = piles.flatMap((pile) => [deckOf(pile), ...pile.pieces.map(deckOfPrint)]).filter((deck) => deck in PRINTS);
    const towers = piles.some(({ pieces }) => pieces[0]?.type === 'tower') ? TOWERS : [];
    const pigs = piles.some(({ kind }) => kind === 'PIG') ? ['PIGS'] : [];
    const ahead = [...decks, ...towers, ...pigs].map((deck) => SHEETS[deck]?.[0] ?? `${deck.toLowerCase()}.webp`);
    const title = showing?.toAct.includes(place.seat) ? 'Your turn · Game Night' : 'Game Night';
    // Safari takes milliseconds even over the same one
    if (document.title !== title) document.title = title;
    draw(document.getElementById('page'), { ...line.state, showing, nudges: line.nudges, chat: chat(), example: () => line.example() }, now, { reading, isLeaving, chatting, order: order(), browsing, isAside, looked, notes: noting && notes().marks, told, played, ...news, opened, draft: form && drafted(form.id) }, act);
    settleFields(isCovered());
    swing(document.getElementById('page'));
    keep(piles.filter(({ place: at }) => at?.type === 'cell'), now?.spots ?? [], act);
    if (!isRace() && !popped && !reading) tipHold(pileOf);
    // Faint once the host is slow to confirm them, from where the fade had got to before the page was drawn again
    for (const { pile, position } of showing?.unsure ?? []) {
        const piece = document.querySelector(`#page [data-pile="${CSS.escape(keyOf(pile))}"][data-position="${position}"]:not(.preview *)`);

        piece?.classList.add('unsure');
        piece?.style.setProperty('animation-delay', `${aheadSince + UNSURE_AFTER - performance.now()}ms`);
    }
    bringPictures(ahead);
    hurry([...wanted(piles).map((cue) => HEARD[cue]), YOUR_TURN, OVER]);
    tell();
    wantMusic(isAtTable());
    dispatchEvent(new Event('drawn'));
    liftPicked();
}

/** What is picked of the hand that is handled here is up for everyone to see for as long as it is picked, as the app's `LiftPicked` has it. */
function liftPicked() {
    const { place, showing } = line.state;
    const lies = showing?.handled?.[place.seat];
    const now = lies && picked && picked.from === keyOf(handledBy(showing.view, place.seat).id) ? picked.positions.map((at) => numbersOf(lies)[at]) : [];
    if (isSame(now, raised)) return;

    const were = raised;
    raised = now;
    line.handle((lying) => put(lying, { up: [...(lying.up ?? []).filter((card) => !were.includes(card)), ...now] }));
}

keepPictures();

// Another invite to the same home is to another table
addEventListener('hashchange', () => location.href !== stayed && location.reload());

/** What closes that which is open over the table, the topmost first, as the app's back has it, if anything is. */
function closing() {
    const shown = document.querySelector('.closeup.stays') ?? document.querySelector('.replay .close, .overview .main');

    return [
        isLeaving && act.stay,
        shown && (() => shown.click()),
        chatting && (() => act.talk(null)),
        reading && (() => act.read()),
        noting && act.note,
        opened && (() => act.open(opened)),
        onTable()?.isReplay && act.replay,
        isAside && (() => act.setAside(false)),
    ].find(Boolean);
}

holdBack(isAtTable, () => (closing() ?? act.leave)());

// Some of it is laid out by that
isWide.addEventListener('change', () => show());
// The words to say are laid out again, in pages or not, for the room there now is
addEventListener('resize', () => show());

// A page loaded again goes back to the table it was at
if (sessionStorage.getItem('joined')) act.rejoin();
else show();
note(`started, protocol ${versions.protocol}, wire ${versions.wire}`);

// A button that is clicked does not take the focus, which it would keep as something else
addEventListener('mousedown', (event) => {
    if (event.target.closest('button')) event.preventDefault();
});

addEventListener('keydown', (event) => {
    const { key, ctrlKey, metaKey, altKey, target } = event;
    const presses = ['Enter', ' '].includes(key) && target.closest('button, a');
    if (key === 'Escape') closing()?.();
    if (key === 'Escape' || isCovered() || ctrlKey || metaKey || altKey || presses || target.matches('input, textarea')) return;

    const name = key.length === 1 ? key.toUpperCase() : key;
    if (!isTyped() || !(offer()?.fill ? /^(.|Enter|Backspace|ArrowUp|ArrowDown)$/ : /^(.|Enter|Backspace)$/).test(name)) return;

    event.preventDefault();
    act.key(name);
});

// A piece that cannot be played now shakes at a click that does nothing else, with a knock heard here alone, but for one that only a peek shows, though nothing is
// sent: but on a board. As the app's `refusing`, with its swings, how far and for how long
addEventListener('click', ({ target }) => {
    const piece = target.closest('#page .card.dim[data-pile]:not(.cell *, .handled *)');
    const { pile, position } = piece?.dataset ?? {};
    const now = piece && offer();
    if (!now?.sources.has(pile) || now.canPlay(pile, Number(position)) || now.canTouch(pile, Number(position))) return;

    shake(piece, 6, '4px', 300);
    if (!line.state.showing.view.piles.some(({ id, secret }) => secret && keyOf(id) === pile)) SAID.KNOCK();
});

// A map moves with the hand by itself, and is drawn anew only for the way back to where play is
addEventListener('looked', ({ detail: look }) => {
    if (look) looked = look;
    else show();
});

addEventListener('arrange', ({ detail: { order, raised } }) => {
    if (line.state.showing?.handled?.[line.state.place.seat]) {
        line.handle((now) => put(now, { order, up: [...now.up ?? [], ...raised] }));
        return;
    }
    arrange(order);
    show();
});

document.addEventListener('visibilitychange', () => {
    if (document.hidden && peeking) act.peek();
    // A window out of sight is kept waiting far longer than it asks to be
    if (document.hidden) sendWritten();
    fade();
});
