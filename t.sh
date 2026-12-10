#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
front() { adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|mResumedActivity" | sed 's/^ *//'; }
t() { echo "tap $1 $2"; adb shell input tap $1 $2; sleep 2; }
bk() { echo "back"; adb shell input keyevent 4; sleep 2; }

GEAR="916 191"
TAB_NOTIF="210 2245"
TAB_NOTES="541 2245"
TAB_TASKS="871 2245"
FAB="234 2000"

echo "== install"
adb install -r "$APK" || exit 1
adb shell am start -n $PKG/.MainActivity
sleep 8
shot 01-onboard
t 540 2213
shot 02-tasks
adb logcat -d | grep -iE "FATAL|AndroidRuntime.*wnotes" | head -10

echo "== new task -> back"
t $FAB
shot 03-taskedit
bk
shot 04-back-tasks
echo "front: $(front)"

echo "== notifications -> log settings -> back"
t $TAB_NOTIF
shot 05-notifs
t $GEAR
shot 06-logsettings
bk
shot 07-back-notifs
echo "front: $(front)"

echo "== notes -> back returns to tasks tab"
t $TAB_NOTES
shot 08-notes
bk
shot 09-notes-back-tasks
echo "front: $(front)"

echo "== widget add deep link"
adb shell am start -a com.Wannoous.wnotes.ADD_TASK -n $PKG/.MainActivity
sleep 4
shot 10-widget-add
echo "front: $(front)"
bk
sleep 1
bk
sleep 2
echo "front after back at root: $(front)"
shot 11-after-exit

echo "== crash check"
adb logcat -d | grep -iE "FATAL EXCEPTION|AndroidRuntime.*com.Wannoous" | head -10
echo "== done"
