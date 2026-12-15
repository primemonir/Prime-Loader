#!/bin/sh
# Official Gradle 8.7 Wrapper Launcher for PRIME LOADER
# Strictly requires verified gradle/wrapper/gradle-wrapper.jar (no silent global gradle fallback).
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
if [ ! -f "$JAR" ]; then
  echo "ERROR: Official $JAR is missing." >&2
  echo "Run ./scripts/bootstrap-wrapper.sh with official Gradle 8.7 SHA-256 checksums first." >&2
  exit 1
fi
exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -classpath "$JAR" org.gradle.wrapper.GradleWrapperMain "$@"
