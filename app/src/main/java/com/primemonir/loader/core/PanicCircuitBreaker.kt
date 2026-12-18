package com.primemonir.loader.core

/**
 * Panic-Detection Circuit Breaker (v1.0.3).
 *
 * Right before `insmod` runs, a persistent `pending_load` marker is written to DataStore
 * with the current `boot_id`, `profileId`, and `payloadSha256`. Once `insmod` finishes
 * and the device remains stable, the marker is cleared.
 *
 * On next startup:
 * - If `pending_load` is still set AND `boot_id` changed -> the device rebooted/panicked
 *   during or right after `insmod`. That profile/payload is quarantined as SUSPECTED_PANIC
 *   and auto-load at boot is automatically disabled.
 * - If `pending_load` is still set AND `boot_id` is unchanged -> the app was merely killed
 *   without a kernel reboot; clear the stale marker without a false-positive quarantine.
 */
enum class PanicBreakerAction {
    NONE,
    CLEAR_STALE_SAME_BOOT,
    QUARANTINE_SUSPECTED_PANIC
}

data class PanicBreakerEvaluation(
    val action: PanicBreakerAction,
    val quarantinedProfileId: String = "",
    val quarantinedPayloadSha: String = "",
    val reason: String = ""
)

object PanicCircuitBreaker {

    fun evaluateOnStartup(
        pendingLoadActive: Boolean,
        pendingBootId: String,
        pendingProfileId: String,
        pendingPayloadSha: String,
        currentBootId: String
    ): PanicBreakerEvaluation {
        if (!pendingLoadActive) {
            return PanicBreakerEvaluation(action = PanicBreakerAction.NONE)
        }

        val prevBoot = pendingBootId.trim()
        val nowBoot = currentBootId.trim()

        // If we cannot confirm boot_id yet, wait safely without false-positive tripping
        if (nowBoot.isBlank() || prevBoot.isBlank()) {
            return PanicBreakerEvaluation(action = PanicBreakerAction.NONE)
        }

        if (prevBoot == nowBoot) {
            return PanicBreakerEvaluation(
                action = PanicBreakerAction.CLEAR_STALE_SAME_BOOT,
                reason = "Pending load marker found in the same boot session (app was closed before cleanup, no kernel panic)."
            )
        }

        val profLabel = pendingProfileId.ifBlank { "unknown_profile" }
        val shaHint = if (pendingPayloadSha.length >= 12) " [SHA ${pendingPayloadSha.take(12)}]" else ""
        return PanicBreakerEvaluation(
            action = PanicBreakerAction.QUARANTINE_SUSPECTED_PANIC,
            quarantinedProfileId = profLabel,
            quarantinedPayloadSha = pendingPayloadSha.lowercase(),
            reason = "Suspected Panic: device rebooted during/immediately after loading '$profLabel'$shaHint (boot_id changed). Auto-load quarantined for safety."
        )
    }

    fun isProfileQuarantined(
        settings: UserSettings,
        profileId: String,
        payloadSha256: String
    ): Boolean {
        if (settings.quarantinedProfileId.isBlank() && settings.quarantinedPayloadSha.isBlank()) return false
        if (payloadSha256.isNotBlank() && settings.quarantinedPayloadSha.isNotBlank() &&
            settings.quarantinedPayloadSha.equals(payloadSha256, ignoreCase = true)
        ) {
            return true
        }
        return profileId.isNotBlank() && settings.quarantinedProfileId.equals(profileId, ignoreCase = true)
    }
}
