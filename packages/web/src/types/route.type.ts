export type RouteEntry = {
  /** Next's page path, for example `/items/[id]`. */
  page: string;
  /** Next's own regex for the page, from `routes-manifest.json`. */
  regex: string;
  /** Exported file path (no extension) served for a match. */
  file: string;
  /** For an optional catch-all, the file served when the segment is absent. */
  emptyFile?: string;
  /** True when the file holds the placeholder, which is swapped for the matched value. */
  substitute: boolean;
};

export type RouteTable = {
  version: 1;
  placeholder: string;
  csp: string;
  routes: RouteEntry[];
  /** File served for a path that matches nothing, for a single-page app. */
  fallback?: string;
};

export type Resolution = {
  /** Exported file to serve, relative to the web root, starting with `/`. */
  file: string;
  status: 200 | 404;
  /** Value to put in place of the placeholder in HTML and RSC files. */
  value?: string;
};
