#!/bin/sh
# Side-by-side screenshots of the original Compose catalog (left) and the View catalog (right).
#
#   scripts/catalog-compare.sh [--view-only] [state ...]
#
# Without arguments every state below is captured. Output: build/reports/catalog/<state>.png
# (left: com.kyant.backdrop.catalog, right: io.github.xenonclient.liquidglass.catalog) and one
# "mean(d)" line per state, computed by ImageMagick over the whole screen. There is no pass
# threshold: text rendering differs between BasicText and TextView. Look at the images.
#
# With --view-only, only the View catalog is captured (build/reports/catalog/view/<state>.png),
# e.g. for README screenshots after the original catalog is gone.
#
# Requirements: both apps installed, one device pinned with ANDROID_SERIAL, `magick` on PATH.
# The original catalog has no direct entry point, so it is driven by tapping its home list. The
# coordinates below were read from its home screen on a 1080 x 2400 device (2201116SG).

set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/build/reports/catalog"
ORIGINAL=com.kyant.backdrop.catalog
VIEW=io.github.xenonclient.liquidglass.catalog
VIEW_ONLY=0
if [ "$1" = "--view-only" ]; then VIEW_ONLY=1; shift; fi
mkdir -p "$OUT/raw" "$OUT/view"

# state | destination | home tap y (original) | home scroll before tapping (0/1) | action after opening
STATES="
Home|Home|0|0|none
Buttons|Buttons|600|0|none
ButtonsPressed|Buttons|600|0|press:540:BUTTON_Y
Toggle|Toggle|746|0|none
TogglePressed|Toggle|746|0|press:510:1000
Slider|Slider|892|0|none
SliderPressed|Slider|892|0|press:533:1010
BottomTabs|BottomTabs|1038|0|none
BottomTabsPressed|BottomTabs|1038|0|press:250:1040
"

settle() { sleep "${1:-2}"; }

# adb reads stdin, which would swallow the rest of the state list.
adb() { command adb "$@" < /dev/null; }

open_original() {
    adb shell am start -W -S -n "$ORIGINAL/.MainActivity" > /dev/null
    settle 2
    if [ "$2" = "1" ]; then
        adb shell input swipe 540 2000 540 600 300
        settle 1
    fi
    if [ "$1" != "0" ]; then
        adb shell input tap 200 "$1"
        settle 3
    fi
}

open_view() {
    adb shell am start -W -S -n "$VIEW/.MainActivity" --es destination "$1" > /dev/null
    settle 3
}

# Runs the action after opening, then captures to $1.
act_and_capture() {
    file="$1"; action="$2"
    case "$action" in
        none)
            adb exec-out screencap -p > "$file"
            ;;
        press:*)
            x=$(echo "$action" | cut -d: -f2); y=$(echo "$action" | cut -d: -f3)
            [ "$y" = "BUTTON_Y" ] && y=$BUTTON_Y
            adb shell input swipe "$x" "$y" "$x" "$y" 2000 &
            sleep 1
            adb exec-out screencap -p > "$file"
            wait
            ;;
        swipe:*)
            args=$(echo "$action" | cut -d: -f2- | tr ':' ' ')
            adb shell input swipe $args
            settle 2
            adb exec-out screencap -p > "$file"
            ;;
    esac
}

# The first button of the Buttons screen (vertical center), found on the View catalog.
BUTTON_Y=935

echo "$STATES" | while IFS='|' read -r state destination tap scroll action; do
    [ -z "$state" ] && continue
    if [ $# -gt 0 ]; then
        case " $* " in *" $state "*) ;; *) continue ;; esac
    fi
    if [ "$VIEW_ONLY" = "1" ]; then
        open_view "$destination"
        act_and_capture "$OUT/view/$state.png" "$action"
        echo "$state: view captured"
        continue
    fi
    open_original "$tap" "$scroll"
    act_and_capture "$OUT/raw/$state-original.png" "$action"
    open_view "$destination"
    act_and_capture "$OUT/raw/$state-view.png" "$action"
    magick "$OUT/raw/$state-original.png" "$OUT/raw/$state-view.png" +append "$OUT/$state.png"
    mean=$(magick compare -metric MAE "$OUT/raw/$state-original.png" "$OUT/raw/$state-view.png" null: 2>&1 | sed 's/.*(\(.*\))/\1/' || true)
    echo "$state: mean(d) = $(awk -v m="$mean" 'BEGIN { printf "%.2f", m * 255 }') (0..255, all channels)"
done

if [ "$VIEW_ONLY" = "0" ]; then
    for package in "$VIEW"; do
        adb logcat -d | grep -E 'FATAL EXCEPTION|Fatal signal' && echo "crash found in logcat" || true
    done
fi
