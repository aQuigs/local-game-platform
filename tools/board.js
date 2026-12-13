/**
 * What the pages here that draw a board and its pieces as clay share: a canvas, and ways to draw on it. A picture of a board has CELL pixels
 * to each of its cells.
 */
const CELL = 12;
const FONT = 'Grandstander';

const canvas = document.body.appendChild(document.createElement('canvas'));
const g = canvas.getContext('2d');

/** Makes room for so many cells, and has all that is drawn measured in them. */
function sized(columns, rows) {
    canvas.width = columns * CELL;
    canvas.height = rows * CELL;
    g.scale(CELL, CELL);
}

function shaded(draw) {
    g.save();
    g.shadowColor = '#173a0899';
    g.shadowBlur = .7 * CELL;
    g.shadowOffsetX = .35 * CELL;
    g.shadowOffsetY = .7 * CELL;
    draw();
    g.restore();
}

function stroke(on, points, color, width) {
    on.beginPath();
    points.forEach(([x, y]) => on.lineTo(x, y));
    Object.assign(on, { strokeStyle: color, lineWidth: width, lineCap: 'round', lineJoin: 'round' });
    on.stroke();
}

const STEPS = 16;

/** A smooth line through `points`, with STEPS points from each to the next. */
const curve = (points) => [...points.slice(0, -1).flatMap((from, index) => {
    const [before, to, after] = [points[index - 1] ?? from, points[index + 1], points[index + 2] ?? points[index + 1]];

    return Array.from({ length: STEPS }, (_, step) => step / STEPS).map((t) => [0, 1].map((k) =>
        .5 * (2 * from[k] + (to[k] - before[k]) * t + (2 * before[k] - 5 * from[k] + 4 * to[k] - after[k]) * t * t + (3 * from[k] - before[k] - 3 * to[k] + after[k]) * t ** 3)));
}), points.at(-1)];

/** Words with an `edge` around them. */
function written(text, x, y, { size, edge, width, color = '#fff', align = 'left', font = FONT, weight = 800 }) {
    Object.assign(g, { font: `${weight} ${size}px ${font}`, textAlign: align, fillStyle: color, strokeStyle: edge, lineWidth: width, lineJoin: 'round' });
    g.strokeText(text, x, y);
    g.fillText(text, x, y);
}

/** From the one color to the other, along a gradient. */
function filled(gradient, ...colors) {
    colors.forEach((color, index) => gradient.addColorStop(index / (colors.length - 1), color));

    return gradient;
}

function box(x, y, width, height, round, color) {
    g.fillStyle = color;
    g.beginPath();
    g.roundRect(x, y, width, height, round);
    g.fill();
}

function oval(x, y, across, down, color) {
    g.fillStyle = color;
    g.beginPath();
    g.ellipse(x, y, across, down, 0, 0, 7);
    g.fill();
}
