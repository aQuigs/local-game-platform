import { appLink, inviteIntent, opensAppsUnasked } from './app.js';
import { invite, seat } from './opened.js';

/**
 * Where a browser comes back to the page when the app does not open, as when it was asked without a tap. It differs from the page's
 * address after the # alone, as the same address would load the page again.
 */
export const stayed = `${location.href}&stayed`;

/** Opens the app at this table, on an Android phone. */
export const toApp = invite && inviteIntent ? `intent:${invite}${seat ? `&seat=${seat}` : ''}#${inviteIntent};S.browser_fallback_url=${encodeURIComponent(stayed)};end` : appLink;

/**
 * Takes a guest with an invite to the app, once in a tab, when the page has loaded, as asking stops whatever is still loading: so
 * before the page sends for anything itself. Not one who plays here.
 */
export async function launch() {
    if (!invite || !toApp || !opensAppsUnasked || sessionStorage.getItem('launched') === invite || sessionStorage.getItem('joined')) return;

    if (document.readyState !== 'complete') await new Promise((loaded) => addEventListener('load', loaded, { once: true }));
    sessionStorage.setItem('launched', invite);
    location.href = toApp;
}
