package com.primemonir.loader.core

/**
 * Universal Root Adapter with explicit backend separation:
 *  - Magisk
 *  - Magisk Delta / Kitsune Mask
 *  - KernelSU
 *  - KernelSU Next
 *  - APatch
 *  - Future / Generic compatible uid=0 implementations
 *
 * Enforces an ALLOWLIST-FIRST `validateInteractiveCommand()` policy for interactive shell input:
 *  - Only explicitly allowlisted read-only diagnostic commands (and safe single-pipe `|` filter chains) are permitted.
 *  - Rejects all shell chaining (`;`, `&&`, `||`), redirection (`>`, `<`), command substitution (`$(...)`, backticks),
 *    unallowlisted/mutating binaries (`rm`, `dd`, `mkfs`, `sh`, `su`, `eval`, etc.), and sensitive credential paths.
 */
object UniversalRootAdapter {

    enum class RootBackend(val displayName: String, val moduleRootDir: String) {
        MAGISK("Magisk", "/data/adb/modules"),
        MAGISK_DELTA("Magisk Delta / Kitsune", "/data/adb/modules"),
        KERNELSU("KernelSU", "/data/adb/modules"),
        KERNELSU_NEXT("KernelSU Next", "/data/adb/modules"),
        APATCH("APatch", "/data/adb/modules"),
        GENERIC_SU("Generic Root (uid=0)", "/data/adb/modules"),
        NONE("Not Rooted", "")
    }

    val ALLOWED_INTERACTIVE_BINARIES: Set<String> = setOf(
        "id", "uname", "getprop", "lsmod", "getenforce", "dmesg",
        "ls", "cat", "head", "tail", "grep", "wc", "cut", "sort", "uniq",
        "ps", "df", "free", "uptime", "stat", "mount", "ip", "which", "whoami", "pwd", "date", "dumpsys", "pm", "wm"
    )

    private val disallowedPathTokens = listOf(
        "wificonfigstore", "wpa_supplicant", "/data/misc/wifi", "/data/misc/apexdata",
        "/data/system/locksettings", "/data/system/users", "/data/misc/keystore", "/dev/block/"
    )

    interface RootManagerAdapter {
        val backend: RootBackend
        fun moduleInstallCommand(cliPath: String, zipPath: String): String?
        fun supportsAdbBootHooks(): Boolean
    }

    private class MagiskFamilyAdapter(override val backend: RootBackend) : RootManagerAdapter {
        override fun moduleInstallCommand(cliPath: String, zipPath: String): String =
            "'$cliPath' --install-module '$zipPath'"
        override fun supportsAdbBootHooks(): Boolean = true
    }

    private class KernelSuFamilyAdapter(override val backend: RootBackend) : RootManagerAdapter {
        override fun moduleInstallCommand(cliPath: String, zipPath: String): String =
            "'$cliPath' module install '$zipPath'"
        override fun supportsAdbBootHooks(): Boolean = true
    }

    private class APatchAdapter : RootManagerAdapter {
        override val backend: RootBackend = RootBackend.APATCH
        override fun moduleInstallCommand(cliPath: String, zipPath: String): String =
            "'$cliPath' module install '$zipPath'"
        override fun supportsAdbBootHooks(): Boolean = true
    }

    private class GenericOrNoneAdapter(override val backend: RootBackend) : RootManagerAdapter {
        override fun moduleInstallCommand(cliPath: String, zipPath: String): String? = null
        override fun supportsAdbBootHooks(): Boolean = false
    }

    fun classifyBackend(env: RootEnvironment): RootBackend {
        if (!env.isRootGranted) return RootBackend.NONE
        val mgr = env.rootManager.lowercase()
        return when {
            "kernelsu next" in mgr || ("ksu" in mgr && "next" in mgr) -> RootBackend.KERNELSU_NEXT
            "kernelsu" in mgr || "ksu" in mgr -> RootBackend.KERNELSU
            "apatch" in mgr -> RootBackend.APATCH
            "delta" in mgr || "kitsune" in mgr -> RootBackend.MAGISK_DELTA
            "magisk" in mgr -> RootBackend.MAGISK
            else -> RootBackend.GENERIC_SU
        }
    }

    fun adapterFor(env: RootEnvironment): RootManagerAdapter = adapterFor(classifyBackend(env))

    fun adapterFor(backend: RootBackend): RootManagerAdapter = when (backend) {
        RootBackend.MAGISK, RootBackend.MAGISK_DELTA -> MagiskFamilyAdapter(backend)
        RootBackend.KERNELSU, RootBackend.KERNELSU_NEXT -> KernelSuFamilyAdapter(backend)
        RootBackend.APATCH -> APatchAdapter()
        RootBackend.GENERIC_SU, RootBackend.NONE -> GenericOrNoneAdapter(backend)
    }

