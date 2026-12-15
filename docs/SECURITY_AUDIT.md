# PRIME LOADER v1.0.2 — Comprehensive Application Security Audit

## 1. Universal Root Architecture & Allowlist-First Command Security
- **Adapter Separation (`UniversalRootAdapter.kt`):** Explicit backend classification and adapter dispatch for `Magisk`, `Magisk Delta / Kitsune`, `KernelSU`, `KernelSU Next`, `APatch`, and `Generic / Future uid=0` implementations.
- **Bounded Subprocess Execution (`RootShellManager.kt`):** Every `su -c` call runs through `runBoundedProcess()` with enforced timeouts (`150ms–180s`), coroutine cancellation checks, separate concurrent `stdout`/`stderr` reader threads with byte (`256 KB`) and line (`1,200`) ceilings, and guaranteed `destroy()` / `destroyForcibly()` + stream close in `finally`.
- **Allowlist-First Interactive Shell (`UniversalRootAdapter.validateInteractiveCommand`):** User-entered shell commands are validated against `ALLOWED_INTERACTIVE_BINARIES` (read-only diagnostic utilities only, max 4 safe single-pipe stages). Rejects shell chaining (`;`, `&&`, `||`), redirection (`>`, `<`), command substitution (`$(...)`, backticks), subshells, explicit path/env-var prefixes, mutating subcommands (`pm install/uninstall`, `wm density <val>`, `mount <args>`, `ip add/del/flush`), unallowlisted binaries (`rm`, `dd`, `sh`, `su`, `eval`, `mkfs`), and restricted credential paths (`WifiConfigStore`, `wpa_supplicant`, `/data/misc/wifi`, `/data/system/locksettings`, `/dev/block/`).

## 2. Capability Detection, Safe Change Management & Persistence
- **6-State Non-Destructive Capabilities (`CapabilityRegistry.kt`):** Uses explicit evidence states (`SUPPORTED`, `PARTIALLY_SUPPORTED`, `UNSUPPORTED`, `PERMISSION_DENIED`, `UNKNOWN`, `NOT_TESTED`). Separates path existence, read permission, write permission indication, verified operation support, and `safeForAutomatedWrite`. Probed in both Rootless and Rooted modes; never runs destructive write probes.
- **Verified Rollback (`SafeChangeManager.kt` + `SystemStateHistory.kt`):** Rejects writes if original-state snapshot fails or is unknown (`REJECTED_SNAPSHOT_FAILED`, zero fabricated shell fallbacks), verifies every applied write and rollback, preserves newly captured baseline on mid-apply `CancellationException`, writes JSON history atomically with `fd.sync()`, and quarantines corrupt JSON files (`*.corrupt.<ts>.bak`).
- **DataStore Crash Resilience (`PreferencesManager.kt`):** Configured with `ReplaceFileCorruptionHandler { emptyPreferences() }` so corrupt preference files recover safely to conservative defaults.

## 3. Module Trust & Signed `.plmod` Runtime (`ModuleTrustManager.kt`, `PublisherKeyRegistry.kt`)
- Separates **File Integrity** (`FileIntegrityReport`), **Publisher Authenticity** (`.plmod` v1 cryptographic signature + key revocation or JAR X.509 signature), and **Code Safety** (`CodeSafetyAssurance.NOT_AUTOMATICALLY_VERIFIABLE`).
- Enforces extraction-time SHA-256 verification (`innerPayloadSha256`) during `extractPlmodPayload()` to close TOCTOU windows.
- Rejects unsigned standard Magisk/KSU ZIPs by default (`UNSIGNED_STANDARD_ZIP`) unless the user explicitly enables **Manual Review-Only Mode** (OFF by default). Revoked keys and tampered signatures are unconditionally rejected.

## 4. Hardened OTA & No-Silent-Install Policy (`UpdateChecker.kt`, `PrimeViewModel.kt`)
- HTTPS-only allowlist (`api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`, `github-releases.githubusercontent.com`), manual validated redirects (`MAX_REDIRECTS = 5`), `html_url` host validation, stream size caps (`4 KB` checksum, `512 KB` API JSON, `64 MB` APK), mandatory 64-hex `.apk.sha256`, package ID (`com.primemonir.loader`) & strict monotonic `longVersionCode` anti-downgrade check, pinned publisher + installed signing certificate continuity, and explicit user-triggered cancellation.
- **No Silent Installation:** Background launch checks notify only; `autoUpdateWithRoot` defaults to `false` and never silently downloads or installs APKs without explicit user action.

## 5. Data Redaction, Permissions & Supply Chain
- **Sensitive-Data Redaction (`DiagnosticRedactor.kt`):** Automatically redacts IPv4/IPv6 addresses (preserving loopback `127.x`), MAC addresses, key/value secrets (`password`, `token`, `imei`, `serialno`), and truncates `bootSessionId` across exported device audits, support diagnostics, and `.log` exports.
- **Removed High-Risk Features:** Saved Wi-Fi credential extraction and vendor PMIC charging sysfs writes are completely removed.
- **Least-Privilege Manifest (`AndroidManifest.xml`):** Only `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, and `INTERNET` (`android:allowBackup="false"`).
- **Dependency & Supply-Chain Audit:** Uses official Google Maven, Maven Central, and JitPack (`com.github.topjohnwu.libsu:core:6.0.0` only); zero ad/analytics/tracking SDKs; Gradle 8.7 + AGP 8.5.2 + Kotlin 2.0.21; `gradlew`/`gradlew.bat` require verified `gradle-wrapper.jar` with zero global fallback.
- **Keystore Password Rotation Note:** If any earlier repository commit or local file ever exposed a release keystore password, rotate `KEYSTORE_PASSWORD` and `KEY_PASSWORD` via `keytool -storepasswd` / `keytool -keypasswd` and update GitHub Repository Secrets (preserving signing certificate continuity).
