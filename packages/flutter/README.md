# inlayer

The Flutter host for inlayer. It shows a web app's static build (a Next.js export, a single-page app
or a plain static site) inside a Flutter app on iOS and Android. The files ship as Flutter assets and
are served from a fixed origin inside the app, with no local server. Every route resolves from the
build's own output, and the page and Dart call each other through a typed bridge.

The web app uses [`@inlayer/web`](../web) for its side of the bridge and for the build.

## Requirements

- Flutter 3.50 or later, iOS 15.1+, Android 7 (API 24)+.
- On Android, a system web view that supports `WEB_MESSAGE_LISTENER` and `DOCUMENT_START_SCRIPT`.
  Without them the view fails to start.

## Install

```sh
flutter pub add inlayer
```

## Bundle the web build

Build the web app with `inlayer build` (see `@inlayer/web`), then copy the export into the Flutter
app. Run this in the folder that holds the app's `pubspec.yaml`:

```sh
dart run inlayer:bundle ../web/out
```

It replaces `inlayer-www/` with the export, puts `x.inlayer.html` in place of `x.html`, and lists every
folder of `inlayer-www/` under `flutter: assets:` in `pubspec.yaml`, since Flutter doesn't include
subfolders on its own. Its lines sit between two `# inlayer-www` comments, and a later run rewrites
only those lines. Run it again after each web build.

| Output or error                                                       | Exit code |
| --------------------------------------------------------------------- | --------- |
| `Copied <dir> into inlayer-www/ (<n> folders listed in pubspec.yaml)` | 0         |
| ``<dir>/_inlayer/routes.json is missing. Run `inlayer build` first.`` | 1         |
| `No pubspec.yaml in <folder>`                                         | 1         |
| `Usage: dart run inlayer:bundle <export dir>`                         | 64        |

Folders whose names start with `_` (`_inlayer/`, `_next/`) and file names with `[`, `]` or `$` all
reach the app.

## Show the web app

```dart
import 'dart:io';

import 'package:inlayer/inlayer.dart';

final controller = InlayerController();

InlayerView(
  path: '/items/42',
  controller: controller,
  handlers: {
    'getPlatform': (args) => Platform.operatingSystem,
    'track': (args) => analytics.log(args.first as String),
  },
  routes: [InlayerRoute(RegExp(r'^/native-only/'), InlayerTarget.native)],
  onNativeRoute: (path) => Navigator.of(context).pushNamed(path),
);
```

### `InlayerView`

| Parameter       | Type                                | What it does                                                                                                   |
| --------------- | ----------------------------------- | -------------------------------------------------------------------------------------------------------------- |
| `path`          | `String`                            | Path to open, default `/`. A new value moves the running page there, as a deep link would.                     |
| `handlers`      | `Map<String, InlayerHandler>`       | The methods the page can call. Each gets the arguments as a list and returns a JSON value, or a future of one. |
| `routes`        | `List<InlayerRoute>`                | Rules for full page loads, checked in order. See below.                                                        |
| `controller`    | `InlayerController?`                | Calls the page, goes back, reloads.                                                                            |
| `onNativeRoute` | `void Function(String path)?`       | Called when a `native` rule stops a load.                                                                      |
| `onBridgeCall`  | `void Function(InlayerBridgeCall)?` | Called after each call from the page, with `method`, `time` and the error code if it failed.                   |
| `onWebError`    | `void Function(InlayerWebError)?`   | Called with errors and rejections the page didn't catch (`message`, `stack`).                                  |
| `devServerUrl`  | `String?`                           | In debug builds, loads this dev server instead of the bundle. Release builds ignore it.                        |
| `media`         | `InlayerMediaPolicy`                | Camera and microphone for the page: `deny`, `prompt` (default) or `grant`. See below.                          |

Handlers use plain names. The page can call any of them without waiting by adding `$` (`$track`
runs the `track` handler), and then the return value and any error are dropped. To fail a call with your own message, throw `InlayerBridgeError('HANDLER_FAILED', 'message')`.
Anything else a handler throws reaches the page as `HANDLER_FAILED` with the error's `toString()`.

In debug builds, when the export has `_inlayer/contract.json`, the view prints a line for each
method the contract lists that `handlers` lacks, and for each handler the contract doesn't list.

### `InlayerController`

