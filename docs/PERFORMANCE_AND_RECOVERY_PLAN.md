# PRIME LOADER v1.0.2 — Performance Measurement & Recovery Drill Procedure

> **Status:** `NOT RUN` — No physical Android devices are attached in the offline sandbox. Zero benchmark numbers are reported here; execute the exact commands below on target hardware and record observed values in `docs/RELEASE_REPORT.md`.

---

## 1. Repeatable Performance Measurement Commands

```bash
PKG="com.primemonir.loader"
ACT="com.primemonir.loader/.MainActivity"

# 1. Cold Startup Latency (repeat 5x, record median TotalTime & WaitTime)
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT"

# 2. Warm Startup Latency (background via HOME key, then relaunch)
adb shell input keyevent KEYCODE_HOME
sleep 1
adb shell am start -W -n "$ACT"

# 3. Memory Footprint (PSS Total, Native Heap, Graphics) after 60s idle & across all 5 tabs
adb shell dumpsys meminfo "$PKG" | head -n 35

# 4. CPU Usage & Background Idle Activity (verify 0% continuous render when screen is idle)
adb shell top -b -n 3 -d 2 | grep "$PKG"

# 5. Battery & Wakeup Attribution (after 30m idle)
adb shell dumpsys batterystats --charged "$PKG" | head -n 40

# 6. Log Buffer Growth Verification
#    Trigger 400+ log entries -> verify Runtime Console stays capped at user `logBufferLimit` (100/250/500)
#    and `prime_state_history.json` stays capped at 120 entries.

# 7. Root Command Latency
#    Use Tools -> Root Speed & Latency Benchmark on device and record su/dmesg/pre-flight ms.
```

## 2. Recovery & Fault-Injection Drills (To Execute on Physical Device)

| Drill | Fault Injected | Expected Safe Recovery Behavior | Status |
| :--- | :--- | :--- | :---: |
| **R1** | Cancel OTA download mid-transfer | Coroutine cancels immediately; `cacheDir/prime_loader_update.apk` deleted; UI resets cleanly | `NOT RUN` |
| **R2** | Hanging root command (`sleep 30`) | `RootShellManager.runBoundedProcess` times out (`exit=124`, `timedOut=true`), destroys subprocess cleanly | `NOT RUN` |
| **R3** | Apply verification failure (read-only / clamped sysctl) | `SafeChangeManager` marks `APPLY_UNVERIFIED`, executes compensating rollback, records full history | `NOT RUN` |
| **R4** | Failed rollback verification | `SafeChangeManager` records `ROLLBACK_FAILED`, keeps change active for retry, never falsely claims success | `NOT RUN` |
| **R5** | Slow boot (exceeds Guardian timeout once) | `99_prime_boot_confirm.sh` logs slow boot, retains counter, does **NOT** quarantine or auto-reboot | `NOT RUN` |
| **R6** | Missing / revoked root permission | Root Guard gate blocks privileged writes, Safe Preview remains usable without crash | `NOT RUN` |
| **R7** | Corrupt / Zip-Slip / tampered `.plmod` | `ModuleTrustManager` rejects before CLI invocation and deletes staged temp file | `NOT RUN` |
| **R8** | Uninstall & cleanup | Uninstalling app clears private DataStore, `noBackupFilesDir`, and cache; Guardian uninstall removes `/data/adb` hooks cleanly | `NOT RUN` |
