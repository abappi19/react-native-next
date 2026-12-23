import { describe, expect, it } from "vitest";

import fixture from "../../../fixtures/resolve-route.json";
import type { RouteTable } from "../../types/route.type";
import { buildRouteTable } from "../build-route-table.util";
import { resolveRoute } from "../resolve-route.util";

const files = new Set(fixture.files);
const isFile = (path: string) => files.has(path);
const table = fixture.table as RouteTable;

describe("resolveRoute", () => {
  it.each(fixture.cases)("$path", ({ path, file, status, ...rest }) => {
    const value = "value" in rest ? rest.value : undefined;
    expect(resolveRoute(path, table, isFile)).toEqual({ file, status, ...(value && { value }) });
  });
});

describe("buildRouteTable", () => {
  it("builds the table the fixture was exported with", () => {
    expect(buildRouteTable(fixture.manifest, isFile, table.csp)).toEqual({ table, missing: [] });
  });

  it("reports a dynamic page that wasn't exported", () => {
    const { missing } = buildRouteTable(
      [{ page: "/users/[id]", regex: "^/users/([^/]+?)(?:/)?$" }],
      isFile,
    );
    expect(missing).toEqual(["/users/[id]"]);
  });

  it("doesn't swap values on a page with several dynamic segments", () => {
    const page = "/a/[x]/b/[y]";
    const { table: built } = buildRouteTable(
      [{ page, regex: "^/a/([^/]+?)/b/([^/]+?)(?:/)?$" }],
      (path) => path === "/a/__rnn__/b/__rnn__.html",
    );
    expect(built.routes[0]?.substitute).toBe(false);
  });
});
