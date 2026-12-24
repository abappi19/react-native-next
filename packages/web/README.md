# @inlayer/web

The web side of inlayer. Your web app imports it to call the native app it runs in, to answer the
app's calls, and to build a static export the app can bundle. The same code runs in a plain browser,
where the bridge reports that it isn't available.

It has no dependencies. The native side is a host package such as `@inlayer/react-native`.

## Install

```sh
npm install @inlayer/web
```

## Define the contract

One type lists the methods each side implements. Keep it in `bridge.ts` with the page's side of the
bridge (below). The native app imports the type from the same file with `import type`, and
`inlayer build --contract bridge.ts` reads it from there.

```ts
// bridge.ts
import { inlayer } from "@inlayer/web";
import type { InlayerContract } from "@inlayer/web";

export type AppBridge = InlayerContract<{
  native: {
    getUser(id: string): Promise<{ name: string }>;
    track(event: string): Promise<void>;
  };
  web: {
    cartCount(): Promise<number>;
    showBanner(text: string): Promise<void>;
  };
}>;
```

`native` runs in the app and `web` runs in the page. Every method returns a promise, and the type
checker rejects one that doesn't. You never declare a `$` method, because the caller gets a `$` twin of
every method. `bridge.native.getUser("42")` waits for the answer, and `bridge.native.$getUser("42")`
sends the same call without waiting. A `$` call returns `void`, gets no reply (not even an error) and
never times out. A contract key that starts with `$` is a type error.

## Connect the page

In the same `bridge.ts`, call `inlayer` with the page's handlers and export the result:

```ts
// bridge.ts, below the contract
export const bridge = inlayer<AppBridge>({
  web: {
    cartCount: async () => cart.length,
    showBanner: (text) => showBanner(text),
  },
});
```

Other files call the app through it:

```ts
import { bridge } from "./bridge";

const user = await bridge.native.getUser("42");
bridge.native.$track("opened");
```

Every page has to load `bridge.ts`, because the app holds its calls to the page until `inlayer` runs,
and in-app navigation needs it. In a Next.js App Router app the root layout is a server component,
so import the bridge from a small client component and render that in the layout:

```tsx
// app/inlayer-bridge.tsx
"use client";
import "../bridge";

export function InlayerBridge() {
  return null;
}
```

```tsx
// app/layout.tsx
import { InlayerBridge } from "./inlayer-bridge";

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>
        <InlayerBridge />
        {children}
      </body>
    </html>
  );
}
```

During the static export `inlayer` runs on the server too, where it returns a bridge that isn't
available, so nothing breaks.

A missing or extra handler in `web` is a type error. Calls reject with an `InlayerError` whose `code`
is one of:

| Code             | When                                                                         |
| ---------------- | ---------------------------------------------------------------------------- |
| `UNKNOWN_METHOD` | The other side has no handler for the method                                 |
| `FORBIDDEN`      | The app refused the call: it came from another origin or a frame in the page |
| `HANDLER_FAILED` | The handler threw. `message` is its error message                            |
| `VERSION`        | The two sides speak different protocol versions                              |
| `TIMEOUT`        | No answer within `timeoutMs` (30 seconds by default)                         |
| `UNAVAILABLE`    | The page isn't running inside an app                                         |

In a plain browser, `available` (exported, and on the bridge) is `false`, calls reject at once with
`UNAVAILABLE`, and `$` calls do nothing.

## Build for the app

An inlayer build is any build with `INLAYER=1` in the environment. `inlayer build` sets it for you.

### Next.js

```ts
// next.config.ts
import type { NextConfig } from "next";
import { withInlayer } from "@inlayer/web/next";

const nextConfig: NextConfig = {};

export default withInlayer(nextConfig);
```

In an inlayer build, `withInlayer` switches to a static export with unoptimized images and adds the
`.inlayer.*` extensions for webpack and Turbopack. It also gives webpack's build cache its own
name, so a browser build and an inlayer build in the same folder never reuse each other's modules.
Every other build gets your config unchanged.

Each App Router page with a dynamic segment exports one placeholder page, which the app serves for
every value:

```ts
// app/items/[id]/page.tsx
import { placeholderParams } from "@inlayer/web/next";

export const generateStaticParams = placeholderParams("id"); // "...slug" for [...slug], "[...opt]" for [[...opt]]
```

Then build:

```sh
npx inlayer build next --contract bridge.ts
```

### Vite

```js
// vite.config.js
import { inlayer } from "@inlayer/web/vite";

export default { plugins: [inlayer()] };
```

```sh
npx inlayer build spa --contract src/bridge.ts
```

### Static sites

```sh
npx inlayer build static --skip-build --out site
```

## Files that only the app build uses

In an inlayer build, an import without an extension, such as `./platform`, finds
`platform.inlayer.tsx`, `.inlayer.ts`, `.inlayer.jsx`, `.inlayer.js` or `.inlayer.mjs` before the
plain file. A browser build never sees those files. An import that names its extension
(`./platform.ts`) is never swapped.

