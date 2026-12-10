#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
t() { adb shell input tap $1 $2; sleep 2; }
back() { adb shell input keyevent 4; sleep 2; }
holdswipe() {
  adb shell input swipe $1 $2 $3 $4 $5 &
  local pid=$!
  sleep 1.2; shot "$6-a"
  sleep 1.2; shot "$6-b"
  sleep 1.2; shot "$6-c"
  wait $pid
  sleep 2; shot "$6-after"
}
taptext() {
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
startapp() { adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity; sleep 7; }

tour() { # $1 = suffix
  local s=$1
  startapp
  shot "$s-01-tasks-list"
  t 250 1862
  shot "$s-02-task-editor"
  taptext "تاريخ آخر" 540 800
  shot "$s-03-date-picker"
  back
  back
  t 540 580
  shot "$s-04-task-detail"
  back
  t 540 2280
  shot "$s-05-notes-list"
  t 540 550
  shot "$s-06-note-editor"
  back
  t 190 2280
  shot "$s-07-notifs-log"
  taptext "ابحث في الإشعارات" 540 400
  adb shell input text "W"
  sleep 2
  shot "$s-07b-notifs-search"
  adb shell input keyevent 67
  sleep 1
  back
  taptext "كل التطبيقات" 900 520
  shot "$s-07c-app-menu"
  taptext "ترتيب التطبيقات" 540 760
  shot "$s-07d-app-order"
  adb shell input swipe 540 484 540 484 900
  sleep 1; shot "$s-07e-app-order-edit"
  adb shell input swipe 970 484 970 340 2000 &
  sleep 1.2; shot "$s-07f-app-order-drag"
  wait
  sleep 1; shot "$s-07g-app-order-after"
  back
  sleep 1; shot "$s-07h-app-order-exited"
  back
  taptext "مسح الكل" 700 560
  shot "$s-08-clear-dialog"
  taptext "إلغاء" 540 1500
  t 157 211
  shot "$s-09-log-settings"
  taptext "مسح تلقائي" 540 400
  shot "$s-09c-autoclear-picker"
  back
  taptext "استثناء تطبيق" 540 900
  shot "$s-09b-exclude-dialog"
  back
  back
  t 540 2280
  t 157 211
  shot "$s-10-settings"
  taptext "التصنيفات" 540 674
  shot "$s-11-categories"
  back
  taptext "النسخ الاحتياطي" 540 890
  shot "$s-12-backup"
  back
  t 63 211
  shot "$s-13-search-empty"
  adb shell input text WNotes
  sleep 2
  shot "$s-14-search-results"
  back
  t 540 2280
  holdswipe 950 550 320 550 6000 "$s-15-swipe-undo"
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
t 540 2213
sleep 2

echo "== seed"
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

echo "== TOUR LIGHT (follow system, system light)"
tour L

echo "== switch to DARK inside the app"
t 540 2280
t 157 211
taptext "داكن" 200 265
shot D-00-settings-after-switch
echo "== TOUR DARK"
tour D

echo "== back to light inside the app"
t 540 2280
t 157 211
taptext "فاتح" 555 265
shot L-00-settings-after-switch-light
t 540 2280
t 157 211
taptext "زي النظام" 890 265

echo "== first run screen, light and dark"
adb shell cmd uimode night no
adb shell pm clear $PKG
adb shell am start -n $PKG/.MainActivity
sleep 6
shot O-01-onboarding-light
t 540 2213
shot O-02-onboarding-light-step2
adb shell cmd uimode night yes
adb shell pm clear $PKG
adb shell am start -n $PKG/.MainActivity
sleep 6
shot O-03-onboarding-dark
t 540 2213
shot O-04-onboarding-dark-step2
adb shell cmd uimode night no

adb logcat -d | grep -iE "FATAL|AndroidRuntime" | head -20
echo "== done"
