# Native core

The iOS and Android code every host shares. It has no framework in it: React Native, Flutter and
Kotlin Multiplatform hosts each compile these sources into their own library and call them from
their web view.

| Piece                            | iOS (`ios/`, a Swift package)                                                               | Android (`android/`, an Android library)                                            |
| -------------------------------- | ------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| Resolver (`spec/ROUTES.md`)      | `RouteResolver.swift`                                                                       | `RouteResolver.kt` (plain Kotlin), `RouteTableJson.kt`                              |
| Serving the export               | `InlayerSchemeHandler`: `install(on:)` a `WKWebViewConfiguration` before the web view exists | `InlayerRequestInterceptor`: call `intercept(request)` from `shouldInterceptRequest` |
| Reading files                    | `InlayerFiles`: `.bundle`, `.directory(url)` or your own                                     | `InlayerFiles`: `assets(assetManager)` or your own                                   |
| Bridge transport (`spec/RPC.md`) | `InlayerBridge(webView:onMessage:)`, `send(_:)`, `InlayerSender`                              | `InlayerBridge(webView, onMessage = …)`, `send(text)`, `InlayerSender`                |

The transport moves message text and tells the host who sent it. The host runs the checks in
`spec/RPC.md` (version, then origin and frame, so it can answer `FORBIDDEN`), and owns ids, `$`
methods and the ready queue.

WebKit takes URL scheme handlers only when the web view is created, so on iOS the host needs the
configuration first. On Android the interceptor and the transport work on any existing `WebView`; the
transport needs a system web view with `WEB_MESSAGE_LISTENER`.

## Tests

Both run the resolver against `spec/fixtures/routes`:

```sh
cd native/ios && xcrun swift test
cd native/android && ./gradlew testDebugUnitTest
```
