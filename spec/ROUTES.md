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
