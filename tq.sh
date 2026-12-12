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

longpress() { # longpress <text> — hold the first node carrying it
  local xy
  xy=$(nodexy "$1") || return 1
  [ -z "$xy" ] && { echo "no node for $1"; return 1; }
  adb shell input swipe $xy $xy 900
  sleep 2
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
    if dump_ui && grep -q 'Task1\|Task2\|أشتري الدوا' /tmp/u.xml; then
      echo "ok: the widget is on the home screen"
      return 0
    fi
    echo "retry: no widget row on the home screen (try $i)"
  done
  echo "FAIL: the widget never reached the home screen"
  return 1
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
GEARY=$((SH * 6 / 100))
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
echo "-- the edit page, in the design he asked for"
tapfind "تعديل" 1 || echo "SKIP edit"
sleep 3
# The title field takes focus when the page opens, so the keyboard has to go before the
# page is scrolled, or the swipe lands on the keys and types into the title.
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
shot 06b-edit-page
dumpall
adb shell input swipe $((SW / 2)) $((SH * 78 / 100)) $((SW / 2)) $((SH * 28 / 100)) 400
sleep 2
shot 06c-edit-page-bottom
adb shell input swipe $((SW / 2)) $((SH * 78 / 100)) $((SW / 2)) $((SH * 28 / 100)) 400
sleep 2
shot 06d-edit-page-end
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3
tapfind "السماح بالإشعارات" 2 || echo "SKIP detail link"
sleep 8
shot 06-detail-landed
top "B task detail link"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3

echo "== C: the settings screen row"
restart_revoked
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
shot 07-settings-top
dumpall
# the fix row lives inside «إعدادات الإشعارات», one screen further in
tapfind "إعدادات الإشعارات" 1 || echo "SKIP notif settings row"
sleep 3
shot 07b-notif-settings
dumpall
tapfind "السماح بالإشعارات" 3 || echo "SKIP settings row"
sleep 8
# The banner is a claim about the phone, so it has to clear itself the moment both
# permissions are actually granted, without a restart.
adb shell cmd deviceidle whitelist +$PKG >/dev/null 2>&1
sleep 2
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3
shot 07c-notif-settings-clear
dumpall
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
shot 08-settings-landed
top "C settings row"
echo "-- «اللغة» opens a page of its own instead of sitting bare on the list"
tapfind "اللغة" 0 || echo "SKIP language row"
sleep 3
shot 08-settings-language
dumpall
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2

echo "== C2: the widget row at the end of the notifications section"
restart_revoked
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
adb shell input swipe $((SW / 2)) $((SH * 78 / 100)) $((SW / 2)) $((SH * 30 / 100)) 400
sleep 2
shot 08b-widget-row
dumpall
echo "-- the row must open the system's own widget sheet"
tapfind "إضافة" 1 || echo "SKIP widget add"
sleep 5
shot 08c-widget-pin
top "C2 widget pin"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2

echo "== C3: the appearance page, true black, and the main screens in it"
restart_revoked
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
tapfind "المظهر" 1 || echo "SKIP appearance row"
sleep 3
shot 08d-appearance
dumpall
tapfind "أسود" 0 || echo "SKIP black chip"
sleep 3
shot 08e-black-appearance
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
t $TASKSX $TABY; sleep 2
shot 08f-black-tasks
t $NOTESX $TABY; sleep 2
shot 08g-black-notes
t $NOTIFX $TABY; sleep 2
shot 08h-black-notifs
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1

echo "== C4: the widget on the home screen, recorded while it is placed and grown"
restart_revoked
adb shell rm -f /sdcard/wm.mp4 >/dev/null 2>&1
( adb shell screenrecord --time-limit 90 --bit-rate 4000000 /sdcard/wm.mp4 >/dev/null 2>&1 & ) ; sleep 2
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
adb shell input swipe $((SW / 2)) $((SH * 78 / 100)) $((SW / 2)) $((SH * 30 / 100)) 400
sleep 2
tapfind "إضافة" 1 || echo "SKIP widget add"
sleep 5
tapfind "Add to home screen" 0 || tapfind "إضافة إلى الشاشة الرئيسية" 0 || echo "SKIP place widget"
sleep 5
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
shot 08i-widget-home
echo "-- one task due today, so the panel must show today and tomorrow together"
adb shell am start -n $PKG/.QuickAddActivity --ei day 0 --es auto_title "Today1" >/dev/null 2>&1
sleep 5
shot 08i2-widget-today
echo "-- fill the panel the way he does it: «إضافة» inside the widget, type, save"
for i in 1 2 3 4 5 6 7; do
  tapfind "إضافة" 0 || echo "SKIP add tap $i"
  sleep 3
  # The field has to be tapped before typing: the text goes to whatever has focus, and
  # without this the save ran on an empty title and nothing was created.
  tapfind "عنوان المهمة" 0 || echo "SKIP field tap $i"
  sleep 1
  adb shell input text "Task$i" >/dev/null 2>&1
  sleep 2
  tapfind "حفظ" 0 || echo "SKIP save $i"
  sleep 2
  adb shell input keyevent 4 >/dev/null 2>&1
  sleep 3
done
sleep 2
shot 08i3-widget-full
echo "-- the boxes must carry the tasks, and the add row must be gone"
if adb shell logcat -d -s WMEMO_WIDGET 2>/dev/null | grep -q "slots=2 filled="; then
  echo "ok: two boxes in the panel, filled from the tasks"
else
  echo "FAIL: the panel did not report two boxes"
fi
echo "-- the plain chips must carry tasks even when the list renders nothing"
if dump_ui && grep -q 'Task' /tmp/u.xml; then
  echo "ok: plain chips carry tasks in the panel"
else
  echo "FAIL: no plain chip text in the panel"
fi
echo "-- the panel at the two heights his launcher actually gives it: 124dp and 87dp"
adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
sleep 7; shot 08i6-lab-sizes
dumpall
echo "-- a long Arabic title must show whole in its box, never as a cut-off fragment"
adb shell am start -n $PKG/.QuickAddActivity --es auto_title "مراجعة الفواتير الشهرية مع المحاسب" >/dev/null 2>&1
sleep 5
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
shot 08i3b-widget-long
dumpall
echo "-- shrink the widget to its smallest size and photograph it"
adb shell input swipe $((SW / 2)) $((SH * 12 / 100)) $((SW / 2)) $((SH * 12 / 100)) 1200
sleep 3
shot 08i4a-widget-resize-mode
# the handle sits just outside the widget's bottom edge: drag it up to shrink
adb shell input swipe $((SW / 2)) $((SH * 20 / 100)) $((SW / 2)) $((SH * 9 / 100)) 800
sleep 3
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
shot 08i4b-widget-smallest
if dump_ui && grep -q 'حدث خطأ عند تحميل التطبيق المصغر' /tmp/u.xml; then
  echo "FAIL: the launcher drew its error card at the smallest size"
else
  echo "ok: no launcher error card at the smallest size"
fi
echo "-- what the row adapter was handed"
adb shell logcat -d -s WMEMO_WIDGET 2>/dev/null | tail -6

echo "-- scroll inside the widget: the lines must move, «إضافة» must stay put"
adb shell input swipe $((SW / 2)) $((SH * 26 / 100)) $((SW / 2)) $((SH * 14 / 100)) 500
sleep 3
shot 08i4-widget-scrolled
adb shell input swipe $((SW / 2)) $((SH * 26 / 100)) $((SW / 2)) $((SH * 14 / 100)) 500
sleep 3
shot 08i5-widget-scrolled-more
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 2
adb shell pkill -INT screenrecord >/dev/null 2>&1; sleep 3
adb pull /sdcard/wm.mp4 /tmp/wm.mp4 >/dev/null 2>&1; ls -l /tmp/wm.mp4
echo "-- now switch the theme to black and come back to the same widget"
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 9
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 4
adb shell input swipe $((SW / 2)) $((SH * 60 / 100)) $((SW / 2)) $((SH * 80 / 100)) 400
sleep 2
tapfind "المظهر" 2 || echo "SKIP appearance row"
sleep 2
tapfind "أسود" 0 || echo "SKIP black chip"
sleep 3
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 4
shot 08j-widget-home-black


restart_revoked
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
adb shell input swipe $((SW / 2)) $((SH * 78 / 100)) $((SW / 2)) $((SH * 30 / 100)) 400
sleep 2
tapfind "إضافة" 1 || echo "SKIP widget add"
sleep 5
tapfind "Add to home screen" 0 || tapfind "إضافة إلى الشاشة الرئيسية" 0 || echo "SKIP place widget"
sleep 5
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
shot 08i-widget-home
echo "-- now switch the theme to black and come back to the same widget"
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 9
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 4
adb shell input swipe $((SW / 2)) $((SH * 60 / 100)) $((SW / 2)) $((SH * 80 / 100)) 400
sleep 2
tapfind "المظهر" 2 || echo "SKIP appearance row"
sleep 2
tapfind "أسود" 0 || echo "SKIP black chip"
sleep 3
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 4
shot 08j-widget-home-black

echo "== C5: the colour he picks reaches the placed widget"
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 9
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 4
adb shell input swipe $((SW / 2)) $((SH * 60 / 100)) $((SW / 2)) $((SH * 80 / 100)) 400
sleep 2
tapfind "المظهر" 2 || echo "SKIP appearance row"
sleep 3
tapfind "اللون" 1 || echo "SKIP colour section"
sleep 1
shot 08k-colour-page
adb shell input tap $((SW * 50 / 100)) $((SH * 31 / 100))
sleep 3
shot 08l-colour-picked
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 4
shot 08m-widget-colour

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
    <string name="pinned_note">أشتري الدوا</string>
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

echo "== E: the wide widget, its text taps and the small box behind them"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
echo "-- a task for tomorrow, written through the app's own quick add"
adb shell am start -n $PKG/.QuickAddActivity --ei day 1 >/dev/null 2>&1
sleep 5; shot 10-quickadd-card; dumpall
taptext "عنوان المهمة" || echo "field hint not found, typing anyway"
sleep 1
adb shell input text "TaskT" >/dev/null 2>&1; sleep 2
dumpall
taptext "حفظ" || echo "SKIP save tomorrow task"
sleep 4; shot 10a-quickadd-saved
dumpall
echo "-- did the task land?"
adb shell "run-as $PKG ls -l databases 2>/dev/null" || true
if [ -n "$(nodexy "TaskT")" ]; then echo "SEEDED TaskT is visible"; else echo "TaskT is not on the panel (the widget shows three lines, so a fourth item stays hidden) - tapping a visible task instead"; fi
echo "-- the widget: note text, task text, one إضافة button, nothing else"
adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
sleep 6; shot 10-widget-wide
dumpall
echo "-- tapping the note text opens the small box with the note in it"
taptext "أشتري الدوا" || echo "SKIP note text"
sleep 4; shot 11-note-sheet
dumpall
echo "-- the box runs in its own task, so nothing of the app sits under it"
adb shell dumpsys activity activities | grep -iE "EditSheetActivity|mResumedActivity" | head -6
echo "-- حذف inside the box, then تراجع while the 3 seconds are up"
tapfast "حذف" || echo "SKIP note delete"
sleep 1; shot 12-note-deleted-undo
# the bar lives three seconds, and a uiautomator dump takes longer than that, so tap
# the «تراجع» spot straight away: the card is centred and the word sits at its left end
adb shell input tap $((SW * 13 / 100)) $((SH * 50 / 100))
sleep 2; shot 12b-note-undo
dumpall
sleep 4
echo "-- tapping a task text opens the same box with its text and its time"
adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1
sleep 5
taptext "مراجعة الفواتير" || taptext "تسليم المشروع" || echo "SKIP task text"
sleep 4; shot 13-task-sheet
dumpall
tapfast "حذف" || echo "SKIP task delete"
echo "-- the sheet must be gone and the undo must live in the task's own row"
sleep 2; shot 14-task-undo-row
dumpall
if dump_ui && grep -q 'تراجع' /tmp/u.xml; then
  echo "ok: the undo row is in the list"
else
  echo "FAIL: no undo row after the delete"
fi
taptext "تراجع" || echo "SKIP undo tap"
sleep 2; shot 14b-task-restored
dumpall
sleep 4
echo "-- and over the launcher: the home screen stays behind the box"
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
adb shell am start -n $PKG/.EditSheetActivity --el task 1 >/dev/null 2>&1
sleep 4; shot 14b-sheet-over-home
adb shell dumpsys activity activities | grep -iE "EditSheetActivity|mResumedActivity" | head -6

echo "-- the edit field must delete where the caret is, not only at the end"
adb shell input text "abc" >/dev/null 2>&1
sleep 2
if dump_ui; then fieldtext > /tmp/ft_before.txt; else : > /tmp/ft_before.txt; fi
# two steps back inside the typed word, then one delete: the last letter must survive
adb shell input keyevent 21 >/dev/null 2>&1; sleep 1
adb shell input keyevent 21 >/dev/null 2>&1; sleep 1
adb shell input keyevent 67 >/dev/null 2>&1; sleep 2
if dump_ui; then fieldtext > /tmp/ft_after.txt; else : > /tmp/ft_after.txt; fi
before=$(cat /tmp/ft_before.txt); after=$(cat /tmp/ft_after.txt)
echo "field before=[$before] after=[$after]"
if [ "$before" = "$after" ]; then
  echo "FAIL: nothing was deleted from the field"
elif [ "${before%abc}" != "$before" ] && [ "${after%bc}" != "$after" ]; then
  echo "ok: the field deleted at the caret, not only at the end"
else
  echo "FAIL: the field ignored the caret move"
fi
shot 14c-field-caret

echo "== G: the app-order screen must open with the reorder handles already out"
adb shell cmd notification allow_listener $PKG/.NotifListener >/dev/null 2>&1
sleep 2
adb shell cmd notification post -t "Messenger" wmemoA "رسالة" >/dev/null 2>&1
sleep 1
adb shell cmd notification post -t "Telegram" wmemoB "رسالة تانية" >/dev/null 2>&1
sleep 1
adb shell cmd notification post -t "واتساب" wmemoC "رسالة تالتة" >/dev/null 2>&1
sleep 3
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 7
t $NOTIFX $TABY; sleep 3
shot 19a-notif-log
dumpall
tapfind "فلتر التطبيقات" 1 || echo "SKIP app filter chip"
sleep 2
tapfind "ترتيب التطبيقات" 1 || echo "SKIP app order entry"
sleep 3
shot 19-app-order
dumpall

echo "== H: can a pinned notification be swiped away on Android 14"
adb shell cmd notification allow_listener $PKG/.NotifListener >/dev/null 2>&1
adb shell cmd notification post -t "Messenger" wmemoP "رسالة تثبيت" >/dev/null 2>&1
sleep 3
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
t $NOTIFX $TABY; sleep 3
tapfind "تثبيت" 1 || echo "SKIP pin control"
sleep 4
shot 20-pinned-posted
echo "-- the reminder channel as the system holds it: id, importance, sound"
CH=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -o "reminders_[a-z0-9]*" | head -1 | tr -d "\r")
echo "reminder channel id: $CH"
echo "-- press «تجربة» in the app: that posts on the app's own channel, then ask audio"
# The pin section leaves us in the notifications tab, so go to settings first.
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 4
tapfind "الإعدادات" 0 || t $GEARX $((SH * 6 / 100)); sleep 3
tapfind "إعدادات الإشعارات" 1 || echo "SKIP notif settings for try"
sleep 3
tapfind "صوت الإشعار" 0 || echo "SKIP sound row for try"
sleep 3
tapfind "تجربة" 0 || echo "SKIP try button"
sleep 4
shot 24-sound-posted
adb shell dumpsys audio 2>/dev/null | grep -A2 "players:" | head -6
adb shell dumpsys notification --noredact 2>/dev/null | grep -o "channel=[a-z_0-9]*" | sort | uniq -c | head -6
echo "-- the sound picker: open the row, screenshot the system list, then read the row back"
tapfind "إعدادات الإشعارات" 1 || echo "SKIP notif settings row for sound"
sleep 3
tapfind "صوت الإشعار" 0 || echo "SKIP sound row"
sleep 4
shot 25-sound-picker
dumpall
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
shot 26-sound-row-after
echo "-- the app's own notification, as the shade sees it"
adb shell dumpsys notification --noredact 2>/dev/null | grep -c "com.Wannoous.wmemo" | sed 's/^/wmemo lines: /'
adb shell cmd statusbar expand-notifications >/dev/null 2>&1; sleep 3
shot 21-shade-with-pin
dumpall
BEFORE=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "com.Wannoous.wmemo")
echo "wmemo records before the swipe: $BEFORE"
ROW=$(nodexy "رسالة تثبيت")
[ -z "$ROW" ] && ROW=$(nodexy "wmemo2")
echo "pinned row node: $ROW"
Y=$(echo "$ROW" | awk '{print $2}')
if [ -z "$Y" ]; then
  echo "PIN TEST INVALID: the pinned row was not on screen, so no swipe was made"
