# Bridge protocol

How a page running in the app calls the host (the native app around it), and how the host calls the
page. Every host (React Native, Flutter, Kotlin Multiplatform) and the web package `@inlayer/web`
follow this file and run `fixtures/rpc.json`.

Protocol version: `1`.

## Transport (internal)

Web code never touches the transport. It imports `@inlayer/web`, which is the only user of the names
below. They are internal and may change with the protocol version.

Every message is a JSON text sent as a string. Nothing is evaluated: no `eval`, no functions, no
code in a message.

- **Page to host.** Before any page script runs, the host puts a non-enumerable, frozen
  `window.__inlayerTransport` into the main frame, for the app origin only:

  ```ts
  interface InlayerTransport {
    postMessage(text: string): void;
  }
  ```

  `@inlayer/web` sends with `__inlayerTransport.postMessage(JSON.stringify(message))`. When it's missing,
  the page isn't running inside an app, `available` is false, and calls fail with `UNAVAILABLE`. On
  Android the object comes from the system web view's message listener, so it may be enumerable.

- **Host to page.** The host runs this in the main frame, and only while the main frame's URL has the
  app origin:

  ```js
  window.dispatchEvent(new MessageEvent("__inlayer", { data: text }));
  ```

  `@inlayer/web` listens for the `__inlayer` event on `window` and reads `event.data`.

App origins: `inlayer://localhost` on iOS and `https://inlayer.localhost` on Android. A debug build that
loads a dev server uses the dev server's origin instead.

## Messages

| Kind   | Shape                                                                          | Sent by         |
| ------ | ------------------------------------------------------------------------------ | --------------- |
| Call   | `{ "v": 1, "id": "7", "method": "getUser", "args": ["1"] }`                    | either side     |
| Signal | `{ "v": 1, "method": "$track", "args": [{ "name": "open" }] }`                 | either side     |
| Result | `{ "v": 1, "id": "7", "ok": true, "value": { "name": "Ada" } }`                | the side called |
| Error  | `{ "v": 1, "id": "7", "ok": false, "error": { "code": "…", "message": "…" } }` | the side called |
| Ready  | `{ "v": 1, "ready": true }`                                                    | page            |

- `v` is the protocol version. `id` is a string the caller picks, unique among its open calls.
- `args` is a JSON array. A missing `args` means `[]`. A `value` of `undefined` is left out.
- A message that isn't a JSON object, or has no number `v`, or a `method` that isn't a string, or
  `args` that isn't an array, is ignored without a reply.

## `$` methods

Every method can be called two ways. A plain call (`getUser`) carries an `id` and always gets exactly
one result or error. Prefixing the name with `$` (`$getUser`) sends a signal instead: no `id`, the
caller doesn't wait, and gets nothing back.

A message whose method is `$name` is a signal for the handler `name`. The receiver runs that handler
and drops its result. It never answers a signal, even when the message carries an `id`, the handler
fails or the method is unknown. Handlers and contracts only use plain names; nobody declares a `$`
method.

Method names match `^[A-Za-z_][A-Za-z0-9_]*$`, plus one leading `$` on the wire for a signal. Names
starting with `inlayer:` are reserved for the protocol and always sent as signals:

| Method             | Direction   | Args                    | Meaning                                    |
| ------------------ | ----------- | ----------------------- | ------------------------------------------ |
| `inlayer:navigate` | host → page | `[path]`                | Client-side navigation to `path`           |
| `inlayer:error`    | page → host | `[{ message, stack? }]` | An uncaught error or rejection in the page |

## Errors

| Code             | Raised by | When                                                                                                              |
| ---------------- | --------- | ----------------------------------------------------------------------------------------------------------------- |
| `UNKNOWN_METHOD` | receiver  | No handler for the method. Only own handler names count, so `toString`, `constructor` and `__proto__` are unknown |
| `FORBIDDEN`      | host      | The call came from another origin or from a frame inside the page                                                 |
| `HANDLER_FAILED` | receiver  | The handler threw or rejected. `message` is the error's message                                                   |
| `VERSION`        | receiver  | `v` isn't a version the receiver speaks                                                                           |
| `TIMEOUT`        | caller    | No answer in time (30 seconds by default). The call is dropped                                                    |
| `UNAVAILABLE`    | caller    | The page called the host outside an app (no `__inlayerTransport`). The call fails at once                         |

The receiver checks in this order: version, origin and frame, method, handler. A failed check on a
call with an `id` gets an error reply. A failed check on a signal is dropped.

## Origin and frame checks

The host accepts a message only when it comes from the main frame and the sender's origin is the app
origin. Hosts whose transport already limits `__inlayerTransport` to the main frame and the app origin still
check both on every message. The page accepts messages only through the `__inlayer` event on `window`.

## Handshake and queue

- The page sends `ready` once its bridge is installed, on every page load.
- The host holds every call and signal for the page in a queue until `ready` arrives, then sends them
  in order. Calls from the host keep their timeout while they wait.
- When the main frame starts loading a new document (a reload, or a navigation that isn't a
  same-document history change), the host marks the page not ready again. Calls already sent to the
  old document fail with `TIMEOUT`.
- The host learns about a new document from the load marker: the transport's document-start script
  posts the plain text `__inlayer:load` (not JSON) in the main frame, on the same channel and before
  any page script runs, so it always arrives before that document's `ready`. The native core's
  `InlayerBridge` turns it into an `onLoad` callback. Hosts reset on the marker, never on a web view's
  page-started callback. Those reach the host on another path than the page's messages, so they can
  arrive after `ready` (Android's `doUpdateVisitedHistory` also fires on every history change), and a
  reset after `ready` leaves the queue closed for good.
- The page never waits for the host: `__inlayerTransport` exists before page scripts run.

## Contract file

`inlayer build` writes `_inlayer/contract.json` next to `_inlayer/routes.json` when the app has a contract:

```json
{ "version": 1, "native": ["getUser", "track"], "web": ["cartCount", "refresh"] }
```

`native` lists the methods the host implements and `web` the ones the page implements. In debug
builds each side compares its handlers with its list and warns about missing and extra names.
Release builds don't read it.

## Fixtures

`fixtures/rpc.json` runs a receiver with three handlers and checks its reply to each message:

- `echo(x)` returns `x`
- `fail()` throws an error with the message `boom`
- `log(...args)` records its arguments

Signals (`$log`, `$echo`, `$fail`) run the same handlers and never get a reply. Each case gives the sender (`origin`, `mainFrame`), the message text, the expected reply (or `null`
for none) and the expected handler calls. A reply's `error` is compared by `code` only, except for
`HANDLER_FAILED`, where `message` is compared too. The receiver's app origin is the fixture's
`origin`.
