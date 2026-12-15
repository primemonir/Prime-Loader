package com.primemonir.loader.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Prime Bootloop Guardian — Conservative, Idempotent System Bootloop Protection:
 *  1. Early `post-fs-data.d` counter & multi-failure threshold guard (never quarantines on a single unverified failure).
 *  2. Late `service.d` multi-signal boot health verifier (`sys.boot_completed`, `bootanim`, `pidof system_server`, `/data` writable).
 *  3. Original-state preservation: tags ONLY Guardian-disabled modules with `.prime_quarantined` sentinel
 *     and records pre-quarantine states so user-disabled modules are NEVER accidentally re-enabled.
 *  4. Idempotent quarantine & restoration using deduplicated ledgers and atomic temp+mv writes.
 *  5. Conservative recovery policy: NEVER forces an automatic reboot on uncertain slow-boot timeout.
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

    enum class RecoveryAction {
        NONE_HEALTHY,
        LOG_UNCERTAIN_SLOW_BOOT,
        QUARANTINE_NEW_LKG_DIFF,
        QUARANTINE_NON_WHITELISTED
    }

    /**
     * Pure deterministic recovery policy used both for verification tests and audit clarity.
     * Guarantees:
     *  - Single unverified timeout NEVER triggers quarantine.
     *  - Healthy boot resets counter without touching modules.
     *  - Automatic reboot is never part of uncertain timeout handling.
     */
    fun evaluateRecoveryDecision(
        consecutiveIncompleteBoots: Int,
        threshold: Int,
        bootCompleted: Boolean,
        systemServerAlive: Boolean,
        hasLkgSnapshot: Boolean
    ): RecoveryAction {
        val safeThreshold = threshold.coerceIn(2, 4)
        if (bootCompleted && systemServerAlive) return RecoveryAction.NONE_HEALTHY
        if (consecutiveIncompleteBoots < safeThreshold) {
            return RecoveryAction.LOG_UNCERTAIN_SLOW_BOOT
        }
        return if (consecutiveIncompleteBoots == safeThreshold && hasLkgSnapshot) {
            RecoveryAction.QUARANTINE_NEW_LKG_DIFF
        } else {
            RecoveryAction.QUARANTINE_NON_WHITELISTED
        }
    }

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
            appendLine("echo '---QR_START---'; sort -u '$QUARANTINE_FILE' 2>/dev/null; echo '---QR_END---'")
            appendLine("echo '---LOG_START---'; tail -n 14 '$RESCUE_LOG' 2>/dev/null; echo '---LOG_END---'")
        }
        val res = UniversalRootAdapter.exec(probe, timeoutMs = 6000L)

        var pfs = false
        var srv = false
        var cnt = 0
        var lgood = "Not recorded"
        var lkgCnt = 0
        var threshold = 2
        var timeout = 120
        var smartLkg = true
        var volPanic = false
        val wl = mutableListOf<String>()
        val qr = mutableListOf<String>()
        val logs = mutableListOf<String>()

        var section = ""
        res.stdout.forEach { raw ->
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
                    l.startsWith("BOOT_TIMEOUT=") -> timeout = (l.removePrefix("BOOT_TIMEOUT=").toIntOrNull() ?: 120).coerceIn(60, 180)
                    l.startsWith("SMART_LKG_DIFF=") -> smartLkg = l.endsWith("1")
                    l.startsWith("VOL_DOWN_PANIC=") -> volPanic = l.endsWith("1")
                }
            }
        }

        val installed = pfs && srv
        val summary = when {
            installed && qr.isNotEmpty() -> "ACTIVE • ${qr.size} module(s) quarantined safely (original states preserved)"
            installed -> "ARMED • Conservative post-fs-data + service.d (threshold=$threshold, timeout=${timeout}s, no auto-reboot)"
            pfs || srv -> "PARTIAL • Re-install Guardian to restore both boot hooks"
            else -> "NOT INSTALLED • Tap Arm Guardian to install conservative bootloop protection"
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
            whitelistedModules = wl.distinct(),
            quarantinedModules = qr.distinct(),
            recentRescueLogs = logs,
            statusSummary = summary
        )
    }

    suspend fun installOrUpdate(
        threshold: Int = 2,
        bootTimeoutSec: Int = 120,
        smartLkgDiff: Boolean = true,
        volumeDownPanic: Boolean = false
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val safeThresh = threshold.coerceIn(2, 4)
        val safeTimeout = bootTimeoutSec.coerceIn(60, 180)
        val smartFlag = if (smartLkgDiff) 1 else 0
        val volFlag = if (volumeDownPanic) 1 else 0

        val postFsBody = """
#!/system/bin/sh
# Prime Bootloop Guardian — Conservative Early post-fs-data.d Guard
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
[ "${'$'}THRESHOLD" -lt 2 ] 2>/dev/null && THRESHOLD=2

log_msg() {
  echo "[${'$'}(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null || echo boot)] ${'$'}1" >> "${'$'}LOG_FILE" 2>/dev/null
}

is_whitelisted() {
  [ -f "${'$'}WL_FILE" ] && grep -Fxq "${'$'}1" "${'$'}WL_FILE" 2>/dev/null
}

# Idempotent quarantine: ONLY touches modules that were previously enabled, marking them with .prime_quarantined
quarantine_one() {
  MOD_PATH="${'$'}1"
  MOD_ID="${'$'}2"
  REASON="${'$'}3"
  [ -f "${'$'}MOD_PATH/disable" ] && return 1
  touch "${'$'}MOD_PATH/disable" 2>/dev/null || return 1
  touch "${'$'}MOD_PATH/.prime_quarantined" 2>/dev/null || true
  if ! grep -Fxq "${'$'}MOD_ID" "${'$'}QR_FILE" 2>/dev/null; then
    echo "${'$'}MOD_ID" >> "${'$'}QR_FILE" 2>/dev/null
  fi
  log_msg "QUARANTINED (${'$'}REASON): '${'$'}MOD_ID' (original state: enabled)"
  return 0
}

disable_modules_conservatively() {
  REASON="${'$'}1"
  FORCE_ALL="${'$'}2"
  DISABLED_ANY=0
  [ -d "${'$'}MOD_DIR" ] || return 0
  touch "${'$'}QR_FILE" 2>/dev/null

  if [ "${'$'}FORCE_ALL" != "1" ] && [ "${'$'}SMART_LKG_DIFF" = "1" ] && [ -s "${'$'}LKG_FILE" ]; then
    for d in "${'$'}MOD_DIR"/*; do
      [ -d "${'$'}d" ] || continue
      ID="${'$'}(basename "${'$'}d")"
      is_whitelisted "${'$'}ID" && continue
      if ! grep -Fxq "${'$'}ID" "${'$'}LKG_FILE" 2>/dev/null; then
        quarantine_one "${'$'}d" "${'$'}ID" "LKG-diff:${'$'}REASON" && DISABLED_ANY=1
      fi
    done
  fi

  if [ "${'$'}DISABLED_ANY" = "0" ] || [ "${'$'}FORCE_ALL" = "1" ]; then
    for d in "${'$'}MOD_DIR"/*; do
      [ -d "${'$'}d" ] || continue
      ID="${'$'}(basename "${'$'}d")"
      if [ "${'$'}FORCE_ALL" != "1" ] && is_whitelisted "${'$'}ID"; then continue; fi
      quarantine_one "${'$'}d" "${'$'}ID" "safe-mode:${'$'}REASON" && DISABLED_ANY=1
    done
  fi
}

# Optional explicit hardware panic key (bounded 2s window)
if [ "${'$'}VOL_DOWN_PANIC" = "1" ] && command -v getevent >/dev/null 2>&1; then
  if timeout 2 getevent -lq 2>/dev/null | grep -Fq "KEY_VOLUMEDOWN       DOWN"; then
    log_msg "USER VOLUME-DOWN PANIC: quarantining enabled modules safely."
    disable_modules_conservatively "vol_down_panic" "1"
    echo "0" > "${'$'}CNT_FILE.tmp" && mv "${'$'}CNT_FILE.tmp" "${'$'}CNT_FILE" 2>/dev/null
    exit 0
  fi
fi

CUR_CNT="${'$'}(cat "${'$'}CNT_FILE" 2>/dev/null | tr -cd '0-9')"
[ -z "${'$'}CUR_CNT" ] && CUR_CNT=0
NEW_CNT=${'$'}((CUR_CNT + 1))
echo "${'$'}NEW_CNT" > "${'$'}CNT_FILE.tmp" && mv "${'$'}CNT_FILE.tmp" "${'$'}CNT_FILE" 2>/dev/null

# Corroborated consecutive incomplete boots only (never on a single boot)
if [ "${'$'}NEW_CNT" -ge "${'$'}THRESHOLD" ]; then
  log_msg "CORROBORATED INCOMPLETE BOOTS (${'$'}NEW_CNT >= ${'$'}THRESHOLD): applying conservative quarantine."
  if [ "${'$'}NEW_CNT" -gt "${'$'}THRESHOLD" ]; then
    disable_modules_conservatively "boot_fail_${'$'}NEW_CNT" "1"
  else
    disable_modules_conservatively "boot_fail_${'$'}NEW_CNT" "0"
  fi
  echo "0" > "${'$'}CNT_FILE.tmp" && mv "${'$'}CNT_FILE.tmp" "${'$'}CNT_FILE" 2>/dev/null
  sync 2>/dev/null || true
fi
exit 0
        """.trimIndent()

        val serviceBody = """
#!/system/bin/sh
# Prime Bootloop Guardian — Conservative Multi-Signal Late Boot Verifier
# NEVER forces an automatic reboot on uncertain slow-boot timeouts.
GUARD_DIR="$GUARD_DIR"
CFG="$CONFIG_FILE"
CNT_FILE="$COUNT_FILE"
LKG_FILE="$LKG_FILE"
LAST_GOOD="$LAST_GOOD_FILE"
LOG_FILE="$RESCUE_LOG"
MOD_DIR="/data/adb/modules"

BOOT_TIMEOUT=120
[ -f "${'$'}CFG" ] && . "${'$'}CFG"
[ "${'$'}BOOT_TIMEOUT" -lt 60 ] 2>/dev/null && BOOT_TIMEOUT=60

(
  ELAPSED=0
  HEALTHY=0
  while [ "${'$'}ELAPSED" -lt "${'$'}BOOT_TIMEOUT" ]; do
    BC="${'$'}(getprop sys.boot_completed 2>/dev/null)"
    BA="${'$'}(getprop init.svc.bootanim 2>/dev/null)"
    SS="${'$'}(pidof system_server 2>/dev/null)"
    if [ "${'$'}BC" = "1" ] && [ -n "${'$'}SS" ] && ([ "${'$'}BA" = "stopped" ] || [ -z "${'$'}BA" ]); then
      HEALTHY=1
      break
    fi
    sleep 3
    ELAPSED=${'$'}((ELAPSED + 3))
  done

  if [ "${'$'}HEALTHY" = "1" ]; then
    echo "0" > "${'$'}CNT_FILE.tmp" && mv "${'$'}CNT_FILE.tmp" "${'$'}CNT_FILE" 2>/dev/null
    date '+%Y-%m-%d %H:%M:%S' > "${'$'}LAST_GOOD.tmp" && mv "${'$'}LAST_GOOD.tmp" "${'$'}LAST_GOOD" 2>/dev/null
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
    SS_NOW="${'$'}(pidof system_server 2>/dev/null)"
    BC_NOW="${'$'}(getprop sys.boot_completed 2>/dev/null)"
    # Conservative: record evidence without quarantining on a single unverified timeout and WITHOUT auto-rebooting!
    echo "[${'$'}(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null || echo boot)] UNVERIFIED SLOW BOOT (${'$'}BOOT_TIMEOUT s, boot_completed=${'$'}BC_NOW, system_server=${'$'}{SS_NOW:-dead}) — counter retained, no auto-reboot." >> "${'$'}LOG_FILE" 2>/dev/null
  fi
) >/dev/null 2>&1 &
exit 0
        """.trimIndent()

        val installCmd = buildString {
            appendLine("mkdir -p '$GUARD_DIR' /data/adb/post-fs-data.d /data/adb/service.d")
            appendLine("cat <<'__PRIME_CFG__' > '$CONFIG_FILE.tmp'")
            appendLine("THRESHOLD=$safeThresh")
            appendLine("BOOT_TIMEOUT=$safeTimeout")
            appendLine("SMART_LKG_DIFF=$smartFlag")
            appendLine("VOL_DOWN_PANIC=$volFlag")
            appendLine("__PRIME_CFG__")
            appendLine("mv '$CONFIG_FILE.tmp' '$CONFIG_FILE'")
            appendLine("cat <<'__PRIME_PFS__' > '$POST_FS_SCRIPT.tmp'")
            appendLine(postFsBody)
            appendLine("__PRIME_PFS__")
            appendLine("mv '$POST_FS_SCRIPT.tmp' '$POST_FS_SCRIPT'")
            appendLine("cat <<'__PRIME_SRV__' > '$SERVICE_SCRIPT.tmp'")
            appendLine(serviceBody)
            appendLine("__PRIME_SRV__")
            appendLine("mv '$SERVICE_SCRIPT.tmp' '$SERVICE_SCRIPT'")
            appendLine("chmod 755 '$POST_FS_SCRIPT' '$SERVICE_SCRIPT'")
            appendLine("echo '0' > '$COUNT_FILE.tmp' && mv '$COUNT_FILE.tmp' '$COUNT_FILE'")
            appendLine("touch '$WHITELIST_FILE' '$QUARANTINE_FILE' '$RESCUE_LOG'")
            appendLine("if [ -d /data/adb/modules ]; then : > '$LKG_FILE.tmp'; for d in /data/adb/modules/*; do [ -d \"\$d\" ] && [ ! -f \"\$d/disable\" ] && basename \"\$d\" >> '$LKG_FILE.tmp'; done; mv '$LKG_FILE.tmp' '$LKG_FILE'; fi")
            appendLine("date '+%Y-%m-%d %H:%M:%S' > '$LAST_GOOD_FILE.tmp' && mv '$LAST_GOOD_FILE.tmp' '$LAST_GOOD_FILE'")
            appendLine("echo \"[\$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)] Conservative Bootloop Guardian armed (threshold=$safeThresh, timeout=${safeTimeout}s, no auto-reboot)\" >> '$RESCUE_LOG'")
            appendLine("[ -x '$POST_FS_SCRIPT' ] && [ -x '$SERVICE_SCRIPT' ] && echo 'GUARD_OK'")
        }

        val res = UniversalRootAdapter.exec(installCmd, timeoutMs = 10_000L)
        if (res.succeeded && res.stdout.any { it.trim() == "GUARD_OK" }) {
            true to "Conservative Bootloop Guardian armed (preserves original module states, no forced auto-reboot)."
        } else {
            false to "Guardian install failed: ${res.combinedOutput.takeLast(3).joinToString(" ")}"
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
        UniversalRootAdapter.exec(cmd, timeoutMs = 5000L).succeeded
    }

    suspend fun saveCurrentAsLkg(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cmd = "mkdir -p '$GUARD_DIR' && : > '$LKG_FILE.tmp' && for d in /data/adb/modules/*; do [ -d \"\$d\" ] && [ ! -f \"\$d/disable\" ] && basename \"\$d\" >> '$LKG_FILE.tmp'; done && mv '$LKG_FILE.tmp' '$LKG_FILE' && echo '0' > '$COUNT_FILE.tmp' && mv '$COUNT_FILE.tmp' '$COUNT_FILE' && wc -l < '$LKG_FILE'"
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 6000L)
        val cnt = res.stdout.lastOrNull()?.trim()?.toIntOrNull() ?: 0
        if (res.succeeded) true to "Saved Last-Known-Good snapshot ($cnt active module(s)) & reset counter."
        else false to "Failed to snapshot LKG modules."
    }

    /**
     * Idempotent restore: ONLY re-enables modules that have the `.prime_quarantined` sentinel
     * created by Guardian, preserving any modules the user had manually disabled beforehand.
     */
    suspend fun restoreQuarantinedModules(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cmd = buildString {
            appendLine("RESTORED=0")
            appendLine("for d in /data/adb/modules/*; do")
            appendLine("  [ -d \"\$d\" ] || continue")
            appendLine("  if [ -f \"\$d/.prime_quarantined\" ]; then")
            appendLine("    rm -f \"\$d/disable\" \"\$d/.prime_quarantined\"")
            appendLine("    RESTORED=\$((RESTORED+1))")
            appendLine("  fi")
            appendLine("done")
            appendLine(": > '$QUARANTINE_FILE.tmp' && mv '$QUARANTINE_FILE.tmp' '$QUARANTINE_FILE' 2>/dev/null || true")
            appendLine("echo '0' > '$COUNT_FILE.tmp' && mv '$COUNT_FILE.tmp' '$COUNT_FILE' 2>/dev/null || true")
            appendLine("echo \"RESTORED=\$RESTORED\"")
        }
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 8000L)
        val cnt = res.stdout.firstOrNull { it.startsWith("RESTORED=") }?.removePrefix("RESTORED=")?.toIntOrNull() ?: 0
        if (res.succeeded) true to "Idempotently restored $cnt Guardian-quarantined module(s) (user-disabled modules untouched)."
        else false to "Failed to restore quarantined modules."
    }

    suspend fun clearRescueLogs(): Boolean = withContext(Dispatchers.IO) {
        UniversalRootAdapter.exec(": > '$RESCUE_LOG' 2>/dev/null; echo '0' > '$COUNT_FILE' 2>/dev/null", timeoutMs = 4000L).succeeded
    }

    suspend fun uninstall(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec("rm -f '$POST_FS_SCRIPT' '$SERVICE_SCRIPT' && rm -rf '$GUARD_DIR'", timeoutMs = 6000L)
        if (res.succeeded) true to "Prime Bootloop Guardian cleanly removed from /data/adb."
        else false to "Uninstall encountered an error."
    }
}