    /**
     * Allowlist-first interactive diagnostic command validator.
     * Permits only read-only diagnostic commands and safe single-pipe filter chains (up to 4 stages).
     */
    fun validateInteractiveCommand(rawCommand: String): Pair<Boolean, String> {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return false to "Empty command."
        if (cmd.length > 512) return false to "Interactive command exceeds 512-character safety limit."
        if (cmd.any { it.code < 32 }) {
            return false to "Multi-line or control characters are blocked in interactive shell."
        }
        // Block shell chaining, backgrounding, redirection, command substitution, and subshells
        val forbiddenSyntax = listOf(";", "&&", "||", "&", ">", "<", "$(", "`", "\${", "(", ")")
        for (tok in forbiddenSyntax) {
            if (tok in cmd) return false to "Shell metacharacter '$tok' is blocked by allowlist policy."
        }

        val lower = cmd.lowercase()
        for (blockedPath in disallowedPathTokens) {
            if (blockedPath in lower) {
                return false to "Access to restricted path '$blockedPath' is prohibited by security policy."
            }
        }

        val stages = cmd.split("|").map { it.trim() }
        if (stages.size > 4 || stages.any { it.isEmpty() }) {
            return false to "Invalid or overly long pipeline (max 4 stages)."
        }

        for (stage in stages) {
            val tokens = stage.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) return false to "Empty pipeline stage."
            val rawBin = tokens.first()
            if ('/' in rawBin || '=' in rawBin) {
                return false to "Explicit path or environment-assignment binary '$rawBin' is not allowed."
            }
            val bin = rawBin.lowercase()
            if (bin !in ALLOWED_INTERACTIVE_BINARIES) {
                return false to "Command '$bin' is not in the read-only diagnostic allowlist."
            }
            // Enforce read-only subcommands on multi-purpose Android utilities
            if (bin == "pm") {
                val sub = tokens.getOrNull(1)?.lowercase().orEmpty()
                if (sub !in setOf("list", "path", "dump")) {
                    return false to "Only read-only 'pm list/path/dump' subcommands are allowed in interactive shell."
                }
            }
            if (bin == "wm") {
                val sub = tokens.getOrNull(1)?.lowercase().orEmpty()
                if (tokens.size > 2 || sub !in setOf("size", "density")) {
                    return false to "Only read-only 'wm size' / 'wm density' queries are allowed in interactive shell."
                }
            }
            if (bin == "ip" && tokens.any { it.lowercase() in setOf("add", "del", "delete", "flush", "set", "replace") }) {
                return false to "Mutating 'ip' subcommands are blocked in interactive shell."
            }
            if (bin == "mount" && tokens.size > 1) {
                return false to "Only read-only 'mount' listing (no arguments) is allowed in interactive shell."
            }
        }
        return true to "Authorized (allowlisted diagnostic command)"
    }

    suspend fun exec(
        command: String,
        timeoutMs: Long = RootShellManager.DEFAULT_TIMEOUT_MS,
        maxBytesPerStream: Int = RootShellManager.DEFAULT_MAX_BYTES
    ): ShellExecResult = RootShellManager.runBoundedSuCommand(
        command = command,
        timeoutMs = timeoutMs,
        maxBytesPerStream = maxBytesPerStream
    )

    suspend fun execInteractiveUserCommand(
        rawCommand: String,
        timeoutMs: Long = 10_000L
    ): ShellExecResult {
        val (allowed, reason) = validateInteractiveCommand(rawCommand)
        if (!allowed) {
            return ShellExecResult(
                exitCode = 126,
                stdout = emptyList(),
                stderr = listOf("Blocked by RootCommandPolicy: $reason"),
                durationMs = 1L
            )
        }
        return exec(rawCommand.trim(), timeoutMs = timeoutMs, maxBytesPerStream = 64 * 1024)
    }

    suspend fun resolveModuleInstallerCommand(zipPath: String): Pair<String, String>? {
        val probe = exec(
            "if [ -x /data/adb/ksud ]; then echo 'KSU|/data/adb/ksud'; " +
                "elif [ -x /data/adb/apd ]; then echo 'AP|/data/adb/apd'; " +
                "elif command -v magisk >/dev/null 2>&1; then echo \"MAG|\$(command -v magisk)\"; " +
                "else echo 'NONE|'; fi",
            timeoutMs = 4000L
        )
        val line = probe.stdout.firstOrNull().orEmpty()
        val parts = line.split("|", limit = 2)
        if (parts.size < 2 || parts[1].isBlank()) return null
        val bin = parts[1].trim()
        val cmd = when (parts[0]) {
            "KSU" -> KernelSuFamilyAdapter(RootBackend.KERNELSU).moduleInstallCommand(bin, zipPath)
            "AP" -> APatchAdapter().moduleInstallCommand(bin, zipPath)
            "MAG" -> MagiskFamilyAdapter(RootBackend.MAGISK).moduleInstallCommand(bin, zipPath)
            else -> null
        } ?: return null
        return bin to cmd
    }
}
