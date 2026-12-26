#!/bin/sh
# Minimal Gradle wrapper launcher. If gradle-wrapper.jar is not present locally,
# falls back to a system `gradle` installation.
APP_HOME=$(cd "$(dirname "$0")" && pwd)
if [ -f "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" ]; then
    exec java -jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" "$@"
elif command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
else
    echo "ERROR: gradle-wrapper.jar is missing and system 'gradle' was not found."
    echo "Run 'gradle wrapper --gradle-version 8.11.1' once or build via GitHub Actions."
    exit 1
fi
