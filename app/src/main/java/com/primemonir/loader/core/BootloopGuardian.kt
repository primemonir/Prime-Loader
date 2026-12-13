package com.primemonir.loader.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Prime Bootloop Guardian — 6-Layer System-Level Root Bootloop Protection:
 *  Layer 1: /data/adb/post-fs-data.d/00_prime_bootguard.sh (Early-boot counter + threshold guard)
 *  Layer 2: /data/adb/service.d/99_prime_boot_confirm.sh (Late-boot completion & bootanim watchdog)
 *  Layer 3: Smart LKG (Last-Known-Good) Diff Quarantine — disables newly added modules first
 *  Layer 4: Optional Hardware Volume-Down Panic Safe-Boot trigger (bounded 2s window)
 *  Layer 5: Module Whitelist protection (never auto-disables critical whitelisted modules in stage 1)
 *  Layer 6: Integrated Rescue Audit Log & 1-Tap Quarantine Recovery
 */
object BootloopGuardian {

    private const val GUARD_DIR = "/data/adb/prime_bootguard"
    private const val CONFIG_FILE = "$GUARD_DIR/config.env"
    private const val COUNT_FILE = "$GUARD_DIR/boot_count"
    private const val LKG_FILE = "$GUARD_DIR/lkg_modules.txt"
    private const val WHITELIST_FILE = "$GUARD_DIR/whitelist.txt"
    private const val QUARANTINE_FILE = "$GUARD_DIR/quarantined.txt"
    private const val LAST_GOOD_FILE = "$GUARD_DIR/last_healthy.txt"
    private const val RESCUE_LOG = "$GUARD_DIR/rescue.log"

    private const val POST_FS_SCRIPT = "/data/adb/post-fs-data.d/00_prime_bootguard.sh"
    private const val SERVICE_SCRIPT = "/data/adb/service.d/99_prime_boot_confirm.sh"

