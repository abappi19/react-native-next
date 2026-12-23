import { createRequire } from "node:module";
import { join, resolve } from "node:path";

export type ContractNames = { native: string[]; web: string[] };

/**
 * Reads the method names from the first exported type in `file` that has `native` and `web`. Uses
 * the project's own TypeScript, which only `inlayer build --contract` needs.
 */
export function readContract(file: string, cwd = process.cwd()): ContractNames {
  const ts: typeof import("typescript") = createRequire(join(cwd, "package.json"))("typescript");
  const path = resolve(cwd, file);
  const program = ts.createProgram([path], { strict: true, skipLibCheck: true, noEmit: true });
  const checker = program.getTypeChecker();
  const source = program.getSourceFile(path);
  const module = source && checker.getSymbolAtLocation(source);
  if (!source || !module) throw new Error(`Can't read ${file}`);
  for (const symbol of checker.getExportsOfModule(module)) {
    const type = checker.getDeclaredTypeOfSymbol(symbol);
    const native = type.getProperty("native");
    const web = type.getProperty("web");
    if (!native || !web) continue;
    const names = (side: import("typescript").Symbol) =>
      checker
        .getTypeOfSymbolAtLocation(side, source)
        .getProperties()
        .map((method) => method.name)
        .sort();
    return { native: names(native), web: names(web) };
  }
  throw new Error(`${file} exports no type with \`native\` and \`web\``);
}
