#!/usr/bin/env bash
set -euo pipefail
adb shell getprop ro.build.version.release
test "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 37
apk=$(find migration/launcher3/build/outputs/apk/debug -name '*.apk' -print -quit)
test -n "$apk"
adb install "$apk"
adb shell pm path app.fluentlauncher.migration | grep -F 'package:'
adb logcat -c
adb shell am start -W -n app.fluentlauncher.migration/com.jasonkung.launcher3.Launcher
sleep 5
adb logcat -d -b crash > "$RUNNER_TEMP/fluent-crash.txt"
cat "$RUNNER_TEMP/fluent-crash.txt"
if grep -Fq 'Process: app.fluentlauncher.migration' "$RUNNER_TEMP/fluent-crash.txt"; then exit 1; fi
adb shell pidof app.fluentlauncher.migration

# Exercise the bottom-to-top drawer gesture on the actual Android 17 emulator.
size=$(adb shell wm size | tail -n 1 | tr -d '\r' | awk '{print $NF}')
width=${size%x*}
height=${size#*x}
adb shell input swipe "$((width / 2))" "$((height * 85 / 100))" "$((width / 2))" "$((height * 25 / 100))" 500
sleep 3
adb logcat -d -b crash > "$RUNNER_TEMP/fluent-drawer-crash.txt"
cat "$RUNNER_TEMP/fluent-drawer-crash.txt"
if grep -Fq 'Process: app.fluentlauncher.migration' "$RUNNER_TEMP/fluent-drawer-crash.txt"; then exit 1; fi
adb shell pidof app.fluentlauncher.migration
if adb shell uiautomator dump /sdcard/fluent-drawer.xml; then
    adb shell cat /sdcard/fluent-drawer.xml > "$RUNNER_TEMP/fluent-drawer.xml"
    grep -Fq 'app.fluentlauncher.migration:id/search_box_input' "$RUNNER_TEMP/fluent-drawer.xml"
fi
