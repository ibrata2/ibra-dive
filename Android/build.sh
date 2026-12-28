#!/usr/bin/env bash
# Builds the three Android apps. Needs JDK 17, Android SDK 35 and ImageMagick.
#   KEYSTORE, KEYSTORE_PASS: the signing key. Without them a throwaway key is made.
#   TEST=1: a build that a test can drive. Never release it.
set -euo pipefail
cd "$(dirname "$0")/.."
BT=${BT:-$(ls -d "$ANDROID_HOME"/build-tools/35.* | tail -1)}
JAR=${JAR:-$ANDROID_HOME/platforms/android-35/android.jar}
VERSION=$(cat Release/version.txt); IFS=. read -r a b c <<<"$VERSION"; CODE=$((a*10000+b*100+c))
D=build/android; rm -rf "$D/classes" "$D/dex" "$D/res" "$D/gen"; mkdir -p "$D"/{classes,dex,out,gen/r}
cp -R Android/res "$D/res"; mkdir -p "$D"/res/{drawable-nodpi,mipmap-xxxhdpi}
ICON=iOS/App/Assets.xcassets/AppIcon.appiconset/Icon.png
convert "$ICON" -resize 192 "$D/res/mipmap-xxxhdpi/icon.png"
convert "$ICON" -resize 300 -background black -gravity center -extent 432x432 "$D/res/drawable-nodpi/front.png"
convert "$ICON" -resize 170 -background black -gravity center -extent 320x180 "$D/res/drawable-nodpi/banner.png"
cat > "$D/gen/Build2.java" <<J
package io.github.ibrata2.dive;
final class Build2 { static final String VERSION="$VERSION"; static final boolean TEST=$([[ "${TEST:-}" == 1 ]] && echo true || echo false); }
J
"$BT/aapt2" compile --dir "$D/res" -o "$D/resources.zip"
manifest() { # id suffix, label
 cat <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.github.ibrata2.ibradive$1" android:versionCode="$CODE" android:versionName="$VERSION">
<uses-sdk android:minSdkVersion="21" android:targetSdkVersion="34"/>
<uses-permission android:name="android.permission.INTERNET"/><uses-permission android:name="android.permission.RECORD_AUDIO"/><uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/><uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE"/><uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE"/>
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>
$3
<uses-feature android:name="android.hardware.touchscreen" android:required="false"/><uses-feature android:name="android.software.leanback" android:required="false"/><uses-feature android:name="android.hardware.microphone" android:required="false"/>
<queries><intent><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent><intent><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/></intent>
<intent><action android:name="android.speech.RecognitionService"/></intent><intent><action android:name="android.intent.action.TTS_SERVICE"/></intent></queries>
<application android:label="$2" android:icon="@mipmap/icon" android:banner="@drawable/banner" android:theme="@style/App" android:allowBackup="false" android:supportsRtl="true" android:usesCleartextTraffic="true">
<activity android:name="io.github.ibrata2.dive.Main" android:exported="true" android:launchMode="singleTask" android:windowSoftInputMode="stateHidden|adjustResize">
<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/></intent-filter>
<intent-filter><action android:name="android.intent.action.VIEW"/><category android:name="android.intent.category.DEFAULT"/><category android:name="android.intent.category.BROWSABLE"/><data android:scheme="ibradive" android:host="openrouter"/></intent-filter></activity>
<activity android:name="io.github.ibrata2.dive.Start" android:exported="true" android:label="Ibra Dive" android:theme="@style/Clear" android:taskAffinity="" android:excludeFromRecents="true" android:configChanges="orientation|screenSize|keyboardHidden">
<intent-filter><action android:name="android.intent.action.ASSIST"/><category android:name="android.intent.category.DEFAULT"/></intent-filter>
<intent-filter><action android:name="android.intent.action.VOICE_COMMAND"/><category android:name="android.intent.category.DEFAULT"/></intent-filter></activity>
<service android:name="io.github.ibrata2.dive.Hands" android:exported="true" android:label="Ibra Dive" android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"><intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter><meta-data android:name="android.accessibilityservice" android:resource="@xml/access"/></service>
<service android:name="io.github.ibrata2.dive.Call" android:exported="false" android:foregroundServiceType="microphone|mediaProjection|specialUse"><property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Typed requests while the owner has turned the microphone off"/></service>
<service android:name="io.github.ibrata2.dive.Tile" android:exported="true" android:label="Ibra Dive" android:icon="@drawable/bars" android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"><intent-filter><action android:name="android.service.quicksettings.action.QS_TILE"/></intent-filter></service>
</application></manifest>
XML
}
manifest "" "Ibra Dive" "" > "$D/AndroidManifest.xml"
"$BT/aapt2" link -I "$JAR" --manifest "$D/AndroidManifest.xml" --java "$D/gen/r" --custom-package io.github.ibrata2.dive -o "$D/raw.apk" "$D/resources.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options,-deprecation -nowarn -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$D/classes" Android/src/*.java "$D/gen/Build2.java" $(find "$D/gen/r" -name '*.java')
find "$D/classes" -name '*.class' -print0 | xargs -0 "$BT/d8" --release --lib "$JAR" --min-api 21 --output "$D/dex"
if [[ -z "${KEYSTORE:-}" ]]; then
 KEYSTORE="$D/throwaway.keystore"; KEYSTORE_PASS=android
 [[ -e "$KEYSTORE" ]] || keytool -genkeypair -alias dive -keyalg RSA -keysize 2048 -validity 3650 -keystore "$KEYSTORE" -storepass android -keypass android -dname 'CN=Ibra Dive Test'
fi
export KEYSTORE_PASS
gps='<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/><uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/><uses-feature android:name="android.hardware.location" android:required="false"/><uses-feature android:name="android.hardware.location.gps" android:required="false"/>'
for name in Phone TV Car; do
 case $name in Phone) manifest "" "Ibra Dive" "";; TV) manifest .tv "Ibra Dive TV" "";; Car) manifest .car "Ibra Dive Car" "$gps";; esac > "$D/AndroidManifest.xml"
 "$BT/aapt2" link -I "$JAR" --manifest "$D/AndroidManifest.xml" -o "$D/raw.apk" "$D/resources.zip"
 zip -qj "$D/raw.apk" "$D/dex/classes.dex"
 "$BT/zipalign" -f 4 "$D/raw.apk" "$D/aligned.apk"
 file="$D/out/Ibra-Dive-Android-$name.apk"
 "$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --out "$file" "$D/aligned.apk"
 "$BT/apksigner" verify --print-certs "$file" | head -2
done
ls -la "$D/out"
