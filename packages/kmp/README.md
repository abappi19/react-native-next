# Inlayer for Kotlin Multiplatform

Shows a web app's static build inside a Compose Multiplatform app on Android and iOS, and connects the page and the app with typed calls both ways.

The build is served from a fixed in-app origin, with no local server:

| Platform | Origin                      | Served by                                             |
| -------- | --------------------------- | ----------------------------------------------------- |
| Android  | `https://inlayer.localhost` | the web view client's `shouldInterceptRequest`        |
| iOS      | `inlayer://localhost`       | a `WKURLSchemeHandler` set before the web view exists |

Every path resolves from the build's route table, including Next's `[id]`, `[...slug]` and `[[...opt]]` pages, and unknown paths get `404.html` with status 404. The web app's own router keeps working. `spec/ROUTES.md` and `spec/RPC.md` at the repository root describe the serving and the bridge in full.

The package isn't on Maven Central yet. Its coordinate will be `dev.axonpack:inlayer`.

## Setup

```kotlin
// shared/build.gradle.kts
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("dev.axonpack:inlayer:0.1.0")
        }
    }
}
```

On Android the library adds the `INTERNET` permission to your manifest. The web view fails every load without it, even though nothing goes to the network. It also needs a system web view with `WEB_MESSAGE_LISTENER` (any recent Android System WebView has it).

## Bundling the web build

Build the web app with `inlayer build` from `@inlayer/web` first. It writes the export, with `_inlayer/routes.json` inside it, to the web app's `out/` folder. Then copy that folder into the app as `inlayer-www`. While copying, `x.inlayer.html` replaces `x.html`, and no `.inlayer.html` file ships (`spec/WEB-BUILD.md`).

On Android, in the app module's `build.gradle.kts`:

```kotlin
val webOut = file("../web/out") // your web app's export
val inlayerWww by tasks.registering(Sync::class) {
    from(webOut) {
        exclude { it.name.endsWith(".html") && File(it.file.parentFile, it.name.replace(Regex("\\.html$"), ".inlayer.html")).exists() }
        rename("(.*)\\.inlayer\\.html", "$1.html")
    }
    into(layout.buildDirectory.dir("inlayer/inlayer-www"))
}
tasks.named("preBuild") { dependsOn(inlayerWww) }

android {
    sourceSets.getByName("main").assets.directories += "build/inlayer"
    // AGP leaves out asset folders whose names start with "_" by default, which drops _inlayer (the
    // route table) and Next's _next (every script and stylesheet). This keeps them.
    androidResources { ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~" }
}
```

A library can't change an app's asset settings, so the `ignoreAssetsPattern` line has to be in your app. Without it the page loads with no routes, scripts or styles.

On iOS, add a Run Script build phase after "Copy Bundle Resources" in Xcode:

```sh
src="$SRCROOT/../web/out" # your web app's export
dest="$TARGET_BUILD_DIR/$UNLOCALIZED_RESOURCES_FOLDER_PATH/inlayer-www"
rm -rf "$dest" && cp -R "$src" "$dest"
find "$dest" -name '*.inlayer.html' | while read -r f; do mv "$f" "${f%.inlayer.html}.html"; done
```

## Showing the web app

```kotlin
@Composable
fun WebScreen() {
    val state = rememberInlayerState(initialPath = "/")
    val bridge = remember {
        Bridge().apply {
            handle("getPlatform") { "android" }
            handle("getUser") { users.find(arg<String>(0)) }
            handle("track") { analytics.log(arg<String>(0)) }
        }
    }
    InlayerView(
        state,
        bridge,
        Modifier.fillMaxSize(),
        rules = listOf(RouteRule(Regex("^/scan"), RouteTarget.Native)),
        onNativeRoute = { path -> openScanner(path) },
    )
}
```

- Android back walks the page's history while there is any, and the iOS swipe-back gesture is on.
- On iOS the page is visible to VoiceOver and to UI test tools.
- `media` decides what the page may do with the camera and microphone (see below).
- `state.navigate("/items/7")` moves the page with the web app's own router. `state.goBack()` goes back in the page's history and returns false when there's nothing to go back to.

