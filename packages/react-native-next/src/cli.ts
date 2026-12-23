#!/usr/bin/env node
import { spawnSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, statSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";

import { BUILD_ENV } from "./consts/env.const";
import { ROUTE_TABLE_FILE } from "./consts/route.const";
import { buildRouteTable } from "./utils/build-route-table.util";

const USAGE = "Usage: react-native-next build [--skip-next] [--csp <policy>]";

function main(args: string[]): number {
  if (args[0] !== "build") {
    console.error(USAGE);
    return 2;
  }
  const cwd = process.cwd();
  if (!args.includes("--skip-next")) {
    const next = spawnSync("npx", ["next", "build"], {
      cwd,
      stdio: "inherit",
      env: { ...process.env, [BUILD_ENV]: "1" },
    });
    if (next.status !== 0) return next.status ?? 1;
  }

  const out = join(cwd, "out");
  const manifestPath = join(cwd, ".next", "routes-manifest.json");
  if (!existsSync(join(out, "index.html")) || !existsSync(manifestPath)) {
    console.error(
      "No static export in ./out. Wrap next.config with withReactNativeNext and run this in the Next app.",
    );
    return 1;
  }
  const manifest = JSON.parse(readFileSync(manifestPath, "utf8"));
  const isFile = (path: string) =>
    existsSync(join(out, path)) && statSync(join(out, path)).isFile();
  const cspIndex = args.indexOf("--csp");
  const { table, missing } = buildRouteTable(
    manifest.dynamicRoutes ?? [],
    isFile,
    cspIndex > 0 ? args[cspIndex + 1] : undefined,
  );
  if (missing.length) {
    console.error(`These dynamic pages weren't exported: ${missing.join(", ")}`);
    console.error(
      "Add `export const generateStaticParams = placeholderParams(...)` to each (from react-native-next/next).",
    );
    return 1;
  }
  const tablePath = join(out, ROUTE_TABLE_FILE);
  mkdirSync(dirname(tablePath), { recursive: true });
  writeFileSync(tablePath, `${JSON.stringify(table, null, 2)}\n`);
  console.log(`Wrote ${ROUTE_TABLE_FILE} with ${table.routes.length} dynamic routes.`);
  return 0;
}

process.exitCode = main(process.argv.slice(2));
