import { appLink, inviteIntent } from './app.js';
import { invite, seat } from './opened.js';

/**
 * Where a browser comes back to the page when there is no app to open. It differs from the page's address after the # alone, as the
 * same address would load the page again.
 */
export const stayed = `${location.href}&stayed`;

/** Opens the app at this table, on an Android phone. */
export const toApp = invite && inviteIntent ? `intent:${invite}${seat ? `&seat=${seat}` : ''}#${inviteIntent};S.browser_fallback_url=${encodeURIComponent(stayed)};end` : appLink;
