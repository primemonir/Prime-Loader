# PRIME LOADER `v1.0.2` — Final Release Candidate Notes

> **Release Decision:** **`RELEASE BLOCKED`** — CI commit-SHA pinning (G4) and `distributionSha256Sum` are resolved and global Gradle fallback is removed; pending official `gradle-wrapper.jar` binary (G3), real JVM build/test/signing verification (G5–G11), and real-device validation (G12–G19). See `docs/RELEASE_REPORT.md`.

## Key Engineering & Security Changes (`v1.0.2`)
- **Allowlist-First Interactive Root Shell & Universal Adapters:** Formal adapters for Magisk, Magisk Delta/Kitsune, KernelSU, KernelSU Next, APatch, and Generic `uid=0`; allowlist-first diagnostic shell validation (`UniversalRootAdapter.kt`).
- **No Silent OTA Installation:** Background launch update check notifies only (`autoUpdateWithRoot` defaults to `false`), adds explicit UI **Cancel** during download, validates API `html_url`, and enforces HTTPS trusted hosts, redirects, size limits, mandatory SHA-256, anti-downgrade, and signing continuity.
- **Crash-Resilient Storage & Diagnostic Redaction:** Added `ReplaceFileCorruptionHandler` to DataStore, `fd.sync()` + corrupt JSON quarantine to `SystemStateHistory`, and `DiagnosticRedactor` for exported diagnostics and logs.
- **Hardened Module Trust & Safe Rollback:** Signed `.plmod` v1 verification with extraction-time `innerPayloadSha256` check, key revocation, `SafeChangeManager` mid-apply cancellation snapshot preservation, and `BootloopGuardian` `BOOT_TIMEOUT >= 60s` shell clamping.
- **Rootless Probing & Brand Finishing:** Proactive Rootless capability/device diagnostics, unified `#0B0E14` native `SplashScreen` eliminating Day-mode flash, dark/light small emblem vectors (`0` unused drawables), and `11` automated JUnit test suites (`45` `@Test` cases).
- **Hardened Release Tooling:** Mandatory distribution + wrapper JAR checksums in `bootstrap-wrapper.sh`, no global Gradle fallback in `gradlew`/`gradlew.bat`, `--apply` atomic SHA pinner in `pin-ci-actions.sh`, and fail-closed `verify-release-rc.sh` + 3-job least-privilege CI.
