#!/bin/bash
# Run after assembling the Android project with Gradle, using its cached Firebase API jar.
set -eu
cd "$(dirname "$0")/.."
studio="${STUDIO_CONTENTS:-/Applications/Android Studio.app/Contents}"
export JAVA_HOME="${JAVA_HOME:-$studio/jbr/Contents/Home}"
compiler="${KOTLINC:-$studio/plugins/Kotlin/kotlinc/bin/kotlinc}"
firestore=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches" -name 'firebase-firestore-*-api.jar' -print -quit)
classes=app/build/tmp/kotlin-classes/debug
classpath="$classes:${ANDROID_HOME:-$HOME/Library/Android/sdk}/platforms/android-35/android.jar:$firestore"
out=$(mktemp -d)
trap 'rm -f "$out/checks.jar"; rmdir "$out"' EXIT
"$compiler" -classpath "$classpath" -Xfriend-paths="$PWD/$classes" -include-runtime -d "$out/checks.jar" \
    checks/HistoryCheck.kt checks/ScheduleCheck.kt
"$JAVA_HOME/bin/java" -cp "$out/checks.jar:$classpath" com.carelink.app.data.HistoryCheckKt
"$JAVA_HOME/bin/java" -cp "$out/checks.jar:$classpath" com.carelink.app.reminder.ScheduleCheckKt
