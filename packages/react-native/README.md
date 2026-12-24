# @inlayer/react-native

Runs a static web build inside a React Native app. The app ships the build in its bundle and serves
it on a fixed origin with no local server, every route resolves from the build's own output
(including `[id]`, `[...slug]` and `[[...opt]]`), and the page and the app call each other through
one typed contract.

The web side is [`@inlayer/web`](../web/README.md). This package is the host: the view, the bridge's
app side and the config plugin.

- Every path loads the right page: `/items/123`, `/docs/a/b`, `/shop`, a reload on any of them, and
  a deep link straight into one.
- URLs look the same as on the web, so Next's `Link` and router work unchanged and no base path is
  needed.
- Android back and the iOS swipe go back through the web app's history.
- Only pages on the app's origin can call the app, and only the methods in the contract.
- iOS serves the files through a URL scheme handler on `inlayer://localhost`, Android through request
  interception on `https://inlayer.localhost`. No cleartext traffic.

## Requirements

- React Native 0.80 or later with the New Architecture, iOS 15.1 or later, Android 7 (API 24) or
  later.
- The config plugin needs Expo SDK 55 or later. Without Expo, see
  [Without the config plugin](#without-the-config-plugin).
- A web build from `inlayer build` (see `@inlayer/web`): Next.js 15 or 16 with `output: 'export'`, a
  Vite or other SPA, or a plain static site.

## Install

```sh
npm install @inlayer/react-native @inlayer/web
```

The package brings its own web view: a copy of
[react-native-webview](https://github.com/react-native-webview/react-native-webview) under its own
names, with a few small native hooks that serve the bundled files and answer camera requests. An app
that also uses react-native-webview keeps working, because the two share no class, package or
component name. What was copied and changed is in [`VENDORED.md`](VENDORED.md), and the license in
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Bundle the web build

Build the web app with `inlayer build` from `@inlayer/web`, then point the config plugin at the
output:

```json
{
  "expo": {
    "plugins": [["@inlayer/react-native", { "webDir": "../web/out" }]]
  }
}
```

At `expo prebuild` the plugin:

- copies `webDir` into `inlayer-www` in the Android assets and in the iOS app (as a folder
  reference, so paths are kept), and renames each `x.inlayer.html` to `x.html` on the way;
- fails if `webDir` has no `_inlayer/routes.json`, which means the build didn't run through
  `inlayer build`;
- declares `android.permission.INTERNET`, without which Android's web view fails every load with
  `ERR_CACHE_MISS`;
- adds `NSCameraUsageDescription` and `NSMicrophoneUsageDescription` to the iOS `Info.plist`, so the
  page can call `getUserMedia`. Set the plugin's `cameraUsage` and `microphoneUsage` options to
  change the text, or `media: "deny"` to leave both out. Values the app already sets are kept;
- makes sure the Android Gradle plugin's `ignoreAssetsPattern` doesn't skip folders starting with
  `_`, so `_inlayer/` and `_next/` reach the APK. An app's own pattern is kept, minus its `<dir>_*`
  entry.

Run `expo prebuild` again after each web build.

### Without the config plugin

Do the same by hand:

- Copy the web build to `android/app/src/main/assets/inlayer-www` and add it to the iOS app target as
  a folder reference named `inlayer-www`. Rename `*.inlayer.html` files to `*.html`.
- Declare `android.permission.INTERNET`.
- For `getUserMedia` on iOS, add `NSCameraUsageDescription` and `NSMicrophoneUsageDescription` to
  `Info.plist`.
- In `android/app/build.gradle`, set a pattern without `<dir>_*`:

  ```groovy
  android {
    androidResources {
      ignoreAssetsPattern = "!.svn:!.cvs:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }
  }
  ```

## Show the web app

The contract lives in the web app's `bridge.ts` (see `@inlayer/web`), next to the page's side of
the bridge:

```ts
// web/bridge.ts
import type { InlayerContract } from "@inlayer/web";

export type AppBridge = InlayerContract<{
  native: {
    getPlatform(): Promise<string>;
    track(event: string): Promise<void>;
  };
  web: {
    cartCount(): Promise<number>;
    showBanner(text: string): Promise<void>;
  };
}>;
```

Create the app's side and pass it to the view:

```tsx
import { createBridge, InlayerView } from "@inlayer/react-native";
import { Platform } from "react-native";

// A type-only import, so none of the page's code ends up in the app.
import type { AppBridge } from "../web/bridge";

const bridge = createBridge<AppBridge>({
  native: {
    getPlatform: async () => Platform.OS,
    track: (event) => console.log("track", event),
  },
});

export function Screen({ path }: { path: string }) {
  return <InlayerView path={path} bridge={bridge} />;
}

// Elsewhere in the app:
const count = await bridge.web.cartCount();
bridge.web.$showBanner("Saved");
```

`native` must have exactly the contract's methods, by their plain names: a missing or extra one is
a type error. `bridge.web` has a `$` twin of every page method (`$showBanner`, `$cartCount`) that
sends without waiting and returns `void`, and the page can do the same with the app's methods: its
`$track("open")` runs your `track` handler and drops the result. Calls through `bridge.web` made
before the page has loaded wait for it. A call still waiting for a reply
when a new page loads fails with `TIMEOUT`.

### `createBridge(options)`

| Option       | Type                            | What it does                                                       |
| ------------ | ------------------------------- | ------------------------------------------------------------------ |
| `native`     | the contract's `native` methods | What the page can call. Arguments and results must be JSON values. |
| `timeoutMs`  | `number`                        | How long a call to the page waits before `TIMEOUT`. Default 30000. |
| `onWebError` | `({ message, stack? }) => void` | Called with errors the page didn't catch.                          |

It returns `{ web }`, whose methods call the page's handlers and whose `$` twins send to them
without waiting. Create a bridge once, outside render
or in `useMemo`, and pass it to one `InlayerView`.

### `InlayerView` props

`InlayerView` takes the web view props (the same as react-native-webview's) except `source`,
`originWhitelist` and `mediaCapturePermissionGrantType`, plus:

| Prop            | Type                                                           | What it does                                                                                             |
| --------------- | -------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `path`          | `string`                                                       | Path to open, default `/`. A later change navigates the page in place, which is how deep links reach it. |
| `bridge`        | from `createBridge`                                            | The app's side of the bridge.                                                                            |
| `routes`        | `{ match: RegExp; target: "web" \| "native" \| "external" }[]` | Rules for paths the web app doesn't own, checked in order.                                               |
| `onNativeRoute` | `(path) => void`                                               | Called when a `native` rule matches.                                                                     |
| `devServerUrl`  | `string`                                                       | In development builds, loads a dev server instead of the bundle, for example `http://localhost:3000`.    |
| `media`         | `"deny" \| "prompt" \| "grant"`                                | How the page's camera and microphone requests are answered. Default `prompt`.                            |

`media` answers `getUserMedia` for the app origin only (on iOS, the main frame only). `deny` refuses
every request. `prompt` lets the system ask for a permission the app doesn't hold yet, then grants it
if the user allows it. `grant` grants what the app already holds, without asking. On Android, declare
`android.permission.CAMERA` and `android.permission.RECORD_AUDIO` for what you grant. On iOS, the app needs
`NSCameraUsageDescription` and `NSMicrophoneUsageDescription` (the config plugin adds them), and
without them WebKit may hide `navigator.mediaDevices`.

`injectedJavaScriptBeforeContentLoaded` runs after inlayer's own script, so the bridge is set up
first. `onMessage` gets only messages that aren't the bridge's, for example from a devtools script
you inject.

The ref's type is `InlayerViewRef`, with `goBack()`, `reload()` and `navigate(path)`. `navigate` moves
the page in place like a new `path` prop, and also works when the path is the same as before.
`allowsBackForwardNavigationGestures` is on by default.

```tsx
import { InlayerView } from "@inlayer/react-native";
import type { InlayerViewRef } from "@inlayer/react-native";
import { useRef } from "react";
import { Button } from "react-native";

export function Shop() {
  const web = useRef<InlayerViewRef>(null);
  return (
    <>
      <Button title="Cart" onPress={() => web.current?.navigate("/cart")} />
      <InlayerView ref={web} bridge={bridge} />
    </>
  );
}
```

`bundleOrigin()` returns the origin the bundle is served from: `inlayer://localhost` on iOS,
`https://inlayer.localhost` on Android.

The package also exports `InlayerError` and the `InlayerContract`, `Handlers` and `Caller` types
from `@inlayer/web`.

### Routing rules

- A path on the app's origin loads in the web view unless a rule says otherwise.
- A URL on any other origin opens in the system browser unless a rule says otherwise.
- A `native` rule only sees full page loads, so use it for paths the web app doesn't have: a Next
  `Link` to a missing page falls back to a full load, which the rule catches. Frames inside the page
  are never redirected.

### Errors

Calls reject with an `InlayerError` whose `code` is one of:

| Code             | When                                                                          |
| ---------------- | ----------------------------------------------------------------------------- |
| `UNKNOWN_METHOD` | The other side has no handler with that name.                                 |
| `FORBIDDEN`      | The message came from a page that isn't on the app's origin, or from a frame. |
| `TIMEOUT`        | No reply within `timeoutMs`.                                                  |
| `HANDLER_FAILED` | The handler threw. The message is the handler's.                              |
| `VERSION`        | The page and the app speak different protocol versions.                       |

## CORS

The page's requests to your API carry the app origin: `inlayer://localhost` on iOS and
`https://inlayer.localhost` on Android. Allow both, as exact strings, in the API's CORS rules. A rule
that only allows hosts named `localhost` covers the iOS origin and not the Android one. See "CORS:
origins your API must allow" in `spec/ROUTES.md`.

## Security

- The bundle is served on its own origin. Pages from it can call the app, and nothing else can.
- Only own keys of `native` can be called; inherited names like `toString` can't.
- Messages are JSON. Nothing from the page is ever evaluated as code.
- Every HTML response carries the Content Security Policy that `inlayer build` wrote (`--csp`).
- No file access and no cleartext traffic are needed. `devServerUrl` only applies in development
  builds.

## Example

`example` is an Expo app that bundles the shared web example in `example/web` at the repo root.

```sh
bun install
bun run build
(cd example/web && bun run build)
cd packages/react-native/example
npx expo prebuild --clean
npx expo run:ios
xcrun simctl openurl <udid> inlayerexample://items/42
```

## Tests

| Command                                                                         | What it checks                                                                                                                                  |
| ------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| `bun run test` (in this folder)                                                 | The bridge's app side, routing rules and the web copy step                                                                                      |
| `maestro test e2e/routing-and-bridge.yaml` (in `example`, with a Release build) | Deep links into each kind of route, client navigation, reload, back, the 404 page, calls each way, `$` methods each way and a native route rule |

The route resolver and the RPC protocol are tested in `native/` and `@inlayer/web` against the
shared fixtures in `spec/fixtures`.

## License

MIT
