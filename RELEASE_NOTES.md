<div align="center">

<img src="[https://raw.githubusercontent.com/primemonir/Prime-Loader/main/docs/prime-banner.svg](https://raw.githubusercontent.com/primemonir/Prime-Loader/main/docs/prime-banner.svg)" alt="PRIME LOADER v1.0.2" width="100%" />

# PRIME LOADER `v1.0.2`

[![Version](https://img.shields.io/badge/Version-v1.0.2%20(102)-2563EB?style=for-the-badge)](https://github.com/primemonir/Prime-Loader/releases/tag/v1.0.2)
[![Package](https://img.shields.io/badge/Package-com.primemonir.loader-0B0E14?style=for-the-badge)](#verification)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015%2B-334155?style=for-the-badge&logo=android&logoColor=3DDC84)](#)
[![Security](https://img.shields.io/badge/Build-R8%20Signed%20%2B%20SHA--256-DC2626?style=for-the-badge)](#verification)
[![License](https://img.shields.io/badge/License-GPLv3-059669?style=for-the-badge)](https://github.com/primemonir/Prime-Loader/blob/main/LICENSE)

**Official Brand Identity Redesign • Hardened Root Architecture • Signed `.plmod` Verification • Safe Rollback Engine**

</div>

---

## Official Brand Identity & Startup Redesign
- **New PRIME LOADER Emblem:** Refined interlocking **P** monogram in metallic silver, restrained crimson, and controlled electric blue across launcher, adaptive (`29.40dp` safe-zone), Material You monochrome, small-size, and splash vector assets.
- **Native AndroidX SplashScreen + Structural Reveal:** Unified Obsidian (`#0B0E14`) cold launch paired with a calm one-shot structural reveal respecting reduced-motion (`ANIMATOR_DURATION_SCALE`) and lifecycle pause/resume.

---

## Core Security & Engineering Upgrades

| Subsystem | What Changed in `v1.0.2` |
| :--- | :--- |
| **Universal Root Adapter** | Explicit adapter separation for **Magisk**, **Magisk Delta / Kitsune**, **KernelSU**, **KernelSU Next**, **APatch**, and generic `uid=0` backends + allowlist-first read-only diagnostic shell policy. |
| **Bounded Root Execution** | Hard timeouts, coroutine cancellation, separate bounded `stdout`/`stderr` streams, and forced subprocess cleanup (`RootShellManager`). |
| **6-State Capability Registry** | Non-destructive probes reporting `SUPPORTED`, `PARTIALLY_SUPPORTED`, `UNSUPPORTED`, `PERMISSION_DENIED`, `UNKNOWN`, and `NOT_TESTED` in both Rooted and Rootless modes. |
| **Signed `.plmod` v1 & Trust** | Cryptographic `.plmod` signature & key-revocation checks (`PublisherKeyRegistry`), extraction-time `payload.zip` SHA-256 check, ZIP-bomb & duplicate-manifest blocking, and default rejection of unsigned ZIPs unless **Manual Review-Only Mode** is enabled. |
| **Safe Change Manager** | Mandatory original-state snapshot, post-apply & post-rollback verification, compensating rollback, `fd.sync()` atomic JSON history with corrupt-file quarantine, and cancellation recovery. |
| **Evidence-Based Kernel Engine** | Distinguishes `UNKNOWN`, `INCOMPATIBLE`, `NOT_TESTED`, and `EXACT_RELEASE_VERIFIED`; blocks `16k` vs `4k` page-size and ELF `vermagic` mismatches. |
| **Hardened OTA Updater** | HTTPS trusted GitHub hosts, manual bounded redirects, download size caps, mandatory `.apk.sha256`, package/anti-downgrade check, signing certificate continuity, download cancel button, and no silent auto-installation. |
| **Boot Automation & Guardian** | All boot opt-ins **OFF** by default; conservative `/data/adb` Bootloop Guardian preserves original module states via `.prime_quarantined` sentinels without forced automatic reboots on uncertain timeouts. |
| **Data Privacy & Redaction** | Added `DiagnosticRedactor` to scrub IPv4/IPv6, MACs, secrets, and session IDs from exported reports/logs, plus DataStore `ReplaceFileCorruptionHandler`. |

---

## Real-Device UI & Telemetry Fixes (from `v1.0.1`)
- Fixed dark shadow box bleed inside selected translucent cards (`compositeOver`).
- Fixed top header wrapping on `360dp` screens by moving theme switch to Settings.
- Fixed Android 15 SELinux `0s` uptime, `Unknown` compiler, and delayed initial temperature via root-batched telemetry.
- Fixed MediaTek `GPU / EGL: meow` via `dumpsys SurfaceFlinger` GLES parsing.
- Fixed long module version wrapping, truncated engine module titles, Guardian Policy overlap, and initial `Unknown` flash.

## Removed for Safety
- Removed saved Wi-Fi credential extraction.
- Removed vendor PMIC charging sysfs write control.
- Removed unused `REQUEST_INSTALL_PACKAGES` permission.

---

## Verification & Upgrade Integrity <a id="verification"></a>

- **Application ID:** `com.primemonir.loader`
- **Version:** `1.0.2` (`versionCode = 102`)
- **Official Release Cert SHA-256:** `38F63974FD13DA21F371EF32E38B3A20C10F822B13235F1E729AE57C20B6BFC3`
- **Automated Test Suite:** `11` JUnit suites (`45` test cases) verified by CI before APK packaging.

~~~bash
# Verify downloaded APK integrity
sha256sum -c PrimeLoader-v1.0.2-universal.apk.sha256
~~~

> **Note:** Bundled ARM64 `.ko.sh` drivers target `4k` kernels (`5.10`–`6.12`); `16k` page-size kernels are blocked by design. Full kernel ABI compatibility depends on the live kernel's `modversions` symbols.

---

<div align="center">

Engineered by **PRIME MÔNÎR** • [Website](https://prime-web.netlify.app/) • [Telegram](https://t.me/Primemonir) • [GitHub](https://github.com/primemonir/Prime-Loader) • Licensed under **GPL-3.0**

</div>
