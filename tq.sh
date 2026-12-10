#!/bin/bash
# A short tour: install, force Arabic and dark, take the three tabs, hold a leftward
# swipe on a note, and open the developer page. It exists because the long tour has
# never finished inside the emulator step's timeout; this one is meant to finish in
# a few minutes and prove the screens, then grow again from there.
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wmemo
APK=app/build/outputs/apk/release/app-release.apk

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
t() { adb shell input tap $1 $2; sleep 2; }

dump_ui() {
  adb shell rm -f /sdcard/u.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  adb shell cat /sdcard/u.xml > /tmp/u.xml 2>/dev/null
  grep -q "<hierarchy" /tmp/u.xml 2>/dev/null
}

taptext() { # tap the first view whose text contains $1
  if ! dump_ui; then echo "SKIP taptext '$1' (no dump)"; return 1; fi
  local xy
  xy=$(python3 - "$1" <<'PYEOF'
import sys, re
t = sys.argv[1]
s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if t in m.group(1):
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(x, y)
        break
PYEOF
)
  if [ -z "$xy" ]; then echo "SKIP taptext '$1' (not on screen)"; return 1; fi
  echo "taptext '$1' at $xy"
  adb shell input tap $xy
  sleep 2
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
SWIPE_Y=$((SH * 21 / 100))
SWIPE_FROM=$((SW * 86 / 100))
SWIPE_TO=$((SW * 28 / 100))
echo "tabs y=$TABY tasks=$TASKSX notes=$NOTESX notifs=$NOTIFX gear=$GEARX,$GEARY swipe=$SWIPE_FROM->$SWIPE_TO at y=$SWIPE_Y"

echo "== launch"
# The launcher ANR dialog covers the app and swallows every tap; drop it before starting.
adb shell am force-stop com.google.android.apps.nexuslauncher >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 8
shot 01-tasks

echo "== make a note so there is something to swipe"
t $NOTESX $TABY
sleep 2
# uiautomator cannot see Compose text on this emulator, so the buttons are tapped at
# fractions of the real screen measured from the tour's own screenshots.
NEWX=$((SW * 22 / 100)); NEWY=$((SH * 84 / 100))
SAVEX=$((SW * 13 / 100)); SAVEY=$((SH * 8 / 100))
taptext "مذكرة جديدة" || t $NEWX $NEWY
sleep 2
# The title box is the one the save needs; the body alone is refused.
TITLEX=$((SW * 50 / 100)); TITLEY=$((SH * 15 / 100))
t $TITLEX $TITLEY
sleep 1
adb shell input text "test" >/dev/null 2>&1
sleep 1
taptext "حفظ" || t $SAVEX $SAVEY
sleep 2
shot 02-notes

echo "== hold a leftward swipe on the first note"
adb shell input swipe $SWIPE_FROM $SWIPE_Y $SWIPE_TO $SWIPE_Y 6000 &
sleep 1.5; shot 03-swipe-a
sleep 1.5; shot 04-swipe-b
sleep 1.5; shot 05-swipe-c
wait
sleep 2; shot 06-after

echo "== notifications: grant the listener and post two so the log has rows"
adb shell cmd notification allow_listener $PKG/.NotifListener >/dev/null 2>&1
sleep 3
adb shell cmd notification post -t "Messenger" wmemo1 "رسالة تجريبية" >/dev/null 2>&1
sleep 2
adb shell cmd notification post -t "اخبار اليوم" wmemo2 "خبر تجريبي" >/dev/null 2>&1
sleep 3
t $NOTIFX $TABY; sleep 2; shot 07-notifs
ROWY=$(nodexy "رسالة تجريبية" | awk '{print $2}')
if [ -z "$ROWY" ]; then ROWY=$(nodexy "خبر تجريبي" | awk '{print $2}'); fi
if [ -z "$ROWY" ]; then ROWY=$((SH * 35 / 100)); echo "no row node found, guessing y"; fi
echo "notif row y=$ROWY"
adb shell input swipe $((SW * 88 / 100)) $ROWY $((SW * 45 / 100)) $ROWY 700
sleep 2; shot 11-notif-open

echo "== settings"
t $NOTESX $TABY; sleep 1
t $GEARX $GEARY
sleep 2
shot 09-settings-top
echo "== settings text nodes"
if dump_ui; then python3 - <<'PYEOF'
import re
s=open('/tmp/u.xml',encoding='utf-8',errors='ignore').read()
for m in re.finditer(r'<node[^>]*>', s):
    t=re.search(r'text="([^"]*)"', m.group(0))
    d=re.search(r'content-desc="([^"]*)"', m.group(0))
    b=re.search(r'bounds="([^"]*)"', m.group(0))
    if (t and t.group(1)) or (d and d.group(1)):
        print('node', repr(t.group(1) if t else ''), repr(d.group(1) if d else ''), b.group(1) if b else '')
PYEOF
fi
echo "== scroll settings to the bottom"
for i in 1 2 3; do adb shell input swipe $((SW * 50 / 100)) $((SH * 75 / 100)) $((SW * 50 / 100)) $((SH * 25 / 100)) 300; sleep 1; done
sleep 1; shot 10-settings-bottom
taptext "المطور" || taptext "About" || echo "SKIP dev row"
sleep 2; shot 08-dev

echo "== widget lab: the real RemoteViews, then its own buttons driven for real"
adb root >/dev/null 2>&1; adb wait-for-device; sleep 2
adb shell am start -n $PKG/.WidgetLabActivity >/dev/null 2>&1
sleep 5; shot 12-widget-lab
taptext "التالي" || echo "SKIP next"
sleep 3; shot 13-widget-section
taptext "حذف" || echo "SKIP delete"
sleep 3; shot 14-widget-undo
taptext "تراجع" || echo "SKIP undo"
sleep 3; shot 15-widget-restored

echo "== a pinned row in the shade must survive a swipe"
taptext "تثبيت" || echo "SKIP pin"
sleep 4
adb shell cmd statusbar expand-notifications >/dev/null 2>&1; sleep 4
shot 16-shade-pinned
adb shell input swipe $((SW * 50 / 100)) $((SH * 60 / 100)) $((SW * 96 / 100)) $((SH * 60 / 100)) 300
sleep 3; shot 17-shade-after-swipe
echo "pinned still in the shade: $(adb shell dumpsys notification --noredact | grep -c 'pin-')"
adb shell cmd statusbar collapse >/dev/null 2>&1; sleep 1

echo "== the save dialog and where its «السماح» really goes"
adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell dumpsys deviceidle whitelist -$PKG >/dev/null 2>&1
adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
t $TASKSX $TABY; sleep 1
t $NEWX $NEWY; sleep 3
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
shot 18-banner-present
t $((SW * 50 / 100)) $((SH * 15 / 100)); sleep 1
adb shell input text "test" >/dev/null 2>&1; sleep 1
taptext "حفظ" || echo "SKIP save"
sleep 3; shot 19-save-dialog
# the dialog's «السماح» is the left button on the last line of the box
t $((SW * 21 / 100)) $((SH * 60 / 100))
sleep 8; shot 20-save-fix-screen
echo "top activity after allow: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity')"
echo "app pid after allow: $(adb shell pidof $PKG)"
echo "--- crash buffer ---"
adb logcat -d -b crash 2>/dev/null | tail -40
echo "--- end crash buffer ---"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 2

echo "== once granted and exempt, the banner is gone"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell dumpsys deviceidle whitelist +$PKG >/dev/null 2>&1
adb shell am force-stop $PKG >/dev/null 2>&1; sleep 1
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 6
t $TASKSX $TABY; sleep 1
t $NEWX $NEWY; sleep 3
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
shot 21-banner-gone
adb unroot >/dev/null 2>&1

echo "== done"
ls -l shots | tail -5
