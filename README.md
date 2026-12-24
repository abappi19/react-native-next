# inlayer

inlayer runs a static web build (a Next.js export, a single-page app or a plain static site) inside a
native app. The app serves the files from a fixed origin inside the app, with no local server,
resolves every route from the build's own output, and gives the page typed calls to native code and
back.

| Folder                  | What it holds                                                                                     |
| ----------------------- | ------------------------------------------------------------------------------------------------- |
| `spec/`                 | The rules every platform follows (serving, the bridge protocol, the web build) and their fixtures |
| `native/`               | The iOS and Android code every host builds on                                                     |
| `packages/web`          | [`@inlayer/web`](packages/web): what the web app imports, plus the build step                     |
| `packages/react-native` | [`@inlayer/react-native`](packages/react-native): the React Native host for iOS and Android       |
| `packages/flutter`      | [`inlayer`](packages/flutter) on pub.dev: the Flutter host for iOS and Android                    |
| `packages/kmp`          | [`dev.axonpack:inlayer`](packages/kmp): the Kotlin Multiplatform host for Android and iOS         |
| `example/web`           | A Next.js site every example app bundles                                                          |

## Development

Bun 1.4.2 and Node 24.

```sh
bun install
bun run build
bun run test
bun run check-types
bun run lint
bun run format
```

`example/web` builds with `bun run build` (for the app) or `bun run build:browser`.
`bun run check:variants` there builds it four ways and checks which `.inlayer.*` files each build
used. The native tests are `xcrun swift test` in `native/ios` and `./gradlew testDebugUnitTest` in
`native/android`. The Flutter package runs `flutter test` and `dart analyze` in `packages/flutter`.

## License

MIT