    suspend fun readStatus(): BootloopGuardianStatus = withContext(Dispatchers.IO) {
        val probe = buildString {
            appendLine("PFS=0; [ -x '$POST_FS_SCRIPT' ] && PFS=1")
            appendLine("SRV=0; [ -x '$SERVICE_SCRIPT' ] && SRV=1")
            appendLine("echo \"PFS=\$PFS\"")
            appendLine("echo \"SRV=\$SRV\"")
            appendLine("echo \"CNT=\$(cat '$COUNT_FILE' 2>/dev/null || echo 0)\"")
            appendLine("echo \"LGOOD=\$(cat '$LAST_GOOD_FILE' 2>/dev/null || echo 'Not recorded')\"")
            appendLine("echo \"LKG_CNT=\$(wc -l < '$LKG_FILE' 2>/dev/null || echo 0)\"")
            appendLine("if [ -f '$CONFIG_FILE' ]; then cat '$CONFIG_FILE'; fi")
            appendLine("echo '---WL_START---'; cat '$WHITELIST_FILE' 2>/dev/null; echo '---WL_END---'")
            appendLine("echo '---QR_START---'; cat '$QUARANTINE_FILE' 2>/dev/null; echo '---QR_END---'")
            appendLine("echo '---LOG_START---'; tail -n 14 '$RESCUE_LOG' 2>/dev/null; echo '---LOG_END---'")
        }
        val (_, lines) = RootShellManager.runDirectSuCommand(probe)

        var pfs = false
        var srv = false
        var cnt = 0
        var lgood = "Not recorded"
        var lkgCnt = 0
        var threshold = 2
        var timeout = 95
        var smartLkg = true
        var volPanic = false
        val wl = mutableListOf<String>()
        val qr = mutableListOf<String>()
        val logs = mutableListOf<String>()

        var section = ""
        lines.forEach { raw ->
            val l = raw.trim()
            when (l) {
                "---WL_START---" -> { section = "WL"; return@forEach }
                "---WL_END---", "---QR_END---", "---LOG_END---" -> { section = ""; return@forEach }
                "---QR_START---" -> { section = "QR"; return@forEach }
                "---LOG_START---" -> { section = "LOG"; return@forEach }
            }
            when (section) {
                "WL" -> if (l.isNotBlank()) wl.add(l)
                "QR" -> if (l.isNotBlank()) qr.add(l)
                "LOG" -> if (l.isNotBlank()) logs.add(l)
                else -> when {
                    l.startsWith("PFS=") -> pfs = l.endsWith("1")
                    l.startsWith("SRV=") -> srv = l.endsWith("1")
                    l.startsWith("CNT=") -> cnt = l.removePrefix("CNT=").toIntOrNull() ?: 0
                    l.startsWith("LGOOD=") -> lgood = l.removePrefix("LGOOD=").ifBlank { "Not recorded" }
                    l.startsWith("LKG_CNT=") -> lkgCnt = l.removePrefix("LKG_CNT=").trim().toIntOrNull() ?: 0
                    l.startsWith("THRESHOLD=") -> threshold = (l.removePrefix("THRESHOLD=").toIntOrNull() ?: 2).coerceIn(2, 4)
                    l.startsWith("BOOT_TIMEOUT=") -> timeout = (l.removePrefix("BOOT_TIMEOUT=").toIntOrNull() ?: 95).coerceIn(60, 180)
                    l.startsWith("SMART_LKG_DIFF=") -> smartLkg = l.endsWith("1")
                    l.startsWith("VOL_DOWN_PANIC=") -> volPanic = l.endsWith("1")
                }
            }
        }

        val installed = pfs && srv
        val summary = when {
            installed && qr.isNotEmpty() -> "ACTIVE • ${qr.size} module(s) quarantined after rescue"
            installed -> "ARMED • post-fs-data + service.d (threshold=$threshold, timeout=${timeout}s)"
            pfs || srv -> "PARTIAL • Re-install Guardian to restore both boot hooks"
            else -> "NOT INSTALLED • Tap Install to arm 6-layer bootloop protection"
        }

        BootloopGuardianStatus(
            installed = installed,
            postFsDataActive = pfs,
            serviceWatchdogActive = srv,
            failureThreshold = threshold,
            bootTimeoutSec = timeout,
            smartLkgDiffEnabled = smartLkg,
            volumeDownPanicEnabled = volPanic,
            currentBootCounter = cnt,
            lastHealthyBootTime = lgood,
            lkgSnapshotCount = lkgCnt,
            whitelistedModules = wl,
            quarantinedModules = qr,
            recentRescueLogs = logs,
            statusSummary = summary
        )
    }

