## Unreleased

- Breaking: handlers use plain names only, and a `$name` signal from the page runs the `name` handler
  and drops its result. `InlayerController.send(method, args)` sends any page method without
  waiting; `call` no longer takes `$` names. Migration: rename `$` handlers to their plain name and
  replace `call(r'$name')` with `send('name')`.
- `media` on `InlayerView` (`deny`, `prompt` or `grant`) answers the page's camera and microphone
  requests on Android and iOS. iOS needs `NSCameraUsageDescription` and
  `NSMicrophoneUsageDescription` in `Info.plist`.

## 0.1.0

- First release: `InlayerView` shows a web app's static build from Flutter assets on iOS and Android,
  served from a fixed in-app origin, with a two-way bridge to Dart, routing rules and back navigation.
- `dart run inlayer:bundle` copies the export into `inlayer-www/` and lists its folders in
  `pubspec.yaml`.
