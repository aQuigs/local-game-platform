// A page whose WebSocket is this program's input and output, and which says back whatever it hears

import { createInterface } from 'node:readline';
import sjcl from './sjcl.cjs';

class WebSocket {
    constructor() {
        setTimeout(() => {
            this.onopen();
            createInterface(process.stdin).on('line', (data) => this.onmessage({ data }));
        });
    }

    send(message) {
        console.log(message);
    }

    close() {
        process.exit(1);
    }
}

Object.assign(globalThis, { sjcl, WebSocket, location: { hash: process.argv[2] } });

const { SealedSocket } = await import('./seal.mjs');
const socket = new SealedSocket();

socket.onopen = () => {};
socket.onmessage = ({ data }) => socket.send(data);
