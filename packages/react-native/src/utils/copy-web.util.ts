import { cpSync, existsSync, readdirSync, renameSync, rmSync } from "node:fs";
import { join, resolve } from "node:path";

import { ROUTE_TABLE_FILE } from "../consts/route.const";

/**
 * Copies the web export into the app (`target` is an `inlayer-www` folder). `x.inlayer.html` replaces
 * `x.html` on the way, and no `.inlayer.html` file ships (spec/WEB-BUILD.md).
 */
export function copyWeb(projectRoot: string, webDir: string, target: string) {
  const source = resolve(projectRoot, webDir);
  if (!existsSync(join(source, ROUTE_TABLE_FILE))) {
    throw new Error(
      `@inlayer/react-native: ${source} has no ${ROUTE_TABLE_FILE}. Run \`inlayer build\` in the web app first.`,
    );
  }
  rmSync(target, { recursive: true, force: true });
  cpSync(source, target, { recursive: true });
  for (const file of readdirSync(target, { recursive: true, encoding: "utf8" })) {
    if (file.endsWith(".inlayer.html")) {
      renameSync(join(target, file), join(target, file.replace(/\.inlayer\.html$/, ".html")));
    }
  }
}
