package com.primemonir.loader

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.primemonir.loader.core.AppThemeMode
import com.primemonir.loader.core.LoaderPhase
import com.primemonir.loader.core.NavTab
import com.primemonir.loader.core.SettingsSubPage
import com.primemonir.loader.core.StealthManager
import com.primemonir.loader.ui.components.AlreadyActiveEmergencyModal
import com.primemonir.loader.ui.components.DeepCheckResultModal
import com.primemonir.loader.ui.components.ExecutionErrorModal
import com.primemonir.loader.ui.components.ExecutionSuccessModal
import com.primemonir.loader.ui.components.HelpSupportModal
import com.primemonir.loader.ui.components.ModuleTrustReviewModal
import com.primemonir.loader.ui.components.PrimeNavBar
import com.primemonir.loader.ui.components.PrimeStickyHeader
import com.primemonir.loader.ui.components.ProfileMismatchWarningModal
import com.primemonir.loader.ui.components.UpdateCheckResultModal
import com.primemonir.loader.ui.screens.AnimatedSplashEntry
import com.primemonir.loader.ui.screens.BiometricLockOverlay
import com.primemonir.loader.ui.screens.DeviceScreen
import com.primemonir.loader.ui.screens.HomeScreen
import com.primemonir.loader.ui.screens.ModulesScreen
import com.primemonir.loader.ui.screens.RootGuardGateScreen
import com.primemonir.loader.ui.screens.SettingsScreen
import com.primemonir.loader.ui.screens.ToolsScreen
import com.primemonir.loader.ui.strings.stringsFor
import com.primemonir.loader.ui.theme.LocalPrimePalette
import com.primemonir.loader.ui.theme.PrimeTheme
import com.primemonir.loader.ui.viewmodel.PrimeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: PrimeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsState()
            val ui by viewModel.ui.collectAsState()
            val strings = remember(settings.language) { stringsFor(settings.language) }
            val systemDark = isSystemInDarkTheme()

            LaunchedEffect(settings.hideRecentsAndScreenshots, settings.cloakRecentsEnabled, settings.stealthDisguiseEnabled) {
                StealthManager.applyWindowPrivacy(
                    activity = this@MainActivity,
                    blockScreenshots = settings.hideRecentsAndScreenshots,
                    cloakRecents = settings.cloakRecentsEnabled,
                    disguiseTaskLabel = settings.stealthDisguiseEnabled
                )
            }

            LaunchedEffect(ui.autoExitRequested) {
                if (ui.autoExitRequested) {
                    delay(450L)
                    finishAndRemoveTask()
                    android.os.Process.killProcess(android.os.Process.myPid())
                }
            }

            LaunchedEffect(settings.themeMode, systemDark) {
                val lightIcons = when (settings.themeMode) {
                    AppThemeMode.DAY -> true
                    AppThemeMode.SYSTEM -> !systemDark
                    else -> false
                }
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = lightIcons
                    isAppearanceLightNavigationBars = lightIcons
                }
            }

            PrimeTheme(
                themeMode = settings.themeMode,
                accent = settings.accent,
                cardStyle = settings.cardStyle,
                borderStyle = settings.borderStyle,
                fontScale = settings.fontScale,
                compactDensity = settings.compactDensity,
                language = settings.language
            ) {
                val palette = LocalPrimePalette.current

                Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
                    when {
                        !ui.splashDone -> AnimatedSplashEntry(speedPreset = settings.animationSpeed, isStillLoading = !ui.env.checked) { viewModel.finishSplash() }
                        ui.lockedByBiometric -> BiometricLockOverlay(settings.hapticsEnabled) { launchBiometricPrompt() }
                        ui.env.checked && !ui.env.isRootGranted && !ui.safePreviewBypassRootGate -> RootGuardGateScreen(
                            env = ui.env, hapticsEnabled = settings.hapticsEnabled,
                            onRetryRoot = { viewModel.refreshEnvironment() },
                            onSafePreview = { viewModel.enterSafePreviewWithoutRoot() },
                            onHelp = { viewModel.setHelpModalVisible(true) }
                        )
                        else -> PrimeMainShell(viewModel = viewModel)
                    }

                    ui.alreadyActiveModal?.let { report ->
                        AlreadyActiveEmergencyModal(
                            report = report,
                            profileName = viewModel.selectedProfile()?.name ?: "Smart Auto-Match Driver",
                            hapticsEnabled = settings.hapticsEnabled,
                            onClose = { viewModel.dismissModals() },
                            onForceReload = { viewModel.requestInitializeCore(forceReload = true) },
                            onHelp = { viewModel.dismissModals(); viewModel.setHelpModalVisible(true) }
                        )
                    }
                    ui.mismatchModal?.let { (profile, compat) ->
                        ProfileMismatchWarningModal(
                            env = ui.env, profile = profile, compatibility = compat,
                            hapticsEnabled = settings.hapticsEnabled,
                            onCancel = { viewModel.dismissModals() },
                            onOverrideConfirm = { viewModel.requestInitializeCore(overrideMismatch = true) },
                            onHelp = { viewModel.dismissModals(); viewModel.setHelpModalVisible(true) }
                        )
                    }
                    ui.successModal?.let { res ->
                        ExecutionSuccessModal(
                            result = res,
                            profileName = viewModel.selectedProfile()?.name ?: "Smart Auto-Match Driver",
                            hapticsEnabled = settings.hapticsEnabled,
                            onDone = { viewModel.dismissModals() }
                        )
                    }
                    ui.errorModal?.let { err ->
                        ExecutionErrorModal(
                            result = err, hapticsEnabled = settings.hapticsEnabled,
                            onClose = { viewModel.dismissModals() },
                            onHelp = { viewModel.dismissModals(); viewModel.setHelpModalVisible(true) }
                        )
                    }
                    ui.deepCheckModal?.let { deep ->
                        DeepCheckResultModal(deep, settings.hapticsEnabled) { viewModel.dismissModals() }
                    }
                    if (ui.showUpdateModal) {
                        UpdateCheckResultModal(
                            status = ui.updateStatus,
                            hapticsEnabled = settings.hapticsEnabled,
                            onInstallRoot = { viewModel.installLatestUpdateWithRoot() },
                            onRetry = { viewModel.checkForUpdates(showResultModal = true) },
                            onDismiss = { viewModel.dismissUpdateModal() }
                        )
                    }
                    ui.pendingModuleTrust?.let { (_, trustRep) ->
                        ModuleTrustReviewModal(
                            report = trustRep,
                            hapticsEnabled = settings.hapticsEnabled,
                            onConfirmInstall = { viewModel.confirmInstallValidatedModule() },
                            onDismiss = { viewModel.dismissModuleTrustModal() }
                        )
                    }
                    if (ui.showHelpModal) {
                        HelpSupportModal(strings, ui.env, ui.lastErrorSummary, settings.hapticsEnabled) { viewModel.setHelpModalVisible(false) }
                    }
                }
            }
        }
    }

    private fun launchBiometricPrompt() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.unlockBiometric()
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = viewModel.unlockBiometric()
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Prime Loader")
                .setSubtitle("Verify your identity to access kernel & root utilities")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }
}

