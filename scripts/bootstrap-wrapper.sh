#!/bin/sh
# Official Gradle 8.7 Wrapper Bootstrap & Mandatory Integrity Verification Script
#
# Enforces TWO distinct official checksums (source: https://gradle.org/release-checksums/):
#   1. Official Gradle 8.7 binary distribution ZIP (gradle-8.7-bin.zip):
#      544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d
#   2. Official Gradle 8.7 wrapper JAR (gradle-8.7-wrapper.jar):
#      cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8
#
# Both checks are mandatory and fail-closed. Any mismatch removes generated artifacts and rolls back.
set -eu

OFFICIAL_DIST_SHA256="544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d"
OFFICIAL_JAR_SHA256="cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8"

EXPECTED_GRADLE_DIST_SHA256="${EXPECTED_GRADLE_DIST_SHA256:-$OFFICIAL_DIST_SHA256}"
EXPECTED_WRAPPER_JAR_SHA256="${EXPECTED_WRAPPER_JAR_SHA256:-$OFFICIAL_JAR_SHA256}"

is_sha256() {
  printf '%s' "$1" | grep -qE '^[0-9a-fA-F]{64}$'
}

if ! is_sha256 "$EXPECTED_GRADLE_DIST_SHA256"; then
  echo "ERROR: Invalid EXPECTED_GRADLE_DIST_SHA256 (must be 64 hex chars)." >&2
  exit 1
fi

if ! is_sha256 "$EXPECTED_WRAPPER_JAR_SHA256"; then
  echo "ERROR: Invalid EXPECTED_WRAPPER_JAR_SHA256 (must be 64 hex chars)." >&2
  exit 1
fi

if ! command -v gradle >/dev/null 2>&1; then
  echo "ERROR: 'gradle' (8.7) is not installed on PATH. Install official Gradle 8.7 first." >&2
  exit 1
fi

GRADLE_VER_OUT=$(gradle --version 2>&1 || true)
if ! printf '%s\n' "$GRADLE_VER_OUT" | grep -Eq 'Gradle 8\.7([^0-9.]|$)'; then
  echo "ERROR: Installed gradle binary is not Gradle 8.7:" >&2
  printf '%s\n' "$GRADLE_VER_OUT" | head -n 5 >&2
  exit 1
fi

DIST_SHA=$(printf '%s' "$EXPECTED_GRADLE_DIST_SHA256" | tr '[:upper:]' '[:lower:]')
JAR_SHA=$(printf '%s' "$EXPECTED_WRAPPER_JAR_SHA256" | tr '[:upper:]' '[:lower:]')

PROPS="gradle/wrapper/gradle-wrapper.properties"
PROPS_BAK=""
if [ -f "$PROPS" ]; then
  PROPS_BAK=$(mktemp)
  cp "$PROPS" "$PROPS_BAK"
fi

cleanup_on_fail() {
  rm -f gradle/wrapper/gradle-wrapper.jar
  if [ -n "$PROPS_BAK" ] && [ -f "$PROPS_BAK" ]; then
    mv "$PROPS_BAK" "$PROPS"
  fi
}

echo "[1/4] Generating official Gradle 8.7 wrapper with distributionSha256Sum..."
if ! gradle wrapper \
  --gradle-version 8.7 \
  --distribution-type bin \
  --gradle-distribution-sha256-sum "$DIST_SHA"; then
  echo "ERROR: gradle wrapper generation failed." >&2
  cleanup_on_fail
  exit 1
fi

echo "[2/4] Verifying gradle-wrapper.properties official URL & distributionSha256Sum..."
if ! grep -Eq '^distributionUrl=https\\://services\.gradle\.org/distributions/gradle-8\.7-bin\.zip$' "$PROPS" || \
   ! grep -Eq "^distributionSha256Sum=${DIST_SHA}$" "$PROPS"; then
  echo "ERROR: gradle-wrapper.properties failed official URL or distributionSha256Sum verification." >&2
  cleanup_on_fail
  exit 1
fi

echo "[3/4] Verifying gradle/wrapper/gradle-wrapper.jar mandatory SHA-256..."
if [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then
  echo "ERROR: gradle/wrapper/gradle-wrapper.jar was not generated." >&2
  cleanup_on_fail
  exit 1
fi
ACTUAL_JAR_SHA=$(sha256sum gradle/wrapper/gradle-wrapper.jar | awk '{print $1}' | tr '[:upper:]' '[:lower:]')
if [ "$ACTUAL_JAR_SHA" != "$JAR_SHA" ]; then
  echo "ERROR: Wrapper JAR SHA-256 mismatch! Expected $JAR_SHA, got $ACTUAL_JAR_SHA" >&2
  cleanup_on_fail
  exit 1
fi

chmod 755 gradlew
[ -n "$PROPS_BAK" ] && rm -f "$PROPS_BAK"

echo "[4/4] Testing clean wrapper execution (./gradlew --version)..."
./gradlew --version --no-daemon
echo "SUCCESS: Gradle 8.7 wrapper JAR ($ACTUAL_JAR_SHA) and distribution checksum verified."
