#!/bin/bash
# Only the three wide widget shapes, each rendered on its own dark screen.
PKG=com.Wannoous.wmemo
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
ADB_BIN=$(command -v adb)
adb() { timeout 60 "$ADB_BIN" "$@"; }
shot() { adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
read SW SH <<< $(adb shell wm size | tr -d '\r' | awk -F'[: x]+' '{print $(NF-1), $NF}')
echo "screen $SW x $SH"
adb shell settings put global hide_error_dialogs 1
adb shell install -r -g app/build/outputs/apk/release/app-release.apk || adb install -r -g app/build/outputs/apk/release/app-release.apk
echo "install rc=$?"
for WSTYLE in 1 2 3; do
  echo "== wide shape $WSTYLE"
  adb root >/dev/null 2>&1; adb wait-for-device; sleep 2
  adb shell am force-stop $PKG >/dev/null 2>&1
  cat > /tmp/wnotes_prefs.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="onboarded" value="true" />
    <int name="lang" value="1" />
    <int name="theme_mode" value="3" />
    <int name="wide_style" value="$WSTYLE" />
    <string name="pinned_note">أشتري الدوا</string>
</map>
X
  adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
  adb shell "mkdir -p /data/data/$PKG/shared_prefs"
  adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "chown \$(stat -c %u:%g /data/data/$PKG) /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
  adb shell "restorecon -R /data/data/$PKG/shared_prefs" >/dev/null 2>&1
  # Stay rooted for the launch: the lab screen is not exported, so only a rooted
  # shell can start it.
  adb shell am start -n $PKG/.WidgetLabActivity --ez wideonly true 2>&1 | tail -2
  sleep 7
  shot "w$WSTYLE"
  echo "-- panel bounds from the lab:"
  adb logcat -d -s WLab:* | tr -d '\r' | grep -E "at=|panel" | head -10
done
echo "== done"
