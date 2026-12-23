import { DEFAULT_CSP, PLACEHOLDER } from "../consts/route.const.js";
import type { RouteEntry, RouteTable } from "../types/route.type.js";

type ManifestRoute = { page: string; regex: string };

const DYNAMIC_SEGMENT = /\[\[\.\.\.[^\]]+\]\]|\[\.\.\.[^\]]+\]|\[[^\]]+\]/g;
const OPTIONAL_TAIL = /\/\[\[\.\.\.[^\]]+\]\]$/;

/**
 * Builds the route table from Next's `routes-manifest.json` dynamic routes and the exported files.
 * App Router pages are exported once with the placeholder as their param; Pages Router pages keep
 * their `[param].html` name. A dynamic route with neither is reported in `missing`.
 */
export function buildRouteTable(
  dynamicRoutes: ManifestRoute[],
  isFile: (path: string) => boolean,
  csp = DEFAULT_CSP,
): { table: RouteTable; missing: string[] } {
  const routes: RouteEntry[] = [];
  const missing: string[] = [];
  for (const { page, regex } of dynamicRoutes) {
    const placeholderFile = page.replace(DYNAMIC_SEGMENT, PLACEHOLDER);
    const emptyFile = OPTIONAL_TAIL.test(page)
      ? page.replace(OPTIONAL_TAIL, "") || "/index"
      : undefined;
    if (isFile(`${placeholderFile}.html`)) {
      // ponytail: one swapped value per page; pages with several dynamic segments keep the
      // placeholder and read the real values with usePathname. Number the placeholders to lift this.
      const substitute = (page.match(DYNAMIC_SEGMENT) ?? []).length === 1;
      routes.push({ page, regex, file: placeholderFile, emptyFile, substitute });
    } else if (isFile(`${page}.html`)) {
      routes.push({ page, regex, file: page, emptyFile: emptyFile && page, substitute: false });
    } else {
      missing.push(page);
    }
  }
  return { table: { version: 1, placeholder: PLACEHOLDER, csp, routes }, missing };
}
