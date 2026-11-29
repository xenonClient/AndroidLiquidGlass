#!/bin/sh
# usage: run.sh <name> <wait-seconds> <am extras...>
# Screenshots go to ./out/<name>.png. Pin the device first: export ANDROID_SERIAL=<serial>
DIR="$(cd "$(dirname "$0")" && pwd)"
NAME="$1"; WAIT="$2"; shift 2
mkdir -p "$DIR/out"
adb shell am force-stop spike.glass
adb logcat -c
adb shell am start -W -n spike.glass/.MainActivity "$@" > /dev/null
sleep "$WAIT"
adb exec-out screencap -p > "$DIR/out/$NAME.png"
adb logcat -d -s SPIKE:V AndroidRuntime:E libc:F DEBUG:F | grep -v -e '^-----' | sed "s/^[0-9-]* [0-9:.]* *[0-9]* *[0-9]* //" | tail -${TAILN:-6}
