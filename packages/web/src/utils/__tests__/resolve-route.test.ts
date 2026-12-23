import { describe, expect, it } from "vitest";

import next from "../../../../../spec/fixtures/routes/next.json" with { type: "json" };
import spa from "../../../../../spec/fixtures/routes/spa.json" with { type: "json" };
import staticSite from "../../../../../spec/fixtures/routes/static.json" with { type: "json" };
import type { RouteTable } from "../../types/route.type.js";
import { buildRouteTable } from "../build-route-table.util.js";
import { resolveRoute } from "../resolve-route.util.js";

type Fixture = {
  files: string[];
  table: unknown;
  cases: { path: string; file: string; status: number; value?: string }[];
};

describe.each([
  ["next", next],
  ["spa", spa],
  ["static", staticSite],
] as [string, Fixture][])("resolveRoute: %s", (_, fixture) => {
  const files = new Set(fixture.files);
  it.each(fixture.cases)("$path", ({ path, file, status, value }) => {
    expect(resolveRoute(path, fixture.table as RouteTable, (p) => files.has(p))).toEqual({
      file,
      status,
      ...(value && { value }),
    });
  });
});

describe("buildRouteTable", () => {
  const files = new Set(next.files);
  const isFile = (path: string) => files.has(path);

  it("builds the table the fixture was exported with", () => {
    expect(buildRouteTable(next.manifest, isFile, next.table.csp)).toEqual({
      table: next.table,
      missing: [],
    });
  });

  it("reports a dynamic page that wasn't exported", () => {
    const { missing } = buildRouteTable(
      [{ page: "/users/[id]", regex: "^/users/([^/]+?)(?:/)?$" }],
      isFile,
    );
    expect(missing).toEqual(["/users/[id]"]);
  });

  it("doesn't swap values on a page with several dynamic segments", () => {
    const { table } = buildRouteTable(
      [{ page: "/a/[x]/b/[y]", regex: "^/a/([^/]+?)/b/([^/]+?)(?:/)?$" }],
      (path) => path === "/a/__inlayer__/b/__inlayer__.html",
    );
    expect(table.routes[0]?.substitute).toBe(false);
  });
});
