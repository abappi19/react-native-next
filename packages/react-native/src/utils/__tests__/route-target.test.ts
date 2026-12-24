import { describe, expect, it } from "vitest";

import { routeTarget } from "../route-target.util";

const origin = "inlayer://localhost";
const rules = [
  { match: /^\/scan/, target: "native" as const },
  { match: /^\/help/, target: "external" as const },
];

describe("routeTarget", () => {
  it.each([
    [`${origin}/items/1`, "web", "/items/1"],
    [origin, "web", "/"],
    [`${origin}/scan/qr`, "native", "/scan/qr"],
    [`${origin}/help`, "external", "/help"],
    ["https://example.com/", "external", "https://example.com/"],
    ["inlayer://localhost.evil/", "external", "inlayer://localhost.evil/"],
    ["about:blank", "web", "about:blank"],
  ])("%s goes to %s", (url, target, path) => {
    expect(routeTarget(url, origin, rules)).toEqual({ target, path });
  });
});