## Camera and microphone

The page's `getUserMedia` goes through `media`. Only the app origin is granted, and on iOS only the main frame.

| `MediaPolicy`      | Android                                                                                             | iOS                                                                               |
| ------------------ | --------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- |
| `Deny`             | Every request is refused                                                                            | Every request is refused                                                          |
| `Prompt` (default) | Android asks for a missing `CAMERA` or `RECORD_AUDIO` permission, then grants what the user allowed | Granted, so iOS shows its own dialog when the app doesn't hold the permission yet |
| `Grant`            | Granted when the app already holds the permission, with no prompt                                   | Granted when the app already holds the permission, with no prompt                 |

On Android, declare `android.permission.CAMERA` and `android.permission.RECORD_AUDIO` in your app's manifest for whatever the page uses; the library doesn't add them. The prompt goes through the hosting activity's `ActivityResultRegistry`, which any `ComponentActivity` has.

On iOS, add `NSCameraUsageDescription` and `NSMicrophoneUsageDescription` to your app's `Info.plist` before the page uses the camera or microphone. iOS refuses real capture without them, and WebKit may hide `navigator.mediaDevices`. WebKit's own per-site prompt never shows. WebKit keeps a camera or microphone grant after it's given, across navigations, until the page is reloaded or the view goes away. A stricter `media` takes effect at the next reload. A refusal isn't kept.

## The bridge

The page uses `@inlayer/web` to call the app and to answer the app's calls. Kotlin and the page agree on method names and on JSON-shaped arguments and results. Kotlin converts them with kotlinx.serialization, so use `@Serializable` classes for anything that isn't a primitive, list or map.

Every method can be called two ways. `call` waits for one value or one error. `send` sends the same method without waiting (a `$` signal), and it never gets an answer. The page can do the same: its `$track(...)` runs the `track` handler and drops the result. Handler names never start with `$`.

```kotlin
// The page calls these.
bridge.handle("getUser") { users.find(arg<String>(0)) } // arguments by position
bridge.handle("ping") { } // returns Unit: the page gets no value

// The app calls the page.
val count: Int = bridge.call("cartCount")
val saved: Boolean = bridge.call<String, Boolean>("save", draft)
bridge.send("showBanner", "Saved") // doesn't wait
```

- Calls and sends to the page wait until the page's bridge is ready, then go out in order.
- A call fails with `BridgeException` when the page answers with an error, when no answer arrives within `timeout` (30 seconds by default), or when the page reloads first. `code` holds the error code from `spec/RPC.md`, such as `TIMEOUT` or `HANDLER_FAILED`.
- Only the main frame on the app origin may call the app. Other frames and origins get `FORBIDDEN`, and unknown methods get `UNKNOWN_METHOD`.
- The page's uncaught errors and promise rejections reach `bridge.onWebError`.
- Use the bridge from the main thread.

## Reference

### `InlayerView`

```kotlin
@Composable
fun InlayerView(
    state: InlayerState,
    bridge: Bridge,
    modifier: Modifier = Modifier,
    rules: List<RouteRule> = emptyList(),
    onNativeRoute: (path: String) -> Unit = {},
    media: MediaPolicy = MediaPolicy.Prompt,
)
```

Shows the bundled `inlayer-www` folder from the app origin, opening at `state.initialPath`, with `bridge` connected to the page. `media` answers the page's camera and microphone requests (see [Camera and microphone](#camera-and-microphone)).

### `MediaPolicy`

`enum class MediaPolicy { Deny, Prompt, Grant }`. What the page may do with the camera and microphone.

### `InlayerState` and `rememberInlayerState`

| Member                                    | What it does                                                              |
| ----------------------------------------- | ------------------------------------------------------------------------- |
| `rememberInlayerState(initialPath = "/")` | Creates and remembers the state                                           |
| `initialPath: String`                     | The path the view opens at                                                |
| `navigate(path: String)`                  | Sends the page to `path` with its own router, once the page is ready      |
| `goBack(): Boolean`                       | Goes back in the page's history; false when there's nothing to go back to |

