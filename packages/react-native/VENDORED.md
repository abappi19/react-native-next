# Vendored react-native-webview

`@inlayer/react-native` carries its own copy of
[react-native-webview](https://github.com/react-native-webview/react-native-webview) 17.2.0
(upstream commit `d739834`), so it doesn't depend on the react-native-webview package and can sit
next to an app's own copy of it. This file lists every way the copy differs from upstream. The MIT
notice is in `THIRD_PARTY_NOTICES.md`.

## What's copied

The iOS and Android parts only:

- `ios/webview/` from upstream `apple/`
- `android/src/main/java/dev/axonpack/inlayer/webview/` from upstream
  `android/src/main/java/com/reactnativecommunity/webview/`
- `android/src/main/res/xml/inlayer_webview_file_provider_paths.xml` from upstream
  `file_provider_paths.xml`
- `src/webview/` from upstream `src/`: `NativeRNCWebViewModule.ts`, `RNCWebViewNativeComponent.ts`,
  `WebView.tsx`, `WebView.ios.tsx`, `WebView.android.tsx`, `WebView.styles.ts`, `WebViewShared.tsx`
  and `WebViewTypes.ts`

The macOS, Windows and visionOS parts aren't copied. The TypeScript files start with
`// @ts-nocheck`, because upstream checks them with its own settings.

## Renames

So nothing clashes with react-native-webview in the same app:

| Upstream                                                                                                                                             | Here                                                                                  |
| ---------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------- |
| `RNC` prefix on every class, protocol and file, the native component (`RNCWebView`), module (`RNCWebViewModule`) and codegen spec (`RNCWebViewSpec`) | `Inlayer` (`InlayerWebView`, `InlayerWebViewModule`, `InlayerWebViewSpec`)            |
| Java package `com.reactnativecommunity.webview`                                                                                                      | `dev.axonpack.inlayer.webview`                                                        |
| `_SwizzleHelperWK`, `CUSTOM_SELECTOR`, `stringTo…Enum`                                                                                               | `InlayerSwizzleHelperWK`, `INLAYER_CUSTOM_SELECTOR`, `inlayerStringTo…Enum`           |
| File provider authority `${applicationId}.fileprovider`, resource `file_provider_paths`                                                              | `${applicationId}.inlayerwebview.fileprovider`, `inlayer_webview_file_provider_paths` |
| Pod `react-native-webview`                                                                                                                           | Part of the `InlayerReactNative` pod                                                  |

## Code changes

New code sits in new files, and each upstream file gets one small call into it.

| File here                                                      | What changed                                                                                                                                       | Why                                                                                                   |
| -------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| `ios/webview/InlayerWebViewSchemeHandlers.h`, `.m` (new)       | An app-wide registry: `registerHandler:forScheme:` stores a `WKURLSchemeHandler`, `applyToConfiguration:` adds every stored one to a configuration | iOS serves a custom scheme only through a handler set on the configuration before the web view exists |
| `ios/webview/InlayerWebViewImpl.m`                             | Calls `applyToConfiguration:` right after `setUpWkWebViewConfig` builds the configuration                                                          | Gives every new web view the registered handlers                                                      |
| `ios/webview/InlayerWebViewMediaCaptureHandlers.h`, `.m` (new) | An app-wide list of handlers for `requestMediaCapturePermissionForOrigin`; the first that returns a decision answers                               | Lets our code decide camera and microphone requests by origin and frame                               |
| `ios/webview/InlayerWebViewImpl.m`                             | `requestMediaCapturePermissionForOrigin` asks the handlers first                                                                                   | Routes permission requests through them                                                               |
| `…/webview/InlayerWebViewRequestInterceptors.java` (new)       | An app-wide list of `BiFunction<WebView, WebResourceRequest, WebResourceResponse>` interceptors; the first non-null response wins                  | Android serves local content by answering `shouldInterceptRequest`                                    |
| `…/webview/InlayerWebViewClient.java`                          | `shouldInterceptRequest` asks the interceptors first                                                                                               | Routes every request through them                                                                     |
| `…/webview/InlayerWebViewPermissionRequestHandlers.java` (new) | An app-wide list of `BiPredicate<WebView, PermissionRequest>` handlers; the first that returns true takes the request                              | Lets our code decide camera and microphone requests by origin                                         |
| `…/webview/InlayerWebChromeClient.java`                        | `onPermissionRequest` asks the handlers first                                                                                                      | Routes permission requests through them                                                               |
| `…/webview/InlayerWebView.java`, `InlayerWebViewManager.kt`    | Android stores the `mediaCapturePermissionGrantType` prop on the view, with a getter (upstream ignores it on Android)                              | The `media` prop reaches the handler through it                                                       |

Our own code uses these hooks: `ios/InlayerSchemeSetup.m` registers the scheme handler and the
media handler, and
`android/src/main/java/dev/axonpack/inlayer/InlayerPackage.kt` registers the request interceptor and
the permission handler. The bridge's load marker and transport need no change here: they go through
the upstream `injectedJavaScriptBeforeContentLoaded` and `onMessage`.

## Updating to a newer upstream release

1. Copy the new release's files listed above over the copy. Keep our new files (the four hook
   registries).
2. Apply the renames, for example with `sed -E -e 's/RNC([A-Z])/Inlayer\1/g' -e
   's/com\.reactnativecommunity\.webview/dev.axonpack.inlayer.webview/g' -e
   's/_SwizzleHelperWK/InlayerSwizzleHelperWK/g' -e 's/CUSTOM_SELECTOR/INLAYER_CUSTOM_SELECTOR/g' -e
   's/([^A-Za-z])stringTo([A-Za-z]+Enum)/\1inlayerStringTo\2/g' -e
   's/"\.fileprovider"/".inlayerwebview.fileprovider"/g'`, rename files that start with `RNC`, and
   add the `// @ts-nocheck` line to the TypeScript files.
3. Re-apply every row of "Code changes". `git diff` against the previous copy shows them.
4. Update the version and commit here and in `THIRD_PARTY_NOTICES.md`.
5. Check that `grep -rn "RNC\|reactnativecommunity" ios/webview android/src/main src/webview` finds
   nothing, then run the tests and both example builds, including one with react-native-webview
   installed alongside.