else
  echo "-- one deliberate swipe across that exact row"
  adb shell input swipe $((SW * 90 / 100)) $Y $((SW * 6 / 100)) $Y 300
  sleep 3
  shot 22-after-swipe
  AFTER=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "com.Wannoous.wmemo")
  echo "wmemo records after the swipe: $AFTER"
  NO_CLEAR=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "FLAG_NO_CLEAR")
  echo "records carrying FLAG_NO_CLEAR after the swipe: $NO_CLEAR"
  if [ "$AFTER" -ge "$BEFORE" ] && [ "$AFTER" -gt 0 ]; then echo "PIN SURVIVED the swipe"
  else echo "PIN WAS SWIPED AWAY"; fi
fi
echo "-- unpinning is the only thing that may remove it"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
t $NOTIFX $TABY; sleep 3
dumpall
if [ -n "$(nodexy "إلغاء التثبيت")" ]; then echo "unpin control is on screen"; else echo "NO unpin control on screen"; fi
tapfind "إلغاء التثبيت" 1 || tapfind "إلغاء التثبيت" 0 || echo "SKIP unpin"
sleep 3
UNPINNED=$(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "com.Wannoous.wmemo")
echo "wmemo records after unpinning: $UNPINNED"
if [ "$UNPINNED" -lt "$BEFORE" ]; then echo "UNPIN REMOVED IT"; else echo "UNPIN LEFT IT IN PLACE"; fi
shot 27-after-unpin
echo "-- and «مسح الكل»"
tapfind "Clear all" 0 || tapfind "مسح الكل" 0 || echo "SKIP clear all"
sleep 3
shot 23-after-clear-all
adb shell dumpsys notification --noredact 2>/dev/null | grep -c "com.Wannoous.wmemo" | sed 's/^/wmemo lines after clear all: /'
adb shell cmd statusbar collapse >/dev/null 2>&1; sleep 1

