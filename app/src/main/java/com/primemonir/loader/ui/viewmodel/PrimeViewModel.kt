package com.primemonir.loader.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.primemonir.loader.core.AppAccent
import com.primemonir.loader.core.AppLanguage
import com.primemonir.loader.core.AppThemeMode
import com.primemonir.loader.core.BootloopGuardian
import com.primemonir.loader.core.BootloopGuardianStatus
import com.primemonir.loader.core.BorderStylePreset
import com.primemonir.loader.core.CardStylePreset
import com.primemonir.loader.core.ConfigBackupManager
import com.primemonir.loader.core.CpuState
import com.primemonir.loader.core.DeepDriverCheckReport
import com.primemonir.loader.core.DeviceFullReport
import com.primemonir.loader.core.DeviceInspector
import com.primemonir.loader.core.DiagnosticItem
import com.primemonir.loader.core.DriverProfile
import com.primemonir.loader.core.ExecutionEngineMode
import com.primemonir.loader.core.ExecutionResult
import com.primemonir.loader.core.HardwareTelemetry
import com.primemonir.loader.core.HideSyncAuditReport
import com.primemonir.loader.core.HideSyncAuditor
import com.primemonir.loader.core.PanicBreakerAction
import com.primemonir.loader.core.PanicCircuitBreaker
import com.primemonir.loader.core.VerifiedProfileCache
import com.primemonir.loader.core.FontScalePreset
import com.primemonir.loader.core.IoTunerState
import com.primemonir.loader.core.KernelEngine
import com.primemonir.loader.core.KernelHealthScan
import com.primemonir.loader.core.LatencyBenchmarkResult
import com.primemonir.loader.core.LoaderPhase
import com.primemonir.loader.core.LogEntry
import com.primemonir.loader.core.LogLevel
import com.primemonir.loader.core.ManagedAppEntry
import com.primemonir.loader.core.NavBarStyle
import com.primemonir.loader.core.NavTab
import com.primemonir.loader.core.NetworkTunerState
import com.primemonir.loader.core.PartitionBackupResult
import com.primemonir.loader.core.PartitionInfo
import com.primemonir.loader.core.PreFlightReport
import com.primemonir.loader.core.PreferencesManager
import com.primemonir.loader.core.ProcessEntry
import com.primemonir.loader.core.ProfileCompatibility
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.core.RootModuleEntry
import com.primemonir.loader.core.RootPowerTools
import com.primemonir.loader.core.RootShellManager
import com.primemonir.loader.core.SettingsSubPage
import com.primemonir.loader.core.SpeedPreset
import com.primemonir.loader.core.StealthManager
import com.primemonir.loader.core.UniversalRootAdapter
import com.primemonir.loader.core.UpdateChecker
import com.primemonir.loader.core.UpdateStatus
import com.primemonir.loader.core.UserSettings
import com.primemonir.loader.core.StorageMountInfo
import com.primemonir.loader.core.AdaptiveRecommendation
import com.primemonir.loader.core.AdaptiveResourceEngine
import com.primemonir.loader.core.CapabilityRegistry
import com.primemonir.loader.core.CapabilitySet
import com.primemonir.loader.core.ChangeRecord
import com.primemonir.loader.core.CompatibilityState
import com.primemonir.loader.core.DeviceIntelligence
import com.primemonir.loader.core.DeviceIntelligenceSummary
import com.primemonir.loader.core.ModuleTrustReport
import com.primemonir.loader.core.SafeChangeManager
import com.primemonir.loader.core.SystemStateHistory
import java.io.File
import com.primemonir.loader.core.ZramTunerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class PrimeUiState(
    val splashDone: Boolean = false,
    val lockedByBiometric: Boolean = false,
    val safePreviewBypassRootGate: Boolean = false,
    val currentTab: NavTab = NavTab.HOME,
    val settingsSubPage: SettingsSubPage = SettingsSubPage.HUB,
    val env: RootEnvironment = RootShellManager.instantLocalSnapshot(),
    val profiles: List<DriverProfile> = emptyList(),
    val selectedProfileId: String = "auto_adaptive",
    val phase: LoaderPhase = LoaderPhase.STANDBY,
    val lastDurationMs: Long = 0L,
    val activeSinceMillis: Long = 0L,
    val logs: List<LogEntry> = emptyList(),
    val consoleExpanded: Boolean = false,
    val lastErrorSummary: String = "",
    // Modals
    val alreadyActiveModal: PreFlightReport? = null,
    val mismatchModal: Pair<DriverProfile, ProfileCompatibility>? = null,
    val successModal: ExecutionResult? = null,
    val errorModal: ExecutionResult? = null,
    val deepCheckModal: DeepDriverCheckReport? = null,
    val showUpdateModal: Boolean = false,
    val showHelpModal: Boolean = false,
    // Deep Device Inspector Tab
    val deviceReport: DeviceFullReport = DeviceFullReport(),
    val inspectingDevice: Boolean = false,
    // 6-Layer Bootloop Guardian & 12 Engine Modules
    val guardianStatus: BootloopGuardianStatus = BootloopGuardianStatus(),
    val guardianBusy: Boolean = false,
    val ioState: IoTunerState = IoTunerState(),
    val networkState: NetworkTunerState = NetworkTunerState(),
    val healthScan: KernelHealthScan? = null,
    val zramState: ZramTunerState = ZramTunerState(),
    val moduleFlashMsg: String = "",
    val loadingRootModules: Boolean = false,
    // Root Powerhouse State
    val checkingDriver: Boolean = false,
    val lastDeepCheck: DeepDriverCheckReport? = null,
    val cpuState: CpuState = CpuState(),
    val lastRamBoostMsg: String = "",
    val topProcesses: List<ProcessEntry> = emptyList(),
    val loadingProcesses: Boolean = false,
    val latencyBenchmark: LatencyBenchmarkResult? = null,
    val runningBenchmark: Boolean = false,
    val installedRootModules: List<RootModuleEntry> = emptyList(),
    val backingUpPartition: Boolean = false,
    val lastPartitionBackup: PartitionBackupResult? = null,
    val managedApps: List<ManagedAppEntry> = emptyList(),
    val loadingApps: Boolean = false,
    val capabilities: CapabilitySet = CapabilitySet(),
    val deviceIntelligence: DeviceIntelligenceSummary = DeviceIntelligenceSummary(),
    val adaptiveRecommendations: List<AdaptiveRecommendation> = emptyList(),
    val changeHistory: List<ChangeRecord> = emptyList(),
    val pendingModuleTrust: Pair<File?, ModuleTrustReport>? = null,
    val networkStatusMsg: String = "",
    val systemProps: List<Pair<String, String>> = emptyList(),
    val shellHistory: List<String> = listOf("Prime Root Shell ready. Select a preset or type any command."),
    val dmesgLines: List<String> = emptyList(),
    val logcatLines: List<String> = emptyList(),
    val displayDensity: String = "",
    val storageMounts: List<StorageMountInfo> = emptyList(),
    val diagnosticItems: List<DiagnosticItem> = emptyList(),
    val updateStatus: UpdateStatus = UpdateStatus(),
    val configBackupMsg: String = "",
    // v1.0.3 Hide Sync Auditor & Auto-Exit
    val hideAuditReport: HideSyncAuditReport = HideSyncAuditReport(),
    val auditingHide: Boolean = false,
    val autoExitRequested: Boolean = false
)

class PrimeViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)
    private val engine = KernelEngine(application)
    private val stateHistory = SystemStateHistory(application)
    private val safeChange = SafeChangeManager(stateHistory)
    private var activeUpdateJob: Job? = null

    val settings: StateFlow<UserSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    private val _ui = MutableStateFlow(PrimeUiState())
    val ui: StateFlow<PrimeUiState> = _ui.asStateFlow()

    // Separate hot telemetry flow so periodic telemetry updates do not recompose the full screen tree
    private val _liveTelemetry = MutableStateFlow(RootShellManager.instantLocalSnapshot().telemetry)
    val liveTelemetry: StateFlow<HardwareTelemetry> = _liveTelemetry.asStateFlow()

    init {
        viewModelScope.launch {
            val s = prefs.current()
            if (s.appLockEnabled) _ui.update { it.copy(lockedByBiometric = true) }
            if (s.watchdogTripped) appendLog(LogLevel.WARN, "Bootloop Watchdog tripped on previous boot — Auto-Start paused.")
            val rootGranted = performEnvironmentProbe()
            _ui.update { it.copy(changeHistory = safeChange.recentHistory()) }
            launch {
                val caps = CapabilityRegistry.probeCapabilities(_ui.value.env)
                val recs = AdaptiveResourceEngine.buildRecommendations(_ui.value.env, caps, settings.value.thermalThresholdC)
                _ui.update { it.copy(capabilities = caps, adaptiveRecommendations = recs) }
                refreshDeviceAudit()
            }
            if (rootGranted) {
                launch { refreshGuardianStatus() }
                launch { refreshRootModules() }
                launch { refreshModuleTelemetries() }
            }
            if (s.autoCheckUpdateOnLaunch) {
                launch { backgroundUpdateCheckOnly() }
            }
        }
        viewModelScope.launch {
            prefs.settingsFlow.collect { s ->
                val list = engine.buildAvailableProfiles(s)
                val validId = if (list.any { it.id == s.lastActiveProfileId }) s.lastActiveProfileId
                else list.firstOrNull()?.id ?: "auto_adaptive"
                _ui.update { it.copy(profiles = list, selectedProfileId = validId) }
            }
        }
    }

    fun finishSplash() = _ui.update { it.copy(splashDone = true) }
    fun unlockBiometric() = _ui.update { it.copy(lockedByBiometric = false) }
    fun enterSafePreviewWithoutRoot() {
        _ui.update { it.copy(safePreviewBypassRootGate = true) }
        appendLog(LogLevel.WARN, "Entered Safe Preview mode without root privileges.")
    }

    fun selectTab(tab: NavTab) {
        _ui.update {
            it.copy(
                currentTab = tab,
                settingsSubPage = if (tab != NavTab.SETTINGS) SettingsSubPage.HUB else it.settingsSubPage
            )
        }
        if (tab == NavTab.DEVICE && _ui.value.deviceReport.inspectDurationMs == 0L) refreshDeviceAudit()
        if (tab == NavTab.MODULES && _ui.value.env.isRootGranted) {
            if (_ui.value.installedRootModules.isEmpty()) refreshRootModules()
            if (!_ui.value.guardianStatus.installed) refreshGuardianStatus()
            if (_ui.value.ioState.currentScheduler == "Unknown") refreshModuleTelemetries()
        }
        if (tab == NavTab.TOOLS && _ui.value.env.isRootGranted && _ui.value.cpuState.currentGovernor == "Unknown") refreshCpuState()
    }

    fun jumpToHomeDashboard() {
        _ui.update { it.copy(currentTab = NavTab.HOME, settingsSubPage = SettingsSubPage.HUB, consoleExpanded = false) }
    }

    fun openSettingsSubPage(page: SettingsSubPage) = _ui.update { it.copy(settingsSubPage = page) }
    fun navigateSettingsBack(): Boolean =
        if (_ui.value.currentTab == NavTab.SETTINGS && _ui.value.settingsSubPage != SettingsSubPage.HUB) {
            _ui.update { it.copy(settingsSubPage = SettingsSubPage.HUB) }
            true
        } else false

    fun quickToggleDayNight() = viewModelScope.launch {
        val next = if (settings.value.themeMode == AppThemeMode.DAY) AppThemeMode.NIGHT else AppThemeMode.DAY
        prefs.setTheme(next)
    }

    fun toggleConsoleExpanded() = _ui.update { it.copy(consoleExpanded = !it.consoleExpanded) }
    fun clearLogs() {
        _ui.update { it.copy(logs = emptyList()) }
        appendLog(LogLevel.SYS, "Runtime console cleared.")
    }
    fun setHelpModalVisible(visible: Boolean) = _ui.update { it.copy(showHelpModal = visible) }
    fun dismissUpdateModal() = _ui.update { it.copy(showUpdateModal = false) }
    fun dismissModals() = _ui.update {
        it.copy(
            alreadyActiveModal = null, mismatchModal = null, successModal = null,
            errorModal = null, deepCheckModal = null, showUpdateModal = false
        )
    }

    fun refreshEnvironment() {
        viewModelScope.launch { performEnvironmentProbe() }
    }

    private suspend fun performEnvironmentProbe(): Boolean {
        val env = RootShellManager.probeEnvironment()
        _liveTelemetry.value = env.telemetry
        val s = prefs.current()

        // v1.0.3 Panic-Detection Circuit Breaker startup evaluation
        val panicEval = PanicCircuitBreaker.evaluateOnStartup(
            pendingLoadActive = s.pendingLoadActive,
            pendingBootId = s.pendingLoadBootId,
            pendingProfileId = s.pendingLoadProfileId,
            pendingPayloadSha = s.pendingLoadPayloadSha,
            currentBootId = env.bootSessionId
        )
        when (panicEval.action) {
            PanicBreakerAction.QUARANTINE_SUSPECTED_PANIC -> {
                prefs.quarantineSuspectedPanic(panicEval.quarantinedProfileId, panicEval.quarantinedPayloadSha, panicEval.reason)
                appendLog(LogLevel.ERR, panicEval.reason)
            }
            PanicBreakerAction.CLEAR_STALE_SAME_BOOT -> {
                prefs.clearPendingKernelLoad()
            }
            PanicBreakerAction.NONE -> Unit
        }

        // v1.0.3 Orphan Sweeper for leftover RAM tmpfs / temp staging directories
        if (env.isRootGranted) {
            val swept = engine.sweepOrphanStagingDirs()
            if (swept > 0) {
                appendLog(LogLevel.SYS, "Orphan Sweeper cleaned $swept leftover staging dir(s).")
            }
        }
        val profiles = engine.buildAvailableProfiles(s)

        val preferredId = if (s.autoSelectMatchingProfile && s.lastActiveProfileId == "auto_adaptive") "auto_adaptive"
        else if (profiles.any { it.id == s.lastActiveProfileId }) s.lastActiveProfileId
        else profiles.first().id
        val selected = profiles.firstOrNull { it.id == preferredId } ?: profiles.first()

        var phase = LoaderPhase.STANDBY
        var activeSince = 0L
        var check: DeepDriverCheckReport? = null

        if (env.isRootGranted) {
            appendLog(LogLevel.OK, "Root ready in ${env.probeDurationMs}ms (${env.rootManager} • ${env.rootPersistence.name}).")
            appendLog(LogLevel.SYS, "Kernel ${env.kernelVersion} • ${env.architecture} • SELinux: ${env.seLinuxMode}")
            check = engine.runKernelCheck(env, selected.moduleSymbol, deepScan = false)
            if (check.isKernelLoaded) {
                phase = LoaderPhase.ACTIVE
                activeSince = if (s.lastActiveTimestamp > 0L) s.lastActiveTimestamp else System.currentTimeMillis()
                appendLog(LogLevel.OK, "Driver active (${check.durationMs}ms): ${check.confidenceLabel}")
            } else {
                appendLog(LogLevel.SYS, "Driver standby (${check.durationMs}ms check) — ready to deploy.")
            }
        } else {
            appendLog(LogLevel.ERR, "Root unavailable (${env.probeDurationMs}ms): ${env.rootManager}")
        }

        _ui.update {
            it.copy(
                env = env, profiles = profiles, selectedProfileId = selected.id,
                phase = phase, activeSinceMillis = activeSince, lastDeepCheck = check
            )
        }
        return env.isRootGranted
    }

    // ==================== DEEP DEVICE INSPECTOR ====================

    fun refreshDeviceAudit() = viewModelScope.launch {
        _ui.update { it.copy(inspectingDevice = true) }
        val rep = DeviceInspector.runFullInspection(getApplication(), _ui.value.env)
        val intel = DeviceIntelligence.analyze(rep, _ui.value.capabilities)
        appendLog(LogLevel.OK, "Device Audit finished in ${rep.inspectDurationMs}ms (${rep.verifiedBootState.name}, Posture: ${intel.postureLabel}).")
        _ui.update { it.copy(inspectingDevice = false, deviceReport = rep, deviceIntelligence = intel) }
    }

    fun backupDiscoveredPartition(part: PartitionInfo) = viewModelScope.launch {
        _ui.update { it.copy(backingUpPartition = true) }
        val res = RootPowerTools.backupStockPartition(part.name, part.blockPath)
        appendLog(if (res.success) LogLevel.OK else LogLevel.ERR, "Partition Backup (${res.partition}): ${res.message}")
        _ui.update { it.copy(backingUpPartition = false, lastPartitionBackup = res) }
    }

    // ==================== 6-LAYER BOOTLOOP GUARDIAN ====================

    fun refreshGuardianStatus() = viewModelScope.launch {
        if (!_ui.value.env.isRootGranted) return@launch
        val st = BootloopGuardian.readStatus()
        _ui.update { it.copy(guardianStatus = st) }
    }

    fun installOrUpdateGuardian(threshold: Int, timeoutSec: Int, smartLkg: Boolean, volPanic: Boolean) = viewModelScope.launch {
        _ui.update { it.copy(guardianBusy = true) }
        val (ok, msg) = BootloopGuardian.installOrUpdate(threshold, timeoutSec, smartLkg, volPanic)
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, "Bootloop Guardian: $msg")
        val fresh = BootloopGuardian.readStatus()
        _ui.update { it.copy(guardianBusy = false, guardianStatus = fresh) }
    }

    fun uninstallGuardian() = viewModelScope.launch {
        _ui.update { it.copy(guardianBusy = true) }
        val (ok, msg) = BootloopGuardian.uninstall()
        appendLog(if (ok) LogLevel.WARN else LogLevel.ERR, "Bootloop Guardian: $msg")
        val fresh = BootloopGuardian.readStatus()
        _ui.update { it.copy(guardianBusy = false, guardianStatus = fresh) }
    }

    fun saveLkgSnapshot() = viewModelScope.launch {
        _ui.update { it.copy(guardianBusy = true) }
        val (ok, msg) = BootloopGuardian.saveCurrentAsLkg()
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, msg)
        val fresh = BootloopGuardian.readStatus()
        _ui.update { it.copy(guardianBusy = false, guardianStatus = fresh) }
    }

    fun restoreQuarantinedModules() = viewModelScope.launch {
        _ui.update { it.copy(guardianBusy = true) }
        val (ok, msg) = BootloopGuardian.restoreQuarantinedModules()
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, msg)
        val fresh = BootloopGuardian.readStatus()
        _ui.update { it.copy(guardianBusy = false, guardianStatus = fresh) }
        refreshRootModules()
    }

    fun clearGuardianLogs() = viewModelScope.launch {
        BootloopGuardian.clearRescueLogs()
        refreshGuardianStatus()
    }

    fun toggleGuardianWhitelist(moduleId: String, whitelist: Boolean) = viewModelScope.launch {
        if (BootloopGuardian.toggleWhitelist(moduleId, whitelist)) {
            appendLog(LogLevel.OK, "Guardian Whitelist: '$moduleId' ${if (whitelist) "PROTECTED" else "removed"}.")
            refreshGuardianStatus()
        }
    }

    // ==================== 12 ENGINE MODULES ACTIONS ====================

    private fun refreshModuleTelemetries() = viewModelScope.launch {
        val io = RootPowerTools.probeIoState()
        val net = RootPowerTools.probeNetworkTuner()
        val zram = RootPowerTools.probeZramState()
        _ui.update { it.copy(ioState = io, networkState = net, zramState = zram) }
    }

    fun runDex2OatOptimizer() = viewModelScope.launch {
        appendLog(LogLevel.SYS, "Starting ART / Dalvik Dex2Oat optimization...")
        val (ok, msg) = RootPowerTools.runDex2OatOptimizer()
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
    }

    fun inspectModuleZipForTrust(uri: Uri, displayName: String) = viewModelScope.launch {
        _ui.update { it.copy(moduleFlashMsg = "Inspecting '$displayName' trust manifest...") }
        val allowReview = settings.value.allowUnverifiedModuleReviewOnly
        val (staged, report) = RootPowerTools.stageAndInspectModuleZip(getApplication(), uri, displayName, allowReview)
        appendLog(
            if (report.isAllowedToInstall) LogLevel.SYS else LogLevel.ERR,
            "Module Trust (${report.trustLevel.name}): ${report.moduleName.ifBlank { displayName }} — ${report.rejectionReason.ifBlank { "ready for user review" }}"
        )
        _ui.update { it.copy(pendingModuleTrust = staged to report, moduleFlashMsg = if (report.isAllowedToInstall) "Review module trust dialog to continue." else report.rejectionReason) }
    }

    fun confirmInstallValidatedModule() = viewModelScope.launch {
        val pending = _ui.value.pendingModuleTrust ?: return@launch
        val (staged, report) = pending
        _ui.update { it.copy(pendingModuleTrust = null) }
        if (staged == null || !report.isAllowedToInstall) return@launch
        _ui.update { it.copy(moduleFlashMsg = "Flashing verified module '${report.moduleName}'...") }
        val (ok, msg) = RootPowerTools.installValidatedModuleZip(staged, report.sha256, report.fileName, settings.value.allowUnverifiedModuleReviewOnly)
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, msg)
        _ui.update { it.copy(moduleFlashMsg = msg) }
        if (ok) refreshRootModules()
    }

    fun dismissModuleTrustModal() {
        _ui.value.pendingModuleTrust?.first?.let { runCatching { it.delete() } }
        _ui.update { it.copy(pendingModuleTrust = null) }
    }

    fun toggleThermalGuard(enabled: Boolean) = viewModelScope.launch {
        prefs.setThermalGuard(enabled)
        if (enabled) runThermalGuardNow()
    }

    fun setThermalThreshold(tempC: Int) = viewModelScope.launch { prefs.setThermalThreshold(tempC) }

    fun runThermalGuardNow() = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.enforceThermalGuard(settings.value.thermalThresholdC, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
        refreshCpuState()
    }

    fun toggleMemoryOptimizer(enabled: Boolean) = viewModelScope.launch {
        prefs.setMemoryOptimizer(enabled)
        val (ok, msg) = RootPowerTools.tuneMemoryOptimizer(enabled, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
        _ui.update { it.copy(env = it.env.copy(telemetry = RootShellManager.readHardwareTelemetry())) }
    }

    fun toggleIoBoost(enabled: Boolean) = viewModelScope.launch {
        prefs.setIoBoost(enabled)
        val (ok, msg) = RootPowerTools.applyIoBoost(enabled, safeChange = safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
        _ui.update { it.copy(ioState = RootPowerTools.probeIoState()) }
    }

    fun toggleAggressiveDoze(enabled: Boolean) = viewModelScope.launch {
        prefs.setAggressiveDoze(enabled)
        val (ok, msg) = RootPowerTools.setAggressiveDoze(enabled, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
    }

    fun toggleNetworkTuner(enabled: Boolean) = viewModelScope.launch {
        prefs.setNetworkTuner(enabled)
        val net = RootPowerTools.probeNetworkTuner()
        if (enabled) {
            if (net.availableCongestions.any { it.equals("bbr", true) }) {
                val (ok, msg) = RootPowerTools.applyTcpCongestion("bbr", safeChange)
                appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
            }
            flushNetworkStack()
        }
        _ui.update { it.copy(networkState = RootPowerTools.probeNetworkTuner()) }
    }

    fun applyTcpCongestionAlgo(algo: String) = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.applyTcpCongestion(algo, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
        _ui.update { it.copy(networkState = RootPowerTools.probeNetworkTuner()) }
    }

    fun togglePanicWatcher(enabled: Boolean) = viewModelScope.launch {
        prefs.setPanicWatcher(enabled)
        if (enabled) scanKernelHealth()
    }

    fun toggleAvcMonitor(enabled: Boolean) = viewModelScope.launch {
        prefs.setAvcMonitor(enabled)
        if (enabled) scanKernelHealth()
    }

    fun scanKernelHealth() = viewModelScope.launch {
        val scan = RootPowerTools.scanKernelHealth()
        appendLog(if (scan.oopsCount == 0) LogLevel.OK else LogLevel.WARN, "Kernel Health: ${scan.oopsCount} oops/panic, ${scan.avcDenialCount} AVC denial(s).")
        _ui.update { it.copy(healthScan = scan) }
    }

    // ==================== KERNEL DRIVER ENGINE ====================

    fun runDeepKernelDriverCheck(showModal: Boolean = true, deepScan: Boolean = true) {
        viewModelScope.launch {
            _ui.update { it.copy(checkingDriver = true) }
            val report = engine.runKernelCheck(_ui.value.env, selectedProfile()?.moduleSymbol ?: "paradise", deepScan = deepScan)
            appendLog(if (report.isKernelLoaded) LogLevel.OK else LogLevel.WARN, "Kernel Check (${report.durationMs}ms): ${report.confidenceLabel}")
            _ui.update {
                it.copy(
                    checkingDriver = false, lastDeepCheck = report,
                    phase = if (report.isKernelLoaded) LoaderPhase.ACTIVE else LoaderPhase.STANDBY,
                    deepCheckModal = if (showModal) report else it.deepCheckModal
                )
            }
        }
    }

    fun selectProfile(profileId: String) = viewModelScope.launch {
        prefs.setSelectedProfile(profileId)
        _ui.value.profiles.firstOrNull { it.id == profileId }?.let { appendLog(LogLevel.SYS, "Selected profile: ${it.name}") }
    }

    fun importCustomPayload(uri: Uri, displayName: String) = viewModelScope.launch {
        val file = engine.importCustomPayloadFromUri(uri, displayName)
        if (file != null) {
            prefs.saveCustomPayload(file.absolutePath, file.name)
            appendLog(LogLevel.OK, "Imported '${file.name}' (${file.length() / 1024} KB) into private vault.")
        } else appendLog(LogLevel.ERR, "Failed to import selected file.")
    }

    fun removeCustomPayload() = viewModelScope.launch {
        engine.removeCustomPayload()
        prefs.clearCustomPayload()
        appendLog(LogLevel.SYS, "Removed custom payload from vault.")
    }

    fun selectedProfile(): DriverProfile? {
        val state = _ui.value
        return state.profiles.firstOrNull { it.id == state.selectedProfileId } ?: state.profiles.firstOrNull()
    }

    fun currentCompatibility(): ProfileCompatibility {
        val p = selectedProfile() ?: return ProfileCompatibility(state = CompatibilityState.UNKNOWN, isCompatible = false, matchScore = 0, matchBadge = "UNKNOWN")
        val cachedKey = VerifiedProfileCache.getForProfile(settings.value.verifiedProfileKeysCache, p.id, settings.value.verifiedProfileKey)
        return engine.evaluateCompatibility(_ui.value.env, p, cachedKey)
    }

    fun requestInitializeCore(forceReload: Boolean = false, overrideMismatch: Boolean = false) {
        viewModelScope.launch {
            val state = _ui.value
            val s = settings.value
            val profile = selectedProfile() ?: return@launch

            if (s.autoClearLogsOnDeploy) _ui.update { it.copy(logs = emptyList()) }

            if (!state.env.isRootGranted) {
                appendLog(LogLevel.ERR, "Root permission required (uid=0).")
                _ui.update {
                    it.copy(
                        lastErrorSummary = "Root access not granted",
                        errorModal = ExecutionResult(false, false, 0, true, 126, "Pre-Flight", "Root permission required (uid=0)", listOf("Grant root in KernelSU Next / Magisk / APatch and retry."))
                    )
                }
                return@launch
            }

            _ui.update { it.copy(phase = LoaderPhase.SCANNING, alreadyActiveModal = null, mismatchModal = null) }
            val pre = engine.runPreFlightCheck(state.env, profile, s)
            appendLog(LogLevel.SYS, "Pre-flight scan finished in ${pre.checkDurationMs}ms.")

            if (pre.isAlreadyActive && !forceReload) {
                appendLog(LogLevel.WARN, "Execution blocked (${pre.checkDurationMs}ms): Driver already active.")
                _ui.update {
                    it.copy(
                        phase = LoaderPhase.ACTIVE, activeSinceMillis = pre.activeSinceMillis,
                        lastErrorSummary = "Already active (${pre.proofDetail})", alreadyActiveModal = pre
                    )
                }
                return@launch
            }

            val cachedKey = VerifiedProfileCache.getForProfile(s.verifiedProfileKeysCache, profile.id, s.verifiedProfileKey)
            val compat = engine.evaluateCompatibility(state.env, profile, cachedKey)
            if (!compat.isCompatible && !overrideMismatch) {
                appendLog(LogLevel.WARN, "Kernel mismatch detected for ${profile.name}.")
                _ui.update {
                    it.copy(
                        phase = LoaderPhase.STANDBY,
                        lastErrorSummary = compat.reasons.firstOrNull() ?: "Kernel mismatch",
                        mismatchModal = profile to compat
                    )
                }
                return@launch
            }

            val payloadSha = engine.computeProfilePayloadSha256(state.env, profile)
            if (PanicCircuitBreaker.isProfileQuarantined(s, profile.id, payloadSha) && !overrideMismatch && !forceReload) {
                val qReason = s.quarantinedReason.ifBlank { "Suspected kernel panic on previous load." }
                appendLog(LogLevel.ERR, "Panic Circuit Breaker blocked '${profile.name}': $qReason")
                _ui.update {
                    it.copy(
                        phase = LoaderPhase.ERROR,
                        lastErrorSummary = "Quarantined (Suspected Panic)",
                        errorModal = ExecutionResult(
                            success = false, kernelVerified = false, durationMs = 0L,
                            tempCleanedVerified = true, exitCode = 125,
                            executionMethod = "Panic Circuit Breaker",
                            summary = "Profile Quarantined (Suspected Panic)",
                            outputLines = listOf(qReason, "Clear quarantine in Settings -> Privacy & Security or switch to a verified profile before retrying.")
                        )
                    )
                }
                return@launch
            }

            _ui.update { it.copy(phase = LoaderPhase.DEPLOYING) }
            prefs.markPendingKernelLoad(profile.id, pre.bootSessionId, payloadSha)
            val (result, freshCheck) = try {
                engine.executeProfile(state.env, profile, s, forceReload = forceReload) { lvl, msg -> appendLog(lvl, msg) }
            } finally {
                prefs.clearPendingKernelLoad()
            }

            if (result.success) {
                val verKey = if (result.kernelVerified) engine.buildVerificationKeyForActiveProfile(state.env, profile) else ""
                prefs.recordActiveSession(pre.bootSessionId, profile.id, profile.name, verKey)
                if (s.loadAndAutoExit) {
                    appendLog(LogLevel.OK, "Load & Auto-Exit enabled — closing root shell and exiting cleanly.")
                    RootShellManager.close()
                    _ui.update {
                        it.copy(
                            phase = LoaderPhase.ACTIVE, lastDurationMs = result.durationMs,
                            activeSinceMillis = System.currentTimeMillis(),
                            lastDeepCheck = freshCheck ?: it.lastDeepCheck,
                            autoExitRequested = true
                        )
                    }
                } else {
                    _ui.update {
                        it.copy(
                            phase = LoaderPhase.ACTIVE, lastDurationMs = result.durationMs,
                            activeSinceMillis = System.currentTimeMillis(),
                            lastDeepCheck = freshCheck ?: it.lastDeepCheck,
                            successModal = result
                        )
                    }
                }
            } else {
                _ui.update { it.copy(phase = LoaderPhase.ERROR, lastErrorSummary = result.summary, errorModal = result) }
            }
        }
    }

    // ==================== ROOT POWER TOOLS ====================

    fun refreshCpuState() = viewModelScope.launch { _ui.update { it.copy(cpuState = RootPowerTools.probeCpuState(), changeHistory = safeChange.recentHistory()) } }
    fun applyCpuPreset(preset: String) = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.applyPerformancePreset(preset, _ui.value.cpuState.availableGovernors, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, "CPU ($preset): $msg")
        refreshCpuState()
    }
    fun applyCpuGovernor(gov: String) = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.applyCpuGovernor(gov, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, "CPU Governor: $msg")
        refreshCpuState()
    }
    fun boostRamDropCaches() = viewModelScope.launch {
        val (freedMb, freshTel) = RootPowerTools.dropKernelCaches()
        val msg = "Caches dropped • Freed ~${freedMb} MB (${freshTel.ramUsedMb}/${freshTel.ramTotalMb} MB)"
        appendLog(LogLevel.OK, msg)
        _ui.update { it.copy(env = it.env.copy(telemetry = freshTel), lastRamBoostMsg = msg) }
    }
    fun tuneSwappiness(value: Int) = viewModelScope.launch {
        val (ok, cur) = RootPowerTools.setVmSwappiness(value, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, "vm.swappiness -> $cur")
        _ui.update { it.copy(env = it.env.copy(telemetry = it.env.telemetry.copy(swappiness = cur))) }
    }
    fun loadTopProcesses() = viewModelScope.launch {
        _ui.update { it.copy(loadingProcesses = true) }
        _ui.update { it.copy(loadingProcesses = false, topProcesses = RootPowerTools.fetchTopProcesses()) }
    }
    fun terminateUserAppProcess(proc: ProcessEntry) = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.terminateUserAppProcess(proc.pid, proc.uid, proc.user, proc.name)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
        loadTopProcesses()
    }

    fun rollbackChange(key: String) = viewModelScope.launch {
        val (ok, msg) = safeChange.rollbackByKey(key)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, "Rollback: $msg")
        _ui.update { it.copy(changeHistory = safeChange.recentHistory(), networkStatusMsg = msg) }
        refreshCpuState()
    }

    fun rollbackAllSafeChanges() = viewModelScope.launch {
        val (restored, failed) = safeChange.rollbackAllActive()
        val msg = "Safe Rollback complete: $restored restored, $failed failed."
        appendLog(if (failed == 0) LogLevel.OK else LogLevel.WARN, msg)
        _ui.update { it.copy(changeHistory = safeChange.recentHistory(), networkStatusMsg = msg) }
        refreshCpuState()
    }
    fun runLatencyBenchmark() = viewModelScope.launch {
        _ui.update { it.copy(runningBenchmark = true) }
        val res = RootPowerTools.runLatencyBenchmark(engine, _ui.value.env)
        appendLog(LogLevel.OK, "Speed Benchmark: su=${res.suLatencyMs}ms, dmesg=${res.dmesgLatencyMs}ms, check=${res.preFlightLatencyMs}ms")
        _ui.update { it.copy(runningBenchmark = false, latencyBenchmark = res) }
    }
    fun refreshRootModules() = viewModelScope.launch {
        _ui.update { it.copy(loadingRootModules = true) }
        val mods = RootPowerTools.loadInstalledRootModules()
        appendLog(LogLevel.SYS, "Scanned /data/adb/modules: ${mods.size} module(s).")
        _ui.update { it.copy(loadingRootModules = false, installedRootModules = mods) }
    }
    fun toggleInstalledRootModule(moduleId: String, enable: Boolean) = viewModelScope.launch {
        if (RootPowerTools.setRootModuleEnabled(moduleId, enable)) {
            appendLog(LogLevel.OK, "Root Module '$moduleId' -> ${if (enable) "ENABLED" else "DISABLED"} (reboot to apply).")
            refreshRootModules()
        }
    }
    fun backupPartition(partitionBase: String) = viewModelScope.launch {
        _ui.update { it.copy(backingUpPartition = true) }
        val res = RootPowerTools.backupBootPartition(partitionBase)
        appendLog(if (res.success) LogLevel.OK else LogLevel.ERR, "Backup (${res.partition}): ${res.message}")
        _ui.update { it.copy(backingUpPartition = false, lastPartitionBackup = res) }
    }
    fun loadManagedApps(query: String = "") = viewModelScope.launch {
        _ui.update { it.copy(loadingApps = true) }
        _ui.update { it.copy(loadingApps = false, managedApps = RootPowerTools.listUserApps(getApplication(), query)) }
    }
    fun toggleFreezeApp(pkg: String, freeze: Boolean, currentQuery: String) = viewModelScope.launch {
        val ok = RootPowerTools.toggleFreezeApp(pkg, freeze)
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, "${if (freeze) "Froze" else "Unfroze"} $pkg")
        loadManagedApps(currentQuery)
    }
    fun forceStopApp(pkg: String) = viewModelScope.launch {
        RootPowerTools.forceStopAndTrimApp(pkg)
        appendLog(LogLevel.OK, "Force-stopped & trimmed cache: $pkg")
    }
    fun flushNetworkStack() = viewModelScope.launch {
        val (_, msg) = RootPowerTools.flushRootNetworkStack()
        appendLog(LogLevel.OK, msg)
        _ui.update { it.copy(networkStatusMsg = msg) }
    }
    fun searchProps(query: String) = viewModelScope.launch {
        _ui.update { it.copy(systemProps = RootPowerTools.searchSystemProps(query)) }
    }
    fun runCustomShellCommand(cmd: String) {
        val trimmed = cmd.trim(); if (trimmed.isBlank()) return
        viewModelScope.launch {
            _ui.update { it.copy(shellHistory = (it.shellHistory + "$ $trimmed").takeLast(120)) }
            val res = UniversalRootAdapter.execInteractiveUserCommand(trimmed)
            val lines = res.combinedOutput
            val suffix = buildString {
                append("(exit ${res.exitCode}")
                if (res.timedOut) append(", timed out")
                if (res.stdoutTruncated || res.stderrTruncated) append(", truncated")
                append(")")
            }
            val formatted = if (lines.isEmpty()) listOf(suffix) else lines + suffix
            _ui.update { it.copy(shellHistory = (it.shellHistory + formatted).takeLast(160)) }
            appendLog(if (res.succeeded) LogLevel.OK else LogLevel.WARN, "Shell: '$trimmed' -> $suffix")
        }
    }
    fun loadDmesg(filter: String) = viewModelScope.launch {
        val lines = RootShellManager.fetchDmesg(filter)
        _ui.update { it.copy(dmesgLines = lines) }
        appendLog(LogLevel.SYS, "dmesg refreshed (${lines.size} lines).")
    }
    fun loadLogcat(level: String, filter: String) = viewModelScope.launch {
        val lines = RootPowerTools.fetchLogcat(level, filter)
        _ui.update { it.copy(logcatLines = lines) }
        appendLog(LogLevel.SYS, "Logcat ($level): captured ${lines.size} lines.")
    }
    fun applyDisplayDpi(dpi: Int?) = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.setDisplayDensity(dpi, safeChange)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, msg)
        _ui.update { it.copy(displayDensity = RootPowerTools.probeDisplayDensity()) }
    }
    fun loadStorageMounts() = viewModelScope.launch {
        val mounts = RootPowerTools.analyzeStoragePartitions()
        appendLog(LogLevel.OK, "Storage Analyzer: scanned ${mounts.size} partition mount(s).")
        _ui.update { it.copy(storageMounts = mounts) }
    }
    fun exportLogsToFile() = viewModelScope.launch {
        val (ok, msg) = RootPowerTools.exportLogsToFile(getApplication(), _ui.value.logs)
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, msg)
    }
    fun runDiagnosticAudit() = viewModelScope.launch {
        val items = engine.runFullDiagnostic(_ui.value.env)
        _ui.update { it.copy(diagnosticItems = items) }
        appendLog(LogLevel.OK, "Diagnostic audit: ${items.count { it.passed }}/${items.size} passed.")
    }
    fun toggleSeLinuxMode() = viewModelScope.launch {
        val currentEnforcing = _ui.value.env.seLinuxMode.equals("Enforcing", true)
        val (ok, newMode) = RootShellManager.toggleSeLinux(targetPermissive = currentEnforcing)
        appendLog(if (ok) LogLevel.OK else LogLevel.WARN, "SELinux -> $newMode")
        _ui.update { it.copy(env = it.env.copy(seLinuxMode = newMode)) }
    }
    fun runPanicReset() = viewModelScope.launch {
        engine.panicCleanAndReset()
        prefs.clearSessionState()
        _ui.update { it.copy(phase = LoaderPhase.STANDBY, activeSinceMillis = 0L) }
        appendLog(LogLevel.OK, "Panic Clean complete: temp & session seal cleared.")
    }
    fun resetAllSettings() = viewModelScope.launch {
        prefs.resetAllPreferences()
        appendLog(LogLevel.WARN, "All preferences restored to defaults.")
    }
    fun triggerPowerAction(mode: String) = viewModelScope.launch {
        appendLog(LogLevel.WARN, "Dispatching instant power command: $mode")
        RootShellManager.powerAction(mode)
    }

    // ==================== CONFIG BACKUP & UNIFIED AUTO-UPDATER ====================

    fun exportConfigJson() = viewModelScope.launch {
        val (ok, msg) = ConfigBackupManager.exportToDisk(getApplication(), settings.value)
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, "Config Export: $msg")
        _ui.update { it.copy(configBackupMsg = msg) }
    }

    fun importConfigJson() = viewModelScope.launch {
        val (ok, msg) = ConfigBackupManager.importFromDisk(prefs)
        appendLog(if (ok) LogLevel.OK else LogLevel.ERR, "Config Restore: $msg")
        _ui.update { it.copy(configBackupMsg = msg) }
    }

    fun checkForUpdates(showResultModal: Boolean = true) = viewModelScope.launch {
        _ui.update { it.copy(updateStatus = it.updateStatus.copy(checking = true)) }
        val result = UpdateChecker.checkLatestRelease()
        _ui.update { it.copy(updateStatus = result, showUpdateModal = showResultModal) }
        appendLog(LogLevel.SYS, "Update check: ${result.message}")
    }

    fun installLatestUpdateWithRoot() {
        val status = _ui.value.updateStatus
        if (status.apkDownloadUrl.isBlank() || status.downloading || status.installing) return
        activeUpdateJob?.cancel()
        activeUpdateJob = viewModelScope.launch {
            try {
                _ui.update { it.copy(updateStatus = it.updateStatus.copy(downloading = true, downloadProgress = 0, message = "Downloading ${status.latestTag}...")) }
                appendLog(LogLevel.SYS, "Downloading ${status.latestTag} for SHA-256 + signing continuity verification...")
                val (ok, msg) = UpdateChecker.downloadAndInstallWithRoot(getApplication(), status.apkDownloadUrl, status.sha256Url) { pct ->
                    _ui.update {
                        it.copy(updateStatus = it.updateStatus.copy(
                            downloading = pct < 100, installing = pct >= 100, downloadProgress = pct,
                            message = if (pct < 100) "Downloading... $pct%" else "Installing verified APK via Root..."
                        ))
                    }
                }
                appendLog(if (ok) LogLevel.OK else LogLevel.ERR, msg)
                _ui.update { it.copy(updateStatus = it.updateStatus.copy(downloading = false, installing = false, message = msg)) }
            } catch (ce: CancellationException) {
                appendLog(LogLevel.WARN, "OTA update cancelled; temporary files cleaned up.")
                _ui.update { it.copy(updateStatus = it.updateStatus.copy(downloading = false, installing = false, downloadProgress = 0, message = "Update cancelled.")) }
                throw ce
            }
        }
    }

    fun cancelOngoingUpdate() {
        activeUpdateJob?.cancel()
        activeUpdateJob = null
    }

    /**
     * Checks for updates in the background and notifies the user ONLY.
     * Never silently downloads or installs an APK without explicit user confirmation.
     */
    private suspend fun backgroundUpdateCheckOnly() {
        val result = UpdateChecker.checkLatestRelease()
        _ui.update { it.copy(updateStatus = result) }
        if (result.hasUpdate) {
            appendLog(LogLevel.OK, "Update ${result.latestTag} available — tap Install to verify SHA-256 & signing continuity.")
        }
    }

    // ==================== SETTINGS SETTERS (35+ CONTROLS) ====================

    fun setTheme(mode: AppThemeMode) = viewModelScope.launch { prefs.setTheme(mode) }
    fun setAccent(accent: AppAccent) = viewModelScope.launch { prefs.setAccent(accent) }
    fun setCardStyle(style: CardStylePreset) = viewModelScope.launch { prefs.setCardStyle(style) }
    fun setBorderStyle(style: BorderStylePreset) = viewModelScope.launch { prefs.setBorderStyle(style) }
    fun setFontScale(scale: FontScalePreset) = viewModelScope.launch { prefs.setFontScale(scale) }
    fun setNavBarStyle(style: NavBarStyle) = viewModelScope.launch { prefs.setNavBarStyle(style) }
    fun setNavAutoHide(enabled: Boolean) = viewModelScope.launch { prefs.setNavAutoHide(enabled) }
    fun setTelemetryStrip(enabled: Boolean) = viewModelScope.launch { prefs.setTelemetryStrip(enabled) }
    fun setCompactDensity(enabled: Boolean) = viewModelScope.launch { prefs.setCompactDensity(enabled) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { prefs.setLanguage(lang) }
    fun setAnimationSpeed(speed: SpeedPreset) = viewModelScope.launch { prefs.setAnimationSpeed(speed) }
    fun setLogTypingSpeed(speed: SpeedPreset) = viewModelScope.launch { prefs.setLogTypingSpeed(speed) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { prefs.setHaptics(enabled) }
    fun setExecutionMode(mode: ExecutionEngineMode) = viewModelScope.launch { prefs.setExecutionMode(mode) }
    fun setAutoVerifyPostLoad(enabled: Boolean) = viewModelScope.launch { prefs.setAutoVerifyPostLoad(enabled) }
    fun setCoreTempShredder(enabled: Boolean) = viewModelScope.launch { prefs.setCoreTempShredder(enabled) }
    fun setSessionGuard(enabled: Boolean) = viewModelScope.launch { prefs.setSessionGuard(enabled) }
    fun setAutoSelectMatchingProfile(enabled: Boolean) = viewModelScope.launch { prefs.setAutoSelectMatchingProfile(enabled) }
    fun setAutoStartBoot(enabled: Boolean) = viewModelScope.launch { prefs.setAutoStartBoot(enabled) }
    fun setBootApplyKernelDriver(enabled: Boolean) = viewModelScope.launch { prefs.setBootApplyKernelDriver(enabled) }
    fun setBootApplyMemoryOptimizer(enabled: Boolean) = viewModelScope.launch { prefs.setBootApplyMemoryOptimizer(enabled) }
    fun setBootApplyIoBoost(enabled: Boolean) = viewModelScope.launch { prefs.setBootApplyIoBoost(enabled) }
    fun setBootApplyThermalGuard(enabled: Boolean) = viewModelScope.launch { prefs.setBootApplyThermalGuard(enabled) }
    fun setBootDelay(seconds: Int) = viewModelScope.launch { prefs.setBootDelay(seconds) }
    fun setBootloopWatchdog(enabled: Boolean) = viewModelScope.launch { prefs.setBootloopWatchdog(enabled) }
    fun setAutoCheckUpdate(enabled: Boolean) = viewModelScope.launch { prefs.setAutoCheckUpdate(enabled) }
    fun setAutoUpdateWithRoot(enabled: Boolean) = viewModelScope.launch { prefs.setAutoUpdateWithRoot(enabled) }
    fun setLogBufferLimit(limit: Int) = viewModelScope.launch { prefs.setLogBufferLimit(limit) }
    fun setShowLogMilliseconds(enabled: Boolean) = viewModelScope.launch { prefs.setShowLogMilliseconds(enabled) }
    fun setConsoleFontSizeSp(sp: Int) = viewModelScope.launch { prefs.setConsoleFontSizeSp(sp) }
    fun setAllowUnverifiedModuleReviewOnly(enabled: Boolean) = viewModelScope.launch { prefs.setAllowUnverifiedModuleReviewOnly(enabled) }
    fun setAutoClearLogsOnDeploy(enabled: Boolean) = viewModelScope.launch { prefs.setAutoClearLogsOnDeploy(enabled) }
    fun setHideRecentsSecure(enabled: Boolean) = viewModelScope.launch { prefs.setHideRecentsSecure(enabled) }
    fun setCloakRecents(enabled: Boolean) = viewModelScope.launch { prefs.setCloakRecents(enabled) }
    fun setLoadAndAutoExit(enabled: Boolean) = viewModelScope.launch { prefs.setLoadAndAutoExit(enabled) }
    fun clearPanicQuarantine() = viewModelScope.launch {
        prefs.clearPanicQuarantine()
        appendLog(LogLevel.OK, "Panic Circuit Breaker quarantine cleared manually.")
    }
    fun runHideSyncAudit() = viewModelScope.launch {
        _ui.update { it.copy(auditingHide = true) }
        val report = HideSyncAuditor.runReadOnlyAudit(_ui.value.env, settings.value)
        appendLog(LogLevel.OK, "Hide Sync Audit finished (${report.durationMs}ms): ${report.score}/100 (${report.gradeLabel}).")
        _ui.update { it.copy(auditingHide = false, hideAuditReport = report) }
    }
    fun setAppLock(enabled: Boolean) = viewModelScope.launch { prefs.setAppLock(enabled) }
    fun setStealthDisguise(enabled: Boolean) = viewModelScope.launch {
        if (StealthManager.applyLauncherDisguise(getApplication(), enabled)) {
            prefs.setStealthDisguise(enabled)
            appendLog(LogLevel.OK, if (enabled) "Launcher switched to 'System Notes'." else "Restored 'Prime Loader' launcher.")
        }
    }

    fun appendLog(level: LogLevel, message: String) {
        val maxKeep = settings.value.logBufferLimit
        _ui.update { state -> state.copy(logs = (state.logs + LogEntry(level = level, message = message)).takeLast(maxKeep)) }
    }
}
