# Testing

| Area                          | Test                                                            |
| ----------------------------- | --------------------------------------------------------------- |
| Resolver                      | `RouteResolverTest`, against `spec/fixtures/routes/*.json`      |
| Receiving calls from the page | `BridgeReceiveTest`, against `spec/fixtures/rpc.json`           |
| Calling the page              | `BridgeCallTest`: ready queue, results, errors, timeout, reload |
| Route rules                   | `RouteTargetTest`                                               |

The tests are in `inlayer/src/commonTest` and run on the Android host and the iOS simulator. A Gradle task turns `spec/fixtures` into Kotlin string constants, so every target reads them the same way.

```sh
./check.sh   # format, ABI, both test runs, and the example's Android build
```

`example/e2e/bridge-and-routing.yaml` (Maestro) runs the example against the shared `example/web` export on an iOS simulator or an Android emulator. It checks every method in the example's contract in both directions (`getPlatform`, `confirm`, `$track`, `cartCount`, `$showBanner`), client-side navigation into dynamic App Router routes and the Pages Router (which loads the `_next/static` chunks), going back with the app's Back button and Android's back button, and a native route rule.

`example/e2e/media-android.yaml` (Android only) opens the example's Camera page and checks each media policy with the example's "Media" toggle: `prompt` asks for `CAMERA` and the page gets the camera once the user allows it, `deny` refuses even when the app holds `CAMERA`, `grant` gets it with no prompt, and `grant` without `CAMERA` refuses without asking.

`example/e2e/media-ios.yaml` (iOS only) does the same on a simulator: `deny` refuses, `prompt` gets the camera, and `grant` gets it in a new web view. The simulator reports the camera as authorized and shows no system dialog, so `grant` without the permission needs a device. `MediaDecisionTest` covers that case, and every other rule, in `commonTest`.

Checked by hand on the emulator with a test page: a frame inside the page gets `FORBIDDEN`. Simulated edge swipes don't start WebKit's swipe-back gesture, so the iOS swipe-back needs a check by hand.
