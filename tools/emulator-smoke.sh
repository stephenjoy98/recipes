#!/usr/bin/env bash
# Emulator smoke test, run by CI on a booted emulator: installs the debug APK, shares a recipe to it as text,
# saves it from the review screen, opens it (Ingredients, servings, Steps, Original), types one in, then taps
# through the Add sheet, Settings (light theme), Backup, Updates, About and Changelog, and saves a screenshot of
# each, a screen recording, the UI tree where a tap missed, and the logs. Exits non-zero only if the app crashed.
#
#   tools/emulator-smoke.sh <debug.apk> <version> [output dir] [suite]
#
# suite = recipe, app or all (default). CI runs the suites at the same time, each on its own
# emulator (app-common docs/CI.md); screenshot names don't overlap, so they can share one folder.
set -uo pipefail

APK=$1
VERSION=$2
OUT=${3:-emulator-output}
SUITE=${4:-all}
PKG=io.github.stephenjoy98.recipes
mkdir -p "$OUT"
NOTES="$OUT/steps.txt"
: > "$NOTES"

note() { echo "$*" | tee -a "$NOTES"; }

# Waits (default 2 s, or $2) for the screen to settle, then saves a screenshot. Taps already wait for what
# they tap, so this pause only covers the animation into the new screen.
shot() {
    sleep "${2:-2}"
    adb exec-out screencap -p > "$OUT/$1.png" && note "screenshot $1"
}

