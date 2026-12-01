#!/usr/bin/env bash
# Builds the Debug app, installs it on a simulator and captures every screen via the `-demo <screen>`
# launch argument (DEBUG-only fixtures; see SpareBirds/App/PreviewFixtures.swift).
# Usage: ios/scripts/screenshots.sh [simulator-udid] [out-dir]
set -euo pipefail
cd "$(dirname "$0")/.."
UDID="${1:-$(xcrun simctl list devices available | grep -m1 'iPhone 17 Pro (' | grep -oE '[0-9A-F-]{36}')}"
OUT="${2:-build/screenshots}"
mkdir -p "$OUT"
xcrun simctl boot "$UDID" 2>/dev/null || true
xcrun simctl status_bar "$UDID" override --time 9:41 --cellularBars 4 --batteryLevel 100 --batteryState charged >/dev/null 2>&1 || true
xcodebuild -project SpareBirds.xcodeproj -scheme SpareBirds -configuration Debug \
  -destination "platform=iOS Simulator,id=$UDID" -derivedDataPath build/DerivedData \
  -clonedSourcePackagesDirPath build/SourcePackages build -quiet
APP="build/DerivedData/Build/Products/Debug-iphonesimulator/SpareBirds.app"
xcrun simctl install "$UDID" "$APP"
SCREENS="${SCREENS:-signin-business preferences explore gate post myslots community profile profile-business posted notconfigured}"
i=0
for s in $SCREENS; do
  i=$((i+1))
  xcrun simctl launch --terminate-running-process "$UDID" app.sparebirds -demo "$s" >/dev/null
  sleep "${WAIT:-3}"
  xcrun simctl io "$UDID" screenshot "$OUT/$(printf %02d $i)-$s.png" >/dev/null 2>&1
  echo "captured $s"
done
