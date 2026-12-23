# Building the web app for inlayer

The web build is the same for every host. `inlayer build`, from `@inlayer/web`, builds the web app and
writes `_inlayer/routes.json` (and `_inlayer/contract.json` when there is a contract) into the export.
The host then bundles the export in its `inlayer-www` folder.

## The inlayer switch

One switch marks a build as being for inlayer: the `INLAYER=1` environment variable. `inlayer build` sets it
for the build it runs, and the bundler integrations (`@inlayer/web/next`, `@inlayer/web/vite`) read it.
There is no second way to turn it on.

## `.inlayer.*` file variants

The same web code runs in a plain browser and inside an app. In an inlayer build:

- **Modules.** An import without an extension, such as `./api`, resolves to `api.inlayer.tsx`,
  `api.inlayer.ts`, `api.inlayer.jsx`, `api.inlayer.js` or `api.inlayer.mjs` first, then to the usual files.
  An import that names its extension (`./api.ts`) is never swapped. A browser build ignores the
  `.inlayer.*` files.
- **HTML.** When the export is copied into `inlayer-www`, `x.inlayer.html` replaces `x.html`, and no
  `.inlayer.html` file ships. This is for static and single-page apps; Next pages come from components
  and use the module variants.

In a plain browser, `@inlayer/web` reports `available === false`, and every call fails at once with
`UNAVAILABLE` (see `RPC.md`), so code that skips the variant files still works.