# The emulator itself sometimes shows "… isn't responding" (often the launcher); tap Wait so it doesn't block.
dismiss_system_dialogs() {
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    if adb shell cat /sdcard/ui.xml | grep -q "isn't responding\|keeps stopping"; then
        local xy
        xy=$(adb shell cat /sdcard/ui.xml | python3 -I -c "
import re, sys
for m in re.finditer(r'text=\"(Wait|Close app|OK)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]', sys.stdin.read()):
    x1, y1, x2, y2 = map(int, m.groups()[1:])
    print((x1 + x2) // 2, (y1 + y2) // 2)
    break
")
        if [ -n "$xy" ]; then
            # shellcheck disable=SC2086
            adb shell input tap $xy
            note "dismissed a system 'not responding' dialog"
            sleep 2
        fi
    fi
}

# Taps the centre of the first on-screen element whose text (mode text) or content description (mode desc)
# is exactly $2. Saves the UI tree and notes it if there's no such element.
# A slow emulator can still be drawing (or showing the launcher) at the first look, so it looks again for ~15 s.
tap() {
    local mode=$1 label=$2 xy="" try
    # One UI dump per look (each takes about a second): the same tree is checked for a "not responding" dialog.
    for try in 1 2 3 4 5 6 7 8 9 10; do
    # A failed dump would leave the previous tree behind; start from none.
    adb shell rm -f /sdcard/ui.xml
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    if grep -q "isn't responding\\|keeps stopping" "$OUT/.ui.xml" 2> /dev/null; then
        dismiss_system_dialogs
        continue
    fi
    xy=$(python3 -I - "$OUT/.ui.xml" "$mode" "$label" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path, mode, label = sys.argv[1:4]
attr = "text" if mode == "text" else "content-desc"
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    if node.get(attr) == label:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
    [ -n "$xy" ] && break
    sleep 1
    done
    if [ -n "$xy" ]; then
        # shellcheck disable=SC2086
        adb shell input tap $xy
        note "tapped $mode \"$label\" at $xy"
    else
        local name
        name="missing-$(echo "$label" | tr -c 'A-Za-z0-9' '-')"
        cp "$OUT/.ui.xml" "$OUT/$name.xml" 2>/dev/null
        note "MISSING $mode \"$label\" (UI tree saved as $name.xml)"
    fi
}

back() { adb shell input keyevent KEYCODE_BACK; sleep "${1:-1}"; }

# Prints "x y" for the centre of the first element whose text is exactly $1 (nothing if there's none).
centre_of() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    if node.get("text") == sys.argv[2]:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

# Centre of the first element whose text starts with $1 (mode "prefix") or whose content-desc is $1 (mode "desc").
centre_match() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" "$2" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
mode, want = sys.argv[2], sys.argv[3]
for node in root.iter("node"):
    ok = (node.get("text") or "").startswith(want) if mode == "prefix" else node.get("content-desc") == want
    if ok:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds", "")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

# Like tap, but scrolls down (up to 5 times) until the element is on screen.
tap_scrolling() {
    local mode=$1 label=$2 attr
    [ "$mode" = text ] && attr=text || attr=content-desc
    for _ in 1 2 3 4 5; do
        adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
        if adb shell cat /sdcard/ui.xml | grep -q "$attr=\"$label\""; then
            tap "$mode" "$label"
            return
        fi
        adb shell input swipe 540 1700 540 700 300
        sleep 1
    done
    tap "$mode" "$label"
}

# The "Add recipe" button sometimes isn't in the UI tree: fall back to its place at the bottom right.
tap_fab() {
    local fx fy sw sh
    read -r fx fy <<< "$(centre_of "Add recipe")"
    if [ -z "${fx:-}" ]; then
        read -r sw sh <<< "$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -n1 | tr x ' ')"
        fx=$((sw * 3 / 4)); fy=$((sh * 842 / 1000))  # above the dock (1.4.0)
        note "Add recipe button not in the UI tree; tapping its usual place"
    fi
    adb shell input tap "$fx" "$fy"
    note "tapped Add recipe at $fx $fy"
}

# Prints true/false: the checked state of the switch on the same row as the text $1 (nothing if there's none).
checked_near() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
try:
    nodes = list(ET.parse(sys.argv[1]).getroot().iter("node"))
except Exception:
    sys.exit(0)
box = lambda n: list(map(int, re.findall(r"\d+", n.get("bounds", "0 0 0 0"))))
label = next((n for n in nodes if n.get("text") == sys.argv[2]), None)
if label is not None:
    y = (box(label)[1] + box(label)[3]) // 2
    for n in nodes:
        b = box(n)
        if n.get("checkable") == "true" and b[1] <= y <= b[3]:
            print(n.get("checked"))
            break
PY
}

# Prints the text of the first element whose text starts with $1 (nothing if there's none).
text_starting() {
    adb shell rm -f /sdcard/ui.xml; rm -f "$OUT/.ui.xml"
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/.ui.xml" > /dev/null 2>&1
    python3 -I - "$OUT/.ui.xml" "$1" <<'PY'
import sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    if (node.get("text") or "").startswith(sys.argv[2]):
        print(node.get("text"))
        break
PY
}

# Brings the app back to the front (on the library if it was closed), so one missed tap can't end the run.
front() {
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    sleep 2
}

adb wait-for-device
note "Cookbook Recipes $VERSION on $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"

# -g grants the runtime permissions it asks for (notifications).
adb install -r -g "$APK" | tee -a "$NOTES"

# Every haptic played goes to the log (app-common's docs/HAPTICS.md); steps.txt lists them at the end.
adb shell setprop log.tag.Haptics VERBOSE
# The emulator's log is small and drops its oldest lines (app-common docs/CI.md, trap 8): make it larger first.
adb logcat -G 16M
adb logcat -c
adb shell screenrecord --time-limit 170 --bit-rate 3000000 /sdcard/run.mp4 &
REC=$!

adb shell am start -W -n "$PKG/.ui.MainActivity" | tee -a "$NOTES"
for _ in $(seq 1 20); do
    dismiss_system_dialogs
    adb shell cat /sdcard/ui.xml | grep -q 'text="Recipes"' && break
    sleep 3
done

# Suite recipe: share a recipe as text, review, save, the recipe page, the Add sheet, a typed recipe, search.
suite_recipe() {
    shot 01-library-empty 4

    # Share a recipe as text, the way another app would.
    RECIPE="Lemon garlic pasta
    Serves 2

    Ingredients
    200 g spaghetti
    2 cloves garlic, sliced
    3 tbsp olive oil
    1 lemon, zest and juice
    1/2 cup grated parmesan

    Method
    1. Cook the spaghetti in salted water until al dente.
    2. Warm the oil and garlic gently until fragrant.
    3. Toss the pasta with the garlic oil, lemon and parmesan. Serve."
    printf '%s' "$RECIPE" > "$OUT/.recipe.txt"
    adb push "$OUT/.recipe.txt" /data/local/tmp/recipe.txt > /dev/null
    adb shell "am start -W -a android.intent.action.SEND -t text/plain -n $PKG/.ui.MainActivity --es android.intent.extra.TEXT \"\$(cat /data/local/tmp/recipe.txt)\"" | tee -a "$NOTES"
    shot 02-review-shared-text 5
    adb shell input swipe 540 1700 540 700 300
    shot 03-review-lists 2
    tap text "Save"
    shot 04-recipe-page 4
    tap desc "More servings"
    tap desc "More servings"
    shot 05-recipe-more-servings 2
    tap text "400 g spaghetti"
    shot 06-ingredient-ticked 1
    tap text "Steps · 3"
    shot 07-steps 2
    # Shared text keeps no original, so there is no Original card to open here.
    tap desc "More"
    shot 09-recipe-menu 2
    back 1
    back
    shot 10-library-one 3

    # The Add sheet, then a typed recipe.
    front
    tap_fab
    shot 11-add-sheet 2
    tap text "Paste a link"
    shot 12-paste-link 2
    back
    front
    # Back closes the Paste a link dialog; the Add sheet may still be open under it.
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb shell cat /sdcard/ui.xml | grep -q 'text="Type it in"' || tap_fab
    tap text "Type it in"
    shot 13-blank-recipe 3
    back
    tap text "Discard"
    shot 14-library-after-discard 2

    # Search.
    front
    tap text "Search recipes, ingredients, authors"
    adb shell input text "garlic"
    shot 15-search 2
    back 1
    back 1
}

# Suite app: Backup, Settings, light and dark, a recipe in light, Updates, About, Changelog, winter, What's new.
suite_app() {
    # Share a recipe as text, the way another app would.
    RECIPE="Lemon garlic pasta
    Serves 2

    Ingredients
    200 g spaghetti
    2 cloves garlic, sliced
    3 tbsp olive oil
    1 lemon, zest and juice
    1/2 cup grated parmesan

    Method
    1. Cook the spaghetti in salted water until al dente.
    2. Warm the oil and garlic gently until fragrant.
    3. Toss the pasta with the garlic oil, lemon and parmesan. Serve."
    printf '%s' "$RECIPE" > "$OUT/.recipe.txt"
    adb push "$OUT/.recipe.txt" /data/local/tmp/recipe.txt > /dev/null
    adb shell "am start -W -a android.intent.action.SEND -t text/plain -n $PKG/.ui.MainActivity --es android.intent.extra.TEXT \"\$(cat /data/local/tmp/recipe.txt)\"" | tee -a "$NOTES"

    # This suite saves the same shared recipe first, without its screenshots, so the light theme has a recipe to show.
    sleep 5
    tap text "Save"

    back
    sleep 1
    # Menu: Settings (light theme), Backup, About.
    front
    # In 1.7.1 this back once didn't leave the recipe page (Menu and Backup went missing): go back again if so.
    if [ -z "$(centre_match desc "Menu")" ]; then note "still on the recipe page after Back; going back again"; back 2; fi
    tap desc "Menu"
    shot 16-menu 1
    tap text "Backup"
    shot 21-backup 3
    back
    # Settings is in the dock (1.4.0), on the right.
    tap desc "Settings"
    shot 17-settings 2
    tap text "Look and feel"
    shot 17b-look 2
    tap text "Light"
    shot 18-look-light 2
    back
    shot 18b-settings-light 2
    back
    shot 19-library-light 3
    tap text "Lemon garlic pasta"
    shot 20-recipe-light 3
    back
    tap desc "Settings"
    tap text "Look and feel"
    tap text "Dark"
    back
    tap_scrolling text "Updates"
    shot 22-updates 4
    back
    tap_scrolling text "About Cookbook Recipes"
    shot 23-about 3
    xy=$(centre_match prefix "See all")
    if [ -n "$xy" ]; then adb shell input tap $xy; note "tapped See all at $xy"; else note "MISSING \"See all\" features row"; fi
    shot 24-about-features 2
    back
    tap_scrolling text "Changelog"
    shot 25-changelog 3
    back
    for i in 1 2 3 4 5; do adb shell input swipe 540 1800 540 400 300; done
    shot 26-about-bottom 2
    back
    back
    shot 27-home-again 3

    # 1.8.0: Settings › Localization. Change the date format and check the recipe's "Saved" date follows.
    tap text "Lemon garlic pasta"
    sleep 2
    saved_before=$(text_starting "Saved ")
    back
    tap desc "Settings"
    tap_scrolling text "Localization"
    shot 28-localization 2
    tap text "Date format"
    shot 28b-date-formats 2
    tap text "31 Jan, 2028"
    shot 28c-localization-changed 2
    back
    back
    front
    tap text "Lemon garlic pasta"
    sleep 2
    saved_after=$(text_starting "Saved ")
    shot 28d-recipe-new-date 1
    if [ -n "$saved_before" ] && [ -n "$saved_after" ] && [ "$saved_before" != "$saved_after" ]; then
        note "date format: \"$saved_before\" became \"$saved_after\" (passed)"
    else
        note "DATE FORMAT FAILED: \"$saved_before\" then \"$saved_after\""
    fi
    back

    # 1.x (2026-12-22): the winter switch, then What's new after an update (short, then all the notes). Pretends the
    # last version seen was 1.0.0 and opens the app again.
    adb shell am force-stop "$PKG"; sleep 1
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    sleep 3
    shot 90-home-dock 2
    tap desc "Settings"
    tap text "Look and feel"
    tap_scrolling text "Winter"
    shot 91-winter-switched 2

    # A tap right after Back must not reach the page that's leaving (app-common eb9a4e0). Snow is off now, so the tree
    # can be read. Animations 5x slower, then Back and a tap on the Winter switch 0.3 s later, in one adb call.
    before=$(checked_near "Winter")
    read -r wx wy <<< "$(centre_of "Winter")"
    if [ -n "$before" ] && [ -n "${wx:-}" ]; then
        adb shell settings put global animator_duration_scale 5
        adb shell "input keyevent KEYCODE_BACK; sleep 0.3; input tap $wx $wy"
        sleep 5
        adb shell settings put global animator_duration_scale 1
        adb shell am force-stop "$PKG"; sleep 1
        front
        tap desc "Settings"
        tap text "Look and feel"
        sleep 2
        after=$(checked_near "Winter")
        if [ "$after" = "$before" ]; then note "tap after Back: Winter stayed $before (passed)"
        else note "TAP AFTER BACK FAILED: Winter went from $before to $after"; fi
        shot 91b-tap-after-back 1
    else
        note "MISSING Winter switch for the tap-after-Back check"
    fi

    tap_scrolling text "Winter"
    shot 92-winter-back 2
    adb shell am force-stop "$PKG"; sleep 1
    adb shell "run-as $PKG sed -i 's|name=\"last_seen_version\">[^<]*<|name=\"last_seen_version\">1.0.0<|' shared_prefs/recipes.xml"
    adb shell am start -W -n "$PKG/.ui.MainActivity" > /dev/null
    shot 93-whats-new-short 6
    tap text "All the notes"
    shot 94-whats-new-all 3
    tap text "Got it"
    shot 95-after-whats-new 2
}

case "$SUITE" in
    recipe) suite_recipe ;;
    app) suite_app ;;
    all) suite_recipe; suite_app ;;
    *) note "Unknown suite: $SUITE"; exit 2 ;;
esac

kill "$REC" 2> /dev/null
sleep 3
adb pull /sdcard/run.mp4 "$OUT/run.mp4" > /dev/null 2>&1 || note "no screen recording"

adb logcat -d > "$OUT/logcat.txt"
note "haptics played: $(grep -o 'Haptics *: .*' "$OUT/logcat.txt" | sed 's/.*: //' | tr -d '\r' | sort | uniq -c | awk '{printf "%s x%s, ", $2, $1}')"
adb logcat -d -b crash > "$OUT/crash.txt"
rm -f "$OUT/.ui.xml" "$OUT/.recipe.txt"

if grep -q "Process: $PKG" "$OUT/crash.txt"; then
    note "CRASH: see crash.txt"
    exit 1
fi
if ! adb shell pidof "$PKG" > /dev/null; then
    note "The app isn't running at the end of the test"
    exit 1
fi
note "No crashes"
