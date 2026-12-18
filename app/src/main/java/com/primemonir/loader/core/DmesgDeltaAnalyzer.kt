package com.primemonir.loader.core

/**
 * dmesg Delta Error Analyzer (v1.0.3).
 *
 * Computes the exact line delta emitted to the kernel ring buffer between pre-insmod and
 * post-insmod snapshots, then combines it with `insmod` stderr to classify root causes:
 *  - EALREADY / File exists
 *  - vermagic mismatch / Invalid module format
 *  - Unknown symbol / modversions CRC mismatch
 *  - 16K vs 4K page size incompatibility
 *  - SELinux avc: denied / EACCES
 *  - Kernel module signature enforcement (ENOKEY)
 *  - CFI failure / Kernel Oops
 */
enum class DmesgErrorCategory {
    NONE,
    EALREADY,
    VERMAGIC_MISMATCH,
    UNKNOWN_SYMBOL_MODVERSIONS,
    PAGE_SIZE_16K_MISMATCH,
    SELINUX_AVC_DENIED,
    MODULE_SIGNATURE_REQUIRED,
    KERNEL_CFI_OR_OOPS,
    EXEC_FORMAT_OR_ARCH,
    UNKNOWN_ERROR
}

data class DmesgErrorDiagnosis(
    val category: DmesgErrorCategory = DmesgErrorCategory.NONE,
    val title: String = "",
    val summary: String = "",
    val remediation: String = "",
    val deltaLines: List<String> = emptyList(),
    val matchedEvidence: List<String> = emptyList()
)

object DmesgDeltaAnalyzer {

    private val timestampRegex = Regex("^\\[\\s*([0-9]+\\.[0-9]+)]")

    /**
     * Extracts only the new dmesg lines emitted after [beforeLines].
     * Uses kernel monotonic timestamps when available, falling back to suffix overlap matching.
     */
    fun extractDelta(beforeLines: List<String>, afterLines: List<String>): List<String> {
        val cleanBefore = beforeLines.map { it.trim() }.filter { it.isNotBlank() }
        val cleanAfter = afterLines.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanAfter.isEmpty()) return emptyList()
        if (cleanBefore.isEmpty()) return cleanAfter.takeLast(24)

        // 1. Try exact anchor match on the last line of `beforeLines`
        val anchor = cleanBefore.last()
        val lastIdx = cleanAfter.lastIndexOf(anchor)
        if (lastIdx >= 0) {
            return cleanAfter.subList(lastIdx + 1, cleanAfter.size).takeLast(32)
        }

        // 2. Fallback: kernel monotonic timestamp comparison `[  123.456789]`
        val maxBeforeTs = cleanBefore.mapNotNull { parseKernelTimestamp(it) }.maxOrNull()
        if (maxBeforeTs != null) {
            val newer = cleanAfter.filter { line ->
                val ts = parseKernelTimestamp(line)
                ts != null && ts > maxBeforeTs
            }
            if (newer.isNotEmpty()) return newer.takeLast(32)
        }

