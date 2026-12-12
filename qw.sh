#!/bin/bash
# Focused tour: the launcher widget's delete (no undo at all) and the box's text field,
# where a number used to type but not erase. Everything is recorded, unedited.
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

fieldtext() { # the text inside the edit field
  python3 - <<'PYEOF'
import re
s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node[^>]*>', s):
    n = m.group(0)
    if 'EditText' in n:
        t = re.search(r'text="([^"]*)"', n)
        print(t.group(1) if t else '')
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

wlog() { adb shell logcat -d -s WMEMO_WIDGET | grep -E 'adapter (items|rows)=' | tail -6; }

new_task() { # new_task <title> — write a task, then prove it is in the list
  local title="$1"
  # The quick-add screen is not exported, so the shell can only open it as root; without
  # that the start was silently refused and the tour had nothing to delete.
  adb root >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell am start -n $PKG/.QuickAddActivity --ei day 0 --es auto_title "$title"
  sleep 5
  adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
  adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
  if dump_ui && grep -q "$title" /tmp/u.xml; then
    echo "ok: task [$title] is in the list"
    return 0
  fi
  echo "the quick add left nothing, writing it through the screen"
  t $((SW * 22 / 100)) $((SH * 84 / 100)); sleep 4
  adb shell input text "$title" >/dev/null 2>&1; sleep 1
  tapfind "حفظ" 0 || t $((SW * 13 / 100)) $((SH * 8 / 100)); sleep 4
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
  adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
  if dump_ui && grep -q "$title" /tmp/u.xml; then
    echo "ok: task [$title] is in the list"
    return 0
  fi
  echo "FAIL: the task [$title] never landed in the list"
  dumpall
  return 1
}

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
new_task "TaskA" || exit 1

echo "== 1: the widget on the home screen, with the task in it"
place_widget || exit 1
shot 01-widget-home
dumpall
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

echo "== the delete, recorded from the home screen with the widget up"
adb shell rm -f /sdcard/wm.mp4 >/dev/null 2>&1
( adb shell screenrecord --time-limit 60 --bit-rate 6000000 /sdcard/wm.mp4 >/dev/null 2>&1 & )
sleep 3

echo "== 2: tapping the task row opens its own box, with the delete in it"
taptext "TaskA" || echo "FAIL: could not tap the task row"
sleep 4
shot 02-widget-task-box
dumpall
if dump_ui && grep -q 'حذف' /tmp/u.xml; then
  echo "ok: the box carries the delete"
else
  echo "FAIL: the box has no delete"
fi

echo "== 3: the delete takes the task away at once, with no undo and no loading"
adb shell logcat -c >/dev/null 2>&1
tapfast "حذف" || echo "FAIL: no «حذف» to tap"
gone=""
for i in $(seq 1 6); do
  if dump_ui && ! grep -q 'TaskA' /tmp/u.xml; then gone="$i"; break; fi
  sleep 1
done
sleep 3
shot 03a-after-delete
dumpall
if [ -n "$gone" ]; then
  echo "ok: the task is gone from the widget (check $gone)"
else
  echo "FAIL: the task is still on the widget after the delete"
fi
if dump_ui && grep -q 'جارى التحميل'; then
  echo "FAIL: the widget sits on the loading placeholder after the delete"
else
  echo "ok: no loading placeholder after the delete"
fi
if dump_ui && grep -q 'تراجع'; then
  echo "FAIL: an undo row is still drawn after the delete"
else
  echo "ok: no undo row anywhere after the delete"
fi
if dump_ui && grep -q 'أشتري الدوا'; then
  echo "ok: the widget still draws its other row"
else
  echo "FAIL: the widget lost its other row too"
fi
wlog
echo "-- the deleted task must not remind him afterwards"
alarms=$(adb shell dumpsys alarm | grep -c "com.Wannoous.wmemo" | tr -d '\r')
echo "alarm lines for the app now: $alarms"
if [ "$alarms" = "0" ]; then
  echo "ok: no alarm of this app is left after the delete"
else
  echo "note: $alarms alarm lines still mention the app"
  adb shell dumpsys alarm | grep "com.Wannoous.wmemo" | head -5
fi
sleep 3
adb shell pkill -2 screenrecord >/dev/null 2>&1; sleep 3
adb pull /sdcard/wm.mp4 /tmp/wm.mp4 >/dev/null 2>&1
ls -la /tmp/wm.mp4

echo "== 4: the box's field — Arabic text, then a number typed and erased for real"
new_task "مراجعة الفواتير" || exit 1
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
adb shell rm -f /sdcard/wm2.mp4 >/dev/null 2>&1
( adb shell screenrecord --time-limit 50 --bit-rate 6000000 /sdcard/wm2.mp4 >/dev/null 2>&1 & )
sleep 3
taptext "مراجعة الفواتير" || echo "FAIL: could not tap the task row"
sleep 4
dumpall
base=$(fieldtext)
echo "field when it opens: [$base]"
adb shell input text "1" >/dev/null 2>&1; sleep 2
if dump_ui; then typed=$(fieldtext); else typed=""; fi
echo "field after typing 1: [$typed]"
shot 04a-typed-one
adb shell input keyevent 67 >/dev/null 2>&1; sleep 2
if dump_ui; then erased=$(fieldtext); else erased=""; fi
echo "field after backspace: [$erased]"
shot 04b-erased-one
if [ "$typed" = "${base}1" ] && [ "$erased" = "$base" ]; then
  echo "ok: the number typed after the Arabic and backspace erased it"
else
  echo "FAIL: the number did not erase (typed=[$typed] erased=[$erased] base=[$base])"
fi
echo "-- two digits, erased one at a time"
adb shell input text "12" >/dev/null 2>&1; sleep 2
if dump_ui; then two=$(fieldtext); else two=""; fi
echo "field after typing 12: [$two]"
adb shell input keyevent 67 >/dev/null 2>&1; sleep 1
if dump_ui; then one=$(fieldtext); else one=""; fi
echo "field after one backspace: [$one]"
adb shell input keyevent 67 >/dev/null 2>&1; sleep 1
if dump_ui; then none=$(fieldtext); else none=""; fi
echo "field after the second backspace: [$none]"
shot 04c-two-digits-erased
if [ "$two" = "${base}12" ] && [ "$one" = "${base}1" ] && [ "$none" = "$base" ]; then
  echo "ok: two digits erased one at a time"
else
  echo "FAIL: two digits did not erase one at a time (two=[$two] one=[$one] none=[$none])"
fi
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 2
adb shell pkill -2 screenrecord >/dev/null 2>&1; sleep 3
adb pull /sdcard/wm2.mp4 /tmp/wm2.mp4 >/dev/null 2>&1
ls -la /tmp/wm2.mp4

echo "== done"

# The tour ends here: every verdict above is printed in the log.
