#!/bin/sh
# End-to-End Release Candidate Gate Verification Script for PRIME LOADER v1.0.2
# Fails closed on ANY missing/mismatched wrapper checksum, unpinned action, failing test,
# missing R8 mapping, debuggable APK, wrong package/version, or signing certificate mismatch.
set -eu

EXPECTED_CERT_SHA="38F63974FD13DA21F371EF32E38B3A20C10F822B13235F1E729AE57C20B6BFC3"

EXPECTED_DIST_SHA="544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d"
EXPECTED_WRAPPER_SHA="${EXPECTED_WRAPPER_JAR_SHA256:-cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8}"

echo "[1/8] Verifying Official Gradle 8.7 Wrapper & Distribution Integrity (Gate G3)..."
test -x ./gradlew
test -f ./gradlew.bat
test -f gradle/wrapper/gradle-wrapper.properties
test -f gradle/wrapper/gradle-wrapper.jar
grep -Eq '^distributionUrl=https\\://services\.gradle\.org/distributions/gradle-8\.7-bin\.zip$' gradle/wrapper/gradle-wrapper.properties
grep -Eq "^distributionSha256Sum=${EXPECTED_DIST_SHA}$" gradle/wrapper/gradle-wrapper.properties

ACTUAL_WRAPPER_SHA=$(sha256sum gradle/wrapper/gradle-wrapper.jar | awk '{print $1}' | tr '[:upper:]' '[:lower:]')
EXP_WRAPPER_SHA=$(printf '%s' "$EXPECTED_WRAPPER_SHA" | tr '[:upper:]' '[:lower:]')
if [ "$ACTUAL_WRAPPER_SHA" != "$EXP_WRAPPER_SHA" ]; then
  echo "ERROR: Wrapper JAR SHA-256 mismatch! Expected $EXP_WRAPPER_SHA, got $ACTUAL_WRAPPER_SHA" >&2
  exit 1
fi
./gradlew --version --no-daemon

echo "[2/8] Checking GitHub Actions Commit-SHA Pinning (Gate G4)..."
UNPINNED=$(grep -nE '^\s*(-\s*)?uses:\s*[^#]+' .github/workflows/build-apk.yml | grep -vE 'uses:\s*\./' | grep -vE '@[0-9a-f]{40}(\s|#|$)' || true)
if [ -n "$UNPINNED" ]; then
  echo "ERROR: Unpinned third-party GitHub Actions found in .github/workflows/build-apk.yml:" >&2
  echo "$UNPINNED" >&2
  exit 1
fi

echo "[3/8] Compiling Debug/Release Kotlin, Running Unit Tests & Android Lint (Gates G5-G7)..."
./gradlew clean compileDebugKotlin compileReleaseKotlin testDebugUnitTest lintDebug --no-daemon --stacktrace

echo "[4/8] Validating Machine-Readable JUnit XML Reports (tests >= 45, failures == 0, errors == 0)..."
python3 - <<'PY'
import glob, sys, xml.etree.ElementTree as ET
files = sorted(glob.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml"))
if not files:
    sys.exit("ERROR: No JUnit XML test reports found!")
total = failures = errors = skipped = 0
for f in files:
    root = ET.parse(f).getroot()
    total += int(root.attrib.get("tests", 0))
    failures += int(root.attrib.get("failures", 0))
    errors += int(root.attrib.get("errors", 0))
    skipped += int(root.attrib.get("skipped", 0))
print(f"JUnit Summary: files={len(files)}, tests={total}, failures={failures}, errors={errors}, skipped={skipped}")
if total < 45 or failures > 0 or errors > 0:
    sys.exit("ERROR: JUnit test gate FAILED (require tests >= 45, failures == 0, errors == 0)!")
PY

echo "[5/8] Verifying Mandatory Permanent Signing Environment..."
test -n "${PRIME_KEYSTORE_PATH:-}" && test -f "${PRIME_KEYSTORE_PATH}"
test -n "${KEYSTORE_PASSWORD:-}"
test -n "${KEY_ALIAS:-}"
test -n "${KEY_PASSWORD:-}"

echo "[6/8] Building R8 Release APK & Verifying R8 Mapping Output (Gate G8)..."
./gradlew assembleRelease --no-daemon --stacktrace
APK=$(find app/build/outputs/apk/release -name "*.apk" | head -n 1)
test -n "$APK" && test -f "$APK"
test -s app/build/outputs/mapping/release/mapping.txt

echo "[7/8] Verifying APK Identity, Version, Non-Debuggable Flag & Signing Continuity (Gates G9-G10)..."
AAPT2=$(find "${ANDROID_HOME:-$HOME/Android/Sdk}/build-tools" -name aapt2 2>/dev/null | sort -V | tail -n 1)
APKSIGNER=$(find "${ANDROID_HOME:-$HOME/Android/Sdk}/build-tools" -name apksigner 2>/dev/null | sort -V | tail -n 1)
test -n "$AAPT2" && test -n "$APKSIGNER"

BADGING=$("$AAPT2" dump badging "$APK")
printf '%s\n' "$BADGING" | head -n 3
printf '%s\n' "$BADGING" | grep -Fq "name='com.primemonir.loader'"
printf '%s\n' "$BADGING" | grep -Fq "versionCode='102'"
printf '%s\n' "$BADGING" | grep -Fq "versionName='1.0.2'"
if printf '%s\n' "$BADGING" | grep -Fq "application-debuggable"; then
  echo "ERROR: Release APK is marked application-debuggable!" >&2
  exit 1
fi

mkdir -p release-output
OUT_APK="release-output/PrimeLoader-v1.0.2-universal.apk"
cp "$APK" "$OUT_APK"

"$APKSIGNER" verify --print-certs "$OUT_APK" > release-output/apksigner-verify.txt
cat release-output/apksigner-verify.txt
CERT_SHA=$(grep -i "Signer #1 certificate SHA-256 digest:" release-output/apksigner-verify.txt | head -n 1 | sed -E 's/.*digest:[[:space:]]*//' | tr -d ':\r\n ' | tr '[:lower:]' '[:upper:]')
if [ "$CERT_SHA" != "$EXPECTED_CERT_SHA" ]; then
  echo "ERROR: Signing certificate mismatch! Expected $EXPECTED_CERT_SHA, got $CERT_SHA" >&2
  exit 1
fi

echo "[8/8] Generating & Self-Verifying APK SHA-256 Digest..."
(
  cd release-output
  sha256sum PrimeLoader-v1.0.2-universal.apk > PrimeLoader-v1.0.2-universal.apk.sha256
  sha256sum -c PrimeLoader-v1.0.2-universal.apk.sha256
)
echo "SUCCESS: Gates G3-G10 passed. Proceed to real-device validation (Gates G12-G19)."