echo "== R: a task that repeats on chosen weekdays is never shown as missed on another day"
# A Sunday-and-Thursday task dated TODAY at 09:00 - a day it does not repeat on. The app must
# pull it onto one of its own days and it must not sit under «فات ميعادها».
adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
adb shell am force-stop $PKG
adb shell "sqlite3 /data/data/$PKG/databases/wnotes.db \"delete from tasks where title='WEEKTEST'\"" >/dev/null 2>&1
adb shell "sqlite3 /data/data/$PKG/databases/wnotes.db \"insert into tasks (title,due_at,repeat,cat_id,pre_min,alarm,done,created_at) values ('WEEKTEST',(strftime('%s','now','start of day','+9 hours')*1000),'days:7,4',0,0,1,0,(strftime('%s','now')*1000))\""
echo "WEEKTEST as stored: $(adb shell "sqlite3 /data/data/$PKG/databases/wnotes.db \"select due_at,repeat,strftime('%w',due_at/1000,'unixepoch') from tasks where title='WEEKTEST'\"" | tr -d '\r')"
adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 3
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 9
shot 09-repeat-day-open
if dump_ui; then
  OVY=$(nodexy "فات ميعادها"); UPY=$(nodexy "قادم"); TTY=$(nodexy "WEEKTEST")
  echo "overdue header y: ${OVY:-none} | upcoming header y: ${UPY:-none} | WEEKTEST y: ${TTY:-none}"
