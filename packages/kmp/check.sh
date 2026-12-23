#!/usr/bin/env bash
# Runs every check for the KMP package: format, ABI, the Android host tests, the iOS simulator tests and the example build.
# Run it before opening a pull request: ./check.sh
set -euo pipefail
cd "$(dirname "$0")"

tasks=(spotlessCheck :inlay:checkKotlinAbi :inlay:testAndroidHostTest)
[ "$(uname -s)" = Darwin ] && tasks+=(:inlay:iosSimulatorArm64Test)

./gradlew "${tasks[@]}" "$@"
./gradlew -p example :androidApp:assembleDebug "$@"
