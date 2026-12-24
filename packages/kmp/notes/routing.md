# Routing

Serving the bundled web app and deciding where each navigation goes.

- [x] Android serves `inlayer-www` from the app's assets on `https://inlayer.localhost`
- [x] iOS serves `inlayer-www` from the app bundle on `inlayer://localhost`
- [x] Paths resolve with `native/android`'s `RouteResolver.kt`, compiled into the shared code, so Android and iOS run the same file
- [x] Unknown paths get `404.html` with status 404; single-page apps get their fallback
- [x] Route rules send main-frame navigations to the web view, a native screen or the system browser
- [x] Android back walks the page's history; the iOS swipe-back gesture is on
- [x] The library declares `INTERNET` on Android
- [ ] Deep links into a running view (`state.navigate` covers it from app code)

## How it's built

**One resolver for every target.** `native/android/.../RouteResolver.kt` is plain Kotlin, so a Gradle `Sync` copies it into `commonMain` and iOS compiles the same file. The rest of `native/android` (the request interceptor, the file source and the transport) is copied into `androidMain` the same way. Nothing is duplicated, and `native/` stays the source.

**iOS is written in Kotlin.** The Swift core in `native/ios` can't be compiled by Kotlin/Native, and wrapping it with cinterop would need an Objective-C layer and framework linking in every app. The iOS side is small enough to write against `platform.WebKit` directly: `SchemeHandler`, `WebTransport` and `NavigationDelegate` in `iosMain`. The scheme handler is set on the `WKWebViewConfiguration` before the web view exists, as WebKit requires.

**The app has to keep `_` folders in its assets.** AGP leaves out asset folders starting with `_` by default, which drops `_inlayer/` and Next's `_next/`. A library can't change that for the app, so the README's Android snippet sets `ignoreAssetsPattern`.

**Camera and microphone come from the core.** On Android the chrome client hands `onPermissionRequest` to the core's `InlayerMedia`, which decides from the media policy, and the view asks for missing runtime permissions with an activity result launcher. One request asks at a time; a request that arrives while Android is asking gets what the app already holds. On iOS a `WKUIDelegate` (`MediaDelegate`) answers `requestMediaCapturePermissionFor`. The Swift core's `InlayerMedia` can't be called from Kotlin/Native, so `grantsMedia` in `commonMain` makes the same decision, and `commonTest` covers it on both targets.

## Won't do

- **A Gradle plugin for the copy step.** A dozen lines in the app's build file do it, and the iOS side is an Xcode build phase anyway.
- **A view without Compose.** The setup functions stay internal until someone needs to use them from plain Android views or SwiftUI.
