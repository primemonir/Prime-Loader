# PRIME LOADER v1.0.2 — Universal Root Compatibility Matrix & Real-Device Test Plan

> **Strict Honesty Policy:** Zero physical devices have been tested on `v1.0.2` in the authoring sandbox. Every row below starts as `NOT RUN` / `NOT_TESTED`. No device or root manager may be claimed verified until real device logs, screenshots, or command outputs are attached.

---

## 1. Universal Root Manager Compatibility Matrix (Target Coverage)

| Root Manager | Adapter Class (`UniversalRootAdapter`) | Detection Basis (`RootShellManager`) | Module CLI | `/data/adb` Boot Hooks | Current Verification Status |
| :--- | :--- | :--- | :--- | :---: | :---: |
| **Rootless (No Root)** | `GenericOrNoneAdapter (NONE)` | `uid != 0` / no `su` | `UNSUPPORTED` | `UNSUPPORTED` | `NOT_TESTED` |
| **Magisk (26–28+)** | `MagiskFamilyAdapter` | `su -v` / `/data/adb/magisk` / `magisk -v` | `magisk --install-module` | Supported by design | `NOT_TESTED` |
| **Magisk Delta / Kitsune Mask** | `MagiskFamilyAdapter` | `su -v` (`delta`/`kitsune`) or `io.github.huskydg.magisk` | `magisk --install-module` | Supported by design | `NOT_TESTED` |
| **KernelSU (GKI / LKM)** | `KernelSuFamilyAdapter` | `su -v` / `/data/adb/ksu` / `/data/adb/ksud` / `/sys/module/kernelsu` | `/data/adb/ksud module install` | Supported by design | `NOT_TESTED` |
| **KernelSU Next** | `KernelSuFamilyAdapter` | `com.rifsxd.ksunext` or `su -v`/`ksud -V` matching `next` | `/data/adb/ksud module install` | Supported by design | `NOT_TESTED` |
| **APatch** | `APatchAdapter` | `su -v` / `/data/adb/ap` / `/data/adb/apd` | `/data/adb/apd module install` | Supported by design | `NOT_TESTED` |
| **Generic `uid=0` `su`** | `GenericOrNoneAdapter` | `id -u == 0` fallback | `UNSUPPORTED` | `UNSUPPORTED` | `NOT_TESTED` |

### Target Device Configuration Matrix (To Record During Gate G6)

