#!/usr/bin/env bash
# Mac/Linux: cần JDK 21 và ANDROID_HOME (Android SDK platform 36) đã cài.
set -e
cd "$(dirname "$0")"
chmod +x gradlew
./gradlew assembleDebug
cp app/build/outputs/apk/debug/*.apk HachihiRemote.apk
echo "XONG: $(pwd)/HachihiRemote.apk"
