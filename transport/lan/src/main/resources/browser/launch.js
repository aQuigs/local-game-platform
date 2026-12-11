import { appLink, inviteIntent, opensAppsUnasked } from './app.js';
import { invite } from './seal.js';

/** Opens the app at this table, on an Android phone. */
export const toApp = invite && inviteIntent ? `intent:${invite}#${inviteIntent};S.browser_fallback_url=${encodeURIComponent(location.href)};end` : appLink;

/** Takes a guest with an invite straight to the app, once: a browser that finds no app comes back to this page. */
export function launch() {
    if (!invite || !toApp || !opensAppsUnasked || sessionStorage.getItem('launched') === invite) return;

    sessionStorage.setItem('launched', invite);
    location.href = toApp;
}