@Composable
private fun PrimeMainShell(viewModel: PrimeViewModel) {
    val settings by viewModel.settings.collectAsState()
    val ui by viewModel.ui.collectAsState()
    val liveTelemetry by viewModel.liveTelemetry.collectAsState()
    val strings = remember(settings.language) { stringsFor(settings.language) }
    val scope = rememberCoroutineScope()
    val stateHolder = rememberSaveableStateHolder()

    val homeState = rememberLazyListState()
    val deviceState = rememberLazyListState()
    val modulesState = rememberLazyListState()
    val toolsState = rememberLazyListState()
    val settingsState = rememberLazyListState()

    fun listStateFor(tab: NavTab): LazyListState = when (tab) {
        NavTab.HOME -> homeState
        NavTab.DEVICE -> deviceState
        NavTab.MODULES -> modulesState
        NavTab.TOOLS -> toolsState
        NavTab.SETTINGS -> settingsState
    }

    val activeListState = listStateFor(ui.currentTab)

    val headerCollapsed by remember(activeListState) {
        derivedStateOf { activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 36 }
    }

    var navScrollVisible by remember { mutableStateOf(true) }

    // Auto-scroll smoothly to top whenever switching tabs & reveal nav bar cleanly!
    LaunchedEffect(ui.currentTab) {
        navScrollVisible = true
        listStateFor(ui.currentTab).scrollToItem(0)
    }
    LaunchedEffect(ui.settingsSubPage) { navScrollVisible = true }

    val navAutoHideConnection = remember(settings.navAutoHideOnScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (settings.navAutoHideOnScroll) {
                    if (available.y < -12f) navScrollVisible = false
                    else if (available.y > 8f) navScrollVisible = true
                } else {
                    navScrollVisible = true
                }
                return Offset.Zero
            }
        }
    }

    BackHandler(enabled = ui.currentTab == NavTab.SETTINGS && ui.settingsSubPage != SettingsSubPage.HUB) {
        viewModel.navigateSettingsBack()
    }
    BackHandler(enabled = ui.currentTab != NavTab.HOME && !(ui.currentTab == NavTab.SETTINGS && ui.settingsSubPage != SettingsSubPage.HUB)) {
        viewModel.jumpToHomeDashboard()
    }

    // Hide bottom navigation on ANY Settings sub-page AND when Home console is expanded!
    val inSettingsSubPage = ui.currentTab == NavTab.SETTINGS && ui.settingsSubPage != SettingsSubPage.HUB
    val navVisible = navScrollVisible && !inSettingsSubPage && !(ui.currentTab == NavTab.HOME && ui.consoleExpanded)
    val tabFadeMs = (140 * settings.animationSpeed.factor).toInt().coerceAtLeast(1)

    val phaseLabel = when (ui.phase) {
        LoaderPhase.ACTIVE -> strings.statusActive
        LoaderPhase.SCANNING -> strings.statusScanning
        LoaderPhase.DEPLOYING -> strings.statusDeploying
        LoaderPhase.ERROR -> "ERROR"
        LoaderPhase.STANDBY -> strings.statusStandby
    }

    Box(modifier = Modifier.fillMaxSize().nestedScroll(navAutoHideConnection)) {
        Column(modifier = Modifier.fillMaxSize()) {
            PrimeStickyHeader(
                appName = strings.appName,
                phaseLabel = phaseLabel,
                phase = ui.phase,
                themeMode = settings.themeMode,
                env = ui.env,
                showTelemetryStrip = settings.telemetryStripEnabled,
                collapsed = headerCollapsed,
                hapticsEnabled = settings.hapticsEnabled,
                onBrandHomeClick = {
                    viewModel.jumpToHomeDashboard()
                    scope.launch { homeState.animateScrollToItem(0) }
                },
                onInfoClick = { viewModel.setHelpModalVisible(true) },
                liveTelemetry = liveTelemetry
            )

            AnimatedContent(
                targetState = ui.currentTab,
                transitionSpec = {
                    fadeIn(tween(durationMillis = tabFadeMs, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(durationMillis = (tabFadeMs * 0.78f).toInt().coerceAtLeast(1), easing = FastOutSlowInEasing))
                },
                label = "snappyTabSwitch",
                modifier = Modifier.weight(1f)
            ) { tab ->
                stateHolder.SaveableStateProvider(tab.name) {
                when (tab) {
                    NavTab.HOME -> HomeScreen(
                        env = ui.env,
                        cpuState = ui.cpuState,
                        profiles = ui.profiles,
                        selectedProfile = viewModel.selectedProfile(),
                        compatibility = viewModel.currentCompatibility(),
                        phase = ui.phase,
                        lastDurationMs = ui.lastDurationMs,
                        activeSinceMillis = ui.activeSinceMillis,
                        checkingDriver = ui.checkingDriver,
                        logs = ui.logs,
                        consoleExpanded = ui.consoleExpanded,
                        updateStatus = ui.updateStatus,
                        guardianArmed = ui.guardianStatus.installed,
                        settings = settings,
                        strings = strings,
                        listState = homeState,
                        onRefreshEnv = { viewModel.refreshEnvironment() },
                        onOpenDeviceTab = { viewModel.selectTab(NavTab.DEVICE) },
                        onSelectProfile = { viewModel.selectProfile(it) },
                        onImportPayload = { uri, name -> viewModel.importCustomPayload(uri, name) },
                        onRemoveCustomPayload = { viewModel.removeCustomPayload() },
                        onInitializeClick = { viewModel.requestInitializeCore() },
                        onQuickDeepCheck = { viewModel.runDeepKernelDriverCheck(showModal = true, deepScan = false) },
                        onToggleConsole = { viewModel.toggleConsoleExpanded() },
                        onClearLogs = { viewModel.clearLogs() },
                        onExportLogsFile = { viewModel.exportLogsToFile() },
                        onInstallUpdate = { viewModel.installLatestUpdateWithRoot() }
                    )
                    NavTab.DEVICE -> DeviceScreen(
                        report = ui.deviceReport,
                        intelligence = ui.deviceIntelligence,
                        capabilities = ui.capabilities,
                        inspecting = ui.inspectingDevice,
                        backingUpPartition = ui.backingUpPartition,
                        lastPartitionBackup = ui.lastPartitionBackup,
                        settings = settings,
                        title = strings.deviceTitle,
                        subtitle = strings.deviceSubtitle,
                        listState = deviceState,
                        onRefreshDevice = { viewModel.refreshDeviceAudit() },
                        onBackupPartition = { part -> viewModel.backupDiscoveredPartition(part) }
                    )
                    NavTab.MODULES -> ModulesScreen(
                        settings = settings,
                        strings = strings,
                        guardianStatus = ui.guardianStatus,
                        guardianBusy = ui.guardianBusy,
                        ioState = ui.ioState,
                        networkState = ui.networkState,
                        healthScan = ui.healthScan,
                        zramState = ui.zramState,
                        moduleFlashMsg = ui.moduleFlashMsg,
                        loadingRootModules = ui.loadingRootModules,
                        adaptiveRecommendations = ui.adaptiveRecommendations,
                        installedRootModules = ui.installedRootModules,
                        listState = modulesState,
                        onRefreshGuardian = { viewModel.refreshGuardianStatus() },
                        onInstallGuardian = { th, to, lkg, vp -> viewModel.installOrUpdateGuardian(th, to, lkg, vp) },
                        onUninstallGuardian = { viewModel.uninstallGuardian() },
                        onSaveLkgSnapshot = { viewModel.saveLkgSnapshot() },
                        onRestoreQuarantined = { viewModel.restoreQuarantinedModules() },
                        onClearRescueLogs = { viewModel.clearGuardianLogs() },
                        onToggleWhitelistModule = { id, wl -> viewModel.toggleGuardianWhitelist(id, wl) },
                        onToggleCoreShredder = { viewModel.setCoreTempShredder(it) },
                        onToggleAutoProfile = { viewModel.setAutoSelectMatchingProfile(it) },
                        onToggleAutoBoot = { viewModel.setAutoStartBoot(it) },
                        onToggleSessionGuard = { viewModel.setSessionGuard(it) },
                        onToggleThermalGuard = { viewModel.toggleThermalGuard(it) },
                        onSetThermalThreshold = { viewModel.setThermalThreshold(it) },
                        onRunThermalGuardNow = { viewModel.runThermalGuardNow() },
                        onToggleMemoryOptimizer = { viewModel.toggleMemoryOptimizer(it) },
                        onToggleIoBoost = { viewModel.toggleIoBoost(it) },
                        onToggleAggressiveDoze = { viewModel.toggleAggressiveDoze(it) },
                        onToggleNetworkTuner = { viewModel.toggleNetworkTuner(it) },
                        onApplyTcpAlgo = { viewModel.applyTcpCongestionAlgo(it) },
                        onFlushNetwork = { viewModel.flushNetworkStack() },
                        onTogglePanicWatcher = { viewModel.togglePanicWatcher(it) },
                        onToggleAvcMonitor = { viewModel.toggleAvcMonitor(it) },
                        onScanKernelHealth = { viewModel.scanKernelHealth() },
                        onRunDex2Oat = { viewModel.runDex2OatOptimizer() },
                        onToggleUnverifiedModuleReview = { viewModel.setAllowUnverifiedModuleReviewOnly(it) },
                        onInstallModuleZip = { uri, name -> viewModel.inspectModuleZipForTrust(uri, name) },
                        onRefreshRootModules = { viewModel.refreshRootModules() },
                        onToggleRootModule = { id, en -> viewModel.toggleInstalledRootModule(id, en) }
                    )
                    NavTab.TOOLS -> ToolsScreen(
                        ui = ui,
                        settings = settings,
                        strings = strings,
                        listState = toolsState,
                        onRunDeepCheck = { viewModel.runDeepKernelDriverCheck(showModal = true, deepScan = true) },
                        onRefreshCpu = { viewModel.refreshCpuState() },
                        onApplyCpuPreset = { viewModel.applyCpuPreset(it) },
                        onApplyCpuGovernor = { viewModel.applyCpuGovernor(it) },
                        onBoostRam = { viewModel.boostRamDropCaches() },
                        onTuneSwappiness = { viewModel.tuneSwappiness(it) },
                        onLoadProcesses = { viewModel.loadTopProcesses() },
                        onKillProcess = { proc -> viewModel.terminateUserAppProcess(proc) },
                        onRunBenchmark = { viewModel.runLatencyBenchmark() },
                        onBackupPartition = { viewModel.backupPartition(it) },
                        onLoadApps = { viewModel.loadManagedApps(it) },
                        onToggleFreezeApp = { pkg, frz, q -> viewModel.toggleFreezeApp(pkg, frz, q) },
                        onForceStopApp = { viewModel.forceStopApp(it) },
                        onFlushNetwork = { viewModel.flushNetworkStack() },
                        onRollbackChange = { viewModel.rollbackChange(it) },
                        onRollbackAllChanges = { viewModel.rollbackAllSafeChanges() },
                        onSearchProps = { viewModel.searchProps(it) },
                        onRunShell = { viewModel.runCustomShellCommand(it) },
                        onLoadDmesg = { viewModel.loadDmesg(it) },
                        onRunDiagnostic = { viewModel.runDiagnosticAudit() },
                        onToggleSeLinux = { viewModel.toggleSeLinuxMode() },
                        onLoadLogcat = { lvl, q -> viewModel.loadLogcat(lvl, q) },
                        onSetDisplayDpi = { viewModel.applyDisplayDpi(it) },
                        onLoadStorage = { viewModel.loadStorageMounts() },
                        onPanicReset = { viewModel.runPanicReset() },
                        onPowerAction = { viewModel.triggerPowerAction(it) }
                    )
                    NavTab.SETTINGS -> SettingsScreen(
                        subPage = ui.settingsSubPage,
                        settings = settings,
                        strings = strings,
                        logs = ui.logs,
                        updateStatus = ui.updateStatus,
                        configBackupMsg = ui.configBackupMsg,
                        listState = settingsState,
                        onOpenSubPage = { viewModel.openSettingsSubPage(it) },
                        onBackToHub = { viewModel.navigateSettingsBack() },
                        onSetLanguage = { viewModel.setLanguage(it) },
                        onSetTheme = { viewModel.setTheme(it) },
                        onSetAccent = { viewModel.setAccent(it) },
                        onSetCardStyle = { viewModel.setCardStyle(it) },
                        onSetBorderStyle = { viewModel.setBorderStyle(it) },
                        onSetFontScale = { viewModel.setFontScale(it) },
                        onSetNavBarStyle = { viewModel.setNavBarStyle(it) },
                        onSetNavAutoHide = { viewModel.setNavAutoHide(it) },
                        onSetTelemetryStrip = { viewModel.setTelemetryStrip(it) },
                        onSetCompactDensity = { viewModel.setCompactDensity(it) },
                        onSetAnimSpeed = { viewModel.setAnimationSpeed(it) },
                        onSetLogSpeed = { viewModel.setLogTypingSpeed(it) },
                        onSetHaptics = { viewModel.setHaptics(it) },
                        onSetExecutionMode = { viewModel.setExecutionMode(it) },
                        onSetAutoVerify = { viewModel.setAutoVerifyPostLoad(it) },
                        onSetCoreShredder = { viewModel.setCoreTempShredder(it) },
                        onSetSessionGuard = { viewModel.setSessionGuard(it) },
                        onSetAutoSelectProfile = { viewModel.setAutoSelectMatchingProfile(it) },
                        onSetAutoBoot = { viewModel.setAutoStartBoot(it) },
                        onSetBootApplyKernel = { viewModel.setBootApplyKernelDriver(it) },
                        onSetBootApplyMem = { viewModel.setBootApplyMemoryOptimizer(it) },
                        onSetBootApplyIo = { viewModel.setBootApplyIoBoost(it) },
                        onSetBootApplyThermal = { viewModel.setBootApplyThermalGuard(it) },
                        onSetBootDelay = { viewModel.setBootDelay(it) },
                        onSetWatchdog = { viewModel.setBootloopWatchdog(it) },
                        onSetAutoCheckUpdate = { viewModel.setAutoCheckUpdate(it) },
                        onSetAutoUpdateRoot = { viewModel.setAutoUpdateWithRoot(it) },
                        onSetLogBuffer = { viewModel.setLogBufferLimit(it) },
                        onSetShowLogMs = { viewModel.setShowLogMilliseconds(it) },
                        onSetConsoleFontSize = { viewModel.setConsoleFontSizeSp(it) },
                        onSetAutoClearLogs = { viewModel.setAutoClearLogsOnDeploy(it) },
                        onClearLogs = { viewModel.clearLogs() },
                        onExportLogsFile = { viewModel.exportLogsToFile() },
                        onSetFlagSecure = { viewModel.setHideRecentsSecure(it) },
                        onSetAppLock = { viewModel.setAppLock(it) },
                        onSetStealthDisguise = { viewModel.setStealthDisguise(it) },
                        onExportConfigJson = { viewModel.exportConfigJson() },
                        onImportConfigJson = { viewModel.importConfigJson() },
                        onPanicReset = { viewModel.runPanicReset() },
                        onRemoveCustomPayload = { viewModel.removeCustomPayload() },
                        onResetAllSettings = { viewModel.resetAllSettings() },
                        onCheckUpdatesWithModal = { viewModel.checkForUpdates(showResultModal = true) },
                        onInstallUpdateRoot = { viewModel.installLatestUpdateWithRoot() },
                        onCancelUpdate = { viewModel.cancelOngoingUpdate() },
                        hideAuditReport = ui.hideAuditReport,
                        auditingHide = ui.auditingHide,
                        onRunHideAudit = { viewModel.runHideSyncAudit() },
                        onSetCloakRecents = { viewModel.setCloakRecents(it) },
                        onSetLoadAndAutoExit = { viewModel.setLoadAndAutoExit(it) },
                        onClearPanicQuarantine = { viewModel.clearPanicQuarantine() }
                    )
                }
                }
            }
        }

        PrimeNavBar(
            currentTab = ui.currentTab,
            tabLabelFor = { tab -> strings.labelForTab(tab) },
            navBarStyle = settings.navBarStyle,
            visible = navVisible,
            hapticsEnabled = settings.hapticsEnabled,
            onSelect = { tab -> viewModel.selectTab(tab) },
            onReselect = { tab ->
                scope.launch { listStateFor(tab).animateScrollToItem(0) }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
