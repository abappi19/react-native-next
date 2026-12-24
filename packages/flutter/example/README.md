# inlayer example

Shows the shared site in `example/web` and implements the app side of its bridge (`example/web/bridge.ts`).

```sh
# from the repo root
bun install
(cd example/web && bun run build)
# from packages/flutter/example
dart run inlayer:bundle ../../../example/web/out
flutter run
maestro test e2e/bridge-and-routing.yaml
maestro test e2e/media-android.yaml   # Android only
maestro test e2e/media-ios.yaml       # iOS only
```
