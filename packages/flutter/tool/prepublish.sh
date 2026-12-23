#!/bin/sh
# Replaces the links to the shared native core (native/ in the repo) with copies, since pub.dev only
# ships files inside the package. Run before `dart pub publish`; `git checkout -- ios android` undoes it.
set -e
cd "$(dirname "$0")/.."
for link in ios/inlayer/Sources/inlayer/core android/src/main/core; do
  target=$(cd "$link" && pwd -P)
  rm "$link"
  cp -R "$target" "$link"
done
