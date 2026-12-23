import { PROTOCOL } from "../types/bridge.type";
import type {
  BridgeCall,
  BridgeErrorCode,
  CallMessage,
  ErrorReport,
  Handlers,
  ResultMessage,
} from "../types/bridge.type";

type Hooks = {
  onCall?: (call: BridgeCall) => void;
  onWebError?: (error: ErrorReport["webError"]) => void;
};

/**
 * Handles one message from the page and returns the reply to send back, or null when there is
 * nothing to send. Only the app's own origin may call, and only own keys of `handlers` are callable.
 */
export async function handleBridgeMessage(
  raw: string,
  senderUrl: string,
  origin: string,
  handlers: Handlers,
  hooks: Hooks = {},
): Promise<string | null> {
  let message: Partial<CallMessage & ErrorReport>;
  try {
    message = JSON.parse(raw);
  } catch {
    return null;
  }
  if (typeof message !== "object" || message === null || !("rnn" in message)) return null;

  const sameOrigin = senderUrl === origin || senderUrl.startsWith(`${origin}/`);
  if (message.webError) {
    if (sameOrigin) hooks.onWebError?.(message.webError);
    return null;
  }
  const { id, method } = message;
  if (typeof id !== "string" || typeof method !== "string") return null;

  const started = Date.now();
  const reply = (result: Omit<ResultMessage, "rnn" | "id">) => {
    const error = result.error?.code;
    hooks.onCall?.({ method, ms: Date.now() - started, ...(error && { error }) });
    return JSON.stringify({ rnn: PROTOCOL, id, ...result });
  };
  const fail = (code: BridgeErrorCode, text: string) =>
    reply({ ok: false, error: { code, message: text } });

  if (message.rnn !== PROTOCOL)
    return fail("VERSION", `Protocol ${message.rnn} isn't supported (expected ${PROTOCOL})`);
  if (!sameOrigin) return fail("FORBIDDEN", `${senderUrl} may not call native methods`);
  if (!Object.hasOwn(handlers, method))
    return fail("UNKNOWN_METHOD", `No native method named ${method}`);
  try {
    const value = await handlers[method](...(Array.isArray(message.args) ? message.args : []));
    return reply({ ok: true, value: value ?? null });
  } catch (error) {
    return fail("HANDLER_FAILED", error instanceof Error ? error.message : String(error));
  }
}
