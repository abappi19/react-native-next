# react-native-next

Runs a Next.js app inside a React Native app. The app ships the web build in its bundle, serves every route of it on a fixed origin, including dynamic, catch-all and optional catch-all routes, and gives the page typed access to native functions. Your web code keeps using Next's `Link` and `router` as it is.

- Every path loads the right page: `/items/123`, `/docs/a/b`, `/shop`, a reload on any of them, and a deep link straight into one.
- Client-side navigation works as on the web, because URLs look the same as on the web (`/items/123`, with no file paths or base path).
- Android back and the iOS swipe go back through the web app's history.
- The page calls native functions through a typed bridge. Only the app's own origin may call, and only the functions you list.
- No local server and no cleartext traffic. iOS serves the files through a URL scheme handler, Android through request interception on a secure origin.

## Requirements

- Expo SDK 55 or later (or React Native with Expo Modules), iOS 16.4+, Android 7+.
- Next.js 15 or 16, App Router or Pages Router.
- The react-native-webview fork with request interception, installed under the `react-native-webview` name. See [Install](#install).

## Install

```sh
npm install react-native-next
```

react-native-next needs two small native hooks that the stock react-native-webview doesn't have: a URL scheme handler registry on iOS and request interception on Android. They live in [abappi19/react-native-webview](https://github.com/abappi19/react-native-webview), whose [`FORK-CHANGES.md`](https://github.com/abappi19/react-native-webview/blob/react-native-webview-3783-request-interception/FORK-CHANGES.md) lists every difference from upstream. Install it under the `react-native-webview` name, so every library in the app uses the same copy:

```json
{
  "dependencies": {
    "react-native-webview": "npm:@abappi19/react-native-webview@<version>"
  }
}
```

The fork isn't on npm yet. Until it is, point the example app at a local checkout with `RNN_WEBVIEW_PATH` (see [Example](#example)).

## Set up the Next app

Wrap the config. Web builds and `next dev` are left unchanged; the app build switches to a static export with unoptimized images.

```js
// next.config.mjs
import { withReactNativeNext } from "react-native-next/next";

export default withReactNativeNext({
  // your config
});
```

App Router pages with a dynamic segment export one placeholder page, which the app fills with the real value at load time. Name the segment as the folder spells it:

```tsx
// app/items/[id]/page.tsx
import { placeholderParams } from "react-native-next/next";

export const generateStaticParams = placeholderParams("id"); // "...slug" for [...slug], "[...opt]" for [[...opt]]
```

The function returns nothing outside the app build. If the page already lists its own params, add the placeholder to them. Pages Router pages need nothing.

Put `NativeBridge` once in the root layout (and in `pages/_app` if you use the Pages Router). It connects every page to the app, so a deep link can move the page and uncaught errors reach `onWebError`. It renders nothing, and does nothing in a browser.

```tsx
// app/layout.tsx
import { NativeBridge } from "react-native-next/web";

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>
        <NativeBridge />
        {children}
      </body>
    </html>
  );
}
```

Build the web app for the native app:

```sh
npx react-native-next build
```

This runs `next build` and writes `out/_rnn/routes.json`, the table the app uses to match paths. Options:

| Flag             | What it does                                                          |
| ---------------- | --------------------------------------------------------------------- |
| `--skip-next`    | Uses the existing `out/` and `.next/` instead of running `next build` |
| `--csp <policy>` | Content Security Policy sent with every HTML page (default below)     |

It exits with 1 when `out/` is missing or a dynamic page wasn't exported, and lists those pages.

## Set up the native app

Add the config plugin with the path to the export. It copies the files into the iOS bundle and the Android assets at prebuild, so run `npx expo prebuild` again after a new web build.

```json
{
  "expo": {
    "plugins": [["react-native-next", { "webDir": "../web/out" }]]
  }
}
```

Show the web app:

```tsx
import { NextView } from "react-native-next";

const handlers = {
  getPlatform: () => Platform.OS,
};
export type NativeHandlers = typeof handlers;

export function Screen({ path }: { path: string }) {
  return <NextView path={path} handlers={handlers} />;
}
```

### `NextView` props

`NextView` takes every react-native-webview prop except `source`, `onMessage` and `originWhitelist`, plus:

| Prop            | Type                                                           | What it does                                                                                             |
| --------------- | -------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `path`          | `string`                                                       | Path to open, default `/`. A later change navigates the page in place, which is how deep links reach it. |
| `handlers`      | `Record<string, function>`                                     | Native functions the page can call. Arguments and results must be JSON values.                           |
| `routes`        | `{ match: RegExp; target: "web" \| "native" \| "external" }[]` | Rules for paths the web app doesn't own, checked in order.                                               |
| `onNativeRoute` | `(path) => void`                                               | Called when a `native` rule matches.                                                                     |
| `onBridgeCall`  | `({ method, ms, error? }) => void`                             | Called after every bridge call, for logs and metrics.                                                    |
| `onWebError`    | `({ message, stack? }) => void`                                | Called with errors the page didn't catch.                                                                |
| `devServerUrl`  | `string`                                                       | In development, loads a Next dev server instead of the bundle, for example `http://localhost:3000`.      |

The ref has `emit(event, data)`, `goBack()` and `reload()`. `allowsBackForwardNavigationGestures` is on by default.

`bundleOrigin()` returns the origin the bundle is served from: `rnn://localhost` on iOS, `https://rnn.localhost` on Android.

### Routing rules

- A path on the app's origin loads in the web view unless a rule says otherwise.
- A URL on any other origin opens in the system browser unless a rule says otherwise.
- A `native` rule only sees full page loads, so use it for paths the web app doesn't have: a Next `Link` to a missing page falls back to a full load, which the rule catches. Frames inside the page are never redirected.

## Call native code from the page

```tsx
"use client";
import { isInApp, nativeBridge, onNativeEvent } from "react-native-next/web";

type NativeHandlers = { getPlatform: () => string };

const native = nativeBridge<NativeHandlers>();
if (isInApp()) native.getPlatform().then(console.log);

const stop = onNativeEvent("battery", (level) => console.log(level));
```

| Export                            | What it does                                                                                                    |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| `NativeBridge`                    | Component for the root layout that connects every page to the app.                                              |
| `nativeBridge<T>({ timeoutMs? })` | Returns an object whose methods call the app's handlers and return promises. The default timeout is 30 seconds. |
| `onNativeEvent(event, listener)`  | Listens for `emit(event, data)` from the app. Returns a function that stops listening.                          |
| `isInApp()`                       | True inside the app, false in a browser.                                                                        |
| `BridgeError`                     | The error calls reject with. `code` is one of the codes below.                                                  |

| Code             | When                                                      |
| ---------------- | --------------------------------------------------------- |
| `UNKNOWN_METHOD` | No handler has that name.                                 |
| `FORBIDDEN`      | The call came from a page that isn't on the app's origin. |
| `TIMEOUT`        | No reply within `timeoutMs`.                              |
| `HANDLER_FAILED` | The handler threw. The message is the handler's.          |
| `VERSION`        | The page and the app speak different protocol versions.   |
| `UNAVAILABLE`    | The page isn't running inside the app.                    |

## What's supported

| Next.js feature                                                           | In the app                                                         |
| ------------------------------------------------------------------------- | ------------------------------------------------------------------ |
| App Router and Pages Router pages                                         | Yes                                                                |
| Dynamic `[id]`, catch-all `[...slug]`, optional catch-all `[[...opt]]`    | Yes. App Router pages need `placeholderParams`.                    |
| Client navigation, prefetching, `useParams`, `usePathname`, `useRouter`   | Yes                                                                |
| Not-found pages                                                           | Yes, served with status 404                                        |
| `next/image`                                                              | Unoptimized                                                        |
| Middleware, API routes, Server Actions, ISR, rewrites, redirects, headers | No. A static export can't run them, and `next build` reports them. |
| Pages Router i18n routing                                                 | No                                                                 |

Known limits:

- On an App Router page with two or more dynamic segments, the page renders with the placeholder until the client reads the real values with `usePathname`.
- A catch-all value that the page renders as text during the build logs a React hydration warning, because the export and the client see different values. The page renders the right values.
- Values with characters other than letters, digits and `._~%/-` are served without swapping, so the page reads them from `usePathname`.

## Security

- The bundle is served on its own origin. Pages from it can call native handlers, and nothing else can.
- Only own keys of `handlers` can be called; inherited names like `toString` can't.
- Messages to the page are JSON. Nothing from the page is ever evaluated as code.
- Every HTML response carries a Content Security Policy. The default allows the app's own scripts and styles (inline included, since Next inlines its payload), images from `https:`, `data:` and `blob:`, and network requests to `https:` and `wss:`:

  ```
  default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob: https:; font-src 'self' data:; connect-src 'self' https: wss:; frame-ancestors 'none'
  ```

- No file access and no cleartext traffic are needed. `devServerUrl` only applies in development builds.

## Example

`example/next` is a Next app with every kind of route, and `example/expo` shows it.

```sh
bun install
bun run build
(cd example/next && bun run build)
cd example/expo
export RNN_WEBVIEW_PATH=/path/to/react-native-webview/packages/react-native-webview
npx expo prebuild --clean
npx expo run:ios
xcrun simctl openurl booted rnnexample://items/42
```

## Tests

| Command                                                                                             | What it checks                                                                                                                                |
| --------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------- |
| `bun run test`                                                                                      | The TypeScript resolver, route table, bridge on both sides, routing rules and Next helpers                                                    |
| `bun run --cwd packages/react-native-next test:ios`                                                 | The Swift resolver                                                                                                                            |
| `./gradlew :react-native-next:testDebugUnitTest` (in `example/expo/android`)                        | The Kotlin resolver                                                                                                                           |
| `maestro test e2e/routing-and-bridge.yaml` (in `example/expo`, with a Release build on a simulator) | Deep links into each kind of route, client navigation, reload on a sub-path, native back, the 404 page, a native call and a native route rule |

The three resolvers share `fixtures/resolve-route.json`, taken from a real export of `example/next`. The iOS swipe-back gesture is checked by hand, since simulated edge swipes don't start it.

## License

MIT
