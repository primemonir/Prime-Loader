package com.primemonir.loader.core

/**
 * Redacts sensitive host/network/device identifiers from exported diagnostic reports and logs
 * before copying to clipboard or writing shareable files.
 */
object DiagnosticRedactor {

    private val ipv4Regex = Regex("""\b(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)(?:/\d{1,2})?\b""")
    private val ipv6Regex = Regex("""\b(?:[0-9a-fA-F]{1,4}:){2,7}[0-9a-fA-F]{1,4}(?:/\d{1,3})?\b""")
    private val macRegex = Regex("""\b(?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}\b""")
    private val secretKeyValRegex = Regex("""(?i)\b(password|passwd|psk|secret|token|apikey|api_key|serialno|ro\.serialno|imei|imsi)\s*[:=]\s*([^\s,;]+)""")

    fun redactText(input: String): String {
        if (input.isBlank()) return input
        var out = input
        out = secretKeyValRegex.replace(out) { m -> "${m.groupValues[1]}=[REDACTED]" }
        out = macRegex.replace(out, "[REDACTED_MAC]")
        out = ipv4Regex.replace(out) { m ->
            val v = m.value
            if (v.startsWith("127.") || v.startsWith("0.0.")) v else "[REDACTED_IP]"
        }
        out = ipv6Regex.replace(out, "[REDACTED_IPV6]")
        return out
    }

    fun redactSessionId(sessionId: String): String {
        val clean = sessionId.trim()
        return if (clean.length <= 8) clean.ifBlank { "N/A" } else "${clean.take(8)}...[REDACTED]"
    }
}
