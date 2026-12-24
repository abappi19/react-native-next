import { describe, expect, it } from "vitest";

import { isInlayerMessage } from "../inlayer-message.util";

describe("isInlayerMessage", () => {
  it("knows the bridge's own messages", () => {
    expect(isInlayerMessage("__inlayer:load")).toBe(true);
    expect(isInlayerMessage('{"v":1,"ready":true}')).toBe(true);
    expect(isInlayerMessage('{"v":1,"id":"1","method":"getUser","args":[]}')).toBe(true);
  });

  it("leaves everything else to the app", () => {
    expect(isInlayerMessage("hello")).toBe(false);
    expect(isInlayerMessage('{"type":"devtools"}')).toBe(false);
    expect(isInlayerMessage("null")).toBe(false);
    expect(isInlayerMessage("42")).toBe(false);
  });
});
