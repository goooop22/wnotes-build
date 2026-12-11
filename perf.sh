#!/bin/bash
# Measures the app on the emulator, old build then new, same steps and same
# data: cold start, then frame stats for the notification log, the tasks list,
# opening the add screen and typing into it.
PKG=com.Wannoous.wmemo
OLD=${OLD_APK:-/tmp/old.apk}
NEW=${NEW_APK:-app/build/outputs/apk/release/app-release.apk}
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
ADB_BIN=$(command -v adb)
adb() { timeout 90 "$ADB_BIN" "$@"; }
shot() { adb exec-out screencap -p > "shots/$1.png"; }

adb shell settings put global hide_error_dialogs 1
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

read SW SH <<< $(adb shell wm size | tr -d '\r' | awk -F'[: x]+' '{print $(NF-1), $NF}')
echo "screen $SW x $SH"
TABY=$((SH - 120))
NOTIFX=$((SW * 18 / 100))
TASKSX=$((SW * 82 / 100))
FINDX=$((SW * 50 / 100)); FINDY=$((SH * 20 / 100))

wait_app() { # block until our app is the focused window
  local i
  for i in $(seq 1 40); do
    adb shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus.*$PKG" && return 0
    sleep 1
  done
  echo "app never came to the front"; return 1
}

cold() { # 3 measured cold starts of the main screen
  local i
  for i in 1 2 3; do
    adb shell am force-stop $PKG; sleep 1
    echo "cold $i: $(adb shell am start -W -n $PKG/.MainActivity | grep -E 'TotalTime|WaitTime' | tr -d '\r' | tr '\n' ' ')"
    sleep 2
  done
}

frames() { # $1 label, $2 commands to run while the frame counter is on
  echo "-- focus before $1: $(adb shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r')"
  adb shell dumpsys gfxinfo $PKG reset >/dev/null 2>&1
  eval "$2"
  sleep 2
  echo "== $1"
  adb shell dumpsys gfxinfo $PKG | grep -E "Total frames rendered|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile" | tr -d '\r' | sed 's/^ */   /'
  shot "g-$1"
}

pass() { # $1 name, $2 apk path
  echo "######## pass $1"
  adb install -r -g "$2"
  echo "versionCode: $(adb shell dumpsys package $PKG | grep -m1 versionCode | tr -d '\r')"
  cold
  adb shell am start -n $PKG/.MainActivity >/dev/null
  wait_app || echo "WARN: app not in front"
  sleep 3
  frames "notif-log" "adb shell input tap $NOTIFX $TABY; sleep 3"
  frames "tasks-list" "adb shell input tap $TASKSX $TABY; sleep 3"
  adb shell am force-stop $PKG; sleep 1
  adb shell am force-stop $PKG; sleep 1
  echo "add screen cold: $(adb shell am start -W -n $PKG/.QuickAddActivity 2>&1 | grep -E 'TotalTime|WaitTime|Error' | tr -d '\r' | tr '\n' ' ')"
  frames "typing" "adb shell input tap $FINDX $FINDY; sleep 1; adb shell input text 'perf_test_text'"
  echo "log db present: $(adb shell run-as $PKG ls -l /data/data/$PKG/databases/ 2>&1 | tr -d '\r' | tr '\n' ' ')"
}

echo "######## seed with the old build"
adb install -r -g "$OLD"
adb shell cmd notification allow_listener $PKG/.NotifListener >/dev/null 2>&1
sleep 2
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 6
for i in $(seq 1 30); do adb shell cmd notification post -t "تطبيق $i" wmperf$i "نص الإشعار رقم $i" >/dev/null 2>&1; done
sleep 4
echo "log db present after seeding: $(adb shell run-as $PKG ls -l /data/data/$PKG/databases/ 2>&1 | tr -d '\r' | tr '\n' ' ')"

pass old "$OLD"
pass new "$NEW"
echo "######## done"