```ts
// platform.ts
export async function platformName(): Promise<string> {
  return "web browser";
}

// platform.inlayer.ts
import { bridge } from "./bridge";

export const platformName = (() =>
  bridge.native.getPlatform()) satisfies typeof import("./platform").platformName;
```

The `satisfies` line keeps the two files' exports in step. For HTML, `index.inlayer.html` replaces
`index.html` in a Vite build, and the host swaps any `x.inlayer.html` for `x.html` when it copies the
export into the app.

### Moving code that uses a package

Variants swap only your own relative imports, never a package import such as `some-sdk`. To change
what a package does in the app, put every use of it behind one file of your own, and give that file
a variant:

```ts
// storage.ts: the browser build
import { get, set } from "some-sdk";
export const storage = { get, set };

// storage.inlayer.ts: the app build
import { bridge } from "./bridge";
export const storage = {
  get: (key: string) => bridge.native.getItem(key),
  set: (key: string, value: string) => bridge.native.setItem(key, value),
} satisfies typeof import("./storage").storage;
```

The rest of the code imports `./storage` and never the package.

### Events from the app

For events the app pushes to the page (battery level, push messages), add one method to `web` and fan
it out in the page:

```ts
// bridge.ts
web: { event(name: string, data: unknown): Promise<void> }

// events.ts
const listeners = new Map<string, Set<(data: unknown) => void>>();

export function on(name: string, listener: (data: unknown) => void) {
  const set = listeners.get(name) ?? new Set();
  listeners.set(name, set.add(listener));
  return () => void set.delete(listener);
}

export const event = (name: string, data: unknown) =>
  listeners.get(name)?.forEach((listener) => listener(data));
```

Pass `event` in `web` when you call `inlayer`, and the app sends with `bridge.web.$event("battery", 80)`,
which doesn't wait for the page.
`on` returns a function that removes the listener, so it can be an effect's cleanup:
`useEffect(() => on("battery", setLevel), [])`.

## Camera, microphone and cookies

The page runs in a secure context on both platforms, so `crypto.subtle` works. Two things differ from
a browser on iOS, where the page is served on a custom scheme:

- There are no cookies. Keep state in `localStorage` or `IndexedDB`, or ask the app.
- The app needs `NSCameraUsageDescription` and `NSMicrophoneUsageDescription` in its `Info.plist`
  before the page uses the camera or microphone, and without them WebKit may hide
  `navigator.mediaDevices`. Without `getUserMedia`, take photos with
  `<input type="file" accept="image/*" capture>`, or add a method to the contract that the app
  implements with its own camera code:

  ```ts
  native: { takePhoto(): Promise<string> } // the app returns a data URL or a file path
  ```

On both platforms, `getUserMedia` works when the host's media policy allows it. See "Secure context
and device access" in `spec/ROUTES.md`.

## CORS

Requests to your API from the app carry `Origin: inlayer://localhost` on iOS and
`Origin: https://inlayer.localhost` on Android. Add both to the API's allowed origins as exact strings.
A rule that only allows hosts named `localhost` matches the iOS one and not the Android one. See "CORS:
origins your API must allow" in `spec/ROUTES.md`.

## CLI

```
inlayer build <next|spa|static> [--out <dir>] [--csp <policy>] [--contract <file>] [--skip-build]
```

| Option         | Default                     | What it does                                                         |
| -------------- | --------------------------- | -------------------------------------------------------------------- |
| `next`         |                             | Runs `next build`, then builds the route table from Next's manifest  |
| `spa`          |                             | Runs `npm run build`; unknown paths get `index.html`                 |
| `static`       |                             | Runs `npm run build`; unknown paths get `404.html`                   |
| `--out`        | `out` for next, else `dist` | The export folder                                                    |
| `--csp`        | the policy below            | The Content Security Policy sent with every HTML page                |
| `--contract`   |                             | Writes `_inlayer/contract.json` with the method names from this file |
| `--skip-build` |                             | Uses the export already on disk                                      |

It writes `_inlayer/routes.json` into the export. It exits with 1 when the export is missing or a
dynamic page wasn't exported, and with 2 on bad usage.

### Content Security Policy

Every HTML page is served with this policy unless you pass `--csp`:

```
default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob: https:; font-src 'self' data:; connect-src 'self' https: wss:; worker-src 'self' blob:; frame-ancestors 'none'
```

`--csp` replaces the whole policy, so start from this one and add what the app needs. For
WebAssembly, add `'wasm-unsafe-eval'` to `script-src`. For scripts from a CDN, add its origin:

```sh
npx inlayer build next --csp "default-src 'self'; script-src 'self' 'unsafe-inline' 'wasm-unsafe-eval' https://cdn.example.com; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob: https:; font-src 'self' data:; connect-src 'self' https: wss:; worker-src 'self' blob:; frame-ancestors 'none'"
```

## Sharing the contract between repos

When the web app and the native app live in different repos, publish the contract as a small types
package, or emit it and copy the file:

```sh
npx tsc bridge.ts --declaration --emitDeclarationOnly --outDir types
```

## Protocol

The bridge protocol, the route table and the build rules are in `spec/` in the repo. Every host
follows them.
