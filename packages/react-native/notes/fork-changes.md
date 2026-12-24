# Fork changes

`@inlayer/react-native` needs a fork of [react-native-webview](https://github.com/react-native-webview/react-native-webview) ([abappi19/react-native-webview](https://github.com/abappi19/react-native-webview)) with two small native hooks, so it can serve the web view's requests itself. This copies the fork's `FORK-CHANGES.md`. Nothing else differs from upstream, and no JavaScript API changes.

New code sits in new files, and each upstream file gets one call into it, so the fork rebases on upstream with little conflict.

| File                                                                                                                            | What changed                                                                                                                                            | Why                                                                                                                                                               | Upstream candidate                          |
| ------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------- |
| `packages/react-native-webview/apple/RNCWebViewSchemeHandlers.h`, `.m` (new)                                                    | An app-wide registry: `registerHandler:forScheme:` stores a `WKURLSchemeHandler`, `applyToConfiguration:` adds every stored handler to a configuration. | iOS can only serve a custom scheme through a handler set on the configuration before the web view is created, and the configuration is built inside this library. | Yes. It covers the iOS half of issue #3783. |
| `packages/react-native-webview/apple/RNCWebViewImpl.m`                                                                          | Imports the registry and calls `applyToConfiguration:` right after `setUpWkWebViewConfig` creates the configuration.                                    | Gives every new web view the registered handlers.                                                                                                                 | Yes, with the registry.                     |
| `packages/react-native-webview/android/src/main/java/com/reactnativecommunity/webview/RNCWebViewRequestInterceptors.java` (new) | An app-wide list of `BiFunction<WebView, WebResourceRequest, WebResourceResponse>` interceptors, asked in order; the first non-null response wins.      | Android serves local content by answering `shouldInterceptRequest`, which this library's `WebViewClient` doesn't expose.                                          | Yes. It's the Android side of issue #3783.  |
| `packages/react-native-webview/android/src/main/java/com/reactnativecommunity/webview/RNCWebViewClient.java`                    | Overrides `shouldInterceptRequest` to ask the registered interceptors, falling back to the default.                                                     | Routes every request through the interceptors.                                                                                                                    | Yes, with the list.                         |

## Vendored copy

This package carries its own copy of the fork's web view, so it doesn't depend on the react-native-webview package and can sit next to an app's own copy of it. The copy is fork commit `c07d9b9` (react-native-webview 17.2.0, upstream commit `d739834`). Its MIT notice is in `THIRD_PARTY_NOTICES.md`.

It holds the iOS and Android parts only: `ios/webview/`, `android/src/main/java/dev/axonpack/inlayer/webview/`, `android/src/main/res/xml/inlayer_webview_file_provider_paths.xml`, and the view layer in `src/webview/`. The macOS, Windows and visionOS parts aren't copied.

Renamed so nothing clashes with react-native-webview in the same app:

| Upstream                                                                                                                                                         | Here                                                                                  |
| ---------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------- |
| `RNC` prefix on every class, protocol, file, the native component (`RNCWebView`), the native module (`RNCWebViewModule`) and the codegen spec (`RNCWebViewSpec`) | `Inlayer` (`InlayerWebView`, `InlayerWebViewModule`, `InlayerWebViewSpec`)            |
| Java package `com.reactnativecommunity.webview`                                                                                                                  | `dev.axonpack.inlayer.webview`                                                        |
| `_SwizzleHelperWK` class, `CUSTOM_SELECTOR` constant, `stringTo…Enum` functions                                                                                  | `InlayerSwizzleHelperWK`, `INLAYER_CUSTOM_SELECTOR`, `inlayerStringTo…Enum`           |
| File provider authority `${applicationId}.fileprovider`, resource `file_provider_paths`                                                                          | `${applicationId}.inlayerwebview.fileprovider`, `inlayer_webview_file_provider_paths` |
| Pod `react-native-webview`                                                                                                                                       | Part of the `InlayerReactNative` pod                                                  |

The vendored TypeScript files start with `// @ts-nocheck`, because upstream checks them with its own settings. Nothing else in the copy is edited.

Our own code connects to the two hooks: `ios/InlayerSchemeSetup.m` registers the scheme handler when the app loads, and `InlayerPackage.kt`, the Android package linked through `react-native.config.js`, registers the request interceptor.

### Updating the copy

1. Rebase the fork's branch `react-native-webview-3783-request-interception` on the new upstream release, and update `FORK-CHANGES.md` there if anything moved.
2. In this package, run `scripts/vendor-webview.sh <fork checkout>/packages/react-native-webview`. It replaces the copy and applies every rename above.
3. Update the commit and version here and in `THIRD_PARTY_NOTICES.md`.
4. Check that `grep -rn "RNC\|reactnativecommunity" ios/webview android/src/main src/webview` finds nothing, then run the tests and both example builds, including the build with react-native-webview installed alongside.
