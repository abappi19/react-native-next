#!/usr/bin/env bash
# Copies the web view from the react-native-webview fork into this package under our own names,
# so it can sit next to an app's own react-native-webview. See notes/fork-changes.md.
# Usage: scripts/vendor-webview.sh <fork checkout>/packages/react-native-webview
set -euo pipefail

src="$(cd "${1:?path to the fork packages/react-native-webview folder}" && pwd)"
pkg="$(cd "$(dirname "$0")/.." && pwd)"
java_from="$src/android/src/main/java/com/reactnativecommunity/webview"
java_to="$pkg/android/src/main/java/dev/axonpack/inlayer/webview"

rm -rf "$pkg/ios/webview" "$java_to" "$pkg/src/webview" "$pkg/android/src/main/res/xml/inlayer_webview_file_provider_paths.xml"
mkdir -p "$pkg/ios/webview" "$java_to/events" "$pkg/src/webview" "$pkg/android/src/main/res/xml"

# iOS and Android only; the macOS, Windows and visionOS parts aren't used.
cp "$src"/apple/*.h "$src"/apple/*.m "$src"/apple/*.mm "$pkg/ios/webview/"
cp "$java_from"/*.java "$java_from"/*.kt "$java_to/"
cp "$java_from"/events/*.kt "$java_to/events/"
cp "$src/android/src/main/res/xml/file_provider_paths.xml" "$pkg/android/src/main/res/xml/inlayer_webview_file_provider_paths.xml"
for f in NativeRNCWebViewModule.ts RNCWebViewNativeComponent.ts WebView.tsx WebView.ios.tsx WebView.android.tsx WebView.styles.ts WebViewShared.tsx WebViewTypes.ts; do
  cp "$src/src/$f" "$pkg/src/webview/$f"
done

# Every name that is global to the app gets our prefix: ObjC classes and protocols, C functions and
# constants, the Java package, the native component and module names, the codegen spec, and the
# file provider authority.
find "$pkg/ios/webview" "$java_to" "$pkg/src/webview" -type f -print0 | xargs -0 sed -i '' -E \
  -e 's/RNC([A-Z])/Inlayer\1/g' \
  -e 's/com\.reactnativecommunity\.webview/dev.axonpack.inlayer.webview/g' \
  -e 's/_SwizzleHelperWK/InlayerSwizzleHelperWK/g' \
  -e 's/CUSTOM_SELECTOR/INLAYER_CUSTOM_SELECTOR/g' \
  -e 's/([^A-Za-z])stringTo([A-Za-z]+Enum)/\1inlayerStringTo\2/g' \
  -e 's/"\.fileprovider"/".inlayerwebview.fileprovider"/g'

for f in $(find "$pkg/ios/webview" "$java_to" "$pkg/src/webview" -type f -name '*RNC*'); do
  mv "$f" "$(dirname "$f")/$(basename "$f" | sed 's/RNC/Inlayer/')"
done

# Upstream checks these with its own TypeScript settings; ours are stricter, so they're not rechecked here.
for f in "$pkg"/src/webview/*; do
  printf '%s\n' '// @ts-nocheck -- vendored from react-native-webview (see notes/fork-changes.md)' | cat - "$f" > "$f.tmp" && mv "$f.tmp" "$f"
done

echo "Vendored $(git -C "$src" rev-parse --short HEAD) from $src"
