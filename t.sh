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
dismiss() { adb shell input tap 326 1362; sleep 2; }
front() { adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity" | sed 's/^ *//'; }

echo "== install"
adb install -r "$APK" || exit 1
adb shell am start -n $PKG/.MainActivity
sleep 8
t 540 2213
sleep 2
shot 00-tasks
dismiss

echo "== notes tab"
t 541 2245
sleep 2
shot 01-notes
dismiss
shot 01b-notes
adb logcat -d | grep -iE "FATAL|AndroidRuntime.*wnotes" | head -10

echo "== back from notes"
adb shell input keyevent 4
sleep 2
dismiss
shot 02-notes-back
echo "front: $(front)"

echo "== notifications tab, permission card at the bottom"
t 210 2245
sleep 2
dismiss
shot 03-notifs-bottom
echo "front: $(front)"

echo "== done"
