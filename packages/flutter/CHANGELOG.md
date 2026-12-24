## Unreleased

- `media` on `InlayerView` (`deny`, `prompt` or `grant`) answers the page's camera and microphone
  requests on Android and iOS. iOS needs `NSCameraUsageDescription` and
  `NSMicrophoneUsageDescription` in `Info.plist`.

## 0.1.0

- First release: `InlayerView` shows a web app's static build from Flutter assets on iOS and Android,
  served from a fixed in-app origin, with a two-way bridge to Dart, routing rules and back navigation.
- `dart run inlayer:bundle` copies the export into `inlayer-www/` and lists its folders in
  `pubspec.yaml`.
