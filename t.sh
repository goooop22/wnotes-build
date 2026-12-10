#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
echo "== install"
adb install -r "$APK" || exit 1
echo "== package info"
adb shell dumpsys package $PKG | grep -E "versionName|versionCode" | head -3
echo "== notification permission state on fresh install"
adb shell dumpsys package $PKG | grep -E "POST_NOTIFICATIONS" | head -3
echo "== exact alarm appop"
adb shell cmd appops get $PKG SCHEDULE_EXACT_ALARM
echo "== launch"
adb shell am start -n $PKG/.MainActivity
sleep 7
adb exec-out screencap -p > shots/01-fresh.png
adb logcat -d | grep -iE "FATAL|AndroidRuntime.*wnotes" | head -20
echo "== grant notification permission"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 5
adb exec-out screencap -p > shots/02-granted.png
echo "== create task through the UI"
adb shell input tap 150 2140
sleep 3
adb exec-out screencap -p > shots/03-edit.png
adb shell input tap 540 600
sleep 1
adb shell input text "TestTask"
sleep 1
adb exec-out screencap -p > shots/04-typed.png
adb shell input keyevent 4
sleep 1
adb exec-out screencap -p > shots/05-afterback.png
echo "== alarms scheduled"
adb shell dumpsys alarm | grep -iE "wnnotes|Wannoous" -A2 | head -40
echo "== screen off, wait for the reminder"
adb shell input keyevent 26
sleep 45
echo "== notifications posted"
adb shell dumpsys notification --noredact | grep -iE "Wannoous|wnotes" -B3 -A8 | head -60
adb exec-out screencap -p > shots/06-after-alarm.png
adb shell input keyevent 26
echo "== reboot"
adb reboot
adb wait-for-device
sleep 60
echo "== alarms after reboot"
adb shell dumpsys alarm | grep -iE "wnnotes|Wannoous" -A2 | head -40
adb shell am start -n $PKG/.MainActivity
sleep 6
adb exec-out screencap -p > shots/07-after-reboot.png
echo "== done"
