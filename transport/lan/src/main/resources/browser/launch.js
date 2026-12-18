import { appLink, inviteIntent, opensAppsUnasked } from './app.js';
import { invite, seat } from './opened.js';

// How long the page may still be in front after the app was asked for, before it is taken that the app is not opening
const STAYED = 2_000;

// Asking for the app stops whatever the page is still loading, so a browser that finds no app comes back to it loaded afresh: at an
// address that differs before the #, as one that does not is not loaded again
const afresh = Object.assign(new URL(location.href), { search: 'again' }).href;

/** Opens the app at this table, on an Android phone. */
export const toApp = invite && inviteIntent ? `intent:${invite}${seat ? `&seat=${seat}` : ''}#${inviteIntent};S.browser_fallback_url=${encodeURIComponent(afresh)};end` : appLink;

// A guest with an invite goes straight to the app, once, without waiting for the rest of the page. One who plays here stays
if (invite && toApp && opensAppsUnasked && sessionStorage.getItem('launched') !== invite && !sessionStorage.getItem('joined')) {
    sessionStorage.setItem('launched', invite);
    location.href = toApp;
    // Loaded afresh for whoever stays: where the app did not open, at once, and where it did, for when they come back
    setTimeout(() => location.reload(), STAYED);
}
