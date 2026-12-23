/** Stands in for a dynamic segment in the exported HTML; the host swaps it for the real value. */
export const PLACEHOLDER = "__inlayer__";

/** Files `inlayer build` writes into the export. */
export const ROUTE_TABLE_FILE = "_inlayer/routes.json";
export const CONTRACT_FILE = "_inlayer/contract.json";

export const DEFAULT_CSP = [
  "default-src 'self'",
  "script-src 'self' 'unsafe-inline'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: blob: https:",
  "font-src 'self' data:",
  "connect-src 'self' https: wss:",
  "worker-src 'self' blob:",
  "frame-ancestors 'none'",
].join("; ");
