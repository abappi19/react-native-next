# Native core

The iOS and Android code every host shares. It has no framework in it: React Native, Flutter and
Kotlin Multiplatform hosts each compile these sources into their own library and call them from
their web view.

| Piece                            | iOS (`ios/`, a Swift package)                                                               | Android (`android/`, an Android library)                                            |
| -------------------------------- | ------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| Resolver (`spec/ROUTES.md`)      | `RouteResolver.swift`                                                                       | `RouteResolver.kt` (plain Kotlin), `RouteTableJson.kt`                              |
| Serving the export               | `InlayerSchemeHandler`: `install(on:)` a `WKWebViewConfiguration` before the web view exists | `InlayerRequestInterceptor`: call `intercept(request)` from `shouldInterceptRequest` |
| Reading files                    | `InlayerFiles`: `.bundle`, `.directory(url)` or your own                                     | `InlayerFiles`: `assets(assetManager)` or your own                                   |
| Bridge transport (`spec/RPC.md`) | `InlayerBridge(webView:onMessage:onLoad:)`, `send(_:)`, `InlayerSender`                            | `InlayerBridge(webView, onLoad = …, onMessage = …)`, `send(text)`, `InlayerSender`               |
| Camera and microphone (`spec/ROUTES.md`) | `InlayerMedia.decide(policy:origin:frame:type:)` from `requestMediaCapturePermissionFor`, returning the `WKPermissionDecision` | `InlayerMedia.onPermissionRequest(request, policy, context, ask)` from `onPermissionRequest` |

The transport moves message text and tells the host who sent it. The host runs the checks in
`spec/RPC.md` (version, then origin and frame, so it can answer `FORBIDDEN`), and owns ids, `$`
methods and the ready queue. `onLoad` runs when a new document starts in the main frame, before any
of its messages, so the host resets its ready queue there and never on a page-started callback.

WebKit takes URL scheme handlers only when the web view is created, so on iOS the host needs the
configuration first. On Android the interceptor and the transport work on any existing `WebView`; the
transport needs a system web view with `WEB_MESSAGE_LISTENER` and `DOCUMENT_START_SCRIPT`.

## Tests

Both run the resolver against `spec/fixtures/routes` and check that `onLoad` comes before the
page's messages on every load. iOS also checks the media policy's decisions. On Android that check needs a device or emulator:

```sh
cd native/ios && xcrun swift test
cd native/android && ./gradlew testDebugUnitTest connectedDebugAndroidTest
```
