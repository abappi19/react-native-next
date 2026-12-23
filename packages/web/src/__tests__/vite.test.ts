import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

import { afterEach, describe, expect, it } from "vitest";

import { inlayer } from "../vite.js";

afterEach(() => {
  delete process.env.INLAYER;
});

const dir = mkdtempSync(join(tmpdir(), "inlayer-vite-"));
writeFileSync(join(dir, "index.inlayer.html"), "<p>app</p>");

describe("the Vite plugin", () => {
  it("leaves every other build alone", () => {
    const config = {};
    inlayer().config(config);
    expect(config).toEqual({});
    expect(
      inlayer().transformIndexHtml.handler("<p>web</p>", { filename: join(dir, "index.html") }),
    ).toBe("<p>web</p>");
  });

  it("puts the .inlayer.* extensions first and builds from index.inlayer.html in an inlayer build", () => {
    process.env.INLAYER = "1";
    const config = { resolve: { extensions: [".ts", ".js"] } };
    inlayer().config(config);
    expect(config.resolve.extensions).toEqual([
      ".inlayer.tsx",
      ".inlayer.ts",
      ".inlayer.jsx",
      ".inlayer.js",
      ".inlayer.mjs",
      ".ts",
      ".js",
    ]);
    const plugin = inlayer();
    expect(
      plugin.transformIndexHtml.handler("<p>web</p>", { filename: join(dir, "index.html") }),
    ).toBe("<p>app</p>");
    expect(
      plugin.transformIndexHtml.handler("<p>x</p>", { filename: join(dir, "other.html") }),
    ).toBe("<p>x</p>");
  });
});