    suspend fun installOrUpdate(
        threshold: Int = 2,
        bootTimeoutSec: Int = 95,
        smartLkgDiff: Boolean = true,
        volumeDownPanic: Boolean = false
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val safeThresh = threshold.coerceIn(2, 4)
        val safeTimeout = bootTimeoutSec.coerceIn(60, 180)
        val smartFlag = if (smartLkgDiff) 1 else 0
        val volFlag = if (volumeDownPanic) 1 else 0

        val postFsBody = """
#!/system/bin/sh
# Prime Bootloop Guardian — Layer 1 (Early post-fs-data.d guard)
GUARD_DIR="$GUARD_DIR"
CFG="$CONFIG_FILE"
CNT_FILE="$COUNT_FILE"
LKG_FILE="$LKG_FILE"
WL_FILE="$WHITELIST_FILE"
QR_FILE="$QUARANTINE_FILE"
LOG_FILE="$RESCUE_LOG"
MOD_DIR="/data/adb/modules"

mkdir -p "${'$'}GUARD_DIR" 2>/dev/null
THRESHOLD=2
SMART_LKG_DIFF=1
VOL_DOWN_PANIC=0
[ -f "${'$'}CFG" ] && . "${'$'}CFG"

log_msg() {
  echo "[${'$'}(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null || echo boot)] ${'$'}1" >> "${'$'}LOG_FILE" 2>/dev/null
}

is_whitelisted() {
  [ -f "${'$'}WL_FILE" ] && grep -Fxq "${'$'}1" "${'$'}WL_FILE" 2>/dev/null
}

disable_modules_smart() {
  REASON="${'$'}1"
  FORCE_ALL="${'$'}2"
  DISABLED_ANY=0
  [ -d "${'$'}MOD_DIR" ] || return 0

  if [ "${'$'}FORCE_ALL" != "1" ] && [ "${'$'}SMART_LKG_DIFF" = "1" ] && [ -s "${'$'}LKG_FILE" ]; then
    for d in "${'$'}MOD_DIR"/*; do
      [ -d "${'$'}d" ] || continue
      ID="${'$'}(basename "${'$'}d")"
      [ -f "${'$'}d/disable" ] && continue
      is_whitelisted "${'$'}ID" && continue
      if ! grep -Fxq "${'$'}ID" "${'$'}LKG_FILE" 2>/dev/null; then
        touch "${'$'}d/disable" 2>/dev/null
        echo "${'$'}ID" >> "${'$'}QR_FILE" 2>/dev/null
        DISABLED_ANY=1
        log_msg "LKG-DIFF QUARANTINE (${'$'}REASON): disabled new module '${'$'}ID'"
      fi
    done
  fi

  if [ "${'$'}DISABLED_ANY" = "0" ] || [ "${'$'}FORCE_ALL" = "1" ]; then
    for d in "${'$'}MOD_DIR"/*; do
      [ -d "${'$'}d" ] || continue
      ID="${'$'}(basename "${'$'}d")"
      [ -f "${'$'}d/disable" ] && continue
      if [ "${'$'}FORCE_ALL" != "1" ] && is_whitelisted "${'$'}ID"; then continue; fi
      touch "${'$'}d/disable" 2>/dev/null
      echo "${'$'}ID" >> "${'$'}QR_FILE" 2>/dev/null
      DISABLED_ANY=1
      log_msg "SAFE-MODE RESCUE (${'$'}REASON): disabled module '${'$'}ID'"
    done
  fi
}

# Optional Layer 4: Bounded 2-second Volume-Down Panic Safe-Boot trigger
if [ "${'$'}VOL_DOWN_PANIC" = "1" ] && command -v getevent >/dev/null 2>&1; then
  if timeout 2 getevent -lq 2>/dev/null | grep -Fq "KEY_VOLUMEDOWN       DOWN"; then
    log_msg "VOLUME-DOWN PANIC TRIGGERED! Disabling all non-core modules..."
    disable_modules_smart "vol_down_panic" "1"
    echo "0" > "${'$'}CNT_FILE" 2>/dev/null
    exit 0
  fi
fi

CUR_CNT="${'$'}(cat "${'$'}CNT_FILE" 2>/dev/null | tr -cd '0-9')"
[ -z "${'$'}CUR_CNT" ] && CUR_CNT=0
NEW_CNT=${'$'}((CUR_CNT + 1))
echo "${'$'}NEW_CNT" > "${'$'}CNT_FILE" 2>/dev/null

if [ "${'$'}NEW_CNT" -ge "${'$'}THRESHOLD" ]; then
  log_msg "BOOTLOOP DETECTED (incomplete boot #${'$'}NEW_CNT >= ${'$'}THRESHOLD). Triggering module rescue!"
  if [ "${'$'}NEW_CNT" -gt "${'$'}THRESHOLD" ]; then
    disable_modules_smart "boot_fail_${'$'}NEW_CNT" "1"
  else
    disable_modules_smart "boot_fail_${'$'}NEW_CNT" "0"
  fi
  echo "0" > "${'$'}CNT_FILE" 2>/dev/null
  sync 2>/dev/null || true
fi
exit 0
        """.trimIndent()

        val serviceBody = """
#!/system/bin/sh
# Prime Bootloop Guardian — Layer 2 (Late-boot completion & bootanim watchdog)
GUARD_DIR="$GUARD_DIR"
CFG="$CONFIG_FILE"
CNT_FILE="$COUNT_FILE"
LKG_FILE="$LKG_FILE"
LAST_GOOD="$LAST_GOOD_FILE"
WL_FILE="$WHITELIST_FILE"
QR_FILE="$QUARANTINE_FILE"
LOG_FILE="$RESCUE_LOG"
MOD_DIR="/data/adb/modules"

BOOT_TIMEOUT=95
SMART_LKG_DIFF=1
[ -f "${'$'}CFG" ] && . "${'$'}CFG"

(
  ELAPSED=0
  HEALTHY=0
  while [ "${'$'}ELAPSED" -lt "${'$'}BOOT_TIMEOUT" ]; do
    BC="${'$'}(getprop sys.boot_completed 2>/dev/null)"
    BA="${'$'}(getprop init.svc.bootanim 2>/dev/null)"
    if [ "${'$'}BC" = "1" ] && ([ "${'$'}BA" = "stopped" ] || [ -z "${'$'}BA" ]); then
      HEALTHY=1
      break
    fi
    sleep 3
    ELAPSED=${'$'}((ELAPSED + 3))
  done

  if [ "${'$'}HEALTHY" = "1" ]; then
    echo "0" > "${'$'}CNT_FILE" 2>/dev/null
    date '+%Y-%m-%d %H:%M:%S' > "${'$'}LAST_GOOD" 2>/dev/null
    # Snapshot Last-Known-Good (LKG) enabled modules
    if [ -d "${'$'}MOD_DIR" ]; then
      : > "${'$'}LKG_FILE.tmp" 2>/dev/null
      for d in "${'$'}MOD_DIR"/*; do
        [ -d "${'$'}d" ] || continue
        [ -f "${'$'}d/disable" ] && continue
        basename "${'$'}d" >> "${'$'}LKG_FILE.tmp" 2>/dev/null
      done
      mv "${'$'}LKG_FILE.tmp" "${'$'}LKG_FILE" 2>/dev/null
    fi
  else
    echo "[${'$'}(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null || echo boot)] SOFT-BOOTLOOP TIMEOUT (${'$'}BOOT_TIMEOUT s) — disabling modules & rebooting safely" >> "${'$'}LOG_FILE" 2>/dev/null
    if [ -d "${'$'}MOD_DIR" ]; then
      for d in "${'$'}MOD_DIR"/*; do
        [ -d "${'$'}d" ] || continue
        ID="${'$'}(basename "${'$'}d")"
        [ -f "${'$'}d/disable" ] && continue
        if [ -f "${'$'}WL_FILE" ] && grep -Fxq "${'$'}ID" "${'$'}WL_FILE" 2>/dev/null; then continue; fi
        touch "${'$'}d/disable" 2>/dev/null
        echo "${'$'}ID" >> "${'$'}QR_FILE" 2>/dev/null
      done
    fi
    echo "0" > "${'$'}CNT_FILE" 2>/dev/null
    sync 2>/dev/null || true
    reboot 2>/dev/null || svc power reboot 2>/dev/null
  fi
) >/dev/null 2>&1 &
exit 0
        """.trimIndent()

        val installCmd = buildString {
            appendLine("mkdir -p '$GUARD_DIR' /data/adb/post-fs-data.d /data/adb/service.d")
            appendLine("cat <<'__PRIME_CFG__' > '$CONFIG_FILE'")
            appendLine("THRESHOLD=$safeThresh")
            appendLine("BOOT_TIMEOUT=$safeTimeout")
            appendLine("SMART_LKG_DIFF=$smartFlag")
            appendLine("VOL_DOWN_PANIC=$volFlag")
            appendLine("__PRIME_CFG__")
            appendLine("cat <<'__PRIME_PFS__' > '$POST_FS_SCRIPT'")
            appendLine(postFsBody)
            appendLine("__PRIME_PFS__")
            appendLine("cat <<'__PRIME_SRV__' > '$SERVICE_SCRIPT'")
            appendLine(serviceBody)
            appendLine("__PRIME_SRV__")
            appendLine("chmod 755 '$POST_FS_SCRIPT' '$SERVICE_SCRIPT'")
            appendLine("echo '0' > '$COUNT_FILE'")
            appendLine("touch '$WHITELIST_FILE' '$QUARANTINE_FILE' '$RESCUE_LOG'")
            // Immediately capture current enabled modules as initial LKG snapshot
            appendLine("if [ -d /data/adb/modules ]; then : > '$LKG_FILE'; for d in /data/adb/modules/*; do [ -d \"\$d\" ] && [ ! -f \"\$d/disable\" ] && basename \"\$d\" >> '$LKG_FILE'; done; fi")
            appendLine("date '+%Y-%m-%d %H:%M:%S' > '$LAST_GOOD_FILE'")
            appendLine("echo \"[\$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)] Prime Bootloop Guardian armed (threshold=$safeThresh, timeout=${safeTimeout}s, LKG=$smartFlag, VolPanic=$volFlag)\" >> '$RESCUE_LOG'")
            appendLine("[ -x '$POST_FS_SCRIPT' ] && [ -x '$SERVICE_SCRIPT' ] && echo 'GUARD_OK'")
        }

        val (code, out) = RootShellManager.runDirectSuCommand(installCmd)
        if (code == 0 && out.any { it.trim() == "GUARD_OK" }) {
            true to "Prime Bootloop Guardian armed in /data/adb/post-fs-data.d & service.d."
        } else {
            false to "Guardian install failed: ${out.takeLast(3).joinToString(" ")}"
        }
    }

