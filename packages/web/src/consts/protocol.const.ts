/** Bridge protocol version (`spec/RPC.md`). */
export const PROTOCOL = 1;

/** The private global every host puts into the page, and the event it sends to the page on. */
export const TRANSPORT = "__inlayerTransport";
export const EVENT = "__inlayer";

/** Reserved methods, always sent as signals: client-side navigation from the host, and page errors to the host. */
export const NAVIGATE = "inlayer:navigate";
export const WEB_ERROR = "inlayer:error";

export const DEFAULT_TIMEOUT_MS = 30_000;
