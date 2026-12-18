<div align="center">

<img src="docs/prime-banner.svg" alt="PRIME LOADER v1.0.3 Official Banner" width="100%" />

<br/><br/>

[![Release Gate](https://img.shields.io/badge/v1.0.3%20Gate-RELEASE%20BLOCKED%20(Build%20%26%20Device%20Pending)-DC2626?style=for-the-badge)](docs/RELEASE_REPORT.md)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-2563EB?style=for-the-badge&logo=gnu)](LICENSE)
[![Android](https://img.shields.io/badge/Android-API%2026--35-0B0E14?style=for-the-badge&logo=android&logoColor=3DDC84)](#build--github-handoff)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-334155?style=for-the-badge&logo=kotlin&logoColor=white)](#architecture)

<br/>

[Brand Identity](docs/BRAND_IDENTITY.md) • [Security Audit](docs/SECURITY_AUDIT.md) • [Test Report](docs/TEST_REPORT.md) • [Feature Matrix](docs/FEATURE_COMPLETENESS_MATRIX.md) • [19-Gate Report](docs/RELEASE_REPORT.md) • [Device Plan](docs/DEVICE_VALIDATION_PLAN.md) • [Performance Plan](docs/PERFORMANCE_AND_RECOVERY_PLAN.md) • [`.plmod` Spec](docs/PLMOD_SPEC.md) • [OTA Rotation](docs/OTA_CERTIFICATE_ROTATION.md) • [Bundled Drivers](docs/BUNDLED_DRIVERS.md)

</div>

---

## Overview & Honest Release Status

**PRIME LOADER** (`com.primemonir.loader`, `v1.0.3`, `versionCode = 103`) is an open-source Android system diagnostics, evidence-based kernel module management, and safe root engineering suite built in Kotlin and Jetpack Compose.

> **Current Status:** **`RELEASE BLOCKED`** *(Source Package Ready — Build & Device Validation Pending)* — Source engineering, security hardening, official brand identity, and 16 automated JUnit test suites (70 `@Test` cases) are complete in source. Gate G4 (40-char CI action pinning & removal of global Gradle fallback) and `distributionSha256Sum` are resolved; Gates G3 (`gradle-wrapper.jar` binary) and G5–G19 (Kotlin compilation, JVM test execution, R8 APK build & signing verification, and real-device validation) remain pending external execution. See [`docs/RELEASE_REPORT.md`](docs/RELEASE_REPORT.md).

---

## Architecture

<div align="center">
<img src="docs/prime-architecture.svg" alt="PRIME LOADER Architecture" width="100%" />
</div>

- **Universal Root Adapter & Allowlist-First Shell (`UniversalRootAdapter`, `RootShellManager`):** Explicit adapter separation for `Magisk`, `Magisk Delta / Kitsune`, `KernelSU`, `KernelSU Next`, `APatch`, and generic `uid=0` environments; bounded timeouts, cancellation, output caps, forced cleanup, and allowlist-first diagnostic shell validation.
- **6-State Non-Destructive Capabilities (`CapabilityRegistry`):** Explicit `SUPPORTED`, `PARTIALLY_SUPPORTED`, `UNSUPPORTED`, `PERMISSION_DENIED`, `UNKNOWN`, and `NOT_TESTED` states probed in both Rootless and Rooted modes. Unsafe charging sysfs control and Wi-Fi credential extraction are removed.
- **Evidence-Based Kernel Compatibility (`KernelEngine`):** Distinguishes `UNKNOWN`, `INCOMPATIBLE`, `NOT_TESTED`, and `EXACT_RELEASE_VERIFIED` (`16k`/`4k` page-size & `vermagic` guards; see [`docs/BUNDLED_DRIVERS.md`](docs/BUNDLED_DRIVERS.md)).
- **Signed `.plmod` Trust & Key Revocation (`ModuleTrustManager`, `PublisherKeyRegistry`):** Verifies signed `.plmod` v1 containers with extraction-time SHA-256 verification and key revocation ([`docs/PLMOD_SPEC.md`](docs/PLMOD_SPEC.md)); rejects unsigned ZIPs by default unless **Manual Review-Only Mode** is enabled.
- **Safe Change Management & Crash-Resilient Storage (`SafeChangeManager`, `SystemStateHistory`, `PreferencesManager`, `DiagnosticRedactor`):** Mandatory original-state snapshot, apply & rollback verification, `fd.sync()` atomic history with corrupt JSON quarantine, DataStore `ReplaceFileCorruptionHandler`, and automatic sensitive-data redaction on exported reports/logs.
- **Conservative Boot & Hardened OTA (`BootAutoStartCoordinator`, `BootloopGuardian`, `UpdateChecker`):** Per-operation boot opt-ins OFF by default; no forced Guardian auto-reboot; HTTPS trusted-host OTA with mandatory SHA-256, package/version/signing continuity, and **no silent installation**.
- **Official Brand Identity & Native SplashScreen (`PrimeLogo`, `SplashAndLockScreens`):** 12-variant emblem family (`docs/BRAND_IDENTITY.md`), unified `#0B0E14` native AndroidX `SplashScreen`, and one-shot reduced-motion-aware structural reveal.

---

## Build & GitHub Handoff

```bash
# 1. Generate & verify official Gradle 8.7 wrapper JAR (Gate G3)
export EXPECTED_GRADLE_DIST_SHA256="<official-64-hex-sha256-of-gradle-8.7-bin.zip>"
export EXPECTED_WRAPPER_JAR_SHA256="<official-64-hex-sha256-of-gradle-8.7-wrapper.jar>"
./scripts/bootstrap-wrapper.sh

# 2. Pin all external GitHub Actions to verified 40-char commit SHAs (Gate G4)
./scripts/pin-ci-actions.sh --apply

# 3. Export permanent signing variables (see signing.env.example) & run Gates G3–G10
source signing.env
./scripts/verify-release-rc.sh
```

---

## Developer & License

Engineered by **PRIME MÔNÎR** — [prime-web.netlify.app](https://prime-web.netlify.app/) • [Telegram `@Primemonir`](https://t.me/Primemonir) • [GitHub](https://github.com/primemonir/Prime-Loader)  
Licensed under **[GNU General Public License v3.0](LICENSE)**. See [`NOTICE`](NOTICE) and [`docs/SECURITY_AUDIT.md`](docs/SECURITY_AUDIT.md).

<div align="center">
<br/>
<img src="docs/prime-footer.svg" alt="PRIME LOADER Footer" width="100%" />
</div>
