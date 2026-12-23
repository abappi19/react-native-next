# Routing

Serving the exported web app and resolving every path to the right file.

- [x] iOS serves the export through a URL scheme handler on `rnn://localhost`
- [x] Android serves it through request interception on `https://rnn.localhost`
- [x] Files are read straight from the app bundle or assets, with no copy at startup
- [x] Static pages, `[id]`, `[...slug]` and `[[...opt]]` resolve, in Next's own order
- [x] App Router dynamic pages are exported once with a placeholder, which is swapped for the real value in the HTML and RSC payloads
- [x] RSC payloads and segment prefetches resolve like their pages, so client navigation works
- [x] Unknown paths get `404.html` with status 404
- [x] HTML responses carry a Content Security Policy, set at build time
- [x] Deep links open a path on a cold start and move the page in place when the app is running
- [x] Android back and the ref's `goBack` walk the web history; the iOS swipe-back gesture is on
- [x] Rules send paths to a native screen or the system browser
- [ ] Downloaded web bundles that replace the bundled one (planned for v2)

## What the design turns on

**URLs look the same as on the web.** The page lives at `/items/123` on its own origin, not at a file path, so Next's router, `Link` and `usePathname` work unchanged and no base path is needed.

**Next's manifest decides the routes.** The build step copies the regexes from `routes-manifest.json`, so dynamic routes match the same way and in the same order as on a server.

**One resolver, three ports.** TypeScript is the reference; Swift and Kotlin follow it line by line and run against the same fixtures.

## Won't do

- **A local HTTP server.** Its port changes per launch, which moves the origin and loses storage, it needs cleartext traffic, and other apps can reach it.
- **Server features.** Middleware, API routes, Server Actions and ISR need a server; a static export can't run them.
