# Serving the web app

How a host serves the exported web app and maps each request path to a file. Every host and
`native/` follow this file and run `fixtures/routes/*.json`.

## Files

- The exported app ships inside the app in a folder named `inlayer-www`, on every platform.
- `inlayer build` (see `WEB-BUILD.md`) writes `inlayer-www/_inlayer/routes.json`, the route table, and
  `inlayer-www/_inlayer/contract.json` when the app has a bridge contract (see `RPC.md`).
- The host reads files through a file source it is given, so each framework can keep the folder
  where its assets live (the app bundle on iOS, the assets on Android, Flutter's asset folder).
  Paths passed to the file source start with `/` and are already percent-decoded.

## Origins

| Platform | Origin                      | How it's served                                   |
| -------- | --------------------------- | ------------------------------------------------- |
| iOS      | `inlayer://localhost`       | a `WKURLSchemeHandler` for the `inlayer` scheme   |
| Android  | `https://inlayer.localhost` | `shouldInterceptRequest` on the web view's client |

Both are secure contexts, stay the same on every launch (so storage survives), and can't be reached
from outside the app.

### Android host requirements

- The app declares `android.permission.INTERNET`. Without it the web view fails every load, even
  the intercepted ones, with `ERR_CACHE_MISS`.
- The app overrides the Android Gradle plugin's `ignoreAssetsPattern`. Its default skips asset
  folders whose names start with `_`, so `inlayer-www/_inlayer/` and `_next/` never reach the APK.
  Keep the default without its `<dir>_*` entry:

  ```groovy
  android {
    androidResources {
      ignoreAssetsPattern = "!.svn:!.cvs:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }
  }
  ```

## CORS: origins your API must allow

A page calling an API on another host sends the app origin in its `Origin` header, the same as a
browser would. The API's CORS rules must allow both origins, as exact strings:

- `inlayer://localhost` (iOS)
- `https://inlayer.localhost` (Android)

Some servers allow `localhost` with a rule that matches the host name, such as `*://localhost`. That
covers the iOS origin only, since the Android host is `inlayer.localhost`. In development, also allow
the dev server's origin (for example `http://localhost:3000`) when the app loads `devServerUrl`.

## Secure context and device access

What a page on the app origin gets, checked in Release builds of the example app (iOS 27.2 simulator,
Android API 37 emulator):

| Check                                          | iOS, `inlayer://localhost`                                                                                                    | Android, `https://inlayer.localhost`        |
| ---------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------- |
| `window.isSecureContext`                       | `true`                                                                                                                        | `true`                                      |
| `crypto.subtle`                                | works                                                                                                                         | works                                       |
| `document.cookie`, plain and `Secure`          | dropped: writes are ignored, reads `""`                                                                                       | both work                                   |
| `navigator.mediaDevices` (`getUserMedia`)      | present when the app declares the usage keys (below), and WebKit may hide it without them; the host's media policy answers it | present; the host's media policy answers it |
| `<input type="file" accept="image/*" capture>` | opens the photo and file picker                                                                                               | opens the camera app                        |

- Cookies on iOS: WebKit keeps no cookies for a custom scheme. Keep state in `localStorage` or
  `IndexedDB`, or ask the app over RPC.
- Camera and microphone on iOS: add `NSCameraUsageDescription` and `NSMicrophoneUsageDescription`
  to the app's `Info.plist` before the page uses them. iOS refuses real capture without them, and
  WebKit may hide `navigator.mediaDevices` (it did in our React Native example). Without
  `getUserMedia`, the page can still take a photo with the file input or call an RPC method such as
  `native.takePhoto()` that the app implements. With the keys, the host
  answers `WKUIDelegate`'s `requestMediaCapturePermissionFor` with `InlayerMedia.decide` from the
  core. It grants only to the app origin in the main frame, and WebKit's own per-site prompt never
  shows:

  | Policy             | What happens                                                                             |
  | ------------------ | ---------------------------------------------------------------------------------------- |
  | `deny`             | Every request is refused                                                                 |
  | `prompt` (default) | Granted, so iOS shows its permission dialog when the app doesn't hold the permission yet |
  | `grant`            | Granted when the app already holds the permission, with no prompt                        |

  WebKit keeps a camera or microphone grant for the origin after it's given. It lasts across
  navigations, including ones that load a new document, until the page is reloaded or the web view
  goes away. So a stricter `media` takes effect at the next reload. A refusal isn't kept: the next
  request asks the policy again.

- Camera and microphone on Android: the host answers `WebChromeClient.onPermissionRequest` with
  `InlayerMedia.onPermissionRequest` from the core. It grants only to the app origin (Android doesn't
  say which frame asked, so a same-origin frame counts as the page), only camera and microphone, and
  only what the media policy allows:

  | Policy             | What happens                                                                                       |
  | ------------------ | -------------------------------------------------------------------------------------------------- |
  | `deny`             | Every request is refused                                                                           |
  | `prompt` (default) | Missing `CAMERA` or `RECORD_AUDIO` permissions are requested, then granted if the user allows them |
  | `grant`            | Granted when the app already holds the permission, with no prompt                                  |

  The app declares `android.permission.CAMERA` and `android.permission.RECORD_AUDIO` in its manifest
  for whatever it grants.

## Route table

```json
{
  "version": 1,
  "placeholder": "__inlayer__",
  "csp": "default-src 'self'; …",
  "routes": [
    {
      "page": "/items/[id]",
      "regex": "^/items/([^/]+?)(?:/)?$",
      "file": "/items/__inlayer__",
      "substitute": true
    },
    {
      "page": "/shop/[[...opt]]",
      "regex": "^/shop(?:/(.+?))?(?:/)?$",
      "file": "/shop/__inlayer__",
      "emptyFile": "/shop",
      "substitute": true
    }
  ],
  "fallback": "/index.html"
}
```

- `routes` come in match order. `regex` has one capture group for the dynamic part.
- `file` is the exported file, without extension, that serves a match. `emptyFile` serves a match
  whose group took no part in it (an optional catch-all with nothing after it).
- `substitute` means the file holds `placeholder`, to be replaced with the matched value.
- `fallback`, when present, serves a path that matches nothing (a single-page app).

The adapters fill it differently: `next` from Next's `routes-manifest.json`, `spa` with no routes and
`fallback: "/index.html"`, `static` with no routes and no fallback.

## Resolving a path

Given the request's percent-encoded path, the table, and `isFile(path)` from the file source, in
that order in every port (`resolveRoute(path, table, isFile)`):

1. Strip trailing slashes, except for `/`. If the path isn't `/` and is a file, serve it.
2. Treat `/` as `/index`.
3. If the path ends in `.html`, `.txt` or `/__next.<anything>.txt`, split it into a base and that
   suffix, and try only that suffix below. Otherwise try `.html`, then `/index.html`.
4. If `base + suffix` is a file, serve it.
5. For each route in order, match its regex against the base (`/` for `/index`). On a match, take
   `file` (or `emptyFile` when the group took no part; skip the route if that's missing), and serve the
   first `file + suffix` that is a file. Pass on the matched value when `substitute` is true and the
   value matches `^[A-Za-z0-9._~%/-]+$`.
6. If `fallback` is set, the path's last segment has no `.`, and `fallback` is a file, serve it.
7. Otherwise serve `/404.html` with status 404.

The TypeScript resolver is the reference. `native/ios` and `native/android` follow it line by line.

## Responses

- Status 200, or 404 for `/404.html` from step 7. A missing `/404.html` gives an empty body.
- When a value was passed on and the file is `.html` or `.txt`, every `placeholder` in the body is
  replaced with the value.
- `Content-Type` from the extension, except `.txt`, which is `text/x-component` (Next's router only
  accepts its payloads with that type). Unknown extensions get `application/octet-stream`.
- `Cache-Control: no-cache` on every response.
- `Content-Security-Policy` from the table on every `.html` response.

## Back and the history list

Both web views leave out history entries the user never interacted with, so Back can go further than
the page's own history suggests. This is how the web views behave; hosts and `@inlayer/web` can't
change it.

- Android skips an entry that was added without a user gesture. After a new `path` moves the page,
  `goBack()` goes one entry further back than on iOS.
- iOS skips a document the user never interacted with. Reload `/items/123`, let the app move the page
  to `/shop` before the user touches it, and Back lands on the page before `/items/123`. A tap on the
  reloaded page first is enough to keep it. `goToBackForwardListItem` skips it too, so a host has no
  native way around it.

## Fixtures

Each file in `fixtures/routes/` has `files` (every file in the export), `table`, and `cases` of
`{ path, file, status, value? }`. `next.json` also has `manifest`, the Next routes it was built from.
