// Starts the page from its modules, which come in one answer, each made a module of its own under its name in an import map.
(async () => {
    const [modules, app] = await Promise.all([fetch('scripts').then((answer) => answer.json()), fetch('app.js').then((answer) => answer.text())]);
    const imports = Object.fromEntries(Object.entries({ ...modules, 'app.js': app }).map(([name, source]) => [name, URL.createObjectURL(new Blob([`${source}\n//# sourceURL=${name}`], { type: 'text/javascript' }))]));

    document.head.append(Object.assign(document.createElement('script'), { type: 'importmap', textContent: JSON.stringify({ imports }) }));
    await import('main.js');
})();