fi
adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
ROW=$(adb shell "sqlite3 /data/data/$PKG/databases/wnotes.db \"select strftime('%w',due_at/1000,'unixepoch'), due_at from tasks where title='WEEKTEST'\"" | tr -d '\r'); DOW=${ROW%%|*}; DUE=${ROW#*|}
echo "WEEKTEST after opening the app: weekday=$DOW due_at=$DUE (0=Sunday, 4=Thursday)"
case "$DOW" in
  0|4) echo "ok: the weekday task sits on one of its own days" ;;
  *) echo "FAIL: the weekday task still sits on a day it does not repeat on" ;;
esac
adb shell "sqlite3 /data/data/$PKG/databases/wnotes.db \"delete from tasks where title='WEEKTEST'\"" >/dev/null 2>&1
adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 2

echo "== crash buffer"
adb logcat -d -b crash 2>/dev/null | tail -30
echo "== done"
ls -l shots | tail -8

echo "== Z: the list at 368x87 with 0, 1, 2 and 3 tasks, a long Arabic title, scrolled, and the add row"
lab() { adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true >/dev/null 2>&1; sleep 6; }
adb shell am start -n $PKG/.WidgetLabActivity --ez clear true >/dev/null 2>&1
sleep 3; lab; shot 08i7a-list-empty
dumpall
adb shell logcat -c >/dev/null 2>&1
echo "-- tapping the «إضافة» row must open the add-task card"
taptext "إضافة" || echo "SKIP add row tap"
sleep 4; shot 08i7a2-list-add-tap
dumpall
if adb shell logcat -d 2>/dev/null | grep -q "FATAL EXCEPTION\|SuperNotCalledException"; then
  echo "FAIL: tapping the widget crashed the app"
  adb shell logcat -d 2>/dev/null | grep -A12 "FATAL EXCEPTION" | head -20
