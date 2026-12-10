#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
t() { adb shell input tap $1 $2; sleep 2; }
dismiss() { adb shell input tap 326 1362; sleep 1; }

echo "== install and open, light"
adb install -r "$APK" || exit 1
adb shell am start -n $PKG/.MainActivity
sleep 8
t 540 2213
sleep 2
shot 00-tasks-light

echo "== system dark -> app dark (default follows system)"
adb shell cmd uimode night yes
sleep 3
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 6
dismiss
shot 01-tasks-dark
adb logcat -d | grep -iE "FATAL|AndroidRuntime.*wnotes" | head -10
t 541 2245
dismiss
shot 02-notes-dark
t 210 2245
dismiss
shot 03-notifs-dark
t 916 191
dismiss
shot 04-settings-dark
adb shell input keyevent 4
sleep 2
adb shell cmd uimode night no
echo "== done"
