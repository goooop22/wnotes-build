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
taptext() { # text fallbackx fallbacky
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  adb shell cat /sdcard/u.xml > /tmp/u.xml 2>/dev/null
  local xy=$(python3 - "$1" <<'PY'
import sys, re
txt=sys.argv[1]
try:
    s=open('/tmp/u.xml',encoding='utf-8',errors='ignore').read()
except Exception:
    s=''
out=''
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if m.group(1).strip()==txt:
        x1,y1,x2,y2=map(int,m.groups()[1:])
        out='%d %d'%((x1+x2)//2,(y1+y2)//2); break
print(out)
PY
)
  if [ -n "$xy" ]; then echo "tap '$1' at $xy"; adb shell input tap $xy; else echo "tap '$1' fallback"; adb shell input tap $2 $3; fi
  sleep 2
}

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put global hide_error_dialogs 1
adb shell cmd notification allow_listener $PKG/$PKG.NotifListener
adb shell cmd uimode night no

echo "== install"
adb install -r "$APK" || exit 1
adb shell am start -n $PKG/.MainActivity
sleep 9
focus
t 540 2213
sleep 2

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
adb shell "chown $APPUID:$APPUID /data/data/$PKG/databases/wnotes.db /data/data/$PKG/databases/notif_log.db"
adb shell "chmod 660 /data/data/$PKG/databases/wnotes.db /data/data/$PKG/databases/notif_log.db"
adb shell "restorecon -R /data/data/$PKG/databases" 2>/dev/null
adb unroot; adb wait-for-device; sleep 3

echo "== LIGHT (follow system, system is light)"
adb shell am start -n $PKG/.MainActivity
sleep 8
focus
shot 01-tasks-light
t 540 2280
shot 02-notes-light
t 190 2280
shot 03-notifs-light

echo "== theme switch: same settings screen, dark"
t 540 2280
t 157 211
shot 20-settings-light
taptext "داكن" 200 265
shot 21-settings-dark

echo "== whole app in dark from the in-app switch"
adb shell input keyevent 4
sleep 2
shot 22-notes-dark
t 190 2280
shot 15-notifs-dark
holdswipe 950 700 320 700 6000 sw-notifs-dark
t 157 211
shot 14-logsettings-dark

echo "== back to light from the in-app switch"
adb shell input keyevent 4
sleep 2
t 540 2280
t 157 211
taptext "فاتح" 555 265
shot 24-settings-light-again
adb shell input keyevent 4
sleep 2
shot 25-notes-light
t 190 2280
shot 26-notifs-light

echo "== restore default (follow system)"
t 540 2280
t 157 211
taptext "زي النظام" 890 265
shot 27-settings-system

adb logcat -d | grep -iE "FATAL|AndroidRuntime" | head -20
echo "== done"