else
  echo "ok: the widget tap did not crash the app"
fi
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
adb shell am start -n $PKG/.WidgetLabActivity --ez clear true --ei seed 1 >/dev/null 2>&1
sleep 3; lab; shot 08i7b-list-one
dumpall
echo "-- a long Arabic title must fill the row, not shrink to a fragment"
adb shell am start -n $PKG/.QuickAddActivity --es auto_title "مراجعة الفواتير الشهرية مع المحاسب" >/dev/null 2>&1
sleep 5
lab; shot 08i7c-list-two-long
dumpall
adb shell am start -n $PKG/.WidgetLabActivity --ei seed 1 >/dev/null 2>&1
sleep 3; lab; shot 08i7d-list-three
dumpall
echo "-- one continuous scroll, every row the same height"
adb shell input swipe $((SW / 2)) $((SH * 12 / 100)) $((SW / 2)) $((SH * 7 / 100)) 500
sleep 3; shot 08i7e-list-scrolled
dumpall

echo "== X: a task row on the launcher's widget must open that task's editor, not the add screen"
place_widget || echo "FAIL: the widget is not on the home screen"
adb shell logcat -c >/dev/null 2>&1
taptext "Task1" || taptext "Task2" || taptext "أشتري الدوا" || echo "SKIP launcher widget tap"
sleep 5; shot 16-launcher-tap
dumpall
if dump_ui && grep -q 'إضافة مهمة' /tmp/u.xml; then
  echo "FAIL: the launcher widget tap opened the add screen"
