package com.primemonir.loader.core

/**
 * Adaptive Resource Engine: evaluates live hardware telemetry and verified device capabilities
 * to recommend safe, reversible system tuning actions without applying blind unverified tweaks.
 */
object AdaptiveResourceEngine {

    fun buildRecommendations(
        env: RootEnvironment,
        caps: CapabilitySet,
        thermalThresholdC: Int
    ): List<AdaptiveRecommendation> {
        val list = mutableListOf<AdaptiveRecommendation>()
        val tel = env.telemetry
        val temp = if (tel.cpuTempC > 0f) tel.cpuTempC else tel.batteryTempC

        if (temp >= thermalThresholdC && temp > 0f) {
            list.add(
                AdaptiveRecommendation(
                    id = "thermal_stepdown",
                    title = "Thermal Step-Down Recommended (${temp.toInt()}°C)",
                    rationale = "Temperature reached ${thermalThresholdC}°C threshold. Step CPU governor to power-saving with verified rollback.",
                    actionKey = "thermal_guard",
                    supported = caps.canWriteCpuFreq
                )
            )
        }

        val ramPct = if (tel.ramTotalMb > 0) (tel.ramUsedMb * 100) / tel.ramTotalMb else 0
        if (ramPct >= 82 && tel.swappiness > 30) {
            list.add(
                AdaptiveRecommendation(
                    id = "vm_tune",
                    title = "High RAM Pressure ($ramPct% used)",
                    rationale = "Tune vm.swappiness to 30 & trim stale page caches via SafeChangeManager (reversible).",
                    actionKey = "memory_opt",
                    supported = caps.canWriteVmSysctl
                )
            )
        }

        if (tel.batteryPercent in 1..25) {
            list.add(
                AdaptiveRecommendation(
                    id = "deep_doze",
                    title = "Low Battery Standby Optimization (${tel.batteryPercent}%)",
                    rationale = "Engage reversible deep deviceidle when screen is off to conserve standby battery.",
                    actionKey = "deep_doze",
                    supported = caps.rootGranted
                )
            )
        }

        if (list.isEmpty()) {
            list.add(
                AdaptiveRecommendation(
                    id = "nominal",
                    title = "System Resources Nominal",
                    rationale = "RAM, thermal, and battery levels are within normal operating margins. No invasive tweaks needed.",
                    actionKey = "none",
                    supported = true
                )
            )
        }
        return list
    }
}
