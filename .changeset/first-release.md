---
"react-native-next": minor
---

First release.

- Serves a statically exported Next.js app inside a React Native app on a fixed origin, from the app bundle
- Resolves every route inside the app, including `[id]`, `[...slug]`, `[[...opt]]` and Pages Router routes, with 404s for unknown paths
- `NextView` component with deep links through `path`, Android back, the iOS swipe-back gesture, and rules that send paths to native screens or the browser
- Typed bridge: `nativeBridge()` on the page calls `handlers` in the app, with origin checks, timeouts, error codes, events and error reporting
- `withReactNativeNext` and `placeholderParams` for the Next config, and the `react-native-next build` CLI
- Expo config plugin that copies the export into the iOS and Android projects
- Its own copy of react-native-webview under its own names, so it works next to an app's react-native-webview
