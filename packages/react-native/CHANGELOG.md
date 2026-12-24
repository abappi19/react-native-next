# @inlayer/react-native

## 0.1.0

### Minor Changes

- 6d3382b: First release of the React Native host.

  - `InlayerView` shows the bundled web build on `inlayer://localhost` (iOS) or `https://inlayer.localhost` (Android), with every route resolved from the build's route table and no local server
  - `createBridge<Contract>({ native })` is the app's side of the bridge: typed handlers for the page and typed calls to it through `web`, including `$` methods that send without waiting
  - Only the main frame on the app's origin can call the app; other callers get `FORBIDDEN`
  - `path` changes and the ref's `navigate(path)` move the page in place, Android back and the iOS swipe walk the web history, and `routes` rules send paths to native screens or the browser
  - The config plugin copies the web build into `inlayer-www`, declares `INTERNET` on Android and keeps `_inlayer/` and `_next/` in the APK
  - `media` (`deny`, `prompt` or `grant`, default `prompt`) decides the page's camera and microphone requests on iOS and Android
  - The config plugin adds the iOS camera and microphone usage keys that `getUserMedia` needs, with `cameraUsage` and `microphoneUsage` to change the text
  - `injectedJavaScriptBeforeContentLoaded` runs after inlayer's script, and `onMessage` gets the messages that aren't the bridge's
  - Brings its own copy of react-native-webview under its own names, so it can sit next to an app's react-native-webview

### Patch Changes

- Updated dependencies [df4da89]
  - @inlayer/web@0.1.0
