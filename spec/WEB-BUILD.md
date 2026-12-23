# Building the web app for inlaid

The web build is the same for every host. `inlaid build`, from `@inlaid/web`, builds the web app and
writes `_inlaid/routes.json` (and `_inlaid/contract.json` when there is a contract) into the export.
The host then bundles the export in its `inlaid-www` folder.

## The inlaid switch

One switch marks a build as being for inlaid: the `INLAID=1` environment variable. `inlaid build` sets it
for the build it runs, and the bundler integrations (`@inlaid/web/next`, `@inlaid/web/vite`) read it.
There is no second way to turn it on.

## `.inlaid.*` file variants

The same web code runs in a plain browser and inside an app. In an inlaid build:

- **Modules.** An import without an extension, such as `./api`, resolves to `api.inlaid.tsx`,
  `api.inlaid.ts`, `api.inlaid.jsx`, `api.inlaid.js` or `api.inlaid.mjs` first, then to the usual files.
  An import that names its extension (`./api.ts`) is never swapped. A browser build ignores the
  `.inlaid.*` files.
- **HTML.** When the export is copied into `inlaid-www`, `x.inlaid.html` replaces `x.html`, and no
  `.inlaid.html` file ships. This is for static and single-page apps; Next pages come from components
  and use the module variants.

In a plain browser, `@inlaid/web` reports `available === false`, and every call fails at once with
`UNAVAILABLE` (see `RPC.md`), so code that skips the variant files still works.
