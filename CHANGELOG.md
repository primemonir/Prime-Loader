## [1.0.3] - 2026-12-18

### UI, Header, Navigation & Performance
- **Fixed 56.dp Clean Top Header:** Locked `PrimeStickyHeader` to a constant `56.dp` height across all scroll positions; removed version badge and subtitle from the header (kept cleanly in Settings -> About & Updates) and removed the redundant `Always Compact Header` toggle.
- **Wobble-Free Bottom Navigation Bar:** Replaced fighting `animateContentSize` + `AnimatedVisibility` + bouncy spring with `RowScope.weight` animation (`tween(190ms, FastOutSlowInEasing)`), `Spring.DampingRatioNoBouncy`, and GPU `graphicsLayer` scaling.
- **PathMeasure Vector Splash Logo:** Upgraded `PrimeLogoMark` to a zero-allocation `PathMeasure` progressive vector stroke-draw -> metallic fill reveal -> crimson/blue shimmer sweep (~840ms one-shot, immediately skipped on `SpeedPreset.INSTANT` or system Reduced Motion).
- **60/90/120Hz Smoothness:** Replaced `Crossfade` with `140ms` `AnimatedContent` + `rememberSaveableStateHolder()`, moved press/alpha/scale modifiers to `graphicsLayer`, and split hot `HardwareTelemetry` into a dedicated `liveTelemetry` `StateFlow`.

### Advanced Kernel Engine & Anti-Panic System
- **Atomic `tmpfs` Boot-Session Lock (`KernelSessionLock`):** POSIX-atomic `/dev/.prime_core_session.lock.d` directory lock state-machine (`NONE -> PENDING -> LOADED / FAILED`) bound to `boot_id` + payload SHA-256 to block duplicate `insmod` kernel panics even when drivers unlink from `/proc/modules`.
- **Panic-Detection Circuit Breaker (`PanicCircuitBreaker`):** Persists a `pending_load` marker right before `insmod` and clears it once stable; if a mid-load reboot changes `boot_id`, automatically quarantines the offending profile/payload as `Suspected Panic` and pauses boot auto-load.
- **`dmesg` Delta Error Analyzer (`DmesgDeltaAnalyzer`):** Captures pre/post `insmod` `dmesg` delta and diagnoses `EALREADY`, `vermagic mismatch`, `Unknown symbol / modversions`, `16K page size`, `SELinux avc: denied`, `ENOKEY`, and `CFI / Oops` right in logs and `ExecutionErrorModal`.
- **RAM-Backed (`tmpfs`) Zero-Trace Staging + Orphan Sweeper:** Stages decoded ELF payloads in `/dev/.pm_rt_*` (`chmod 700`) with automatic `/data/local/tmp` fallback and startup cleanup of any crash-orphaned staging directories.
- **Per-Profile Compatibility Cache (`VerifiedProfileCache`):** Stores exact-release verification keys independently per profile ID so switching between bundled and custom payloads never loses verified status.
- **Quick Settings Tile (`PrimeQuickTileService`):** Adds an Android Quick Settings tile for live kernel residency status (`Active` / `Standby`) and one-tap `Verify Status` or `Deploy + Auto-Exit` with full Panic Circuit Breaker & Atomic Lock guards.
- **Bundled Drivers Refreshed:** Re-synced all 5 bundled `.ko.sh` drivers (`5.10`, `5.15`, `6.1`, `6.6`, `6.12`) with verified SHA-256 checksums.

### Stealth, Privacy & Environment Hardening
- **Load & Auto-Exit Mode:** Optional mode that closes root shell and exits Prime Loader automatically right after verified driver load and temp cleanup.
- **Capability-Driven Hide Sync Auditor (`HideSyncAuditor`):** Strictly read-only probe of KernelSU / KernelSU Next, SusFS, LSPosed, Magisk DenyList, Zygisk, tmpfs staging, and app privacy settings producing a 0–100 Stealth Readiness Score without mutating configs.
- **Upgraded `StealthManager`:** Independent controls for `FLAG_SECURE` screenshot blocking, Recents cloaking (`setExcludeFromRecents` + `TaskDescription` masking), and launcher icon disguise state inspection.

### Automated Testing & CI
- Added 5 new JUnit test suites (`KernelSessionLockTest`, `PanicCircuitBreakerTest`, `DmesgDeltaAnalyzerTest`, `HideSyncAuditorTest`, `VerifiedProfileCacheTest`) bringing total automated coverage from 45 to **70 `@Test` cases**.
- Verified GitHub CI `apksigner` V3.0 SHA-256 parsing and automatic non-draft release publishing (`draft: false`, `make_latest: true`).


# Changelog

## `[1.0.2-rc]` — 2026-12-15 (`RELEASE BLOCKED` Pending External Build & Device Gates)

### Security, Persistence & Root Architecture
- Upgraded `UniversalRootAdapter.validateInteractiveCommand` to an explicit allowlist-first read-only diagnostic command policy blocking shell chaining, redirection, subshells, unallowlisted/mutating commands, and credential paths.
- Eliminated silent background OTA installation (`autoUpdateWithRoot` defaults to `false`; explicit user install & UI cancel button); added API `html_url` trusted-host validation.
- Added `DiagnosticRedactor` to redact IPv4/IPv6, MACs, secrets, and session IDs from exported diagnostics and `.log` files.
- Added `ReplaceFileCorruptionHandler` to `PreferencesManager` DataStore and `fd.sync()` + corrupt-file quarantine (`.corrupt.<ts>.bak`) to `SystemStateHistory`.
- Added extraction-time `innerPayloadSha256` verification to `ModuleTrustManager.extractPlmodPayload`, mid-apply cancellation snapshot preservation to `SafeChangeManager`, and `BOOT_TIMEOUT >= 60s` shell clamping to `BootloopGuardian`.
- Enabled proactive `CapabilityRegistry` & `DeviceIntelligence` probing in Rootless mode.

### Brand, Testing & Release Tooling
- Unified `Theme.PrimeLoader.Splash` to Obsidian `#0B0E14` (eliminating Day-mode launch flicker and duplicate night splash XML), added `drawable-night/ic_prime_emblem_small.xml`, and wired `R.drawable.ic_prime_emblem_small` in `ModulesScreen.kt` (`0` unused drawables).
- Added verified official Gradle 8.7 `distributionSha256Sum` to `gradle/wrapper/gradle-wrapper.properties`, pinned all 9 external GitHub Actions in `.github/workflows/build-apk.yml` to verified 40-character commit SHAs, and removed all global Gradle fallback paths from CI.
- Hardened `scripts/bootstrap-wrapper.sh` (mandatory distribution + wrapper JAR SHA-256), `gradlew`/`gradlew.bat` (no global fallback), `scripts/pin-ci-actions.sh` (`--apply` atomic allowlisted SHA pinner), `scripts/verify-release-rc.sh` & `.github/workflows/build-apk.yml` (removed `apksigner | tee` pipe masking, added JUnit XML parser, R8 `mapping.txt` & non-debuggable checks).
- Expanded automated test suite to `11` suites (`45` `@Test` cases) and synchronized all documentation with the 19-gate validation matrix.

## `[1.0.1]` — 2026-12-14
- Added Device Audit tab, expanded modules, 6 languages, and UI updates.

## `[1.0.0]` — 2026-12-13
- Initial release with direct ARM64 ELF `insmod` engine and bundled drivers.
