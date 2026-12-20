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