    suspend fun toggleWhitelist(moduleId: String, whitelist: Boolean): Boolean = withContext(Dispatchers.IO) {
        val safe = moduleId.replace(Regex("[^a-zA-Z0-9._-]"), "")
        if (safe.isBlank()) return@withContext false
        val cmd = if (whitelist) {
            "mkdir -p '$GUARD_DIR' && touch '$WHITELIST_FILE' && (grep -Fxq '$safe' '$WHITELIST_FILE' || echo '$safe' >> '$WHITELIST_FILE')"
        } else {
            "[ -f '$WHITELIST_FILE' ] && grep -Fxv '$safe' '$WHITELIST_FILE' > '$WHITELIST_FILE.tmp' && mv '$WHITELIST_FILE.tmp' '$WHITELIST_FILE' || true"
        }
        RootShellManager.runDirectSuCommand(cmd).first == 0
    }

    suspend fun saveCurrentAsLkg(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cmd = "mkdir -p '$GUARD_DIR' && : > '$LKG_FILE' && for d in /data/adb/modules/*; do [ -d \"\$d\" ] && [ ! -f \"\$d/disable\" ] && basename \"\$d\" >> '$LKG_FILE'; done && echo '0' > '$COUNT_FILE' && wc -l < '$LKG_FILE'"
        val (code, out) = RootShellManager.runDirectSuCommand(cmd)
        val cnt = out.lastOrNull()?.trim()?.toIntOrNull() ?: 0
        if (code == 0) true to "Saved Last-Known-Good snapshot ($cnt active module(s)) & reset counter."
        else false to "Failed to snapshot LKG modules."
    }

    suspend fun restoreQuarantinedModules(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cmd = "if [ -s '$QUARANTINE_FILE' ]; then while IFS= read -r m; do [ -n \"\$m\" ] && rm -f \"/data/adb/modules/\$m/disable\"; done < '$QUARANTINE_FILE'; : > '$QUARANTINE_FILE'; fi; echo '0' > '$COUNT_FILE'"
        val (code, _) = RootShellManager.runDirectSuCommand(cmd)
        if (code == 0) true to "Re-enabled quarantined modules (reboot to apply)."
        else false to "Failed to restore quarantined modules."
    }

    suspend fun clearRescueLogs(): Boolean = withContext(Dispatchers.IO) {
        RootShellManager.runDirectSuCommand(": > '$RESCUE_LOG' 2>/dev/null; echo '0' > '$COUNT_FILE' 2>/dev/null").first == 0
    }

    suspend fun uninstall(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val (code, _) = RootShellManager.runDirectSuCommand("rm -f '$POST_FS_SCRIPT' '$SERVICE_SCRIPT' && rm -rf '$GUARD_DIR'")
        if (code == 0) true to "Prime Bootloop Guardian cleanly removed from /data/adb."
        else false to "Uninstall encountered an error."
    }
}
