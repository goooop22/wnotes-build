#!/bin/bash
# Focused tour: the launcher widget's own delete and its undo, and nothing else.
# It places the widget on the home screen for real, proves it is there, then taps a task
# row, deletes from the box's own «حذف», and watches the undo row appear and put it back.
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wmemo
ADB_BIN=$(command -v adb)
adb() { timeout 40 "$ADB_BIN" "$@"; }
set -x
APK=app/build/outputs/apk/release/app-release.apk

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
t() { adb shell input tap $1 $2; sleep 2; }
top() { echo "TOP[$1]: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity')"; }

dump_ui() {
  adb shell rm -f /sdcard/u.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  adb shell cat /sdcard/u.xml > /tmp/u.xml 2>/dev/null
  grep -q "<hierarchy" /tmp/u.xml 2>/dev/null
}

nodexy() { # print "x y" centre of the first node whose text or desc contains $1
  if ! dump_ui; then return 1; fi
  python3 - "$1" <<'PYEOF'
import sys, re
t = sys.argv[1]
s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node[^>]*>', s):
    txt = re.search(r'text="([^"]*)"', m.group(0))
    dsc = re.search(r'content-desc="([^"]*)"', m.group(0))
    val = (txt.group(1) if txt else '') + ' ' + (dsc.group(1) if dsc else '')
    if t in val:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', m.group(0))
        if b:
            print((int(b.group(1)) + int(b.group(3))) // 2, (int(b.group(2)) + int(b.group(4))) // 2)
            break
PYEOF
}

taptext() { # taptext <text> — tap the first node carrying it
  local xy
  xy=$(nodexy "$1") || return 1
  [ -z "$xy" ] && { echo "no node for $1"; return 1; }
  t $xy
}

tapfast() { # tap the node carrying this text and come back immediately
  local xy
  xy=$(nodexy "$1") || return 1
  [ -z "$xy" ] && { echo "no node for $1"; return 1; }
  adb shell input tap $xy
}

dumpall() { # print every node that carries text, with its bounds
  if ! dump_ui; then echo "dumpall: no dump"; return 1; fi
  python3 - <<'PYEOF'
import re
s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node[^>]*>', s):
    t = re.search(r'text="([^"]*)"', m.group(0))
    d = re.search(r'content-desc="([^"]*)"', m.group(0))
    b = re.search(r'bounds="([^"]*)"', m.group(0))
    if (t and t.group(1)) or (d and d.group(1)):
        print('node', repr(t.group(1) if t else ''), repr(d.group(1) if d else ''), b.group(1) if b else '')
PYEOF
}

tapfind() { # tapfind <text> [scrolls] — find the text, scrolling down between tries
  local want="$1" left="${2:-0}" xy
  while : ; do
    xy=$(nodexy "$want")
    if [ -n "$xy" ]; then
      echo "tapfind '$want' at $xy"
      adb shell input tap $xy
      sleep 2
      return 0
    fi
    echo "tapfind '$want' not on screen (scrolls left $left)"
    [ "$left" -le 0 ] && return 1
    adb shell input swipe $((SW / 2)) $((SH * 72 / 100)) $((SW / 2)) $((SH * 40 / 100)) 400
    sleep 1
    left=$((left - 1))
  done
}

wlog() { adb shell logcat -d -s WMEMO_WIDGET | grep -E 'adapter (items|rows)=' | tail -4; }

place_widget() { # put the widget on the home screen through the app's own row, then prove it
  local i
  for i in 1 2 3; do
    adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
    tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
    adb shell input swipe $((SW / 2)) $((SH * 78 / 100)) $((SW / 2)) $((SH * 30 / 100)) 400
    sleep 2
    if tapfind "إضافة" 1; then
      sleep 5
      tapfind "Add to home screen" 0 || tapfind "إضافة إلى الشاشة الرئيسية" 0 || echo "no pin button on the sheet"
      sleep 4
    fi
    adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 4
    if dump_ui && grep -q 'TaskA' /tmp/u.xml; then
      echo "ok: the widget is on the home screen"
      return 0
    fi
    echo "retry: no widget row on the home screen (try $i)"
  done
  echo "FAIL: the widget never reached the home screen"
  return 1
}

echo "== commit $(git rev-parse --short HEAD 2>/dev/null || echo unknown)"

echo "== quiet the system dialogs"
adb shell settings put global hide_error_dialogs 1
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

echo "== install"
adb install -r -g "$APK" || exit 1

echo "== prefs: onboarded, Arabic, dark, one pinned note"
adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
cat > /tmp/wnotes_prefs.xml <<'X'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarded" value="true" />
    <int name="lang" value="1" />
    <int name="theme_mode" value="2" />
    <string name="pinned_note">أشتري الدوا</string>
</map>
X
adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
adb shell "mkdir -p /data/data/$PKG/shared_prefs"
adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chown \$(stat -c %u:%g /data/data/$PKG) /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "restorecon -R /data/data/$PKG/shared_prefs" >/dev/null 2>&1
adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 2

echo "== screen size"
read SW SH <<< $(adb shell wm size | tr -d '\r' | awk -F'[: x]+' '{print $(NF-1), $NF}')
echo "screen $SW x $SH"
GEARX=$((SW * 6 / 100))

echo "== a task due today, written the way he writes one"
# The quick-add extra is tried first, but the card itself is the proof: if the task is not
# in the app's own list, the run writes it through the screen the way he does.
adb shell am start -n $PKG/.QuickAddActivity --ei day 0 --es auto_title "TaskA" >/dev/null 2>&1
sleep 6
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7
if dump_ui && grep -q 'TaskA' /tmp/u.xml; then
  echo "ok: the task is in the app's list"
else
  echo "the quick add left no task, writing it through the screen"
  t $((SW * 22 / 100)) $((SH * 84 / 100)); sleep 4
  adb shell input text "TaskA" >/dev/null 2>&1; sleep 1
  tapfind "حفظ" 0 || t $((SW * 13 / 100)) $((SH * 8 / 100))
  sleep 4
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
  adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7
  if dump_ui && grep -q 'TaskA' /tmp/u.xml; then
    echo "ok: the task is in the app's list"
  else
    echo "FAIL: no task in the app's list to delete"
    dumpall
    exit 1
  fi
fi

echo "== 1: the widget on the home screen, with the task in it"
place_widget || exit 1
shot 01-widget-home
dumpall
wlog
if dump_ui && grep -q 'جارى التحميل' /tmp/u.xml; then
  echo "FAIL: the widget sits on the loading placeholder"
else
  echo "ok: no loading placeholder on the widget"
fi
if dump_ui && grep -q 'TaskA' /tmp/u.xml; then
  echo "ok: the widget shows the task"
else
  echo "FAIL: the widget does not show the task"
fi

echo "== the recording: the widget, the tap, the delete, and what appears in its place"
adb shell rm -f /sdcard/wm.mp4 >/dev/null 2>&1
( adb shell screenrecord --time-limit 90 --bit-rate 6000000 /sdcard/wm.mp4 >/dev/null 2>&1 & )
sleep 3

echo "== 2: tapping the task row opens its own box, with the delete in it"
xy_task=$(nodexy "TaskA")
echo "task row at $xy_task"
taptext "TaskA" || echo "FAIL: could not tap the task row"
sleep 4
shot 02-widget-task-box
dumpall
top "task box from the widget"
if dump_ui && grep -q 'حذف' /tmp/u.xml; then
  echo "ok: the box carries the delete"
else
  echo "FAIL: the box has no delete"
fi

echo "== 3: «حذف» must leave the undo row on the widget"
adb shell logcat -c >/dev/null 2>&1
tapfast "حذف" || echo "FAIL: no «حذف» to tap"
sleep 4
shot 03b-after-four-seconds
dumpall
found=""
for i in $(seq 1 10); do
  if dump_ui && grep -q 'تراجع' /tmp/u.xml; then found="$i"; break; fi
  sleep 1
done
shot 03a-undo-on-widget
if [ -n "$found" ]; then
  echo "ok: the undo row is drawn on the widget (seen on check $found)"
else
  echo "FAIL: no «تراجع» drawn on the widget"
  dumpall
fi
adb shell logcat -d -s WMEMO_UNDO | tail -8
adb shell logcat -d -s WMEMO_WIDGET | grep -E 'adapter (items|rows)=' | tail -6
echo "-- the app's own list after the same delete"
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
dumpall
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
if adb shell logcat -d -s WMEMO_WIDGET | grep -q 'adapter rows=[^ ]*:-3:'; then
  echo "ok: the widget was handed the undo row"
else
  echo "FAIL: the widget was never handed the undo row"
fi

echo "== 4: «تراجع» on the widget puts the task back"
if [ -n "$found" ]; then
  tapfast "تراجع" || echo "FAIL: could not tap «تراجع»"
  sleep 2
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
fi
shot 04b-widget-restored
dumpall
if dump_ui && grep -q 'TaskA' /tmp/u.xml; then
  echo "ok: the task is back on the widget"
else
  echo "FAIL: the task did not come back to the widget"
fi
wlog

echo "== stop the recording and take it out of the emulator"
adb shell pkill -2 screenrecord >/dev/null 2>&1
sleep 3
adb pull /sdcard/wm.mp4 /tmp/wm.mp4 >/dev/null 2>&1
ls -la /tmp/wm.mp4

echo "== done"
