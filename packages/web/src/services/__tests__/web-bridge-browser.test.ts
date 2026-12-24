import { describe, expect, it } from "vitest";

import { available, inlayer } from "../../index.js";

describe("in a plain browser", () => {
  const bridge = inlayer<{
    native: { getUser(id: string): Promise<string>; track(): Promise<void> };
    web: Record<string, never>;
  }>({
    web: {},
  });

  it("isn't available, and calls fail at once", async () => {
    expect(available).toBe(false);
    expect(bridge.available).toBe(false);
    await expect(bridge.native.getUser("1")).rejects.toMatchObject({ code: "UNAVAILABLE" });
    expect(bridge.native.$track()).toBeUndefined();
  });
});
