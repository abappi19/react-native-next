/** Protocol version carried by every message. Bump it on a breaking change to the envelope. */
export const PROTOCOL = 1;

export type BridgeErrorCode =
  | "UNKNOWN_METHOD"
  | "FORBIDDEN"
  | "TIMEOUT"
  | "HANDLER_FAILED"
  | "VERSION"
  | "UNAVAILABLE";

export type CallMessage = { rnn: number; id: string; method: string; args: unknown[] };
export type ErrorReport = { rnn: number; webError: { message: string; stack?: string } };
export type ResultMessage = {
  rnn: number;
  id: string;
  ok: boolean;
  value?: unknown;
  error?: { code: BridgeErrorCode; message: string };
};
export type EventMessage = { rnn: number; event: string; data: unknown };

/** Functions the app exposes to the web page. Arguments and results must be JSON values. */
export type Handlers = Record<string, (...args: any[]) => unknown>;

/** The web side's view of `Handlers`: every method returns a promise. */
export type Remote<T extends Handlers> = {
  [K in keyof T]: (...args: Parameters<T[K]>) => Promise<Awaited<ReturnType<T[K]>>>;
};

export type BridgeCall = { method: string; ms: number; error?: BridgeErrorCode };

/** Reserved event: the app asks the page to navigate to a path. */
export const NAVIGATE_EVENT = "rnn:navigate";
