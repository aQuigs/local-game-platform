const SVG = ['svg', 'g', 'image', 'use', 'circle', 'rect', 'path', 'text'];

/** An element. Its children are elements or text, never markup: much of the text is what another player typed. */
export function h(tag, { onclick = null, onsubmit = null, ...attributes } = {}, ...children) {
    const space = SVG.includes(tag) ? 'http://www.w3.org/2000/svg' : 'http://www.w3.org/1999/xhtml';
    const node = Object.assign(document.createElementNS(space, tag), { onclick, onsubmit });

    for (const [name, value] of Object.entries(attributes)) {
        if (value !== undefined && value !== false) node.setAttribute(name, value);
    }
    node.append(...children.flat().filter(Boolean));

    return node;
}

/** The style of an element that has these `values` for what its looks are worked out from. */
export const style = (values) => Object.entries(values).map(([name, value]) => `--${name}: ${value}`).join('; ');

/** A row of a table, with each of `columns` in a `cell`. */
export const row = (cell, ...columns) => h('tr', {}, columns.map((words) => h(cell, {}, `${words}`)));

/** Something to read over the whole page, which a click anywhere on it closes. */
export const overAll = (title, content, onclick) => h('div', { class: 'over', onclick }, h('section', { class: 'sheet' }, h('h1', {}, title), content, h('button', { class: 'main' }, 'Close')));

/** Makes `old` the same as `fresh`, keeping what it can, so that nothing under the pointer is replaced halfway through a click. */
export function update(old, fresh) {
    if (old.nodeName !== fresh.nodeName) {
        old.replaceWith(fresh);
        return;
    }
    if (old.nodeType === Node.TEXT_NODE) {
        if (old.data !== fresh.data) old.data = fresh.data;
        return;
    }

    for (const { name } of [...old.attributes]) {
        if (!fresh.hasAttribute(name)) old.removeAttribute(name);
    }
    for (const { name, value } of fresh.attributes) {
        if (old.getAttribute(name) !== value) old.setAttribute(name, value);
    }
    old.onclick = fresh.onclick;
    old.onsubmit = fresh.onsubmit;

    const children = [...fresh.childNodes];
    // What is drawn over a piece as it turns, and chips on their way, go by themselves
    const were = [...old.childNodes].filter((node) => !node.matches?.('.was, .thrown'));
    were.splice(children.length).forEach((node) => node.remove());
    children.forEach((child, index) => {
        if (were[index]) update(were[index], child);
        else old.append(child);
    });
}
