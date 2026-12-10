#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wnotes
APK=app/build/outputs/apk/release/app-release.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }

# tap the bottom-most node whose text or content-desc contains the argument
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
adb shell dumpsys package $PKG | grep -E "versionName|versionCode" | head -3
echo "== launch (fresh install, light system)"
adb shell am start -n $PKG/.MainActivity
sleep 8
shot 01-onboard-light
adb logcat -d | grep -iE "FATAL|AndroidRuntime.*wnotes" | head -20

echo "== skip onboarding"
tap "ابدأ الاستخدام"
sleep 3
shot 02-tasks-light

echo "== notes tab"
tap "المذكرات"
sleep 2
shot 03-notes-light

echo "== settings (light)"
tap "الإعدادات"
sleep 2
shot 04-settings-light

echo "== switch to dark"
tap "داكن"
sleep 3
shot 05-settings-dark
adb shell input keyevent 4
sleep 2

echo "== tasks tab (dark)"
tap "المهام"
sleep 2
shot 06-tasks-dark

echo "== notes tab (dark)"
tap "المذكرات"
sleep 2
shot 07-notes-dark

echo "== notifications tab (dark)"
tap "الإشعارات"
sleep 2
shot 08-notifs-dark

echo "== log settings (dark)"
tap "الإعدادات"
sleep 2
shot 09-logsettings-dark
adb shell input keyevent 4
sleep 2

echo "== back to following the system, then dark system + fresh first run"
tap "الإعدادات"
sleep 2
tap "حسب النظام"
sleep 2
adb shell input keyevent 4
sleep 1
adb shell cmd uimode night yes
adb shell pm clear $PKG
sleep 2
adb shell am start -n $PKG/.MainActivity
sleep 8
shot 10-onboard-dark
echo "== app dark when system is dark (after skipping)"
tap "ابدأ الاستخدام"
sleep 3
shot 11-tasks-dark-system
adb shell cmd uimode night no

echo "== crash check"
adb logcat -d | grep -iE "FATAL EXCEPTION|AndroidRuntime.*com.Wannoous" | head -20
echo "== done"
