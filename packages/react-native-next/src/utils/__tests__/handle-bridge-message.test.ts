import { describe, expect, it, vi } from "vitest";

import { handleBridgeMessage } from "../handle-bridge-message.util";

const origin = "rnn://localhost";
const handlers = {
  add: (a: number, b: number) => a + b,
  fail: async () => {
    throw new Error("no battery");
  },
};
const call = (method: string, args: unknown[] = [], extra = {}) =>
  JSON.stringify({ rnn: 1, id: "1", method, args, ...extra });
const send = async (raw: string, url = `${origin}/items/1`, onCall = vi.fn()) =>
  JSON.parse((await handleBridgeMessage(raw, url, origin, handlers, { onCall })) ?? "null");

describe("handleBridgeMessage", () => {
  it("calls a handler and returns its value", async () => {
    const onCall = vi.fn();
    expect(await send(call("add", [2, 3]), undefined, onCall)).toEqual({
      rnn: 1,
      id: "1",
      ok: true,
      value: 5,
    });
    expect(onCall).toHaveBeenCalledWith(expect.objectContaining({ method: "add" }));
  });

  it.each([
    ["an unknown method", call("nope"), undefined, "UNKNOWN_METHOD"],
    ["an inherited key", call("toString"), undefined, "UNKNOWN_METHOD"],
    ["another origin", call("add"), "https://evil.example/x", "FORBIDDEN"],
    ["a lookalike origin", call("add"), "rnn://localhost.evil/x", "FORBIDDEN"],
    ["a newer protocol", call("add", [], { rnn: 2 }), undefined, "VERSION"],
    ["a throwing handler", call("fail"), undefined, "HANDLER_FAILED"],
  ])("rejects %s", async (_, raw, url, code) => {
    const reply = await send(raw, url);
    expect(reply.ok).toBe(false);
    expect(reply.error.code).toBe(code);
  });

  it("ignores messages that aren't bridge calls", async () => {
    expect(await send("not json")).toBeNull();
    expect(await send(JSON.stringify({ hello: 1 }))).toBeNull();
  });

  it("passes page errors on only from the app's origin", async () => {
    const onWebError = vi.fn();
    const report = JSON.stringify({ rnn: 1, webError: { message: "boom" } });
    await handleBridgeMessage(report, `${origin}/`, origin, handlers, { onWebError });
    await handleBridgeMessage(report, "https://evil.example/", origin, handlers, { onWebError });
    expect(onWebError).toHaveBeenCalledTimes(1);
    expect(onWebError).toHaveBeenCalledWith({ message: "boom" });
  });
});
