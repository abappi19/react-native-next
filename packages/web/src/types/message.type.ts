export type ErrorCode =
  | "UNKNOWN_METHOD"
  | "FORBIDDEN"
  | "HANDLER_FAILED"
  | "VERSION"
  | "TIMEOUT"
  | "UNAVAILABLE";

/** Every message on the bridge (`spec/RPC.md`). Calls carry an `id`; `$` signals don't. */
export type Message = {
  v: number;
  id?: string;
  method?: string;
  args?: unknown[];
  ok?: boolean;
  value?: unknown;
  error?: { code: ErrorCode; message: string };
  ready?: true;
};

/** Where a message came from, as the host saw it. The page doesn't check this. */
export type Sender = { origin: string; mainFrame: boolean };
