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
# With --perf <state>, the state is opened in both apps and the same swipes are repeated for 5 s;
# `dumpsys gfxinfo` (reset first) gives the janky frame ratio and the p50/p90/p99 frame times.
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
PERF=0
if [ "$1" = "--view-only" ]; then VIEW_ONLY=1; shift; fi
if [ "$1" = "--perf" ]; then PERF=1; shift; fi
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
Dialog|Dialog|1184|0|none
LockScreen|LockScreen|1470|0|none
ControlCenter|ControlCenter|1616|0|none
Magnifier|Magnifier|1762|0|none
MagnifierDragged|Magnifier|1762|0|swipe:540:1200:700:1000:800
GlassPlayground|GlassPlayground|1676|1|none
GlassPlaygroundSlider|GlassPlayground|1676|1|swipe:533:1267:1040:1267:800
AdaptiveLuminanceGlass|AdaptiveLuminanceGlass|1822|1|none
ProgressiveBlur|ProgressiveBlur|1968|1|none
ScrollContainer|ScrollContainer|2114|1|none
ScrollContainerHalf|ScrollContainer|2114|1|swipe:540:1800:540:900:3000
LazyScrollContainer|LazyScrollContainer|2260|1|none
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

# Repeats a swipe pattern for 5 seconds. ControlCenter drags the background up and down; the
# scroll containers scroll up and down.
swipe_for_5s() {
    end=$(( $(date +%s) + 5 ))
    while [ "$(date +%s)" -lt "$end" ]; do
        if [ "$1" = "ControlCenter" ]; then
            adb shell input swipe 540 1900 540 1300 250
            adb shell input swipe 540 1300 540 1900 250
        else
            adb shell input swipe 540 1900 540 700 200
            adb shell input swipe 540 700 540 1900 200
        fi
    done
}

gfx() {
    adb shell dumpsys gfxinfo "$1" | awk '
        /Total frames rendered/ { total = $4 }
        /Janky frames:/ { janky = $3 " " $4 }
        /^50th percentile/ { p50 = $3 }
        /^90th percentile/ { p90 = $3 }
        /^99th percentile/ { p99 = $3 }
        /^50th gpu percentile/ { g50 = $4 }
        /^90th gpu percentile/ { g90 = $4 }
        END { print "frames=" total " janky=" janky " p50=" p50 " p90=" p90 " p99=" p99 " gpu50=" g50 " gpu90=" g90 }'
}

echo "$STATES" | while IFS='|' read -r state destination tap scroll action; do
    [ -z "$state" ] && continue
    if [ $# -gt 0 ]; then
        case " $* " in *" $state "*) ;; *) continue ;; esac
    fi
    if [ "$PERF" = "1" ]; then
        open_original "$tap" "$scroll"
        adb shell dumpsys gfxinfo "$ORIGINAL" reset > /dev/null
        swipe_for_5s "$destination"
        echo "$state original: $(gfx "$ORIGINAL")"
        open_view "$destination"
        adb shell dumpsys gfxinfo "$VIEW" reset > /dev/null
        swipe_for_5s "$destination"
        echo "$state view: $(gfx "$VIEW")"
        continue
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
