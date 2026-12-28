#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
BT=${BT:-$ANDROID_HOME/build-tools/35.0.0}
JAR=${JAR:-$ANDROID_HOME/platforms/android-35/android.jar}
D=build/android
mkdir -p "$D"/{classes,dex,res/drawable-nodpi,out}
ICON=iOS/App/Assets.xcassets/AppIcon.appiconset/Icon.png
convert "$ICON" -resize 192 "$D/res/drawable-nodpi/icon.png"
convert "$ICON" -resize 160 -background black -gravity center -extent 320x180 "$D/res/drawable-nodpi/banner.png"
"$BT/aapt2" compile --dir "$D/res" -o "$D/resources.zip"
if [[ -n "${ECJ:-}" ]];then
 java -jar "$ECJ" -1.8 -proc:none -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$D/classes" Android/Main.java
else
 javac -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$D/classes" Android/Main.java
fi
"$BT/d8" --lib "$JAR" --min-api 21 --output "$D/dex" "$D"/classes/io/github/ibrata2/dive/*.class
if [[ ! -e "$D/debug.keystore" ]];then
 keytool -genkeypair -alias dive -keyalg RSA -keysize 2048 -validity 3650 -keystore "$D/debug.keystore" -storepass android -keypass android -dname 'CN=Ibra Dive Test'
fi
if (( $# == 0 )); then set -- Universal Phone Tablet TV Car Box; fi
for name in "$@"; do
 version=3; permissions=""
 if [[ "$name" == Car ]];then
  permissions='<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/><uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/><uses-feature android:name="android.hardware.location.gps" android:required="false"/><uses-feature android:name="android.hardware.location" android:required="false"/>'
 fi
 slug=$(echo "$name"|tr A-Z a-z)
 cat > "$D/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.github.ibrata2.dive.$slug" android:versionCode="$version" android:versionName="1.1.0">
<uses-permission android:name="android.permission.INTERNET"/>
<uses-sdk android:minSdkVersion="21" android:targetSdkVersion="35"/>
<uses-feature android:name="android.hardware.touchscreen" android:required="false"/>
<uses-feature android:name="android.software.leanback" android:required="false"/>
$permissions
<queries><package android:name="com.google.android.youtube.tv"/><package android:name="com.google.android.youtube"/></queries>
<application android:label="Ibra Dive · $name" android:banner="@drawable/banner" android:icon="@drawable/icon" android:theme="@android:style/Theme.Material.NoActionBar" android:allowBackup="false">
<activity android:name="io.github.ibrata2.dive.Main" android:exported="true" android:windowSoftInputMode="stateHidden|adjustResize">
<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/></intent-filter>
</activity></application></manifest>
XML
 "$BT/aapt2" link -I "$JAR" --manifest "$D/AndroidManifest.xml" -o "$D/raw.apk" "$D/resources.zip"
 zip -qj "$D/raw.apk" "$D/dex/classes.dex"
 "$BT/zipalign" -f 4 "$D/raw.apk" "$D/aligned.apk"
 file="$D/out/Ibra-Dive-Android-$name.apk"
 "$BT/apksigner" sign --ks "$D/debug.keystore" --ks-pass pass:android --out "$file" "$D/aligned.apk"
 "$BT/apksigner" verify "$file"
 "$BT/aapt2" dump badging "$file"|grep '^package:'
done
