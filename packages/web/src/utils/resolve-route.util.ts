import type { Resolution, RouteTable } from "../types/route.type.js";

// Requests for an exported page's own files: the HTML, the RSC payload and the segment prefetches.
const PAGE_SUFFIX = /^(.*?)(\.html|\.txt|\/__next\.[^/]*\.txt)$/;
// A substituted value is written into HTML and JSON strings, so it may only hold URL-safe characters.
const SAFE_VALUE = /^[A-Za-z0-9._~%/-]+$/;

/**
 * Maps a request path to the exported file that serves it. The Swift and Kotlin ports follow this
 * line by line and run against the same fixtures (`spec/fixtures/routes`).
 */
export function resolveRoute(
  pathname: string,
  table: RouteTable,
  isFile: (path: string) => boolean,
): Resolution {
  let path = pathname.length > 1 ? pathname.replace(/\/+$/, "") : "/";
  if (path !== "/" && isFile(path)) return { file: path, status: 200 };
  if (path === "/") path = "/index";

  const suffixMatch = PAGE_SUFFIX.exec(path);
  const base = suffixMatch ? suffixMatch[1] : path;
  const suffixes = suffixMatch ? [suffixMatch[2]] : [".html", "/index.html"];

  for (const suffix of suffixes) {
    if (isFile(base + suffix)) return { file: base + suffix, status: 200 };
  }

  for (const route of table.routes) {
    const match = new RegExp(route.regex).exec(base === "/index" ? "/" : base);
    if (!match) continue;
    const value = match[1];
    const file = value === undefined ? route.emptyFile : route.file;
    if (!file) continue;
    for (const suffix of suffixes) {
      if (!isFile(file + suffix)) continue;
      const swap = route.substitute && value !== undefined && SAFE_VALUE.test(value);
      return { file: file + suffix, status: 200, ...(swap && { value }) };
    }
  }

  if (table.fallback && !/\.[^/]*$/.test(path) && isFile(table.fallback)) {
    return { file: table.fallback, status: 200 };
  }
  return { file: "/404.html", status: 404 };
}
