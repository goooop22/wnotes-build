#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
t() { adb shell input tap $1 $2; sleep 2; }
focus() { adb shell dumpsys window | grep -m1 mCurrentFocus; }
holdswipe() { # x1 y1 x2 y2 dur name
  adb shell input swipe $1 $2 $3 $4 $5 &
  local pid=$!
  sleep 1.2; shot "$6-a"
  sleep 1.2; shot "$6-b"
  sleep 1.2; shot "$6-c"
  wait $pid
  sleep 2; shot "$6-after"
}

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put global hide_error_dialogs 1
adb shell cmd notification allow_listener $PKG/$PKG.NotifListener

echo "== install"
adb install -r "$APK" || exit 1
adb shell am start -n $PKG/.MainActivity
sleep 9
focus
t 540 2213
sleep 2
shot 00-first-run

echo "== seed data"
adb root; adb wait-for-device; sleep 4
adb shell am force-stop $PKG
adb shell "rm -f /data/data/$PKG/databases/wnotes.db* /data/data/$PKG/databases/notif_log.db*"
base64 -d seed/wnotes.db.b64 > /tmp/wnotes.db
base64 -d seed/notif_log.db.b64 > /tmp/notif_log.db
adb push /tmp/wnotes.db /data/local/tmp/wnotes.db
adb push /tmp/notif_log.db /data/local/tmp/notif_log.db
adb shell "mkdir -p /data/data/$PKG/databases"
adb shell "cp /data/local/tmp/wnotes.db /data/data/$PKG/databases/wnotes.db"
adb shell "cp /data/local/tmp/notif_log.db /data/data/$PKG/databases/notif_log.db"
APPUID=$(adb shell stat -c %u /data/data/$PKG/databases | tr -d '\r')
echo "app uid $APPUID"
adb shell "chown $APPUID:$APPUID /data/data/$PKG/databases/wnotes.db /data/data/$PKG/databases/notif_log.db"
adb shell "chmod 660 /data/data/$PKG/databases/wnotes.db /data/data/$PKG/databases/notif_log.db"
adb shell "restorecon -R /data/data/$PKG/databases" 2>/dev/null
adb unroot; adb wait-for-device; sleep 3

echo "== LIGHT"
adb shell am start -n $PKG/.MainActivity
sleep 8
focus
shot 01-tasks-light
holdswipe 950 470 320 470 6000 sw-tasks-light-1
holdswipe 950 760 320 760 6000 sw-tasks-light-2

t 540 2280
shot 02-notes-light
holdswipe 950 500 320 500 6000 sw-notes-light-1
holdswipe 950 760 320 760 6000 sw-notes-light-2

t 190 2280
shot 03-notifs-light
holdswipe 950 500 320 500 6000 sw-notifs-light-1
holdswipe 950 780 320 780 6000 sw-notifs-light-2

echo "== DARK"
adb shell cmd uimode night yes
sleep 3
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
focus
shot 04-tasks-dark
holdswipe 950 470 320 470 6000 sw-tasks-dark-1
holdswipe 950 760 320 760 6000 sw-tasks-dark-2

t 540 2280
shot 05-notes-dark
holdswipe 950 500 320 500 6000 sw-notes-dark-1
holdswipe 950 760 320 760 6000 sw-notes-dark-2

t 190 2280
shot 06-notifs-dark
holdswipe 950 500 320 500 6000 sw-notifs-dark-1
holdswipe 950 780 320 780 6000 sw-notifs-dark-2

adb shell cmd uimode night no
adb logcat -d | grep -iE "FATAL|AndroidRuntime" | head -20
echo "== done"
