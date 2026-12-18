# PRIME LOADER v1.0.3 (`versionCode = 103`)

**PRIME LOADER v1.0.3** delivers a ground-up upgrade across UI fluidity, anti-panic kernel safety, RAM-backed zero-trace staging, and read-only stealth auditing — backed by **70 automated JUnit tests**.

---

## Highlights in v1.0.3

### 1. Precision UI, Navigation & 120Hz Smoothness
- **Fixed `56.dp` Clean Header:** Eliminated scroll-triggered height jumping and header crowding by locking `PrimeStickyHeader` to `56.dp`, moving version metadata to **Settings → About & Updates**, and removing the legacy `Always Compact Header` toggle.
- **Wobble-Free Bottom Navigation:** Replaced competing `animateContentSize` + `AnimatedVisibility` + bouncy springs with smooth `RowScope.weight` animation (`190ms`, `FastOutSlowInEasing`), `DampingRatioNoBouncy`, and GPU `graphicsLayer` scaling.
- **Progressive `PathMeasure` Splash Logo:** Zero-allocation vector stroke-draw → metallic fill reveal → crimson/blue shimmer sweep (~840ms one-shot; automatically skipped when `SpeedPreset.INSTANT` or system Reduced Motion is active).
- **Faster Tab Switching & Lower Recomposition:** Replaced `Crossfade` with `140ms` `AnimatedContent` + `rememberSaveableStateHolder()`, moved scale/alpha animations to `graphicsLayer`, and isolated hot telemetry into a dedicated `liveTelemetry` `StateFlow`.

### 2. Advanced Kernel Engine & Anti-Panic Protection
- **Atomic `tmpfs` Boot-Session Lock (`/dev/.prime_core_session.lock.d`):** POSIX-atomic `NONE → PENDING → LOADED / FAILED` lock bound to `boot_id` + payload SHA-256 prevents duplicate `insmod` kernel panics even when drivers unlink themselves from `/proc/modules`.
- **Panic-Detection Circuit Breaker:** Writes a persistent `pending_load` marker right before `insmod` and clears it once stable. If a mid-load kernel panic/reboot changes `boot_id`, the offending profile is quarantined as **Suspected Panic** and boot auto-load is automatically paused.
- **`dmesg` Delta Error Analyzer:** Diffs kernel ring-buffer lines before and after `insmod` to surface exact root causes (`EALREADY`, `vermagic mismatch`, `Unknown symbol / modversions`, `16K page size`, `SELinux avc: denied`, `ENOKEY`, `CFI / Oops`) with remediation guidance directly in logs and `ExecutionErrorModal`.
- **RAM-Backed (`tmpfs`) Zero-Trace Staging + Orphan Sweeper:** Stages decoded ELF drivers in `/dev/.pm_rt_*` (`chmod 700`) to avoid disk traces (with automatic `/data/local/tmp` fallback), shreds private temp files on completion, and sweeps any crash-orphaned staging directories on launch.
- **Per-Profile Compatibility Cache (`VerifiedProfileCache`):** Preserves exact-release verification keys independently for every profile (`auto_adaptive`, `gki_*`, `custom_payload`) with seamless legacy fallback.
- **Quick Settings Tile (`PrimeQuickTileService`):** One-tap Android Quick Settings tile showing live residency (`Active` / `Standby`) for instant `Verify Status` or `Deploy + Auto-Exit` guarded by Atomic Lock & Panic Circuit Breaker.
- **Refreshed Bundled Drivers:** Synced all 5 ARM64 `.ko.sh` kernel drivers (`5.10`, `5.15`, `6.1`, `6.6`, `6.12`) with verified SHA-256 checksums.

### 3. Stealth, Privacy & Environment Hardening
- **Load & Auto-Exit Mode:** Optional setting that closes root shell handles and exits Prime Loader automatically once driver load, verification, and temp cleanup finish.
- **Capability-Driven Hide Sync Auditor (Read-Only):** Non-destructively probes KernelSU / KernelSU Next, SusFS, LSPosed, Magisk DenyList, Zygisk, `tmpfs` staging, and app privacy flags to compute a **Stealth Readiness Score (0–100)** with zero risk of bootloops.
- **Upgraded `StealthManager`:** Independent toggles for `FLAG_SECURE` screenshot blocking, Recents overview cloaking (`setExcludeFromRecents` + disguised `TaskDescription`), and launcher alias state inspection.

### 4. Automated Test Coverage & CI
- Expanded JVM test coverage from 45 to **70 `@Test` cases** across 16 suites (`KernelSessionLockTest`, `PanicCircuitBreakerTest`, `DmesgDeltaAnalyzerTest`, `HideSyncAuditorTest`, `VerifiedProfileCacheTest`).
- Verified GitHub Actions universal release APK pipeline with `apksigner` V3.0 SHA-256 signing continuity check and automatic release publishing (`draft: false`, `make_latest: true`).

---

## Bundled Driver SHA-256 Manifest
| Driver | SHA-256 |
|---|---|
| `5.10.ko.sh` | `79bd81db5ceb8fbd795df250705c3332bd8cb16a3ef5ecb867606c0d53c2e6ab` |
| `5.15.ko.sh` | `40d729c52b18b6360443e35c938da4842cd188cc41ca17bd35a743fba6ffda59` |
| `6.1.ko.sh` | `823ba9d9a5269d68b12541c8c1482185809f9ec80e320eaec06043ea962b6043` |
| `6.6.ko.sh` | `73b0763a6280ee2b068696b52b996b4427851526e29fbc9661561ba2fb57beb5` |
| `6.12.ko.sh` | `f0519b5c15750ead6264b10cd7e60ef53726db447826e061987a55397899cd6c` |