        // 3. Fallback: set-difference preserving order (when ring buffer rolled slightly)
        val beforeSet = cleanBefore.toHashSet()
        return cleanAfter.filter { it !in beforeSet }.takeLast(24)
    }

    fun analyze(
        beforeLines: List<String>,
        afterLines: List<String>,
        insmodOutput: List<String>,
        exitCode: Int
    ): DmesgErrorDiagnosis {
        val delta = extractDelta(beforeLines, afterLines)
        if (exitCode == 0) {
            return DmesgErrorDiagnosis(
                category = DmesgErrorCategory.NONE,
                title = "Clean Kernel Load",
                summary = if (delta.isNotEmpty()) "Loaded cleanly (${delta.size} new dmesg lines captured)." else "Loaded cleanly.",
                deltaLines = delta
            )
        }

        val combined = (insmodOutput + delta).map { it.trim() }.filter { it.isNotBlank() }
        val joined = combined.joinToString("\n").lowercase()

        fun matching(vararg needles: String): List<String> =
            combined.filter { line ->
                val l = line.lowercase()
                needles.any { l.contains(it) }
            }.take(6)

        return when {
            joined.contains("file exists") || joined.contains("ealready") || joined.contains("already loaded") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.EALREADY,
                title = "Already Loaded (EALREADY)",
                summary = "Kernel reported the module is already resident in memory.",
                remediation = "No re-load needed. Use Verify Status on Home; avoid forcing a duplicate insmod.",
                deltaLines = delta,
                matchedEvidence = matching("file exists", "ealready", "already loaded")
            )

            joined.contains("16k") || joined.contains("page size") || joined.contains("page_size") || joined.contains("invalid page") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.PAGE_SIZE_16K_MISMATCH,
                title = "16K Page Size Mismatch",
                summary = "Device kernel uses 16KB pages while the module was compiled for 4KB pages (or vice versa).",
                remediation = "Use a module built specifically for your kernel's page size (16K vs 4K).",
                deltaLines = delta,
                matchedEvidence = matching("16k", "page size", "page_size", "invalid page")
            )

            joined.contains("unknown symbol") || joined.contains("disagrees about version of symbol") ||
                joined.contains("no symbol version") || joined.contains("modversions") || joined.contains("symbol_crc") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.UNKNOWN_SYMBOL_MODVERSIONS,
                title = "Unknown Symbol / Modversions Mismatch",
                summary = "Kernel rejected module symbols due to CONFIG_MODVERSIONS CRC or missing exported symbol.",
                remediation = "Match the exact kernel build/GKI KMI release or import a module compiled against this device's Module.symvers.",
                deltaLines = delta,
                matchedEvidence = matching("unknown symbol", "disagrees about version", "no symbol version", "modversions")
            )

            joined.contains("vermagic") || joined.contains("version magic") || joined.contains("invalid module format") || joined.contains("enoexec") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.VERMAGIC_MISMATCH,
                title = "Vermagic / Kernel Release Mismatch",
                summary = "Module vermagic does not match the running kernel release or config flags.",
                remediation = "Select the exact kernel branch profile or import a module matching `uname -r`.",
                deltaLines = delta,
                matchedEvidence = matching("vermagic", "version magic", "invalid module format", "enoexec")
            )

            joined.contains("avc: denied") || joined.contains("selinux") || joined.contains("permission denied") ||
                joined.contains("operation not permitted") || joined.contains("eperm") || joined.contains("eacces") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.SELINUX_AVC_DENIED,
                title = "SELinux / Permission Denied (AVC)",
                summary = "SELinux policy or root context blocked module loading (`sys_module` / `module_load`).",
                remediation = "Check your root manager's SELinux policy rules (KernelSU/Magisk sepolicy) or staging context.",
                deltaLines = delta,
                matchedEvidence = matching("avc: denied", "selinux", "permission denied", "operation not permitted", "eperm", "eacces")
            )

            joined.contains("required key not available") || joined.contains("enokey") ||
                joined.contains("module verification failed") || joined.contains("loading of unsigned module is rejected") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.MODULE_SIGNATURE_REQUIRED,
                title = "Module Signature Enforced (ENOKEY)",
                summary = "Kernel enforces CONFIG_MODULE_SIG_FORCE and rejected an unsigned .ko module.",
                remediation = "This kernel requires signed modules or a kernel build without forced signature checks.",
                deltaLines = delta,
                matchedEvidence = matching("required key", "enokey", "verification failed", "unsigned module")
            )

            joined.contains("cfi failure") || joined.contains("unable to handle kernel") ||
                joined.contains("internal error:") || joined.contains("oops:") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.KERNEL_CFI_OR_OOPS,
                title = "Kernel CFI / Memory Fault",
                summary = "Kernel reported a CFI check failure or fault during module initialization.",
                remediation = "Do NOT retry this payload on the current kernel; inspect dmesg delta and use a compatible build.",
                deltaLines = delta,
                matchedEvidence = matching("cfi failure", "unable to handle kernel", "internal error", "oops:")
            )

            joined.contains("exec format error") || joined.contains("bad architecture") || joined.contains("invalid elf") -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.EXEC_FORMAT_OR_ARCH,
                title = "Invalid ELF / Architecture",
                summary = "Payload is not a valid kernel ELF for this device architecture.",
                remediation = "Verify the module is compiled for arm64-v8a and not corrupted.",
                deltaLines = delta,
                matchedEvidence = matching("exec format", "architecture", "invalid elf")
            )

            else -> DmesgErrorDiagnosis(
                category = DmesgErrorCategory.UNKNOWN_ERROR,
                title = "Kernel Load Failed (exit $exitCode)",
                summary = delta.lastOrNull() ?: insmodOutput.lastOrNull() ?: "insmod returned exit code $exitCode with no dmesg error detail.",
                remediation = "Inspect the console log & dmesg delta below, and verify kernel compatibility.",
                deltaLines = delta,
                matchedEvidence = delta.takeLast(4)
            )
        }
    }

    private fun parseKernelTimestamp(line: String): Double? {
        val m = timestampRegex.find(line) ?: return null
        return m.groupValues.getOrNull(1)?.toDoubleOrNull()
    }
}
