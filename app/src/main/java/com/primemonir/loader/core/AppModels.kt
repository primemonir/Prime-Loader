package com.primemonir.loader.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ==================== APPEARANCE, NAVIGATION & LOCALIZATION ====================

enum class AppThemeMode { DAY, NIGHT, AMOLED, SYSTEM }
enum class AppAccent { EMERALD, SLATE, INDIGO, AMBER, CRIMSON, TEAL }
enum class AppLanguage(val code: String, val nativeName: String, val englishName: String, val isRtl: Boolean = false) {
    EN("en", "English", "English"),
    BN("bn", "বাংলা", "Bengali"),
    HI("hi", "हिन्दी", "Hindi"),
    AR("ar", "العربية", "Arabic", isRtl = true),
    ID("id", "Bahasa Indonesia", "Indonesian"),
    RU("ru", "Русский", "Russian")
}

enum class SpeedPreset(val factor: Float) { INSTANT(0f), FAST(0.55f), NORMAL(1.0f) }
enum class ExecutionEngineMode { AUTO_ELF_FIRST, DIRECT_SH_SCRIPT, STRICT_ELF_ONLY }
enum class CardStylePreset(val cornerDp: Int) { SHARP(12), BALANCED(18), SOFT(24) }
enum class FontScalePreset(val scale: Float) { SMALL(0.92f), STANDARD(1.0f), LARGE(1.08f) }
enum class BorderStylePreset(val widthDp: Float) { SUBTLE(0.8f), STANDARD(1.0f), CRISP(1.5f) }
enum class NavBarStyle { FLOATING_PILL, DOCKED_BAR }

enum class NavTab { HOME, DEVICE, MODULES, TOOLS, SETTINGS }

enum class SettingsSubPage {
    HUB,
    APPEARANCE,
    LANGUAGE,
    KERNEL_ENGINE,
    BOOT_AUTOMATION,
    AUTO_UPDATES,
    CONSOLE_LOGGING,
    PRIVACY_SECURITY,
    MAINTENANCE,
    USER_MANUAL,
    ABOUT_APP,
    DEVELOPER_PROFILE
}

enum class LoaderPhase { STANDBY, SCANNING, DEPLOYING, ACTIVE, ERROR }
enum class RootFailureReason { NONE, NO_SU_BINARY, PERMISSION_DENIED, SHELL_TIMEOUT }
enum class LogLevel { SYS, OK, WARN, ERR }

enum class RootPersistenceType { PERMANENT, TEMPORARY_LKM_JAILBREAK, UNKNOWN, NOT_ROOTED }
enum class VerifiedBootState { GREEN, YELLOW, ORANGE, RED, UNKNOWN }

// ==================== TELEMETRY & LOGGING ====================

data class LogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()),
    val level: LogLevel,
    val message: String
)

data class HardwareTelemetry(
    val ramUsedMb: Int = 0,
    val ramTotalMb: Int = 0,
    val swapUsedMb: Int = 0,
    val swapTotalMb: Int = 0,
    val swappiness: Int = 60,
    val vfsCachePressure: Int = 100,
    val batteryPercent: Int = -1,
    val batteryTempC: Float = 0f,
    val uptimeLabel: String = "0m",
    val cpuCores: Int = Runtime.getRuntime().availableProcessors()
)

data class CpuState(
    val currentGovernor: String = "Unknown",
    val availableGovernors: List<String> = emptyList(),
    val currentFreqMhz: Int = 0,
    val maxFreqMhz: Int = 0,
    val policyCount: Int = 1,
    val cpuTempC: Float = 0f
)

data class ProcessEntry(
    val pid: Int,
    val user: String,
    val cpuPct: String,
    val memMb: String,
    val name: String,
    val isProtected: Boolean = false
)

data class LatencyBenchmarkResult(
    val suLatencyMs: Long,
    val dmesgLatencyMs: Long,
    val preFlightLatencyMs: Long,
    val totalMs: Long
)

data class RootModuleEntry(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val enabled: Boolean
)

data class ManagedAppEntry(
    val packageName: String,
    val label: String,
    val disabled: Boolean
)

