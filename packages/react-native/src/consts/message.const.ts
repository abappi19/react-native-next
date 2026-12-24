/**
 * Sent by each new document before anything else, on the same channel as its messages, so the app
 * resets the bridge before that document's `ready`. `onLoadStart` can't do this: Android also fires
 * it for history changes, after the page is ready.
 */
export const LOAD_MARKER = "__inlayer:load";
