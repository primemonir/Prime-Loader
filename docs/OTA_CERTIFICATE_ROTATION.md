# PRIME LOADER — OTA Signing Security & Certificate Rotation Runbook

## 1. Current Production Signing Pin
- **Application ID:** `com.primemonir.loader`
- **Pinned Release Certificate SHA-256:** `38F63974FD13DA21F371EF32E38B3A20C10F822B13235F1E729AE57C20B6BFC3`
- **Signing Schemes Enabled (`app/build.gradle.kts`):** APK Signature Scheme v1, v2, and v3 (`enableV3Signing = true`).

## 2. Mandatory OTA Verification Gates (`UpdateChecker.kt`)
Every OTA download and installation enforces all of the following before staging or calling `pm install -r`:
1. **HTTPS & Trusted Host Allowlist:** Only `https://` URLs targeting `api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`, or `github-releases.githubusercontent.com` are permitted. Every HTTP redirect (`301/302/303/307/308`) is followed manually and re-validated (`MAX_REDIRECTS = 5`).
2. **Bounded Download Sizes:** `4 KB` checksum cap, `512 KB` GitHub API cap, `64 MB` APK cap (`MIN_APK_BYTES = 100 KB`).
3. **Mandatory SHA-256 Digest:** Missing, unreachable, malformed, or mismatched `.apk.sha256` aborts installation.
4. **Package Identity & Anti-Downgrade:** Downloaded APK `packageName` MUST equal `com.primemonir.loader` and `longVersionCode` MUST be strictly greater than the installed `longVersionCode`.
5. **Publisher Pin & Continuity:** Downloaded APK signing certificate set must intersect BOTH `UpdateChecker.TRUSTED_PUBLISHER_CERTS_SHA256` AND the live installed package's signing certificate history.

## 3. Planned Certificate Rotation Procedure (APK Signature Scheme v3)
If the release signing key must ever be rotated without breaking in-place upgrades:
1. **Generate Rotation Lineage:** Use Android `apksigner rotate` with the old keystore (`K1`) and new keystore (`K2`) to produce a signed `lineage` proof file linking `K1 -> K2`.
2. **Bridge Release (Release N — Signed with `K1`, Pinning `K1 + K2`):**
   - Add `K2`'s SHA-256 fingerprint alongside `K1` in `UpdateChecker.TRUSTED_PUBLISHER_CERTS_SHA256` and `PublisherKeyRegistry`.
   - Ship Release N signed with `K1` so existing users receive the dual-pin allowlist.
3. **Rotated Release (Release N+1 — Signed with `K2` + `K1->K2` Lineage):**
   - Sign Release N+1 with `K2` plus the v3 rotation lineage (`signingCertificateHistory` contains both `K1` and `K2`, preserving continuity on Android 9+).
   - Update CI `EXPECTED_SHA` in `.github/workflows/build-apk.yml` to `K2`.
4. **Retire Old Key (Release N+2):**
   - Remove `K1` from `TRUSTED_PUBLISHER_CERTS_SHA256` and mark `K1` as `revoked = true` in `PublisherKeyRegistry`.

## 4. Emergency Key Compromise Procedure
If `K1` is compromised:
- Immediately revoke `K1` in `PublisherKeyRegistry`, remove `K1` from `TRUSTED_PUBLISHER_CERTS_SHA256`, issue a public security advisory, and require clean uninstall + reinstall signed with a freshly generated `K2` key (in-place OTA continuity is intentionally broken when a signing key is compromised).