elif dump_ui && grep -q 'حذف' /tmp/u.xml; then
  echo "ok: the launcher widget tap opened the task's editor with its delete"
else
  echo "FAIL: the launcher widget tap opened no editor"
fi
if adb shell logcat -d 2>/dev/null | grep -q "FATAL EXCEPTION"; then
  echo "FAIL: the launcher widget tap crashed the app"
  adb shell logcat -d 2>/dev/null | grep -A10 "FATAL EXCEPTION" | head -16
else
  echo "ok: the launcher widget tap did not crash the app"
fi
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2

echo "== Y: the delete from the widget's box, the undo row it leaves, and «تراجع»"
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
xy_task=$(nodexy "Task1")
[ -z "$xy_task" ] && xy_task=$(nodexy "Task2")
echo "task row at $xy_task"
adb shell logcat -c >/dev/null 2>&1
taptext "Task1" || taptext "Task2" || echo "SKIP widget row tap"
sleep 4; shot 15-task-box
dumpall
tapfast "حذف" || echo "SKIP delete tap"
sleep 1; shot 15a-undo-on-widget
dumpall
if adb shell logcat -d -s WMEMO_WIDGET | grep -q 'adapter rows=[^ ]*:-3:'; then
  echo "ok: the widget was handed the undo row after the delete"
