# PRIME LOADER Signed Module Format Specification (`.plmod` v1)

## 1. Purpose
Standard Magisk / KernelSU `.zip` archives are unsigned ZIP files. Calculating a file's SHA-256 hash verifies only **file integrity**, not **publisher authenticity** or **script safety**. `.plmod` v1 adds cryptographic publisher verification and key revocation on top of standard module archives.

## 2. Container Structure
A `.plmod` file is a ZIP archive containing **exactly three** allowed file entries (any extra unauthenticated entry causes immediate rejection):

```text
example-module.plmod
├── PLMOD-META/
│   ├── plmod.json         # UTF-8 JSON manifest (max 64 KB)
│   └── signature.sig      # Base64 cryptographic signature over exact raw bytes of plmod.json (max 16 KB)
└── payload.zip            # Standard root module ZIP (max 128 MB)
```

### `PLMOD-META/plmod.json` Schema (v1)
```json
{
  "formatVersion": 1,
  "moduleId": "example_module",
  "name": "Example Module",
  "version": "1.0.0",
  "publisherKeyId": "primemonir-release-2026",
  "payloadSha256": "<64-char-lowercase-hex-sha256-of-payload.zip>"
}
```

## 3. Verification Order (`ModuleTrustManager.kt`)
1. **Outer Container Validation:** Rejects empty/oversized files (`> 128 MB`), path traversal (`..`, absolute paths, backslashes, NUL/control characters), duplicate entries, and any unexpected file outside the 3 allowed paths.
2. **Payload Integrity Binding:** Computes SHA-256 of `payload.zip` and requires exact match with `payloadSha256` in `plmod.json`.
3. **Inner `payload.zip` Structural Validation:** Streams actual decompressed bytes via `ZipInputStream` to enforce:
   - Max `4,000` entries, max `32 MB` per entry, max `128 MB` total decompressed, max `100×` compression ratio (ZIP bomb protection).
   - Zero duplicate or case-colliding entries (`module.prop` vs `./module.prop`).
   - Strict `module.prop` field validation (`id`, `name`, `version`, optional integer `versionCode`, `author`) and exact `moduleId` parity with `plmod.json`.
4. **Publisher Authenticity & Revocation (`PublisherKeyRegistry.kt`):**
   - Looks up `publisherKeyId` in `PublisherKeyRegistry`.
   - If the key is marked `revoked = true` -> **`REVOKED_PUBLISHER` -> HARD REJECT** (cannot be bypassed even in Manual Review-Only Mode).
   - Verifies `signature.sig` over exact raw `plmod.json` bytes using the registered public key (`SHA256withRSA` / `SHA256withECDSA` / `Ed25519`).
   - Invalid or tampered signature -> **`INVALID_SIGNATURE` -> HARD REJECT**.
5. **Code Safety Boundary:** Even for `TRUSTED_SIGNED` packages, `codeSafety` is always `NOT_AUTOMATICALLY_VERIFIABLE`. Privileged shell scripts (`post-fs-data.sh`, `service.sh`, `customize.sh`, `sepolicy.rule`) are explicitly inventoried and surfaced for user confirmation before CLI execution.

## 4. Handling Standard Magisk / KernelSU `.zip` Files
- Standard `.zip` archives without cryptographic JAR signatures are classified as `UNSIGNED_STANDARD_ZIP` and **rejected by default**.
- Users may explicitly opt into **Manual Review-Only Mode** (`allowUnverifiedModuleReviewOnly = true`, OFF by default), which permits inspection and manual slide-to-confirm flashing while labeling the package `UNVERIFIED_REVIEW_ONLY`.
- Revoked or tampered signatures remain unconditionally rejected in all modes.
