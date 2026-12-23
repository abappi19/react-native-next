import { afterEach, describe, expect, it } from "vitest";

import { placeholderParams, withInlayer } from "../next.js";

const VARIANTS = [".inlayer.tsx", ".inlayer.ts", ".inlayer.jsx", ".inlayer.js", ".inlayer.mjs"];

afterEach(() => {
  delete process.env.INLAYER;
});

describe("withInlayer", () => {
  it("leaves every other build alone", () => {
    const config = { output: "standalone", images: { remotePatterns: [] } };
    expect(withInlayer(config)).toBe(config);
    expect(placeholderParams("id")()).toEqual([]);
  });

  it("switches an inlayer build to a static export with placeholder params", () => {
    process.env.INLAYER = "1";
    const config = withInlayer({ images: { remotePatterns: [] } });
    expect(config).toMatchObject({
      output: "export",
      images: { remotePatterns: [], unoptimized: true },
    });
    expect(placeholderParams("id")()).toEqual([{ id: "__inlayer__" }]);
    expect(placeholderParams("...slug")()).toEqual([{ slug: ["__inlayer__"] }]);
    expect(placeholderParams("[...opt]")()).toEqual([{ opt: [] }, { opt: ["__inlayer__"] }]);
  });

  it("puts the .inlayer.* extensions first for Turbopack and webpack", () => {
    process.env.INLAYER = "1";
    const config = withInlayer({
      turbopack: { resolveExtensions: [".ts", ".js"] },
      webpack: (base: { resolve?: { extensions?: string[] } }, _context: unknown) => ({
        ...base,
        mode: "x",
      }),
    });
    expect(config.turbopack?.resolveExtensions).toEqual([...VARIANTS, ".ts", ".js"]);
    const webpack = config.webpack!({ resolve: { extensions: [".tsx", ".ts"] } }, {});
    expect(webpack).toEqual({ mode: "x", resolve: { extensions: [...VARIANTS, ".tsx", ".ts"] } });
    expect(withInlayer({}).turbopack?.resolveExtensions?.slice(VARIANTS.length)).toEqual([
      ".tsx",
      ".ts",
      ".jsx",
      ".js",
      ".mjs",
      ".json",
    ]);
  });

  it("gives webpack's persistent cache its own name in an inlayer build", () => {
    process.env.INLAYER = "1";
    const cache = { type: "filesystem", name: "client-production" };
    const webpack = withInlayer({}).webpack!({ cache }, {});
    expect(webpack.cache).toEqual({ type: "filesystem", name: "client-production-inlayer" });
    expect(withInlayer({}).webpack!({ cache: false }, {}).cache).toBe(false);
  });
});