data class WifiCredentialEntry(
    val ssid: String,
    val password: String,
    val security: String
)

// ==================== DEEP DEVICE INSPECTOR & PARTITIONS ====================

data class PartitionInfo(
    val name: String,
    val blockPath: String,
    val sizeMb: String,
    val isSlotSpecific: Boolean,
    val description: String
)

data class PartitionBackupResult(
    val success: Boolean,
    val partition: String,
    val outputPath: String,
    val sizeMb: String,
    val sha256: String,
    val message: String
)

data class DeviceFullReport(
    val inspectedAt: String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
    val inspectDurationMs: Long = 0L,
    // Boot & Verified Security
    val bootloaderUnlocked: Boolean? = null,
    val flashLockedRaw: String = "Unknown",
    val verifiedBootState: VerifiedBootState = VerifiedBootState.UNKNOWN,
    val verifiedBootRaw: String = "Unknown",
    val verityMode: String = "Unknown",
    val avbVersion: String = "Unknown",
    val seLinuxMode: String = "Unknown",
    val developerOptionsEnabled: Boolean? = null,
    val adbEnabled: Boolean? = null,
    val oemUnlockAllowed: Boolean? = null,
    val encryptionState: String = "Unknown",
    val securityPatch: String = android.os.Build.VERSION.SECURITY_PATCH ?: "Unknown",
    // Root & Persistence Analysis
    val rootGranted: Boolean = false,
    val rootManager: String = "Unknown",
    val rootVersion: String = "",
    val rootPersistence: RootPersistenceType = RootPersistenceType.UNKNOWN,
    val rootPersistenceDetail: String = "Checking root architecture...",
    val isJailbreakOrTemp: Boolean = false,
    val zygiskStatus: String = "Not Detected",
    val activeDaemon: String = "None",
    val suBinaryPath: String = "None",
    val busyboxPath: String = "Not Found",
    val activeRootModulesCount: Int = 0,
    // Ramdisk & Root Flash Advisor
    val abSlotSuffix: String = "",
    val isAbDevice: Boolean = false,
    val isDynamicPartitions: Boolean = false,
    val isSystemAsRoot: Boolean = true,
    val ramdiskPartition: String = "Unknown",
    val recommendedRootFlashPartition: String = "Unknown",
    val rootFlashAdvice: String = "Run inspection to identify the exact partition to patch/flash for permanent root.",
    val backupablePartitions: List<PartitionInfo> = emptyList(),
    // Hardware, Battery & System Specs
    val manufacturer: String = android.os.Build.MANUFACTURER ?: "Unknown",
    val brand: String = android.os.Build.BRAND ?: "Unknown",
    val model: String = android.os.Build.MODEL ?: "Android Device",
    val deviceCodename: String = android.os.Build.DEVICE ?: "Unknown",
    val boardName: String = android.os.Build.BOARD ?: "Unknown",
    val socName: String = "Unknown",
    val cpuArchitecture: String = "arm64-v8a",
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val cpuClusterSummary: String = "",
    val gpuRenderer: String = "Unknown",
    val ramTotalMb: Int = 0,
    val ramUsedMb: Int = 0,
    val zramTotalMb: Int = 0,
    val storageTotalGb: String = "Unknown",
    val storageFreeGb: String = "Unknown",
    val dataFsType: String = "Unknown",
    val displaySummary: String = "Unknown",
    val batteryPercent: Int = -1,
    val batteryStatus: String = "Unknown",
    val batteryHealth: String = "Unknown",
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val batteryCurrentMa: Int = 0,
    val batteryCycleCount: String = "N/A",
    val androidVersion: String = "Android ${android.os.Build.VERSION.RELEASE ?: ""}",
    val apiLevel: Int = android.os.Build.VERSION.SDK_INT,
    val buildFingerprint: String = android.os.Build.FINGERPRINT ?: "Unknown",
    val kernelVersion: String = "Unknown",
    val kernelBranch: String = "",
    val kernelCompiler: String = "Unknown",
    val isGki: Boolean = false,
    val vndkVersion: String = "Unknown",
    val trebleEnabled: Boolean = false,
    val uptimeLabel: String = "0m",
    val bootSessionId: String = "N/A"
)

