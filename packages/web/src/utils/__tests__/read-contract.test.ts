import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

import { describe, expect, it } from "vitest";

import { readContract } from "../read-contract.util.js";

describe("readContract", () => {
  it("lists the method names on both sides", () => {
    const dir = mkdtempSync(join(tmpdir(), "inlayer-contract-"));
    const file = join(dir, "bridge.ts");
    writeFileSync(
      file,
      `export type Other = { a: 1 };
       export type AppBridge = {
         native: { getUser(id: string): Promise<string>; $track(e: string): void };
         web: { cartCount(): Promise<number>; $navigate(path: string): void };
       };`,
    );
    // TypeScript comes from the project; here that's this package.
    expect(readContract(file, process.cwd())).toEqual({
      native: ["$track", "getUser"],
      web: ["$navigate", "cartCount"],
    });
  });
});
