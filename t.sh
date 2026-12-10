#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
front() { adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|mResumedActivity" | sed 's/^ *//'; }

tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local xy
  xy=$(python3 - "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
want = sys.argv[1]
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception:
    sys.exit(0)
hits = []
for n in root.iter('node'):
    txt = (n.get('text') or '') + '|' + (n.get('content-desc') or '')
    if want in txt:
        m = re.findall(r'\d+', n.get('bounds') or '')
        if len(m) == 4:
            x1, y1, x2, y2 = map(int, m)
            hits.append(((x1 + x2) // 2, (y1 + y2) // 2))
if hits:
    x, y = max(hits, key=lambda p: p[1])
    print(f"{x} {y}")
PY
)
  if [ -n "$xy" ]; then echo "tap [$1] -> $xy"; adb shell input tap $xy; else echo "tap [$1] -> NOT FOUND"; fi
  sleep 2
}

echo "== install"
adb install -r "$APK" || exit 1
adb shell am start -n $PKG/.MainActivity
sleep 8
shot 01-onboard
tap "ابدأ الاستخدام"
sleep 2
shot 02-tasks
adb logcat -d | grep -iE "FATAL|AndroidRuntime.*wnotes" | head -20

echo "== sub-screen back: tasks -> new task -> back"
tap "مهمة جديدة"
sleep 2
shot 03-taskedit
adb shell input keyevent 4
sleep 2
shot 04-back-to-tasks
echo "front: $(front)"

echo "== sub-screen back: settings -> categories -> back -> settings -> back -> tasks"
tap "الإعدادات"
sleep 2
shot 05-settings
tap "التصنيفات"
sleep 2
shot 06-cats
adb shell input keyevent 4
sleep 2
shot 07-back-to-settings
adb shell input keyevent 4
sleep 2
shot 08-back-to-tasks

echo "== notes tab -> back returns to tasks tab"
tap "المذكرات"
sleep 2
shot 09-notes
adb shell input keyevent 4
sleep 2
shot 10-notes-back-tasks

echo "== notifications tab -> log settings -> back stays in app"
tap "الإشعارات"
sleep 2
shot 11-notifs
tap "الإعدادات"
sleep 2
shot 12-logsettings
adb shell input keyevent 4
sleep 2
shot 13-logsettings-back
echo "front: $(front)"

echo "== widget add deep link"
adb shell am start -a com.Wannoous.wnotes.ADD_TASK -n $PKG/.MainActivity
sleep 4
shot 14-widget-add
echo "front: $(front)"

echo "== back at main screen"
adb shell input keyevent 4
sleep 2
adb shell input keyevent 4
sleep 2
echo "front after back at root: $(front)"
shot 15-after-exit

echo "== crash check"
adb logcat -d | grep -iE "FATAL EXCEPTION|AndroidRuntime.*com.Wannoous" | head -20
echo "== done"