else
  echo "FAIL: the widget was never handed the undo row"
fi
if dump_ui && grep -q 'تراجع' /tmp/u.xml; then
  echo "ok: the undo row is drawn on the widget"
else
  echo "FAIL: no undo row drawn on the widget"
fi
echo "-- and the widget must not sit on «جارى التحميل» after a delete"
if dump_ui && grep -q 'جارى التحميل' /tmp/u.xml; then
  echo "FAIL: the widget sits on the loading placeholder after a delete"
else
  echo "ok: the widget is not on the loading placeholder after a delete"
fi
echo "-- «تراجع» on the widget puts the task back"
[ -n "$xy_task" ] && adb shell input tap $xy_task; sleep 1
[ -n "$xy_task" ] && adb shell input tap $xy_task; sleep 2
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1; sleep 3
shot 15b-widget-restored
dumpall
adb shell logcat -d -s WMEMO_WIDGET | grep -E 'adapter (items|rows)=' | tail -4
if adb shell logcat -d -s WMEMO_WIDGET | grep 'adapter rows=' | tail -1 | grep -q 'Task1\|Task2'; then
  echo "ok: the task is back on the widget"
else
  echo "FAIL: the task did not come back to the widget"
fi

echo "== Z: the same delete inside the app's list, and the undo row in place"
restart_revoked
taptext "Task1" || taptext "Task2" || echo "SKIP task row tap"
sleep 4; shot 15c-task-page
dumpall
if dump_ui && grep -q 'تم إنجاز المهمة' /tmp/u.xml; then
  echo "ok: the task row opened the task's own page"
else
  echo "FAIL: the task row did not open the task page"
fi
tapfind "تعديل" 1 || echo "SKIP edit tap"
sleep 4; shot 15d-edit-page
dumpall
tapfind "حذف المهمة" 2 || tapfast "حذف" || echo "SKIP delete in the edit page"
sleep 1; shot 15e-undo-in-list
dumpall
if dump_ui && grep -q 'تراجع' /tmp/u.xml; then
  echo "ok: the undo row is in the list"
else
  echo "FAIL: no undo row in the list"
fi
tapfast "تراجع" || echo "SKIP undo tap"
sleep 3; shot 15f-task-restored
dumpall
if dump_ui && grep -q 'Task1\|Task2' /tmp/u.xml; then
  echo "ok: the task is back in the list"
else
  echo "FAIL: the task did not come back"
fi
