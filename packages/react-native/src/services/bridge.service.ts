import { createPeer, NAVIGATE, WEB_ERROR } from "@inlayer/web/host";
import type { AnyContract, Caller, Handlers, Peer } from "@inlayer/web/host";

export type BridgeOptions<C extends AnyContract> = {
  /** The methods the page can call in the app. */
  native: Handlers<C["native"]>;
  /** How long a call to the page waits before it fails with `TIMEOUT`. */
  timeoutMs?: number;
  /** Errors the page didn't catch. */
  onWebError?: (error: { message: string; stack?: string }) => void;
};

/** Pass it to `InlayerView` as `bridge`, and call the page through `web`. */
export type InlayerBridge<C extends AnyContract> = {
  /** Calls into the page. Calls made before the page has loaded wait for it. */
  web: Caller<C["web"]>;
};

type Wiring = {
  peer: Peer;
  /** Set by the view: where messages for the page go, and the app origin they may come from. */
  target: { send?: (text: string) => void; origin?: string };
};

const wiring = new WeakMap<object, Wiring>();

/**
 * Creates the app's side of the bridge from the shared contract. Create it once (outside render,
 * or in `useMemo`) and pass it to one `InlayerView`.
 */
export function createBridge<C extends AnyContract>(options: BridgeOptions<C>): InlayerBridge<C> {
  const target: Wiring["target"] = {};
  const peer = createPeer({
    // Read on every message, so the view can set it later.
    get origin() {
      return target.origin;
    },
    handlers: {
      ...(options.native as Record<string, (...args: any[]) => unknown>),
      [WEB_ERROR]: (error: { message: string; stack?: string }) => options.onWebError?.(error),
    },
    send: (text) => target.send?.(text),
    timeoutMs: options.timeoutMs,
    waitForReady: true,
  });
  const bridge = { web: peer.caller as unknown as Caller<C["web"]> };
  wiring.set(bridge, { peer, target });
  return bridge;
}

/** For `InlayerView` only. */
export function wire(
  bridge: InlayerBridge<AnyContract>,
  origin: string,
  send: (text: string) => void,
) {
  const found = wiring.get(bridge);
  if (!found) throw new Error("Pass a bridge made with createBridge");
  found.target.send = send;
  found.target.origin = origin;
  return {
    receive: (text: string, url: string) =>
      // The vendored web view only reports the sending page's URL, so a frame inside the page that
      // reaches the channel directly counts as the main frame.
      found.peer.receive(text, { origin: originOf(url), mainFrame: true }),
    reset: found.peer.reset,
    navigate: (path: string) => found.peer.signal(NAVIGATE, [path]),
  };
}

function originOf(url: string): string {
  const match = /^([a-z][a-z0-9+.-]*:\/\/[^/?#]*)/i.exec(url);
  return match ? match[1]! : url;
}
