#!/bin/bash
# Focused tour: where every «السماح بالإشعارات» control actually lands.
# Each one must open this app's own notification page (AppNotificationSettingsActivity),
# never the app's settings screen and never the app-info page.
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wmemo
# Every adb call gets a hard cap, so one stuck command cannot hang the whole tour.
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

restart_revoked() { # permission off, fresh process, on the tasks tab
  adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
  adb shell dumpsys deviceidle whitelist -$PKG >/dev/null 2>&1
  adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
  adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7
  t $TASKSX $TABY; sleep 1
}

echo "== commit $(git rev-parse --short HEAD 2>/dev/null || echo unknown)"

echo "== quiet the system dialogs"
adb shell settings put global hide_error_dialogs 1
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

echo "== install"
adb install -r -g "$APK" || exit 1

echo "== prefs: onboarded, Arabic, dark"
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
TABY=$((SH - 120))
NOTESX=$((SW * 50 / 100))
TASKSX=$((SW * 82 / 100))
NOTIFX=$((SW * 18 / 100))
GEARX=$((SW * 6 / 100))
GEARY=$((SH * 9 / 100))
NEWX=$((SW * 22 / 100)); NEWY=$((SH * 84 / 100))
SAVEX=$((SW * 13 / 100)); SAVEY=$((SH * 8 / 100))
BANNERX=$((SW * 7 / 100)); BANNERY=$((SH * 63 / 100))

echo "== launch"
adb shell am force-stop com.google.android.apps.nexuslauncher >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 8
shot 01-tasks

echo "== A: the new-task screen banner, permission off"
restart_revoked
t $NEWX $NEWY; sleep 4
# the title takes focus on entry, so the keyboard hides the banner: put it away first
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
shot 02-newtask-banner
dumpall
tapfind "السماح بالإشعارات" 0 || t $BANNERX $BANNERY
sleep 8
shot 03-banner-landed
top "A new-task banner"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3

echo "== B: make a task, then the task detail link"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell dumpsys deviceidle whitelist +$PKG >/dev/null 2>&1
adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7
t $TASKSX $TABY; sleep 1
t $NEWX $NEWY; sleep 4
adb shell input text "TaskA" >/dev/null 2>&1; sleep 1
tapfind "حفظ" 0 || t $SAVEX $SAVEY
sleep 4
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
shot 04-task-list
dumpall

echo "== B: detail link with the permission off"
restart_revoked
tapfind "TaskA" 1 || t $((SW * 50 / 100)) $((SH * 40 / 100))
sleep 3
shot 05-task-detail
dumpall
tapfind "السماح بالإشعارات" 2 || echo "SKIP detail link"
sleep 8
shot 06-detail-landed
top "B task detail link"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3

echo "== C: the settings screen row"
restart_revoked
t $GEARX $GEARY; sleep 3
shot 07-settings-top
dumpall
# the fix row lives inside «إعدادات الإشعارات», one screen further in
tapfind "إعدادات الإشعارات" 1 || echo "SKIP notif settings row"
sleep 3
shot 07b-notif-settings
dumpall
tapfind "السماح بالإشعارات" 3 || echo "SKIP settings row"
sleep 8
shot 08-settings-landed
top "C settings row"

echo "== D: the weekday block in three shapes, one pref each"
for STYLE in 1 2 3; do
  adb root >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell am force-stop $PKG >/dev/null 2>&1
  cat > /tmp/wnotes_prefs.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarded" value="true" />
    <int name="lang" value="1" />
    <int name="theme_mode" value="2" />
    <int name="wd_style" value="$STYLE" />
</map>
X
  adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
  adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "chown \$(stat -c %u:%g /data/data/$PKG) /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "restorecon -R /data/data/$PKG/shared_prefs" >/dev/null 2>&1
  adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
  adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7
  t $TASKSX $TABY; sleep 1
  t $NEWX $NEWY; sleep 4
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
  tapfind "أسبوعي" 1 || echo "SKIP weekly pill"
  sleep 3
  shot "09-days-style$STYLE"
  dumpall
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
done

echo "== F: a full swipe on a notification deletes at once, a short one opens the panel"
adb shell cmd notification allow_listener $PKG/.NotifListener >/dev/null 2>&1
sleep 3
adb shell cmd notification post -t "Messenger" wmemo1 "رسالة تجريبية" >/dev/null 2>&1
sleep 2
adb shell cmd notification post -t "اخبار اليوم" wmemo2 "خبر تجريبي" >/dev/null 2>&1
sleep 3
t $NOTIFX $TABY; sleep 3
shot 16-notif-list
dumpall
ROWY=$(nodexy "رسالة تجريبية" | awk '{print $2}')
if [ -z "$ROWY" ]; then ROWY=$((SH * 35 / 100)); echo "no row node, guessing y"; fi
echo "notif row y=$ROWY"
echo "-- full swipe: must delete at once"
adb shell input swipe $((SW * 88 / 100)) $ROWY $((SW * 4 / 100)) $ROWY 300
sleep 3; shot 17-notif-full-swipe
echo "-- «تراجع» must work while the bar is up (it holds 3 seconds)"
U=$(nodexy "تراجع"); if [ -n "$U" ]; then echo "undo at $U"; t $U; else echo "undo node missing"; fi; sleep 2; shot 17c-undo-restored
echo "-- and the bar must be gone a few seconds after a delete"
ROWY3=$(nodexy "رسالة تجريبية" | awk '{print $2}'); if [ -z "$ROWY3" ]; then ROWY3=$ROWY; fi
adb shell input swipe $((SW * 88 / 100)) $ROWY3 $((SW * 4 / 100)) $ROWY3 300
sleep 1; shot 17d-bar-after-delete
sleep 4; shot 17e-bar-gone-after-4s
echo "-- short swipe: must park the row over the trash"
ROWY2=$(nodexy "خبر تجريبي" | awk '{print $2}')
if [ -z "$ROWY2" ]; then ROWY2=$ROWY; fi
adb shell input swipe $((SW * 88 / 100)) $ROWY2 $((SW * 60 / 100)) $ROWY2 400
sleep 3; shot 18-notif-short-swipe
echo "-- tapping the trash still deletes"
Z=$(nodexy "مسح الإشعار"); if [ -n "$Z" ]; then echo "trash at $Z"; t $Z; else echo "trash node missing"; fi; sleep 4; shot 18b-after-trash-tap

