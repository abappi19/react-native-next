# @inlayer/web

## 0.2.0

### Minor Changes

- 727b2c2: Every contract method gets a `$` twin that doesn't wait.

  - Declare each method once, with its plain name and a promise return: `track(event: string): Promise<void>`
  - Callers get `$name` for every method on both sides: `bridge.native.$getUser("1")` and `bridge.web.$cartCount()` send without waiting and return `void`
  - Handlers implement the plain name only. A `$track` signal runs the `track` handler, drops its result and never sends an error back
  - A contract key that starts with `$` is now a type error, and `contract.json` lists plain names
  - Migration: remove the `$` methods from your contract (declare them as plain methods that return a promise), rename their handlers to the plain name, and call `$name` wherever you don't want to wait

## 0.1.0

### Minor Changes

- df4da89: First release of the web side of inlayer.

  - `inlayer<Contract>({ web })` connects a page to the app it runs in: typed calls to the app through `native`, handlers the app can call, and `$` methods that send without waiting
  - `InlayerContract` checks the contract: `$` methods return `void`, every other method returns a promise, and a missing or extra handler is a type error
  - In a plain browser `available` is false and calls fail at once with `UNAVAILABLE`
  - `withInlayer` and `placeholderParams` from `@inlayer/web/next` turn a Next.js app into a static export that serves every dynamic route; `withInlayer` takes Next's own `NextConfig` type, as in create-next-app's `next.config.ts`
  - `inlayer()` from `@inlayer/web/vite` for Vite builds
  - `.inlayer.*` files replace their plain siblings in an inlayer build, with Next (webpack and Turbopack) and Vite
  - `inlayer build <next|spa|static>` CLI writes the route table and, with `--contract`, the contract file the hosts read
  - An inlayer build keeps its own webpack cache, so browser and inlayer builds in one folder don't mix
  - The default Content Security Policy allows `blob:` workers; `--csp` replaces it
