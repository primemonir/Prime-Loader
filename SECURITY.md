# Security Policy

See [`docs/SECURITY_AUDIT.md`](docs/SECURITY_AUDIT.md) for the complete `v1.0.2` security audit.

## Supported Versions

| Version | Status |
| :--- | :--- |
| `1.0.2-rc` | Release Candidate (`BLOCKED` pending CI/device gates — see `docs/RELEASE_REPORT.md`) |
| `1.0.1` / `1.0.0` | Superseded |

## Key Security Controls
- **Hardened OTA:** HTTPS trusted GitHub hosts, manual bounded redirects, file-size caps, mandatory 64-hex `.apk.sha256`, package identity & anti-downgrade check, and pinned publisher + installed certificate continuity (`docs/OTA_CERTIFICATE_ROTATION.md`).
- **Signed Module Trust (`.plmod` v1):** Cryptographic signature verification with publisher key revocation (`PublisherKeyRegistry`), ZIP-bomb & duplicate-manifest rejection, default rejection of unsigned ZIPs, and explicit `CodeSafetyAssurance.NOT_AUTOMATICALLY_VERIFIABLE` disclosure (`docs/PLMOD_SPEC.md`).
- **Command & Process Boundaries:** Bounded `su -c` timeouts/cancellation/output limits, interactive `RootCommandPolicy`, restricted user-app process stopping (`UID >= 10000`, `PID > 100`, `SIGTERM`), and removal of saved Wi-Fi extraction and charging sysfs writes.
- **Least-Privilege Permissions:** `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `INTERNET` only (`android:allowBackup="false"`).

## Reporting a Vulnerability
Report vulnerabilities privately to **PRIME MÔNÎR** via [Telegram `@Primemonir`](https://t.me/Primemonir) or [`prime-web.netlify.app`](https://prime-web.netlify.app/).
