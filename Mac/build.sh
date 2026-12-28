#!/usr/bin/env bash
# Builds Ibra Dive for Mac, for Apple and Intel processors. TEST=1 adds the self-test.
set -euo pipefail
cd "$(dirname "$0")/.."
D=build/mac; A="$D/Ibra Dive.app"; rm -rf "$D"; mkdir -p "$A/Contents/MacOS" "$A/Contents/Resources" "$D/icon.iconset"
V=$(cat Release/version.txt); flags=(); [[ "${TEST:-}" == 1 ]] && flags=(-D TEST)
for arch in arm64 x86_64; do
 swiftc -O -swift-version 5 -parse-as-library -target $arch-apple-macos14.0 ${flags[@]+"${flags[@]}"} -module-name IbraDive Mac/Sources/*.swift -o "$D/$arch"
done
lipo -create "$D/arm64" "$D/x86_64" -output "$A/Contents/MacOS/IbraDive"
sed "s/VERSION/$V/g" Mac/Info.plist > "$A/Contents/Info.plist"; plutil -lint "$A/Contents/Info.plist"
# A Mac icon has a margin and round corners.
swift Mac/icon.swift iOS/App/Assets.xcassets/AppIcon.appiconset/Icon.png "$D/icon.png"
for s in 16 32 128 256 512; do sips -z $s $s "$D/icon.png" --out "$D/icon.iconset/icon_${s}x$s.png" >/dev/null; sips -z $((s*2)) $((s*2)) "$D/icon.png" --out "$D/icon.iconset/icon_${s}x$s@2x.png" >/dev/null; done
iconutil -c icns "$D/icon.iconset" -o "$A/Contents/Resources/AppIcon.icns"
codesign --force --sign - --identifier io.github.ibrata2.ibradive.mac "$A"; codesign --verify --strict "$A"
mkdir "$D/dmg"; cp -R "$A" "$D/dmg/"; ln -s /Applications "$D/dmg/Applications"
hdiutil create -quiet -volname "Ibra Dive" -srcfolder "$D/dmg" -format UDZO "$D/Ibra-Dive-Mac.dmg"
lipo -info "$A/Contents/MacOS/IbraDive"; ls -la "$D"/*.dmg