// ==================== 6-LAYER BOOTLOOP GUARDIAN ====================

data class BootloopGuardianStatus(
    val installed: Boolean = false,
    val postFsDataActive: Boolean = false,
    val serviceWatchdogActive: Boolean = false,
    val failureThreshold: Int = 2,
    val bootTimeoutSec: Int = 95,
    val smartLkgDiffEnabled: Boolean = true,
    val volumeDownPanicEnabled: Boolean = false,
    val currentBootCounter: Int = 0,
    val lastHealthyBootTime: String = "Not recorded",
    val lkgSnapshotCount: Int = 0,
    val whitelistedModules: List<String> = emptyList(),
    val quarantinedModules: List<String> = emptyList(),
    val recentRescueLogs: List<String> = emptyList(),
    val statusSummary: String = "Not installed"
)

// ==================== ADVANCED ENGINE MODULE REPORTS ====================

data class IoTunerState(
    val blockDevice: String = "sda",
    val currentScheduler: String = "Unknown",
    val availableSchedulers: List<String> = emptyList(),
    val readAheadKb: Int = 128
)

data class NetworkTunerState(
    val currentCongestion: String = "cubic",
    val availableCongestions: List<String> = emptyList(),
    val wlanIp: String = "",
    val dnsSummary: String = ""
)

data class KernelHealthScan(
    val scannedAt: String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
    val oopsCount: Int = 0,
    val avcDenialCount: Int = 0,
    val oopsLines: List<String> = emptyList(),
    val avcLines: List<String> = emptyList()
)

// ==================== ROOT ENVIRONMENT & KERNEL PROFILES ====================

data class RootEnvironment(
    val checked: Boolean = false,
    val isRootGranted: Boolean = false,
    val failureReason: RootFailureReason = RootFailureReason.NONE,
    val rootManager: String = "Detecting...",
    val rootPersistence: RootPersistenceType = RootPersistenceType.UNKNOWN,
    val kernelVersion: String = "Detecting...",
    val kernelBranch: String = "",
    val isGki: Boolean = false,
    val architecture: String = "arm64-v8a",
    val seLinuxMode: String = "Checking...",
    val activeSlot: String = "",
    val bootSessionId: String = "N/A",
    val busyboxAvailable: Boolean = false,
    val probeDurationMs: Long = 0L,
    val deviceModel: String = android.os.Build.MODEL ?: "Android Device",
    val androidVersion: String = "Android ${android.os.Build.VERSION.RELEASE ?: ""}",
    val telemetry: HardwareTelemetry = HardwareTelemetry()
)

enum class ProfileSourceType { BUNDLED_ASSET, CUSTOM_FILE, RUNTIME_PROBE }

data class DriverProfile(
    val id: String,
    val name: String,
    val targetKernelPrefix: String,
    val requiresGki: Boolean,
    val targetArch: String,
    val moduleSymbol: String,
    val sourceType: ProfileSourceType,
    val assetOrFilePath: String,
    val description: String,
    val sizeBytes: Long = 0L,
    val vermagicHint: String = ""
)

data class ProfileCompatibility(
    val isCompatible: Boolean,
    val matchScore: Int = 100,
    val matchBadge: String = "Compatible",
    val reasons: List<String> = emptyList()
)

data class CheckLayerResult(
    val layerName: String,
    val detected: Boolean,
    val detail: String,
    val isKernelProof: Boolean = true
)

data class DeepDriverCheckReport(
    val checkedAt: String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
    val isKernelLoaded: Boolean,
    val confidenceLabel: String,
    val durationMs: Long,
    val layers: List<CheckLayerResult>,
    val dmesgProofLines: List<String>,
    val verdictSummary: String
)

data class PreFlightReport(
    val isAlreadyActive: Boolean,
    val checkDurationMs: Long,
    val matchedByKernelProof: Boolean,
    val matchedByBootSession: Boolean,
    val matchedByRuntimeLock: Boolean,
    val bootSessionId: String,
    val activeSinceMillis: Long,
    val proofDetail: String = ""
)

