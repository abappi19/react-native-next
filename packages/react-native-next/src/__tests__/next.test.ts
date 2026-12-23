import { afterEach, describe, expect, it } from "vitest";

import { placeholderParams, withReactNativeNext } from "../next";

afterEach(() => {
  delete process.env.REACT_NATIVE_NEXT_BUILD;
});

describe("next helpers", () => {
  it("leave the web build alone", () => {
    const config = { output: "standalone", images: { remotePatterns: [] } };
    expect(withReactNativeNext(config)).toBe(config);
    expect(placeholderParams("id")()).toEqual([]);
  });

  it("switch to a static export with placeholder params in the app build", () => {
    process.env.REACT_NATIVE_NEXT_BUILD = "1";
    expect(withReactNativeNext({ images: { remotePatterns: [] } })).toEqual({
      output: "export",
      images: { remotePatterns: [], unoptimized: true },
    });
    expect(placeholderParams("id")()).toEqual([{ id: "__rnn__" }]);
    expect(placeholderParams("...slug")()).toEqual([{ slug: ["__rnn__"] }]);
    expect(placeholderParams("[...opt]")()).toEqual([{ opt: [] }, { opt: ["__rnn__"] }]);
  });
});
