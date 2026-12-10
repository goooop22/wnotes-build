#!/bin/bash
mkdir -p shots
exec > >(tee vlog.txt) 2>&1
PKG=com.Wannoous.wmemo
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
slider_set() { # $1 = fraction from the low end (0 = 85%, 1 = 130%). RTL: the low end is on the right.
  python3 - "$1" <<'PYEOF' > /tmp/slider.txt
import re,sys
f=float(sys.argv[1])
s=open('/tmp/u.xml',encoding='utf-8',errors='ignore').read()
m=re.search(r'class="android.widget.SeekBar"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
if not m:
    print("NONE"); raise SystemExit
x0,y0,x1,y1=[int(v) for v in m.groups()]
y=(y0+y1)//2
x=int(x1-(x1-x0)*f)
print(x,y)
PYEOF
  read X Y < /tmp/slider.txt
  if [ "$X" = "NONE" ] || [ -z "$X" ]; then echo "SKIP slider (not on screen)"; return 1; fi
  echo "slider tap $X $Y"
  adb shell input swipe $X $Y $X $Y 150
  sleep 1
}

tapdone() { # tap the done circle on the row whose title is $1
  if ! dump_ui; then echo "SKIP tapdone '$1' (no dump)"; return 1; fi
  local xy=$(python3 - "$1" <<'PYEOF'
import sys, re
t = sys.argv[1]
s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if t in m.group(1):
        x1 = int(m.group(4)); y = (int(m.group(3)) + int(m.group(5))) // 2
        print(x1 + 45, y)
        break
PYEOF
)
  if [ -z "$xy" ]; then echo "SKIP tapdone '$1' (row not on screen)"; return 1; fi
  echo "tapdone '$1' at $xy"
  adb shell input tap $xy
  sleep 1
}

dump_ui() {
  local i
  for i in 1 2 3; do
    adb shell rm -f /sdcard/u.xml >/dev/null 2>&1
    adb shell uiautomator dump /sdcard/u.xml > /tmp/dump.out 2>&1
    adb shell cat /sdcard/u.xml > /tmp/u.xml 2>/dev/null
    if grep -q "<hierarchy" /tmp/u.xml 2>/dev/null; then
      echo "dump ok (try $i)"
      return 0
    fi
    echo "dump retry $i: $(tr '\n' ' ' < /tmp/dump.out | cut -c1-160)"
    sleep 2
  done
  echo "dump FAILED: $(tr '\n' ' ' < /tmp/dump.out | cut -c1-200)"
  return 1
}

dragdesc() { # $1 = content-desc, $2 = dy in px
  if ! dump_ui; then echo "SKIP drag '$1' (no dump)"; return 1; fi
  local xy=$(python3 - "$1" <<'PYEOF'
import sys, re
txt = sys.argv[1]
try:
    s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
except Exception:
    s = ''
out = ''
for m in re.finditer(r'<node\b[^>]*>', s):
    tag = m.group(0)
    d = re.search(r'content-desc="([^"]*)"', tag)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if d and b and d.group(1).strip() == txt:
        x1, y1, x2, y2 = map(int, b.groups())
        if x2 > x1 and y2 > y1:
            out = '%d %d' % ((x1 + x2) // 2, (y1 + y2) // 2)
            break
print(out)
PYEOF
)
  if [ -z "$xy" ]; then echo "SKIP drag '$1' (not on screen)"; return 1; fi
  local x=$(echo "$xy" | cut -d' ' -f1)
  local y=$(echo "$xy" | cut -d' ' -f2)
  echo "drag '$1' from $x,$y by $2"
  adb shell input draganddrop $x $y $x $((y + $2)) 1200
  sleep 2
}

tapfind() { # $1 = text or content-desc value, $2 = text|desc
  if ! dump_ui; then echo "SKIP '$1' (no dump)"; return 1; fi
  local xy=$(python3 - "$1" "$2" <<'PYEOF'
import sys, re
txt = sys.argv[1]
mode = sys.argv[2]
try:
    s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
except Exception:
    s = ''
out = ''
for m in re.finditer(r'<node\b[^>]*>', s):
    tag = m.group(0)
    attr = 'content-desc' if mode == 'desc' else 'text'
    d = re.search(attr + r'="([^"]*)"', tag)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if d and b and d.group(1).strip() == txt:
        x1, y1, x2, y2 = map(int, b.groups())
        if x2 > x1 and y2 > y1:
            out = '%d %d' % ((x1 + x2) // 2, (y1 + y2) // 2)
            break
print(out)
PYEOF
)
  if [ -z "$xy" ]; then echo "SKIP '$1' (not on screen)"; return 1; fi
  echo "tap $2 '$1' at $xy"
  adb shell input tap $xy
  sleep 2
  return 0
}

taptext() { tapfind "$1" text; }
tapdesc() { tapfind "$1" desc; }
goback() { tapdesc "رجوع" || tapdesc "Back" || adb shell input keyevent 4; sleep 1; }
type_text() {
  if [ "$HAVE_ADBK" = "1" ]; then
    adb shell am broadcast -a ADB_INPUT_TEXT --es msg "$1" >/dev/null 2>&1
  else
    adb shell input text "$1"
  fi
  sleep 1
}
startapp() { adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity; sleep 7; }
dbq() { # $1 = sql; prints rows from the notification log
  adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
  echo "-- db: $1"
  adb shell "sqlite3 /data/data/$PKG/databases/notif_log.db \"$1\"" 2>&1 | head -8
  adb unroot >/dev/null 2>&1; adb wait-for-device; sleep 2
}

tour() { # $1 = suffix
  local s=$1
  startapp
  shot "$s-01-tasks-list"
  t 250 1862
  shot "$s-02-task-editor"
  taptext "تاريخ آخر" 540 800
  shot "$s-03-date-picker"
  goback
  taptext "اكتب عنوان المهمة" 540 380
  type_text "اختبار تنبيه"
  sleep 1
  taptext "أيام محددة" 800 900
  sleep 1
  shot "$s-03b-days-row"
  taptext "السبت" 540 1000
  taptext "الاثنين" 540 1000
  sleep 1
  shot "$s-03c-days-chosen"
  adb shell input swipe 540 1600 540 1000 300
  sleep 1
  shot "$s-03d-categories"
  taptext "تصنيف جديد" 800 1200
  sleep 1
  shot "$s-03e-new-cat-dialog"
  taptext "اسم التصنيف" 540 900
  type_text "رياضة"
  sleep 1
  shot "$s-03f-new-cat-name"
  taptext "إضافة" 800 1400
  sleep 1
  shot "$s-03g-new-cat-chip"
  taptext "حفظ" 900 150
  sleep 3
  echo "== scheduled alarms for the app"
  adb shell dumpsys alarm 2>/dev/null | grep -i -e Wannoous -e wnnotes | head -6
  shot "$s-03h-after-save"
  t 540 580
  shot "$s-04-task-detail"
  goback
  t 540 2280
  shot "$s-05-notes-list"
  t 540 550
  shot "$s-06-note-editor"
  goback
  t 190 2280
  shot "$s-07-notifs-log"
  echo "== log rows"
  adb shell "sqlite3 /data/data/$PKG/databases/notif_log.db 'select id,app_label,title from notif_log order by ts desc'" 2>&1 | head -8
  taptext "رسالة طويلة من الإدارة" 540 700
  sleep 1; shot "$s-07a1-detail-long"
  adb shell input swipe 540 1500 540 800 300
  sleep 1; shot "$s-07a2-detail-scrolled"
  goback
  taptext "إشعار من تطبيق غير مثبت" 540 820
  sleep 1; shot "$s-07a3-detail-gone"
  goback
  taptext "ابحث في الإشعارات" 540 400
  type_text "what"
  sleep 2; shot "$s-07b1-search-latin"
  adb shell input keyevent 67 67 67 67 67 67
  sleep 1
  type_text "فاتوره"
  sleep 2; shot "$s-07b2-search-arabic"
  taptext "فلتر التطبيقات" 900 520
  taptext "Gmail" 540 700
  sleep 1; shot "$s-07b3-search-chip"
  adb shell input keyevent 67 67 67 67 67 67 67 67
  sleep 1; shot "$s-07b4-search-cleared"
  taptext "Gmail" 900 520
  taptext "كل التطبيقات" 540 700
  sleep 1; shot "$s-07b5-chip-reset"
  taptext "فلتر التطبيقات" 900 520
  shot "$s-07c-app-menu"
  taptext "ترتيب التطبيقات" 540 760
  shot "$s-07d-app-order"
  adb shell input swipe 540 484 540 484 900
  sleep 1; shot "$s-07e-app-order-edit"
  adb shell input swipe 970 484 970 340 2000 &
  sleep 1.2; shot "$s-07f-app-order-drag"
  wait
  sleep 1; shot "$s-07g-app-order-after"
  goback
  sleep 1; shot "$s-07h-app-order-exited"
  goback
  taptext "مسح الكل" 700 560
  shot "$s-08-clear-dialog"
  taptext "إلغاء" 540 1500
  t 157 211
  shot "$s-09-log-settings"
  taptext "مسح تلقائي" 540 400
  shot "$s-09c-autoclear-picker"
  goback
  taptext "استثناء تطبيق" 540 900
  sleep 3; shot "$s-09b-exclude-dialog"
  taptext "ابحث عن تطبيق" 540 700
  type_text "whats"
  sleep 1; shot "$s-09b1-exclude-search"
  tapdesc "استثناء WhatsApp"
  sleep 1; shot "$s-09b2-exclude-ticked"
  adb shell input keyevent 67 67 67 67 67
  sleep 1; shot "$s-09b3-exclude-full-list"
  taptext "تم" 800 1400
  sleep 1; shot "$s-09b4-exclude-count"
  taptext "استثناء تطبيق" 540 900
  sleep 3; shot "$s-09b5-exclude-kept"
  tapdesc "استثناء WhatsApp"
  sleep 1
  taptext "تم" 800 1400
  sleep 1
  goback
  goback
  t 540 2280
  t 157 211
  shot "$s-10-settings"
  taptext "التصنيفات" 540 674
  shot "$s-11-categories"
  goback
  taptext "النسخ الاحتياطي" 540 890
  shot "$s-12-backup"
  goback
  shot "$s-13-topbar-gear-only"
  t 157 211
  sleep 1; shot "$s-13b-settings-open"
  goback
  echo "== swipe thresholds: notes"
  t 540 2280
  sleep 1
  adb shell input swipe 300 550 480 550 400
  sleep 1; shot "$s-16a-notes-short-snapback"
  adb shell input swipe 540 1500 540 800 300
  sleep 1; shot "$s-16b-notes-scroll-no-panel"
  adb shell input swipe 300 550 950 550 500
  sleep 1; shot "$s-16c-notes-full-delete"
  sleep 3; shot "$s-16d-notes-after-delete"
  echo "== swipe thresholds: tasks"
  t 890 2280
  sleep 1
  adb shell input swipe 300 700 480 700 400
  sleep 1; shot "$s-16e-tasks-short-snapback"
  adb shell input swipe 300 700 950 700 500
  sleep 1; shot "$s-16f-tasks-full-delete"
  sleep 3
  echo "== swipe thresholds: notifications"
  t 190 2280
  sleep 1
  adb shell input swipe 300 900 480 900 400
  sleep 1; shot "$s-16g-notifs-short-snapback"
  adb shell input swipe 300 900 950 900 500
  sleep 1; shot "$s-16h-notifs-full-delete"
  sleep 3
  t 540 2280
  holdswipe 300 550 930 550 6000 "$s-15-swipe-undo"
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

echo "== dump diagnostic"
adb shell uiautomator dump /sdcard/u0.xml 2>&1 | tail -2
adb shell ls -l /sdcard/u0.xml 2>&1 | tail -1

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
echo "== app prefs: onboarded and forced Arabic (the emulator device language is English)"
printf "%s\n" '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>' '<map>' '    <boolean name="onboarded" value="true" />' '    <int name="lang" value="1" />' '</map>' > /tmp/wnotes_prefs.xml
adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
adb shell "mkdir -p /data/data/$PKG/shared_prefs"
adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chown $APPUID:$APPUID /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "restorecon -R /data/data/$PKG/shared_prefs" 2>/dev/null
echo "== allow posting notifications, which pinning now needs"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>&1
adb shell cmd appops set $PKG POST_NOTIFICATION allow 2>&1
adb unroot; adb wait-for-device; sleep 3

echo "== arabic input ime"
HAVE_ADBK=0
if curl -sSL --max-time 60 -o /tmp/adbk.apk https://github.com/senzhk/ADBKeyBoard/raw/master/ADBKeyboard.apk; then
  if adb install -r /tmp/adbk.apk >/dev/null 2>&1; then
    adb shell ime enable com.android.adbkeyboard/.AdbIME >/dev/null 2>&1
    adb shell ime set com.android.adbkeyboard/.AdbIME >/dev/null 2>&1
    HAVE_ADBK=1
  fi
fi
echo "HAVE_ADBK=$HAVE_ADBK"

tour() { # $1 = prefix
  local s=$1
  startapp
  shot "$s-01-tasks"
  t 540 2280; sleep 1; shot "$s-02-notes"
  t 190 2280; sleep 1; shot "$s-03-notifs"

  echo "== pinned note from the add button"
  taptext "تثبيت ملاحظة"
  shot "$s-04-pin-dialog"
  taptext "اكتب الملاحظة"
  type_text "ملاحظة مثبتة للاختبار"
  shot "$s-05-pin-typed"
  taptext "حفظ"
  sleep 1; shot "$s-06-pin-card"

  echo "== pin notifications"
  tapdesc "تثبيت محمد"
  shot "$s-07-pin-one"
  sleep 2
  echo "-- shade after pin:"
  adb shell dumpsys notification --noredact 2>/dev/null | grep -c 'pin-'
  adb shell cmd statusbar expand-notifications; sleep 3; shot "$s-07p-shade-pinned"
  adb shell cmd statusbar collapse; sleep 1
  echo "-- notifs list scrolled to the end, to see the floating button against the last card"
  t 190 2280; sleep 1
  adb shell input swipe 540 1900 540 700 300; sleep 1
  adb shell input swipe 540 1900 540 700 300; sleep 1
  shot "$s-07q-notifs-bottom"
  adb shell input swipe 540 700 540 1900 300; sleep 1
  dbq "select count(*), id, pinTs, read from notif_log where title='محمد'"
  tapdesc "تثبيت منبه"
  shot "$s-08-pin-two"
  startapp
  t 190 2280; sleep 1
  shot "$s-09-pins-after-restart"
  echo "-- shade after a restart, the pinned one should still be there:"
  adb shell dumpsys notification --noredact 2>/dev/null | grep -c 'pin-' 
  dbq "select count(*), id, pinTs, read from notif_log where title='محمد'"
  dbq "select count(*) from (select pkg,title,body,count(*) c from notif_log group by pkg,title,body,ts/60000 having c > 1)"
  taptext "فلتر التطبيقات"
  taptext "Gmail"
  shot "$s-10-pins-with-filter"
  taptext "Gmail"
  taptext "كل التطبيقات"

  echo "== swipe thresholds"
  t 540 2280; sleep 1
  adb shell input swipe 300 550 480 550 400
  sleep 1; shot "$s-11-short-snapback"
  adb shell input swipe 540 1500 540 800 300
  sleep 1; shot "$s-12-scroll-no-panel"
  adb shell input swipe 300 550 950 550 500
  sleep 1; shot "$s-13-full-delete"
  sleep 3

  echo "== settings separation"
  t 890 2280; sleep 1
  tapdesc "الإعدادات"; sleep 1; shot "$s-29-settings"
  adb shell input swipe 540 1700 540 900 300; sleep 1
  shot "$s-29b-settings-scrolled"
  taptext "عن المطور"; sleep 2; shot "$s-35-dev"
  goback
  goback
  t 190 2280; sleep 1; shot "$s-30-notifs-header-gear"
  tapdesc "الإعدادات"; sleep 1
  taptext "إعدادات الإشعارات"; sleep 1; shot "$s-31-notif-settings"
  goback
  goback

  echo "== categories reorder"
  t 890 2280; sleep 1
  tapdesc "الإعدادات"; sleep 1
  taptext "التصنيفات"; sleep 2
  shot "$s-32-cats-before"
  dragdesc "مقبض ترتيب التصنيف" 230
  sleep 2; shot "$s-33-cats-after"
  goback
  sleep 1
  taptext "التصنيفات"; sleep 2
  shot "$s-34-cats-after-reopen"
  goback
  sleep 1
  goback

  echo "== language"
  t 890 2280; sleep 1
  tapdesc "الإعدادات"; sleep 1
  shot "$s-36-settings-language"
  taptext "English"; sleep 3
  shot "$s-37-english-settings"
  goback
  t 890 2280; sleep 1; shot "$s-38-english-tasks"
  t 540 2280; sleep 1; shot "$s-39-english-notes"
  t 190 2280; sleep 1; shot "$s-40-english-notifs"
  t 890 2280; sleep 1
  tapdesc "Settings"; sleep 1
  shot "$s-41-english-settings-again"
  adb shell input swipe 540 1700 540 900 300; sleep 1
  taptext "About the developer"; sleep 2; shot "$s-41b-english-dev"
  goback
  adb shell input swipe 540 900 540 1700 300; sleep 1
  taptext "العربية"; sleep 3
  goback
  t 190 2280; sleep 1

  echo "== launcher icon"
  adb shell input keyevent 3; sleep 2
  adb shell input swipe 540 1900 540 700 300; sleep 3
  shot "$s-42-app-drawer"
  adb shell am start -n $PKG/.MainActivity; sleep 3

  echo "== other screens: the task editor"
  t 890 2280; sleep 1
  t 273 1978; sleep 2
  shot "$s-14-task-editor-empty"
  # save with no title: the field itself says what is missing
  taptext "حفظ"; sleep 2; shot "$s-14a-task-title-required"
  type_text "تسليم التقرير الشهري"
  sleep 1
  adb shell input keyevent 111; sleep 1
  shot "$s-14b-task-editor-typed"
  echo "== repeat control"
  taptext "أسبوعي"; sleep 2; shot "$s-14c-repeat-weekdays-picker"
  taptext "السبت"; sleep 1
  taptext "الاثنين"; sleep 1
  taptext "تم"; sleep 2; shot "$s-14d-repeat-days-picked"
  taptext "شهري"; sleep 2; shot "$s-14e-month-day-picker"
  taptext "15"; sleep 1
  taptext "تم"; sleep 2; shot "$s-14e2-monthly-words"
  taptext "سنوي"; sleep 2; shot "$s-14f-year-picker"
  taptext "مارس"; sleep 1
  taptext "3"; sleep 1
  taptext "تم"; sleep 2; shot "$s-14f2-yearly-words"
  taptext "يومي"; sleep 1; shot "$s-14g-repeat-daily"
  taptext "مرة"; sleep 1
  taptext "رياضة"; sleep 1; shot "$s-14h-task-editor-filled"
  adb shell input keyevent 4; sleep 2
  echo "== notes search"
  t 540 2280; sleep 1; shot "$s-15a-notes-tab"
  tapdesc "بحث في المذكرات"; sleep 2; shot "$s-15b-notes-search-open"
  type_text "شراء"; sleep 2; shot "$s-15c-notes-search-results"
  adb shell input keyevent 111; sleep 1
  tapdesc "إغلاق البحث"; sleep 1; shot "$s-15d-notes-search-closed"
  taptext "قائمة مشتريات"
  shot "$s-15-note-editor"
  echo "== find inside the note: one tap, then typing"
  tapdesc "بحث داخل المذكرة"; sleep 2; shot "$s-15e-note-find-open"
  type_text "ال"; sleep 2; shot "$s-15f-note-find-typed"
  tapdesc "إغلاق البحث"; sleep 1
  adb shell input keyevent 4; sleep 2
  echo "== the pin sheet only opens from its button"
  t 190 2280; sleep 2
  if dump_ui && grep -q 'اكتب الملاحظة' /tmp/u.xml; then
    echo "FAIL: the pin sheet is open just from entering the tab"
  else
    echo "ok: the notifications tab opens with no sheet"
  fi
  shot "$s-13e-notifs-no-pin-sheet"
  taptext "تثبيت ملاحظة"; sleep 2; shot "$s-13f-pin-sheet-from-button"
  taptext "إلغاء"; sleep 1
  if dump_ui && grep -q 'اكتب الملاحظة' /tmp/u.xml; then echo "FAIL: the sheet stayed open after إلغاء"; fi

  echo "== a new note saved with no title"
  t 540 2280; sleep 1
  taptext "مذكرة جديدة"; sleep 2
  taptext "حفظ"; sleep 2; shot "$s-15g-note-title-required"
  type_text "ملاحظة قصيرة"; sleep 1; shot "$s-15h-note-title-ok"
  adb shell input keyevent 4; sleep 2
  echo "== delete paths"
  # notes list: long press deletes at once and offers undo
  t 540 2280; sleep 1; shot "$s-16i-notes-before-longpress"
  adb shell input motionevent DOWN 540 430; sleep 1.1
  adb shell input motionevent UP 540 430; sleep 1
  shot "$s-16j-notes-longpress-menu"
  taptext "حذف"; sleep 1
  shot "$s-16j2-notes-longpress-undo"
  taptext "تراجع"; sleep 2; shot "$s-16k-notes-undo-restored"
  # tasks list: same gesture
  t 890 2280; sleep 1
  adb shell input motionevent DOWN 540 430; sleep 1.1
  adb shell input motionevent UP 540 430; sleep 1
  shot "$s-16l-tasks-longpress-menu"
  taptext "حذف"; sleep 1
  shot "$s-16l2-tasks-longpress-undo"
  taptext "تراجع"; sleep 2; shot "$s-16m-tasks-undo-restored"
  # the note editor asks first
  t 540 2280; sleep 1
  taptext "قائمة مشتريات"; sleep 2
  taptext "حذف المذكرة"; sleep 2; shot "$s-16n-note-delete-confirm"
  taptext "إلغاء"; sleep 2; shot "$s-16o-note-delete-cancelled"
  adb shell input keyevent 4; sleep 2
  echo "== done state: a repeating task ticks this occurrence only"
  t 890 2280; sleep 1
  t 273 1978; sleep 2
  type_text "رياضة الصباح"; sleep 1
  adb shell input keyevent 111; sleep 1
  taptext "أسبوعي"; sleep 2
  taptext "تم"; sleep 2
  taptext "حفظ"; sleep 3
  shot "$s-17a-repeating-task-open"
  tapdone "رياضة الصباح"; sleep 1
  shot "$s-17b-repeating-task-done"
  adb shell input keyevent 4; sleep 1
  t 890 2280; sleep 2
  shot "$s-17c-repeating-task-still-today"
  echo "== largest font"
  t 157 211; sleep 1
  dump_ui
  slider_set 1.0
  sleep 1; shot "$s-17-settings-largest"
  goback
  t 890 2280; sleep 1; shot "$s-18-tasks-largest"
  t 540 2280; sleep 1; shot "$s-19-notes-largest"
  t 190 2280; sleep 1; shot "$s-20-notifs-largest"
  t 890 2280; sleep 1
  tapdesc "الإعدادات"; sleep 1; shot "$s-20d-settings-largest"
  goback
  t 190 2280; sleep 1
  t 157 211; sleep 1
  dump_ui
  slider_set 0.34
  sleep 1; shot "$s-20e-settings-back-to-normal"

  echo "== log settings and the exclusion dialog"
  taptext "إعدادات السجل"
  sleep 1; shot "$s-21-log-settings"
  taptext "استثناء تطبيق"
  sleep 3; shot "$s-22-exclude-list"
  taptext "ابحث عن تطبيق"
  type_text "whats"
  sleep 1; shot "$s-23-exclude-search"
  tapdesc "استثناء WhatsApp"
  shot "$s-24-exclude-ticked"
  adb shell input keyevent 67 67 67 67 67
  sleep 1; shot "$s-25-exclude-full-list"
  taptext "تم"
  sleep 1; shot "$s-26-exclude-count"
  taptext "استثناء تطبيق"
  sleep 3; shot "$s-27-exclude-kept"
  tapdesc "استثناء WhatsApp"
  taptext "تم"
  sleep 1
  goback
  goback
  t 540 2280
}

echo "== TOUR LIGHT"
tour L

echo "== switch to DARK"
t 540 2280
t 157 211
taptext "داكن"
shot D-00-settings-dark
echo "== TOUR DARK"
tour D

echo "== back to light"
t 540 2280
t 157 211
taptext "فاتح"
shot L-00-settings-light
taptext "زي النظام"

echo "== first run: notification access"
adb shell cmd notification disallow_listener $PKG/$PKG.NotifListener
adb shell pm clear $PKG
adb shell cmd uimode night no
adb shell am start -n $PKG/.MainActivity
sleep 8
shot O-01-onboarding-access-card
adb shell input keyevent 3; sleep 1
adb shell cmd notification allow_listener $PKG/$PKG.NotifListener
adb shell am start -n $PKG/.MainActivity
sleep 4
shot O-02-onboarding-access-granted
adb shell input keyevent 3; sleep 1
adb shell cmd notification disallow_listener $PKG/$PKG.NotifListener
adb shell am start -n $PKG/.MainActivity
sleep 4
shot O-03-onboarding-access-back
t 540 2213
sleep 3; shot O-04-after-skip
echo "== empty tasks tab in Arabic: the one-line empty state"
adb shell am force-stop $PKG
adb root; adb wait-for-device; sleep 2
adb push /tmp/wnotes_prefs.xml /data/local/tmp/wnotes_prefs.xml >/dev/null
adb shell "mkdir -p /data/data/$PKG/shared_prefs"
adb shell "cp /data/local/tmp/wnotes_prefs.xml /data/data/$PKG/shared_prefs/wnotes.xml"
APPUID2=$(adb shell stat -c %u /data/data/$PKG | tr -d '\r')
adb shell "chown $APPUID2:$APPUID2 /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "chmod 660 /data/data/$PKG/shared_prefs/wnotes.xml"
adb shell "restorecon -R /data/data/$PKG/shared_prefs" 2>/dev/null
adb unroot; adb wait-for-device; sleep 3
adb shell am start -n $PKG/.MainActivity; sleep 6
t 890 2280; sleep 1; shot O-04b-tasks-empty-arabic
t 190 2280; sleep 1; shot O-05-empty-log-and-add-button
adb shell cmd notification allow_listener $PKG/$PKG.NotifListener
adb shell cmd uimode night yes
adb shell pm clear $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
shot O-06-onboarding-dark
adb shell cmd uimode night no

echo "== reboot check"
adb reboot
adb wait-for-device
sleep 45
adb shell dumpsys alarm 2>/dev/null | grep -i -e Wannoous -e wnnotes | head -6
adb shell am start -n $PKG/.MainActivity
sleep 6
shot R-01-after-reboot

adb logcat -d | grep -iE "FATAL|AndroidRuntime" | head -20
echo "== widget: add it and resize it three ways"
adb shell input keyevent 3; sleep 3
adb shell input motionevent DOWN 540 1150; sleep 1.2; adb shell input motionevent UP 540 1150
sleep 2; shot "$s-60-home-menu"
if taptext "Widgets"; then
  sleep 3; shot "$s-60b-widgets-list"
  found=0
  for i in 1 2 3 4 5 6 7 8; do
    if dump_ui && grep -q 'W Memo' /tmp/u.xml; then found=1; break; fi
    adb shell input swipe 540 1500 540 700 350; sleep 1
  done
  if [ "$found" = "1" ]; then
    taptext "W Memo"; sleep 3; shot "$s-60c-widget-preview"
    taptext "Add"; sleep 4; shot "$s-60d-widget-default"
    echo "-- tap the widget: it must open the app on the tasks tab"
    adb shell input tap 540 560; sleep 4
    shot "$s-60d2-widget-tap-opened"
    if dump_ui && grep -q 'المهام' /tmp/u.xml; then echo "ok: widget tap opened the tasks tab"; else echo "FAIL: widget tap did not open the app"; fi
    adb shell input keyevent 3; sleep 3
    echo "-- resize the widget: drag its corner in, then out"
    if dump_ui; then
      read WX WY WH < <(python3 - <<'PYEOF'
import re
s = open('/tmp/u.xml', encoding='utf-8', errors='ignore').read()
best = None
for m in re.finditer(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    x0, y0, x1, y1 = [int(v) for v in m.groups()]
    if (x1 - x0) > 500 and (y1 - y0) > 200 and y0 > 200 and y1 < 2000:
        if best is None or (x1 - x0) * (y1 - y0) > best[2]:
            best = (x1, y1, (x1 - x0) * (y1 - y0))
print(best[0] if best else 0, best[1] if best else 0, 1)
PYEOF
)
      echo "widget corner approx $WX $WY"
      if [ "$WX" != "0" ]; then
        adb shell input motionevent DOWN $WX $WY; sleep 0.4
        adb shell input swipe $WX $WY $((WX - 240)) $((WY - 130)) 600
        sleep 3; shot "$s-60e-widget-small"
        adb shell input motionevent DOWN $((WX - 240)) $((WY - 130)); sleep 0.4
        adb shell input swipe $((WX - 240)) $((WY - 130)) $((WX + 40)) $((WY + 260)) 600
        sleep 3; shot "$s-60f-widget-large"
      fi
    fi
  else
    echo "SKIP widget add (W Memo not in the picker list)"
    shot "$s-60c-widget-not-found"
  fi
else
  echo "SKIP widget add (no Widgets entry)"
fi
adb shell am start -n $PKG/.MainActivity; sleep 3

echo "== done"