| Method                 | What it does                                                                                                     |
| ---------------------- | ---------------------------------------------------------------------------------------------------------------- |
| `call(method, [args])` | Calls a `web` method of the page and completes with its result. Calls wait until the page has loaded its bridge. |
| `send(method, [args])` | Sends a `web` method to the page without waiting (a `$` signal). Its result and errors are dropped.              |
| `goBack()`             | Goes back in the web app's history.                                                                              |
| `reload()`             | Reloads the page.                                                                                                |

Pass plain names to both: `send('showBanner', ['Saved'])` reaches the page's `showBanner` handler.
Calls fail with an `InlayerBridgeError` whose `code`
is `UNKNOWN_METHOD`, `HANDLER_FAILED`, `VERSION` or `TIMEOUT` (no answer in 30 seconds), or
`UNAVAILABLE` when no `InlayerView` uses the controller.

`bundleOrigin()` returns the origin the bundle is served from: `inlayer://localhost` on iOS and
`https://inlayer.localhost` on Android.

### Routing rules

- A load on the app's origin stays in the web view unless a rule says otherwise.
- A load on any other origin opens in the system browser unless a rule says otherwise.
- `InlayerTarget.native` stops the load and calls `onNativeRoute` with the path.
- Rules see full page loads only. Client-side navigation inside the web app never reaches them, and
  frames inside the page load on their own terms.

### Camera and microphone

The page can call `getUserMedia`, and `media` decides what it gets. Only pages from the app's origin
are ever granted, and only the camera and microphone.

| `media`            | What happens                                                                    |
| ------------------ | ------------------------------------------------------------------------------- |
| `deny`             | Every request is refused                                                        |
| `prompt` (default) | Granted, and the system asks first when the app doesn't hold the permission yet |
| `grant`            | Granted when the app already holds the permission, with no prompt               |

A new `media` value applies to the next request. A dev server (`devServerUrl`) isn't the app's
origin, so its requests are refused.

On Android, declare `android.permission.CAMERA` and `android.permission.RECORD_AUDIO` in the app's
manifest for whatever the page may use. Missing permissions are requested at runtime. A frame on the
same origin counts as the page, since Android doesn't say which frame asked.

On iOS, add `NSCameraUsageDescription` and `NSMicrophoneUsageDescription` to the app's
`Info.plist`. Without them WebKit gives the page no `navigator.mediaDevices` at all. Only the main
frame is granted, and iOS's own permission dialog is the only one the user sees. WebKit keeps a
camera or microphone grant after it's given, across navigations, until the page is reloaded or the
view goes away. A stricter `media` takes effect at the next reload. A refusal isn't kept.

### Back navigation

On Android, the back button walks the web history while there is any, through a `PopScope`. That
needs a route above the view, which `MaterialApp`, `CupertinoApp` and `WidgetsApp` with
`onGenerateRoute` all give. On iOS the swipe from the left edge walks the web history.

Android's web view skips history entries that were added without a user gesture. So after a new
`path` moves the page, `goBack()` on Android goes one entry further back than on iOS.

## Security

- Only pages from the app's origin, in the main frame, can call `handlers`. Anything else gets
  `FORBIDDEN`. Only the names in `handlers` can be called.
- Messages are JSON text. Nothing from the page runs as Dart or native code.
- The web app gets no file access and no cleartext traffic. Every HTML response carries the Content
  Security Policy that `inlayer build` wrote.

## Example

`example/` shows the shared site in `example/web` of the repo and implements the native side of its
bridge. Its README has the steps, and `example/e2e/bridge-and-routing.yaml` is the Maestro flow that
checks it on an iOS simulator and an Android emulator.

## Tests

| Command                                            | What it checks                                                                                                      |
| -------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------- |
| `flutter test`                                     | The bridge protocol against `spec/fixtures/rpc.json`, routing rules, the contract check and the bundle step         |
| `maestro test example/e2e/media-android.yaml`      | Android only: `prompt` with the user allowing, `deny` while the app holds `CAMERA`, and `grant` with and without it |
| `maestro test example/e2e/media-ios.yaml`          | iOS only: `prompt`, `deny` while the app holds the camera permission, and `grant` with and without it               |
| `maestro test example/e2e/bridge-and-routing.yaml` | Calls both ways, `$` signals, each kind of route, reloads, back, a new `path` and a native rule, in the example app |

The route resolver and the transport live in the shared native core (`native/` in the repo) and are
tested there.

## Publishing

The plugin builds the shared native core through two links, `ios/inlayer/Sources/inlayer/core` and
`android/src/main/core`. pub.dev ships only files inside the package, so run `tool/prepublish.sh`
before `dart pub publish` to replace the links with copies, and `git checkout -- ios android`
afterwards.

## License

MIT
