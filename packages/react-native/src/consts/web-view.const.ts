import { TRANSPORT } from "@inlayer/web/host";
import { Platform } from "react-native";

/** Origin the bundled web app is served from: `inlayer://localhost` on iOS, `https://inlayer.localhost` on Android. */
export const bundleOrigin = (): string =>
  Platform.OS === "ios" ? "inlayer://localhost" : "https://inlayer.localhost";

/**
 * Sent by each new document before anything else, on the same channel as its messages, so the app
 * resets the bridge before that document's `ready`. `onLoadStart` can't do this: Android also fires
 * it for history changes, after the page is ready.
 */
export const LOAD_MARKER = "__inlayer:load";

/** Runs before the page's scripts and gives it the private transport over the web view's own channel. */
export const TRANSPORT_SCRIPT = `Object.defineProperty(window, ${JSON.stringify(TRANSPORT)}, { value: Object.freeze({
  postMessage: function (text) { window.ReactNativeWebView.postMessage(String(text)); }
}) }); window.ReactNativeWebView.postMessage(${JSON.stringify(LOAD_MARKER)}); true;`;
