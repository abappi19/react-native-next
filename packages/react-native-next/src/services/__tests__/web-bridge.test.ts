import { afterEach, describe, expect, it, vi } from "vitest";

import { BridgeError, nativeBridge, onNativeEvent } from "../web-bridge.service";

type Listener = (event: { data: unknown }) => void;

// The page globals exist before `../web` installs its listeners on import.
const page = vi.hoisted(() => {
  const listeners: Listener[] = [];
  const posted: string[] = [];
  const push = vi.fn();
  const addEventListener = (type: string, listener: Listener) =>
    type === "message" && listeners.push(listener);
  Object.assign(globalThis, {
    window: {
      addEventListener,
      ReactNativeWebView: { postMessage: (m: string) => posted.push(m) },
      next: { router: { push } },
    },
    document: { addEventListener: () => {} },
  });
  return { listeners, posted, push };
});

afterEach(() => {
  page.posted.length = 0;
  vi.useRealTimers();
});

const deliver = (message: object) =>
  page.listeners.forEach((l) => l({ data: JSON.stringify(message) }));
const lastCall = () => JSON.parse(page.posted.at(-1) ?? "{}");

describe("web bridge", () => {
  it("resolves a call with the app's reply", async () => {
    const result = nativeBridge<{ add: (a: number, b: number) => number }>().add(2, 3);
    const { id, method, args } = lastCall();
    expect({ method, args }).toEqual({ method: "add", args: [2, 3] });
    deliver({ rnn: 1, id, ok: true, value: 5 });
    await expect(result).resolves.toBe(5);
  });

  it("rejects with the app's error code", async () => {
    const result = nativeBridge<{ scan: () => string }>().scan();
    deliver({ rnn: 1, id: lastCall().id, ok: false, error: { code: "FORBIDDEN", message: "no" } });
    await expect(result).rejects.toEqual(new BridgeError("FORBIDDEN", "no"));
  });

  it("times out when the app doesn't answer", async () => {
    vi.useFakeTimers();
    const result = nativeBridge<{ slow: () => void }>({ timeoutMs: 10 }).slow();
    vi.advanceTimersByTime(10);
    await expect(result).rejects.toMatchObject({ code: "TIMEOUT" });
  });

  it("delivers events and the app's navigate requests", () => {
    const listener = vi.fn();
    const stop = onNativeEvent("battery", listener);
    deliver({ rnn: 1, event: "battery", data: 0.5 });
    stop();
    deliver({ rnn: 1, event: "battery", data: 0.4 });
    expect(listener).toHaveBeenCalledExactlyOnceWith(0.5);
    deliver({ rnn: 1, event: "rnn:navigate", data: "/items/9" });
    expect(page.push).toHaveBeenCalledWith("/items/9");
  });
});
