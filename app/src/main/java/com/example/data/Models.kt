package com.example.data

enum class AppTab {
    CONTROL,
    SETUP,
    LOGS,
}

enum class LogCategory {
    ALL,
    TRIGGER,
    NETWORK,
    SYSTEM,
    ERROR,
}

enum class TriggerOutcome {
    NONE,
    ENABLED_OK,
    ENABLED_REVERTED_NO_WIFI,
    ENABLED_REVERTED_OS,
    ROOT_ENABLED_OK,
    ROOT_FAILED,
    MISSING_PERMISSION,
    DISABLED_OK,
    ERROR,
}

data class NetworkSnapshot(
    val isMobileDataActive: Boolean = false,
    val isWifiActive: Boolean = false,
    val isInternetValidated: Boolean = false,
    val activeTransportLabel: String = "Offline",
    val ipv4Address: String? = null,
    val interfaceName: String? = null,
) {
    val isMobileWithoutWifi: Boolean
        get() = isMobileDataActive && !isWifiActive
}

data class AdbSystemState(
    val hasWriteSecureSettings: Boolean = false,
    val isWirelessDebugEnabled: Boolean = false,
    val isUsbDebugEnabled: Boolean = false,
    val isDevOptionsEnabled: Boolean = false,
    val isNotificationsGranted: Boolean = false,
    val isRootBinaryPresent: Boolean = false,
)

data class ActivityLogEntry(
    val id: Long,
    val timestampMs: Long,
    val category: LogCategory,
    val title: String,
    val detail: String,
)

data class AutomationConfig(
    val autoEnableOnData: Boolean = true,
    val autoDisableOnDataOff: Boolean = false,
    val requireNoWifiOnly: Boolean = true,
    val startOnBoot: Boolean = true,
    val ensureUsbAdbFirst: Boolean = true,
    val useRootTcpFallback: Boolean = false,
    val tcpPort: Int = 5555,
)

data class TriggerResult(
    val outcome: TriggerOutcome,
    val title: String,
    val detail: String,
    val wirelessDebugNowOn: Boolean,
)
