#!/usr/bin/env bash
# Drives a real call on an emulator. $1: Phone, TV or Car.
set -uo pipefail
name=$1; out=shots/$name; mkdir -p "$out"; rm -f "$out"/*; pkg=io.github.ibrata2.ibradive
NAV=0; [[ $name == Car ]] && NAV=48 # The car's test screen keeps a bar of buttons below.
case $name in TV) pkg=$pkg.tv;; Car) pkg=$pkg.car;; esac
python3 Tests/Android/brain.py "$out" & brain=$!
shot() { adb exec-out screencap -p > "$out/$1.png"; }
[[ $name == Car ]] && { adb shell wm size 1024x600; adb shell wm density 160; sleep 3; }
[[ $name == Phone ]] && { adb shell 'echo "_ --disable-fre --no-first-run --no-default-browser-check" > /data/local/tmp/chrome-command-line'; adb shell am set-debug-app --persistent com.android.chrome; adb shell pm grant com.android.chrome android.permission.POST_NOTIFICATIONS; }
adb shell settings put global hide_error_dialogs 1; sleep 25
adb install -r build/android/out/Ibra-Dive-Android-$name.apk || exit 1
adb shell am start -W -n $pkg/io.github.ibrata2.dive.Main; sleep 4; shot 1-setup
adb shell settings put secure enabled_accessibility_services $pkg/io.github.ibrata2.dive.Hands; adb shell settings put secure accessibility_enabled 1
adb shell pm grant $pkg android.permission.RECORD_AUDIO; adb shell pm grant $pkg android.permission.POST_NOTIFICATIONS 2>/dev/null
sleep 3; adb logcat -c
adb shell "am start -W -n $pkg/io.github.ibrata2.dive.Main --es base http://10.0.2.2:8099/v1 --es say 'سوي هذا الشي من الجهاز' --ei wait $([[ $name == Phone ]] && echo 1800 || echo 13000)"
# Android 5 to 10 ask before the screen is shared.
[[ $name == Car ]] && { sleep 3; shot 2-share; adb shell input tap 722 361; sleep 2; }
sleep 1; shot 2-call
[[ $name == Phone ]] || { adb shell input keyevent 3; sleep 2; }
for i in $(seq 1 100); do sleep 1; [[ $i == 16 ]] && shot 3-work; grep -q 'stage 7' "$out/brain.log" && break; done
sleep 3; shot 3-ask; [[ $name == TV ]] && { adb shell input keyevent KEYCODE_DPAD_RIGHT; sleep 1; shot 3-focus; }
read -r w h < <(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+' | tr x ' '); d=$(adb shell wm density | tail -1 | grep -oE '[0-9]+')
if [[ $name == TV ]]; then adb shell input keyevent KEYCODE_DPAD_CENTER
else adb shell input tap $((w/2 + 90*d/160)) $((h - (28+16+29)*d/160 - ${NAV:-0})); fi
for i in $(seq 1 25); do sleep 1; grep -q 'stage 9' "$out/brain.log" && break; done
sleep 2; shot 4-done
adb shell am start -W -n $pkg/io.github.ibrata2.dive.Main; sleep 2; shot 5-home
if [[ $name != TV ]]; then adb shell input keyevent 4; fi
adb logcat -d -s AndroidRuntime:E ActivityManager:W > "$out/crash.log"; adb logcat -d | grep -iE "ibradive|dive\." | tail -80 > "$out/log.txt"
kill $brain; cat "$out/brain.log"; echo "== crashes"; grep -A12 FATAL "$out/crash.log"
grep -q 'stage 9' "$out/brain.log" && ! grep -q 'paired=False' "$out/brain.log" && ! grep -q "FATAL" "$out/crash.log"
