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

Checked on the emulator and the simulator with a test page: the page loads from the app origin, the transport is there, a call returns its value, an unknown method gets `UNKNOWN_METHOD`, a frame inside the page gets `FORBIDDEN` (Android), a dynamic path loads through the fallback, Android back returns to the previous page, and a native route rule opens the native screen.
