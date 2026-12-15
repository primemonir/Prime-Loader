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
