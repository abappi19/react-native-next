#!/usr/bin/env bash
# Publishes each public package whose version isn't on npm yet, web first because react-native
# depends on it. In .github/workflows/release.yml npm authenticates with trusted publishing (OIDC).
# `bun pm pack` turns `workspace:*` into the real version. DRY_RUN=1 packs and runs
# `npm publish --dry-run` instead, and creates no tags.
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT

for dir in packages/web packages/react-native; do
  name=$(node -p "require('./$dir/package.json').name")
  version=$(node -p "require('./$dir/package.json').version")
  if npm view "$name@$version" version >/dev/null 2>&1; then
    echo "$name@$version is already on npm, skipping"
    continue
  fi
  tgz="$out/$(basename "$dir").tgz"
  (cd "$dir" && bun run build && bun pm pack --filename "$tgz" --quiet)
  npm publish "$tgz" --access public ${DRY_RUN:+--dry-run}
  [ -n "${DRY_RUN:-}" ] && continue
  # changesets/action pushes tags and turns these lines into GitHub releases.
  git tag "$name@$version"
  echo "New tag: $name@$version"
done
