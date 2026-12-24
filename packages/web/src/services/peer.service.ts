import { DEFAULT_TIMEOUT_MS, PROTOCOL } from "../consts/protocol.const.js";
import type { ErrorCode, Message, Sender } from "../types/message.type.js";
import { InlayerError } from "../utils/inlayer-error.util.js";

type Fn = (...args: any[]) => unknown;

export type PeerOptions = {
  /** Methods the other side may call, including the reserved ones this side answers. */
  handlers: Record<string, Fn>;
  /** Hands a message's text to the transport. */
  send: (text: string) => void;
  timeoutMs?: number;
  /** Host only: hold outgoing messages until the page sends `ready`. */
  waitForReady?: boolean;
  /** Host only: the app origin. Calls from another origin or a frame inside the page are refused. */
  origin?: string;
};

export type Peer = ReturnType<typeof createPeer>;

/**
 * One side of the bridge (`spec/RPC.md`). Both the page and every JavaScript host use it: it
 * answers calls and `$` signals with `handlers`, makes calls and signals of its own, and matches replies.
 */
export function createPeer(options: PeerOptions) {
  const { send, timeoutMs = DEFAULT_TIMEOUT_MS } = options;
  let handlers = options.handlers;
  let queue: string[] | null = options.waitForReady ? [] : null;
  let lastId = 0;
  const pending = new Map<
    string,
    { resolve: (value: unknown) => void; reject: (error: unknown) => void }
  >();

  const post = (message: Message) => {
    const text = JSON.stringify(message);
    if (queue) queue.push(text);
    else send(text);
  };

  const call = (method: string, args: unknown[]) =>
    new Promise<unknown>((resolve, reject) => {
      const id = String(++lastId);
      const timer = setTimeout(() => {
        pending.delete(id);
        reject(new InlayerError("TIMEOUT", `${method} got no answer in ${timeoutMs} ms`));
      }, timeoutMs);
      const settle = (fn: (value: unknown) => void) => (value: unknown) => {
        clearTimeout(timer);
        pending.delete(id);
        fn(value);
      };
      pending.set(id, { resolve: settle(resolve), reject: settle(reject) });
      post({ v: PROTOCOL, id, method, args });
    });

  /** Sends `method` as a signal (`$method`): no id, no answer. */
  const signal = (method: string, args: unknown[]) =>
    post({ v: PROTOCOL, method: `$${method}`, args });

  async function receive(text: string, from?: Sender): Promise<void> {
    let message: Message;
    try {
      message = JSON.parse(text);
    } catch {
      return;
    }
    if (typeof message !== "object" || message === null || Array.isArray(message)) return;
    if (typeof message.v !== "number") return;
    if (message.ready === true) return flush();
    if (typeof message.ok === "boolean") return settle(message);

    const { id, args = [] } = message;
    if (typeof message.method !== "string" || !Array.isArray(args)) return;
    // `$name` is a signal for the handler `name`, and never gets an answer.
    const isSignal = message.method.startsWith("$");
    const method = isSignal ? message.method.slice(1) : message.method;
    const answers = typeof id === "string" && !isSignal;
    const reply = (result: Omit<Message, "v" | "id">) => {
      if (answers) send(JSON.stringify({ v: PROTOCOL, id, ...result }));
    };
    const fail = (code: ErrorCode, text: string) =>
      reply({ ok: false, error: { code, message: text } });

    if (message.v !== PROTOCOL) return fail("VERSION", `Protocol ${message.v} isn't supported`);
    if (
      options.origin !== undefined &&
      from &&
      (!from.mainFrame || from.origin !== options.origin)
    ) {
      return fail("FORBIDDEN", `${method} isn't allowed from ${from.origin}`);
    }
    // Own keys only, so `toString` and `__proto__` don't count as methods.
    if (!Object.hasOwn(handlers, method)) return fail("UNKNOWN_METHOD", `No handler for ${method}`);
    try {
      const value = await handlers[method]!(...args);
      reply(value === undefined ? { ok: true } : { ok: true, value });
    } catch (error) {
      fail("HANDLER_FAILED", error instanceof Error ? error.message : String(error));
    }
  }

  function settle({ id, ok, value, error }: Message) {
    const call = id === undefined ? undefined : pending.get(id);
    if (!call) return;
    if (ok) call.resolve(value);
    else
      call.reject(
        new InlayerError(error?.code ?? "HANDLER_FAILED", error?.message ?? "Call failed"),
      );
  }

  function flush() {
    if (!queue) return;
    const held = queue;
    queue = null;
    held.forEach(send);
  }

  /** Calls the other side: `name` returns a promise, `$name` sends a signal. */
  const caller = new Proxy({} as Record<string, (...args: unknown[]) => unknown>, {
    get: (_, method) => {
      if (typeof method !== "string" || method === "then") return undefined;
      return method.startsWith("$")
        ? (...args: unknown[]) => {
            signal(method.slice(1), args);
          }
        : (...args: unknown[]) => call(method, args);
    },
  });

  return {
    caller,
    call,
    signal,
    receive,
    setHandlers: (next: Record<string, Fn>) => {
      handlers = next;
    },
    /** Host only: a new document started loading, so hold messages until it sends `ready`. */
    reset: () => {
      if (options.waitForReady && !queue) queue = [];
    },
  };
}