| Device Model | Android / API | Kernel Release & Page Size | ABI | Root Manager & Version | Status | Failures / Unsupported Capabilities |
| :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| *(Pending Device #1)* | Android 15 (API 35) | `6.6.x` (`4k` or `16k`) | `arm64-v8a` | KernelSU Next *(ver)* | `NOT RUN` | *(Attach actual findings)* |
| *(Pending Device #2)* | Android 14 (API 34) | `6.1.x` (`4k`) | `arm64-v8a` | Magisk *(ver)* | `NOT RUN` | *(Attach actual findings)* |
| *(Pending Device #3)* | Android 13 (API 33) | `5.15.x` (`4k`) | `arm64-v8a` | APatch / Magisk Delta | `NOT RUN` | *(Attach actual findings)* |
| *(Pending Device #4)* | Android 12 or lower | `5.10.x` or vendor | `arm64-v8a` | Rootless (Safe Preview) | `NOT RUN` | *(Attach actual findings)* |

---

## 2. Reproducible 17-Scenario Real-Device Test Plan

| ID | Scenario | Preconditions | Exact Steps | Expected Result | Actual Result | Evidence Required | Pass/Fail Criteria |
| :-: | :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| **T01** | Rootless Install & Startup | Unrooted Android 8–15 device | Install `PrimeLoader-v1.0.2-universal.apk`; launch app; tap **Safe Preview** | Native splash -> structural reveal -> Root Guard screen -> Safe Preview opens without crash; capabilities report `PERMISSION_DENIED` | `NOT RUN` | Screen recording + `logcat` | Zero crashes; no false `SUPPORTED` claims |
| **T02** | Root Grant & Denial | Rooted device with prompt enabled | Deny root prompt once -> observe Root Guard (`PERMISSION_DENIED`); grant root -> tap **Request Root Access** | Denies cleanly without crash; grants and probes `uid=0`, kernel, SELinux & capabilities on retry | `NOT RUN` | Screenshots + Runtime Console log | Accurate failure state + clean recovery |
| **T03** | Magisk Validation | Magisk-rooted device | Open Home, Device, Modules, Tools; verify `RMGR=Magisk`, `CapabilityRegistry`, `/data/adb/modules` | Accurate Magisk version, non-destructive capabilities, module list populated | `NOT RUN` | Device Audit export `.txt` | Zero false-positive writable flags |
| **T04** | Magisk Delta / Kitsune | Magisk Delta / Kitsune device | Open app; check Device Audit & Root Manager label | Reports `Magisk Delta`; `MagiskFamilyAdapter` selected | `NOT RUN` | Device Audit export `.txt` | Accurate backend classification |
| **T05** | KernelSU (Standard) | KernelSU device | Open app; verify detection, `ksud` CLI capability, `/data/adb/modules` | Reports `KernelSU` and `/data/adb/ksud` | `NOT RUN` | Device Audit export `.txt` | Accurate manager + CLI path |
| **T06** | KernelSU Next | KernelSU Next device | Open app; check Permanent vs Temporary/LKM detection & capabilities | Reports `KernelSU Next`, persistence type, real GPU (`GLES`) & uptime | `NOT RUN` | Device Audit export `.txt` + screenshot | Zero `0s` uptime / `GPU: meow` regressions |
| **T07** | APatch | APatch device | Open app; verify `APatch` detection & `/data/adb/apd` CLI | Reports `APatch` and `/data/adb/apd` | `NOT RUN` | Device Audit export `.txt` | Accurate manager + CLI path |
| **T08** | Upgrade `v1.0.1 -> v1.0.2` | Official permanent-signed `v1.0.1` installed with saved settings | Install permanent-signed `v1.0.2` over `v1.0.1` (ADB or OTA) | In-place upgrade succeeds with zero `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; preferences preserved | `NOT RUN` | `pm dump com.primemonir.loader` + screenshot | `versionCode=102`, settings preserved |
| **T09** | Config JSON Migration (`v1 -> v2`) | Legacy `schema: 1` `prime_loader_config.json` in `/sdcard/Download` | Settings -> Maintenance -> **Restore JSON** | Migrates `v1 -> v2`, maps `PLATINUM -> SLATE`, keeps per-op boot opt-ins `false` | `NOT RUN` | Runtime Console log + settings screenshot | No crash; boot opt-ins remain OFF |
| **T10** | OTA Verification & Interruption | Test release with missing/bad `.sha256` & valid release | 1) Test missing/bad checksum; 2) Cancel download mid-stream; 3) Verify temp cleanup | Missing/bad checksum rejected; cancellation clears cache APK & resets UI state | `NOT RUN` | Runtime Console log + `ls cacheDir` | Fails closed; zero leftover `.apk` |
| **T11** | Safe Change Manager Snapshot / Apply / Rollback | Rooted device with writable `vm.swappiness` | Toggle VM Memory Optimizer ON -> verify `/proc/sys/vm/swappiness` -> tap **Undo** in Tools | Snapshots original value (e.g. `60`), verifies `30`, rollback verifies return to `60`, history retains both entries | `NOT RUN` | `cat /proc/sys/vm/swappiness` before/after + history screenshot | Both apply & rollback independently verified |
| **T12** | Module Trust (`.plmod` & Standard ZIP) | Unsigned `.zip`, Zip-Slip `.zip`, and signed `.plmod` | Attempt flash with Review-Only OFF -> then Review-Only ON | Unsigned `.zip` rejected by default; Zip-Slip always rejected; Review-Only clearly labels `UNVERIFIED_REVIEW_ONLY` | `NOT RUN` | Modal screenshots + Console log | Default-reject enforced; script warning visible |
| **T13** | Boot Automation Default-Off | Fresh install or migrated settings | Inspect Settings -> Boot Automation; reboot device | Master switch & all 4 per-op opt-ins OFF by default; nothing executes on boot | `NOT RUN` | Screenshot + post-reboot `logcat` | Zero unauthorized boot execution |
| **T14** | Bootloop Guardian Conservative Behavior | Rooted device with `/data/adb` | Arm Guardian -> reboot normally -> inspect `boot_count`, `lkg_modules.txt`, `rescue.log` | `boot_count` resets to `0`, `last_healthy.txt` updates, no forced reboot, user-disabled modules untouched | `NOT RUN` | `cat /data/adb/prime_bootguard/*` | Idempotent state; original module states intact |
| **T15** | Restart & Crash Recovery | Active session with logs & pending state | Force-stop app -> relaunch -> verify state restoration | App relaunches cleanly, re-probes environment, preserves persisted history | `NOT RUN` | Screen recording | Clean recovery, zero ANR |
| **T16** | Accessibility, Themes & 6 Languages | Physical device | Test Day/Night/AMOLED, all 6 languages (`ar` RTL), TalkBack focus, `ANIMATOR_DURATION_SCALE=0` | Readable contrast, clean RTL layout, TalkBack reads emblem descriptions, reduced motion skips reveal | `NOT RUN` | Screenshots (Day/Night/RTL) | Zero overlap, clipping, or broken nav |
| **T17** | Launcher Icon & Splash Rendering | Android 12–15 launcher (circle/squircle/themed icons) | Inspect home screen icon, Material You themed monochrome icon, cold launch splash | Crisp interlocking `P` emblem inside safe zone; smooth OS splash -> reveal -> Home | `NOT RUN` | Launcher screenshots + cold-start recording | Zero clipping or visual distortion |
