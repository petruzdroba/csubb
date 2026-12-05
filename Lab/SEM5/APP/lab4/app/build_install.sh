#!/bin/bash
set -e

./gradlew assembleOriginalDebug assembleSecondDebug

adb install -r app/build/outputs/apk/original/debug/app-original-debug.apk
adb install -r app/build/outputs/apk/second/debug/app-second-debug.apk