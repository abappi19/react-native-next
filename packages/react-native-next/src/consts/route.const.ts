/** Stands in for a dynamic segment in the exported HTML; the app swaps it for the real value. */
export const PLACEHOLDER = "__rnn__";

/** Folder the web build is copied to inside the app (iOS bundle, Android assets). */
export const WEB_DIR = "rnn-www";

/** Route table the build step writes next to the exported files. */
export const ROUTE_TABLE_FILE = "_rnn/routes.json";

export const IOS_ORIGIN = "rnn://localhost";
export const ANDROID_ORIGIN = "https://rnn.localhost";

export const DEFAULT_CSP = [
  "default-src 'self'",
  "script-src 'self' 'unsafe-inline'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: blob: https:",
  "font-src 'self' data:",
  "connect-src 'self' https: wss:",
  "frame-ancestors 'none'",
].join("; ");
