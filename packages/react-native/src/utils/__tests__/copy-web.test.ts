import { existsSync, mkdirSync, mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

import { describe, expect, it } from "vitest";

import { copyWeb } from "../copy-web.util";

describe("copyWeb", () => {
  it("copies the export and swaps in the .inlayer.html pages", () => {
    const root = mkdtempSync(join(tmpdir(), "inlayer-copy-"));
    mkdirSync(join(root, "out/_inlayer"), { recursive: true });
    mkdirSync(join(root, "out/about"));
    writeFileSync(join(root, "out/_inlayer/routes.json"), "{}");
    writeFileSync(join(root, "out/index.html"), "web");
    writeFileSync(join(root, "out/index.inlayer.html"), "app");
    writeFileSync(join(root, "out/about/index.inlayer.html"), "app about");
    const target = join(root, "inlayer-www");

    copyWeb(root, "out", target);

    expect(readFileSync(join(target, "index.html"), "utf8")).toBe("app");
    expect(readFileSync(join(target, "about/index.html"), "utf8")).toBe("app about");
    expect(existsSync(join(target, "index.inlayer.html"))).toBe(false);
    expect(readFileSync(join(root, "out/index.html"), "utf8")).toBe("web");
  });

  it("refuses an export with no route table", () => {
    const root = mkdtempSync(join(tmpdir(), "inlayer-copy-"));
    mkdirSync(join(root, "out"));
    expect(() => copyWeb(root, "out", join(root, "www"))).toThrow(/Run `inlayer build`/);
  });
});