### `Bridge`

| Member                                                                    | What it does                                                                                                    |
| ------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| `Bridge(timeout: Duration = 30.seconds)`                                  | Creates a bridge. `timeout` applies to calls to the page                                                        |
| `handle(method) { … }`                                                    | Registers a method the page can call. Read arguments with `arg<T>(index)`; return the value, or `Unit` for none |
| `handleJson(method) { args: JsonArray -> JsonElement? }`                  | The same with raw JSON; return null for no value                                                                |
| `call<R>(method)`, `call<A, R>(method, a)`, `call<A, B, R>(method, a, b)` | Calls a page method and returns its value. Suspends                                                             |
| `callJson(method, args: List<JsonElement>): JsonElement?`                 | The same with raw JSON                                                                                          |
| `send(method)`, `send<A>(method, a)`                                      | Sends a page method without waiting, as a `$` signal                                                            |
| `sendJson(method, args: List<JsonElement>)`                               | The same with raw JSON                                                                                          |
| `onWebError: ((message: String, stack: String?) -> Unit)?`                | Receives the page's uncaught errors and rejections                                                              |
| `timeout: Duration`                                                       | How long a call waits for the page                                                                              |

Method names match `^[A-Za-z_][A-Za-z0-9_]*$`. `handle`, `call` and `send` throw `IllegalArgumentException` for other names, including any name that starts with `$`.

### `Args`

| Member                  | What it does                                                            |
| ----------------------- | ----------------------------------------------------------------------- |
| `arg<T>(index: Int): T` | Decodes argument `index` as `T`; a missing argument decodes from `null` |
| `json: JsonArray`       | The raw arguments                                                       |

### `BridgeException`

Thrown by `call` and `callJson`. `code` is `TIMEOUT`, `HANDLER_FAILED`, `UNKNOWN_METHOD`, `FORBIDDEN` or `VERSION`, and `message` says what happened.

### `RouteRule` and `RouteTarget`

`RouteRule(match: Regex, target: RouteTarget)`. Rules apply to navigations of the main frame and are checked in order. The first rule whose `match` finds the path decides; for a URL off the app origin, `match` is tried on the full URL. With no matching rule, the app origin stays in the view (`Web`) and anything else opens in the system browser (`External`).

| `RouteTarget` | Where the navigation goes                          |
| ------------- | -------------------------------------------------- |
| `Web`         | Stays in the view                                  |
| `Native`      | `onNativeRoute(path)`; the view stays where it was |
| `External`    | The system browser                                 |

### Android core classes

On Android the package also exposes the shared native core it's built on: `InlayerRequestInterceptor`, `InlayerFiles`, `InlayerBridge`, `InlayerSender`, `InlayerMedia`, `InlayerMediaPolicy`, `InlayerMediaDecision`, `RouteResolver`, `RouteTable`, `Resolution` and `parseRouteTable`. They serve and connect a `WebView` you create yourself; `native/README.md` describes them.

## Example

`example/` is a Compose Multiplatform app (Android and iOS) that shows the repository's shared example web app, `example/web`, and implements both sides of its contract (`example/web/bridge.ts`). From the repository root:

```sh
bun install && cd example/web && bun run build && cd -   # writes example/web/out
cd packages/kmp
./gradlew -p example :androidApp:installDebug            # Android
open example/iosApp/iosApp.xcodeproj                     # iOS, then run in Xcode
maestro test example/e2e/bridge-and-routing.yaml         # the end-to-end flow, on either
maestro test example/e2e/media-android.yaml              # the media policy, Android only
maestro test example/e2e/media-ios.yaml                  # the media policy, iOS only
```

## Development

```sh
./check.sh   # format, ABI, tests on the Android host and the iOS simulator, the example build
```

The tests run `spec/fixtures` on every target. `notes/` explains how the package is put together.
