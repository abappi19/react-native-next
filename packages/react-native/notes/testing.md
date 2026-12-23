# Testing

| Area                          | Test                                                                |
| ----------------------------- | ------------------------------------------------------------------- |
| Resolver (Swift, Kotlin)      | `native/`, against `spec/fixtures/routes`                           |
| Protocol (shared peer)        | `packages/web`, against `spec/fixtures/rpc.json`                    |
| Bridge, app side              | `src/services/__tests__/bridge.test.ts`                             |
| Routing rules                 | `src/utils/__tests__/route-target.test.ts`                          |
| Copying the web build         | `src/utils/__tests__/copy-web.test.ts`                              |
| End to end on iOS and Android | `example/e2e/routing-and-bridge.yaml` (Maestro, on a Release build) |

Checked by hand: the iOS swipe-back gesture, since simulated edge swipes don't start WebKit's gesture.
