package com.primemonir.loader.core

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android Quick Settings Tile for Prime Loader (v1.0.3 Final).
 *
 * - Displays live kernel driver residency (`Active` vs `Standby`) in the Quick Settings shade.
 * - When Standby: runs pre-flight, respects Panic Circuit Breaker & Atomic tmpfs Lock,
 *   deploys the active/auto-matched profile, and closes root shell cleanly when Load & Auto-Exit is ON.
 * - When Active: runs a fast read-only Verify Status check without risking a duplicate `insmod`.
 */
class PrimeQuickTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    private fun scope(): CoroutineScope {
        val existing = tileScope
        if (existing != null) return existing
        return CoroutineScope(SupervisorJob() + Dispatchers.IO).also { tileScope = it }
    }

    override fun onStartListening() {
        super.onStartListening()
        scope().launch { refreshTileState() }
    }

    override fun onStopListening() {
        super.onStopListening()
        tileScope?.cancel()
        tileScope = null
    }

    override fun onDestroy() {
        tileScope?.cancel()
        tileScope = null
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        scope().launch {
            val prefs = PreferencesManager(applicationContext)
            val engine = KernelEngine(applicationContext)
            val settings = prefs.current()

            updateTileUi(
                state = Tile.STATE_ACTIVE,
                label = "Prime Loader",
                subtitle = "Scanning..."
            )

            val env = RootShellManager.probeEnvironment()
            if (!env.isRootGranted) {
                updateTileUi(
                    state = Tile.STATE_UNAVAILABLE,
                    label = "Prime Loader",
                    subtitle = "Root required"
                )
                return@launch
            }

            val profiles = engine.buildAvailableProfiles(settings)
            val profile = profiles.firstOrNull { it.id == settings.lastActiveProfileId } ?: profiles.first()
            val pre = engine.runPreFlightCheck(env, profile, settings)

            // If already active, perform safe Verify Status only (never duplicate insmod from QS Tile)
            if (pre.isAlreadyActive) {
                val rep = engine.runKernelCheck(env, profile.moduleSymbol, deepScan = false)
                updateTileUi(
                    state = if (rep.isKernelLoaded) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE,
                    label = "Prime Loader",
                    subtitle = if (rep.isKernelLoaded) "Verified (${rep.durationMs}ms)" else "Standby"
                )
                return@launch
            }

            val payloadSha = engine.computeProfilePayloadSha256(env, profile)
            if (PanicCircuitBreaker.isProfileQuarantined(settings, profile.id, payloadSha)) {
                updateTileUi(
                    state = Tile.STATE_INACTIVE,
                    label = "Prime Loader",
                    subtitle = "Quarantined (Panic)"
                )
                return@launch
            }

            val verifiedKey = VerifiedProfileCache.getForProfile(
                settings.verifiedProfileKeysCache,
                profile.id,
                settings.verifiedProfileKey
            )
            val compat = engine.evaluateCompatibility(env, profile, verifiedKey)
            if (!compat.isCompatible) {
                updateTileUi(
                    state = Tile.STATE_INACTIVE,
                    label = "Prime Loader",
                    subtitle = "Kernel mismatch"
                )
                return@launch
            }

            updateTileUi(
                state = Tile.STATE_ACTIVE,
                label = "Prime Loader",
                subtitle = "Deploying..."
            )

            prefs.markPendingKernelLoad(profile.id, pre.bootSessionId, payloadSha)
            val (result, _) = try {
                engine.executeProfile(env, profile, settings, forceReload = false) { _, _ -> }
            } finally {
                prefs.clearPendingKernelLoad()
            }

            if (result.success) {
                val newVerKey = if (result.kernelVerified) engine.buildVerificationKeyForActiveProfile(env, profile) else ""
                prefs.recordActiveSession(pre.bootSessionId, profile.id, profile.name, newVerKey)
                if (settings.loadAndAutoExit) {
                    RootShellManager.close()
                }
                updateTileUi(
                    state = Tile.STATE_ACTIVE,
                    label = "Prime Loader",
                    subtitle = if (settings.loadAndAutoExit) "Loaded • Clean Exit" else "Active (${result.durationMs}ms)"
                )
            } else {
                updateTileUi(
                    state = Tile.STATE_INACTIVE,
                    label = "Prime Loader",
                    subtitle = result.dmesgDiagnosis?.category?.name ?: "Load failed"
                )
            }
        }
    }

    private suspend fun refreshTileState() {
        val prefs = PreferencesManager(applicationContext)
        val engine = KernelEngine(applicationContext)
        val settings = prefs.current()
        val env = RootShellManager.probeEnvironment()

        if (!env.isRootGranted) {
            updateTileUi(Tile.STATE_UNAVAILABLE, "Prime Loader", "Root unavailable")
            return
        }

        val profiles = engine.buildAvailableProfiles(settings)
        val profile = profiles.firstOrNull { it.id == settings.lastActiveProfileId } ?: profiles.first()
        val check = engine.runKernelCheck(env, profile.moduleSymbol, deepScan = false)

        if (check.isKernelLoaded) {
            updateTileUi(
                state = Tile.STATE_ACTIVE,
                label = "Prime Loader",
                subtitle = "Active • Tap to verify"
            )
        } else {
            updateTileUi(
                state = Tile.STATE_INACTIVE,
                label = "Prime Loader",
                subtitle = if (settings.loadAndAutoExit) "Deploy + Auto-Exit" else "Standby • Tap to deploy"
            )
        }
    }

    private suspend fun updateTileUi(state: Int, label: String, subtitle: String) = withContext(Dispatchers.Main) {
        val tile = qsTile ?: return@withContext
        tile.state = state
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.updateTile()
    }
}