echo "== W: the wide widget as it will render on his home screen"
adb root >/dev/null 2>&1; adb wait-for-device; sleep 2
adb shell am force-stop $PKG >/dev/null 2>&1
cat > /tmp/wnotes_prefs.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarded" value="true" />
    <int name="lang" value="1" />
    <int name="theme_mode" value="2" />
</map>
X
adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
adb shell "mkdir -p /data/data/$PKG/shared_prefs"
adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chown \$(stat -c %u:%g /data/data/$PKG) /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "restorecon -R /data/data/$PKG/shared_prefs" >/dev/null 2>&1
adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
sleep 6
shot "15-wide"
dumpall

echo "== F: a full swipe on a notification deletes at once, a short one opens the panel"
adb shell cmd notification allow_listener $PKG/.NotifListener >/dev/null 2>&1
sleep 3
adb shell cmd notification post -t "Messenger" wmemo1 "رسالة تجريبية" >/dev/null 2>&1
sleep 2
adb shell cmd notification post -t "اخبار اليوم" wmemo2 "خبر تجريبي" >/dev/null 2>&1
sleep 3
t $NOTIFX $TABY; sleep 3
shot 16-notif-list
dumpall
ROWY=$(nodexy "رسالة تجريبية" | awk '{print $2}')
if [ -z "$ROWY" ]; then ROWY=$((SH * 35 / 100)); echo "no row node, guessing y"; fi
echo "notif row y=$ROWY"
echo "-- full swipe: must delete at once"
adb shell input swipe $((SW * 88 / 100)) $ROWY $((SW * 4 / 100)) $ROWY 300
sleep 3; shot 17-notif-full-swipe
echo "-- «تراجع» must work while the bar is up (it holds 3 seconds)"
U=$(nodexy "تراجع"); if [ -n "$U" ]; then echo "undo at $U"; t $U; else echo "undo node missing"; fi; sleep 2; shot 17c-undo-restored
echo "-- and the bar must be gone a few seconds after a delete"
ROWY3=$(nodexy "رسالة تجريبية" | awk '{print $2}'); if [ -z "$ROWY3" ]; then ROWY3=$ROWY; fi
adb shell input swipe $((SW * 88 / 100)) $ROWY3 $((SW * 4 / 100)) $ROWY3 300
sleep 1; shot 17d-bar-after-delete
sleep 4; shot 17e-bar-gone-after-4s
echo "-- short swipe: must park the row over the trash"
ROWY2=$(nodexy "خبر تجريبي" | awk '{print $2}')
if [ -z "$ROWY2" ]; then ROWY2=$ROWY; fi
adb shell input swipe $((SW * 88 / 100)) $ROWY2 $((SW * 60 / 100)) $ROWY2 400
sleep 3; shot 18-notif-short-swipe
echo "-- tapping the trash still deletes"
Z=$(nodexy "مسح الإشعار"); if [ -n "$Z" ]; then echo "trash at $Z"; t $Z; else echo "trash node missing"; fi; sleep 4; shot 18b-after-trash-tap

echo "== W: the three wide shapes, each on its own"
for WSTYLE in 1 2 3; do
  adb root >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell am force-stop $PKG >/dev/null 2>&1
  cat > /tmp/wnotes_prefs.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarded" value="true" />
    <int name="lang" value="1" />
    <int name="theme_mode" value="2" />
    <int name="wide_style" value="$WSTYLE" />
</map>
X
  adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
  adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "chown \$(stat -c %u:%g /data/data/$PKG) /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "restorecon -R /data/data/$PKG/shared_prefs" >/dev/null 2>&1
  adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
  sleep 6
  shot "15-wide$WSTYLE"
  dumpall
done

echo "== E: the wide widget, its text taps and the editors behind them"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
echo "-- a task for tomorrow, written through the app's own quick add"
adb shell am start -n $PKG/.QuickAddActivity --ei day 1 >/dev/null 2>&1
sleep 5; dumpall
adb shell input text "TaskT" >/dev/null 2>&1; sleep 1
taptext "حفظ" || echo "SKIP save tomorrow task"
sleep 3; shot 10a-quickadd-saved
echo "-- the widget: note text, task text, one إضافة button, nothing else"
adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
sleep 6; shot 10-widget-wide
dumpall
echo "-- tapping the note text must open its editor with a delete inside"
taptext "أشتري الدوا" || echo "SKIP note text"
sleep 4; shot 11-note-editor
dumpall
taptext "حذف الملاحظة" || echo "SKIP note delete"
sleep 3; shot 12-note-deleted-undo
dumpall
echo "-- tapping a task text must open that task, which deletes with undo"
adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
sleep 5
taptext "TaskT" || echo "SKIP task text"
sleep 4; shot 13-task-detail
dumpall
taptext "حذف المهمة" || echo "SKIP task delete"
sleep 3; shot 14-task-deleted-undo
dumpall

echo "== crash buffer"
adb logcat -d -b crash 2>/dev/null | tail -30
echo "== done"
ls -l shots | tail -8
