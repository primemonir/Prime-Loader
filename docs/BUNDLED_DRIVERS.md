# Bundled Kernel Drivers — Inspected Metadata & Exact Limitations

Prime Loader bundles 5 pre-built ARM64 `.ko.sh` payloads under `app/src/main/assets/drivers/`.
**Branch matching does NOT guarantee full kernel ABI compatibility.** Every bundled driver is compiled with `modversions` and a specific kernel tree configuration; live `Module.symvers` CRCs, vendor symbol exports, page size (`4k` vs `16k`), and kernel hardening flags (`CFI`, `CONFIG_MODULE_SIG_FORCE`, `LTO`) vary across devices.

## Inspected Asset Inventory

| Asset | Script Size | Embedded ELF Size | ELF Architecture | Inspected `vermagic` | Documented Limitations |
| :--- | :---: | :---: | :--- | :--- | :--- |
| `5.10.ko.sh` | `443,031 B` | `327,480 B` | 64-bit AArch64 (`arm64-v8a`) | `5.10.252-dirty SMP preempt mod_unload modversions aarch64` | ARM64 `5.10.x` GKI/compatible kernels only. Incompatible with non-`SMP`/non-`preempt`, 32-bit `armeabi-v7a`, kernels enforcing mandatory module signing (`CONFIG_MODULE_SIG_FORCE`), or vendor kernels with altered symbol CRCs (`modversions`). |
| `5.15.ko.sh` | `475,419 B` | `351,456 B` | 64-bit AArch64 (`arm64-v8a`) | `5.15.202-android13-5.15.202_r00-dirty SMP preempt mod_unload modversions aarch64` | ARM64 `5.15.x` (`android13` GKI baseline) only. May fail with `ENOEXEC` / `EINVAL` on OEM-modified `5.15` kernels whose exported symbol CRCs diverge from GKI `5.15.202`. |
| `6.1.ko.sh` | `491,046 B` | `363,024 B` | 64-bit AArch64 (`arm64-v8a`) | `6.1.166-dirty SMP preempt mod_unload modversions aarch64` | ARM64 `6.1.x` (`4k` page size) only. Cannot load on `16k` page-size kernels, 32-bit ABIs, or kernels enforcing strict module signature verification. |
| `6.6.ko.sh` | `394,561 B` | `291,600 B` | 64-bit AArch64 (`arm64-v8a`) | `6.6.127-4k-g46a034eca005-dirty SMP preempt mod_unload modversions aarch64` | ARM64 `6.6.x` **`4k` page-size** kernels only. **Hard-blocked** on Android 15+ `16k` page-size kernels (`-16k`). Symbol CRC compatibility is unproven until runtime verification on the exact kernel release. |
| `6.12.ko.sh` | `444,502 B` | `328,568 B` | 64-bit AArch64 (`arm64-v8a`) | `6.12.76-4k-gae4e2f4f997e-dirty SMP preempt mod_unload modversions aarch64` | ARM64 `6.12.x` **`4k` page-size** kernels only. **Hard-blocked** on `16k` page-size kernels (`-16k`) and non-`arm64-v8a` devices. |

## Verification State Policy in `KernelEngine.kt`

- **`UNKNOWN`:** Kernel release, branch, or architecture is missing/unconfirmed — execution blocked.
- **`INCOMPATIBLE`:** Hard ABI, kernel branch, `16k` vs `4k` page-size, missing asset, or ELF `vermagic` mismatch — execution blocked.
- **`NOT_TESTED`:** Candidate branch/ABI match only (`abiAssurance = UNPROVEN_WITHOUT_LIVE_SYMVERS`) — **never auto-executed at boot**.
- **`EXACT_RELEASE_VERIFIED`:** Previously loaded and verified via `dmesg` proof on this exact `kernelVersion + architecture + payload SHA-256 + ELF vermagic`. Any kernel OTA update invalidates this proof back to `NOT_TESTED`.
