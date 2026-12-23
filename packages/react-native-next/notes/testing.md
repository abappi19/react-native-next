# Testing

| Area                  | Test                                                                               |
| --------------------- | ---------------------------------------------------------------------------------- |
| Resolver (TypeScript) | `src/utils/__tests__/resolve-route.test.ts`, against `fixtures/resolve-route.json` |
| Resolver (Swift)      | `native-tests/ios/main.swift`, run by `bun run test:ios`                           |
| Resolver (Kotlin)     | `android/src/test/.../RouteResolverTest.kt`, run by Gradle                         |
| Route table           | `src/utils/__tests__/resolve-route.test.ts`                                        |
| Bridge, app side      | `src/utils/__tests__/handle-bridge-message.test.ts`                                |
| Bridge, page side     | `src/services/__tests__/web-bridge.test.ts`                                        |
| Routing rules         | `src/utils/__tests__/route-target.test.ts`                                         |
| Next helpers          | `src/__tests__/next.test.ts`                                                       |
| End to end on iOS     | `example/expo/e2e/routing-and-bridge.yaml` (Maestro)                               |

The fixture comes from a real export of `example/next` with Next 16. Rebuild it when the example's routes change.

Checked by hand: the iOS swipe-back gesture, since simulated edge swipes don't start WebKit's gesture.
