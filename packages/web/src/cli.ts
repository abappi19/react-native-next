#!/usr/bin/env node
import { spawnSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, statSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { parseArgs } from "node:util";

import { BUILD_ENV } from "./consts/build.const.js";
import { CONTRACT_FILE, DEFAULT_CSP, PLACEHOLDER, ROUTE_TABLE_FILE } from "./consts/route.const.js";
import type { RouteTable } from "./types/route.type.js";
import { buildRouteTable } from "./utils/build-route-table.util.js";
import { readContract } from "./utils/read-contract.util.js";

const USAGE =
  "Usage: inlayer build <next|spa|static> [--out <dir>] [--csp <policy>] [--contract <file>] [--skip-build]";
const ADAPTERS = ["next", "spa", "static"];

function write(out: string, file: string, data: unknown) {
  mkdirSync(dirname(join(out, file)), { recursive: true });
  writeFileSync(join(out, file), `${JSON.stringify(data, null, 2)}\n`);
}

function main(argv: string[]): number {
  let parsed;
  try {
    parsed = parseArgs({
      args: argv,
      allowPositionals: true,
      options: {
        out: { type: "string" },
        csp: { type: "string", default: DEFAULT_CSP },
        contract: { type: "string" },
        "skip-build": { type: "boolean", default: false },
      },
    });
  } catch {
    parsed = undefined;
  }
  const [command, adapter] = parsed?.positionals ?? [];
  if (!parsed || command !== "build" || !adapter || !ADAPTERS.includes(adapter)) {
    console.error(USAGE);
    return 2;
  }
  const { values } = parsed;
  const cwd = process.cwd();

  if (!values["skip-build"]) {
    const [cmd, ...args] = adapter === "next" ? ["npx", "next", "build"] : ["npm", "run", "build"];
    const env = { ...process.env, [BUILD_ENV]: "1" };
    const run = spawnSync(cmd!, args, { cwd, stdio: "inherit", env });
    if (run.status !== 0) return run.status ?? 1;
  }

  const out = join(cwd, values.out ?? (adapter === "next" ? "out" : "dist"));
  if (!existsSync(join(out, "index.html"))) {
    console.error(`No index.html in ${out}. Build the web app first, or pass --out.`);
    return 1;
  }

  let table: RouteTable = { version: 1, placeholder: PLACEHOLDER, csp: values.csp, routes: [] };
  if (adapter === "spa") table.fallback = "/index.html";
  if (adapter === "next") {
    const manifest = join(cwd, ".next", "routes-manifest.json");
    if (!existsSync(manifest)) {
      console.error(
        "No .next/routes-manifest.json. Wrap next.config with withInlayer and run this in the Next app.",
      );
      return 1;
    }
    const isFile = (path: string) =>
      existsSync(join(out, path)) && statSync(join(out, path)).isFile();
    const routes = JSON.parse(readFileSync(manifest, "utf8")).dynamicRoutes ?? [];
    const built = buildRouteTable(routes, isFile, values.csp);
    if (built.missing.length) {
      console.error(`These dynamic pages weren't exported: ${built.missing.join(", ")}`);
      console.error(
        "Add `export const generateStaticParams = placeholderParams(...)` to each (from @inlayer/web/next).",
      );
      return 1;
    }
    table = built.table;
  }

  write(out, ROUTE_TABLE_FILE, table);
  console.log(`Wrote ${ROUTE_TABLE_FILE} with ${table.routes.length} dynamic routes.`);
  if (values.contract) {
    write(out, CONTRACT_FILE, { version: 1, ...readContract(values.contract, cwd) });
    console.log(`Wrote ${CONTRACT_FILE}.`);
  }
  return 0;
}

process.exitCode = main(process.argv.slice(2));
