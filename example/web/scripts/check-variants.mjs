// Builds the site browser, inlayer, then browser again in one folder, with Turbopack and with
// webpack, and checks which platform module each build used: platform.ts in the browser build,
// platform.inlayer.ts in the app. Building in turn catches a cache that mixes the two.
import { execFileSync } from "node:child_process";
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";

const chunks = () => {
  const dir = join(".next", "static", "chunks");
  return readdirSync(dir, { recursive: true, encoding: "utf8" })
    .filter((file) => file.endsWith(".js"))
    .map((file) => readFileSync(join(dir, file), "utf8"))
    .join("\n");
};

let failed = false;
for (const bundler of ["--turbopack", "--webpack"]) {
  for (const inlayer of [false, true, false]) {
    const env = { ...process.env, INLAYER: inlayer ? "1" : "0" };
    execFileSync("npx", ["next", "build", bundler], { env, stdio: "ignore" });
    const code = chunks();
    const used = code.includes("getPlatform")
      ? "platform.inlayer.ts"
      : code.includes("web browser")
        ? "platform.ts"
        : "neither";
    const want = inlayer ? "platform.inlayer.ts" : "platform.ts";
    console.log(`${bundler.slice(2)} ${inlayer ? "inlayer" : "browser"} build: ${used}`);
    if (used !== want) failed = true;
  }
}
process.exitCode = failed ? 1 : 0;
