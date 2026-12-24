#!/usr/bin/env bash
# Copies the framework-free core from native/ into this package, so it ships inside the npm package.
# The copies are gitignored; edit the sources in native/.
set -euo pipefail
cd "$(dirname "$0")/.."
core=../../native
rm -rf ios/core android/core
mkdir -p ios/core android/core/dev/axonpack/inlayer
cp "$core"/ios/Sources/Inlayer/*.swift ios/core/
cp "$core"/android/src/main/java/dev/axonpack/inlayer/*.kt android/core/dev/axonpack/inlayer/
