import { describe, expect, it, vi } from "vitest";

import { createBridge, wire } from "../bridge.service";

type Bridge = {
  native: { getUser(id: string): Promise<string>; track(event: string): Promise<void> };
  web: { cartCount(): Promise<number>; showBanner(text: string): Promise<void> };
};

const origin = "inlayer://localhost";
const ready = JSON.stringify({ v: 1, ready: true });

function setup() {
  const track = vi.fn();
  const onWebError = vi.fn();
  const bridge = createBridge<Bridge>({
    native: { getUser: async (id) => `user ${id}`, track },
    onWebError,
  });
  const sent: unknown[] = [];
  const link = wire(bridge, origin, (text) => sent.push(JSON.parse(text)));
  return { bridge, link, sent, track, onWebError };
}

describe("the app's side of the bridge", () => {
  it("answers the page's calls and runs its $ calls with the plain handler", async () => {
    const { link, sent, track, onWebError } = setup();
    await link.receive(
      JSON.stringify({ v: 1, id: "1", method: "getUser", args: ["7"] }),
      `${origin}/items/1`,
    );
    expect(sent).toEqual([{ v: 1, id: "1", ok: true, value: "user 7" }]);
    await link.receive(JSON.stringify({ v: 1, method: "$track", args: ["open"] }), `${origin}/`);
    expect(track).toHaveBeenCalledWith("open");
    await link.receive(JSON.stringify({ v: 1, method: "$getUser", args: ["8"] }), `${origin}/`);
    const report = { message: "boom", stack: "at x" };
    await link.receive(
      JSON.stringify({ v: 1, method: "$inlayer:error", args: [report] }),
      `${origin}/`,
    );
    expect(onWebError).toHaveBeenCalledWith(report);
    expect(sent).toHaveLength(1);
  });

  it("refuses calls from another origin", async () => {
    const { link, sent } = setup();
    await link.receive(
      JSON.stringify({ v: 1, id: "1", method: "getUser", args: ["7"] }),
      "https://example.com/",
    );
    expect(sent).toEqual([
      { v: 1, id: "1", ok: false, error: { code: "FORBIDDEN", message: expect.any(String) } },
    ]);
  });

  it("holds calls to the page until it's ready, and again while a new page loads", async () => {
    const { bridge, link, sent } = setup();
    const count = bridge.web.cartCount();
    bridge.web.$showBanner("hi");
    link.navigate("/items/2");
    expect(sent).toEqual([]);
    await link.receive(ready, `${origin}/`);
    expect(sent).toEqual([
      { v: 1, id: "1", method: "cartCount", args: [] },
      { v: 1, method: "$showBanner", args: ["hi"] },
      { v: 1, method: "$inlayer:navigate", args: ["/items/2"] },
    ]);
    await link.receive(JSON.stringify({ v: 1, id: "1", ok: true, value: 3 }), `${origin}/`);
    await expect(count).resolves.toBe(3);

    link.reset();
    bridge.web.$showBanner("again");
    expect(sent).toHaveLength(3);
    await link.receive(ready, `${origin}/`);
    expect(sent).toHaveLength(4);
  });
});
