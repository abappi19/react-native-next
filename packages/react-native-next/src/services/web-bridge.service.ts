import { NAVIGATE_EVENT, PROTOCOL } from "../types/bridge.type";
import type {
  BridgeErrorCode,
  EventMessage,
  Handlers,
  Remote,
  ResultMessage,
} from "../types/bridge.type";

type Pending = {
  resolve: (value: unknown) => void;
  reject: (error: unknown) => void;
  timer: ReturnType<typeof setTimeout>;
};
type Host = { postMessage: (message: string) => void };

/** An error raised by a native call, with the code the app or the bridge gave it. */
export class BridgeError extends Error {
  constructor(
    readonly code: BridgeErrorCode,
    message: string,
  ) {
    super(message);
    this.name = "BridgeError";
  }
}

const pending = new Map<string, Pending>();
const listeners = new Map<string, Set<(data: unknown) => void>>();
let nextId = 0;
let installed = false;

const host = (): Host | undefined =>
  typeof window === "undefined"
    ? undefined
    : (window as unknown as { ReactNativeWebView?: Host }).ReactNativeWebView;

/** True when the page runs inside the app rather than a browser. */
export const isInApp = (): boolean => host() !== undefined;

function receive(event: MessageEvent) {
  if (typeof event.data !== "string") return;
  let message: Partial<ResultMessage & EventMessage>;
  try {
    message = JSON.parse(event.data);
  } catch {
    return;
  }
  if (message?.rnn !== PROTOCOL) return;
  if (typeof message.event === "string") {
    listeners.get(message.event)?.forEach((listener) => listener(message.data));
    return;
  }
  const call = message.id === undefined ? undefined : pending.get(message.id);
  if (!call || message.id === undefined) return;
  pending.delete(message.id);
  clearTimeout(call.timer);
  if (message.ok) call.resolve(message.value);
  else
    call.reject(
      new BridgeError(
        message.error?.code ?? "HANDLER_FAILED",
        message.error?.message ?? "Native call failed",
      ),
    );
}

function navigate(path: unknown) {
  if (typeof path !== "string" || !path.startsWith("/")) return;
  const router = (window as unknown as { next?: { router?: { push: (href: string) => void } } })
    .next?.router;
  if (router) router.push(path);
  else window.location.assign(path);
}

/** Starts listening to the app. Safe to call more than once, and does nothing outside the app. */
export function installBridge() {
  if (installed || !isInApp()) return;
  installed = true;
  // Android delivers the app's messages on document, iOS on window.
  window.addEventListener("message", receive);
  document.addEventListener("message", receive as EventListener);
  onNativeEvent(NAVIGATE_EVENT, navigate);
  const report = (message: string, stack?: string) =>
    host()?.postMessage(JSON.stringify({ rnn: PROTOCOL, webError: { message, stack } }));
  window.addEventListener("error", (event) => report(event.message, event.error?.stack));
  window.addEventListener("unhandledrejection", (event) =>
    report(String(event.reason?.message ?? event.reason), event.reason?.stack),
  );
}

/**
 * Typed access to the app's native methods. Each call returns a promise that rejects with a
 * `BridgeError` when the method fails, doesn't exist, or takes longer than `timeoutMs`.
 */
export function nativeBridge<T extends Handlers>({ timeoutMs = 30_000 } = {}): Remote<T> {
  installBridge();
  return new Proxy({} as Remote<T>, {
    get: (_, method) => {
      if (typeof method !== "string" || method === "then") return undefined;
      return (...args: unknown[]) =>
        new Promise((resolve, reject) => {
          const target = host();
          if (!target) return reject(new BridgeError("UNAVAILABLE", "Not running inside the app"));
          const id = `${Date.now()}-${nextId++}`;
          const timer = setTimeout(() => {
            pending.delete(id);
            reject(new BridgeError("TIMEOUT", `${method} took longer than ${timeoutMs} ms`));
          }, timeoutMs);
          pending.set(id, { resolve, reject, timer });
          target.postMessage(JSON.stringify({ rnn: PROTOCOL, id, method, args }));
        });
    },
  });
}

/** Listens for an event the app sends with `emit`. Returns a function that stops listening. */
export function onNativeEvent(event: string, listener: (data: unknown) => void): () => void {
  installBridge();
  const set = listeners.get(event) ?? new Set();
  set.add(listener);
  listeners.set(event, set);
  return () => set.delete(listener);
}