data class ExecutionResult(
    val success: Boolean,
    val kernelVerified: Boolean,
    val durationMs: Long,
    val tempCleanedVerified: Boolean,
    val exitCode: Int,
    val executionMethod: String,
    val summary: String,
    val outputLines: List<String>,
    val dmesgProof: List<String> = emptyList()
)

data class DiagnosticItem(
    val label: String,
    val value: String,
    val passed: Boolean
)

data class UpdateStatus(
    val checking: Boolean = false,
    val checked: Boolean = false,
    val hasUpdate: Boolean = false,
    val isOfflineOrError: Boolean = false,
    val latestTag: String = "",
    val releaseNotes: String = "",
    val releaseUrl: String = "https://github.com/primemonir/Prime-Loader/releases",
    val apkDownloadUrl: String = "",
    val sha256Url: String = "",
    val downloading: Boolean = false,
    val downloadProgress: Int = 0,
    val installing: Boolean = false,
    val message: String = ""
)

// ==================== USER SETTINGS (35+ REAL CONTROLS) ====================

data class UserSettings(
    // Appearance & Display (Day / White default)
    val themeMode: AppThemeMode = AppThemeMode.DAY,
    val accent: AppAccent = AppAccent.EMERALD,
    val cardStyle: CardStylePreset = CardStylePreset.BALANCED,
    val fontScale: FontScalePreset = FontScalePreset.STANDARD,
    val borderStyle: BorderStylePreset = BorderStylePreset.STANDARD,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING_PILL,
    val navAutoHideOnScroll: Boolean = true,
    val compactHeaderMode: Boolean = false,
    val telemetryStripEnabled: Boolean = true,
    val compactDensity: Boolean = false,
    val language: AppLanguage = AppLanguage.EN,
    val animationSpeed: SpeedPreset = SpeedPreset.FAST,
    val logTypingSpeed: SpeedPreset = SpeedPreset.INSTANT,
    val hapticsEnabled: Boolean = true,
    // Kernel Engine & 12 Prime Engine Modules
    val executionEngineMode: ExecutionEngineMode = ExecutionEngineMode.AUTO_ELF_FIRST,
    val autoVerifyPostLoad: Boolean = true,
    val coreTempShredderEnabled: Boolean = true,
    val sessionGuardEnabled: Boolean = true,
    val autoSelectMatchingProfile: Boolean = true,
    val thermalGuardEnabled: Boolean = false,
    val thermalThresholdC: Int = 44,
    val memoryOptimizerEnabled: Boolean = false,
    val ioBoostEnabled: Boolean = false,
    val aggressiveDozeEnabled: Boolean = false,
    val networkTunerEnabled: Boolean = false,
    val panicWatcherEnabled: Boolean = true,
    val avcMonitorEnabled: Boolean = false,
    // Boot Automation & Watchdog
    val autoStartWithBoot: Boolean = false,
    val bootDelaySeconds: Int = 15,
    val bootloopWatchdogEnabled: Boolean = true,
    // Auto-Update (ON by default)
    val autoCheckUpdateOnLaunch: Boolean = true,
    val autoUpdateWithRoot: Boolean = true,
    // Console & Logging
    val logBufferLimit: Int = 250,
    val showLogMilliseconds: Boolean = true,
    val autoClearLogsOnDeploy: Boolean = false,
    // Privacy & Security
    val hideRecentsAndScreenshots: Boolean = false,
    val appLockEnabled: Boolean = false,
    val stealthDisguiseEnabled: Boolean = false,
    // Session & Vault State
    val lastActiveBootId: String = "",
    val lastActiveTimestamp: Long = 0L,
    val lastActiveProfileId: String = "auto_adaptive",
    val lastActiveProfileName: String = "",
    val customPayloadPath: String = "",
    val customPayloadName: String = "",
    val bootPendingAttempt: Boolean = false,
    val consecutiveBootFailures: Int = 0,
    val watchdogTripped: Boolean = false
)
