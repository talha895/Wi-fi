package com.example.ui

import android.app.Application
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityLogEntry
import com.example.data.AdbSystemState
import com.example.data.AppPreferences
import com.example.data.AutomationConfig
import com.example.data.LogCategory
import com.example.data.NetworkSnapshot
import com.example.data.TriggerOutcome
import com.example.service.MonitorService
import com.example.system.SystemAdbController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val network: NetworkSnapshot = NetworkSnapshot(),
    val adbState: AdbSystemState = AdbSystemState(),
    val config: AutomationConfig = AutomationConfig(),
    val isServiceRunning: Boolean = false,
    val isBusy: Boolean = false,
    val lastOutcome: TriggerOutcome = TriggerOutcome.NONE,
    val lastOutcomeMessage: String? = null,
    val lastOutcomeTimeMs: Long = 0L,
    val logs: List<ActivityLogEntry> = emptyList(),
    val selectedLogFilter: LogCategory = LogCategory.ALL,
    val grantCommand: String = "",
    val tcpCommand: String = "",
    val connectCommand: String = "",
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = AppPreferences.getInstance(appContext)
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)

    private var trackedCellular: Network? = null
    private var trackedWifi: Network? = null
    private var callbacksRegistered = false

    private val _network = MutableStateFlow(SystemAdbController.readNetworkSnapshot(appContext))
    private val _adbState = MutableStateFlow(SystemAdbController.readAdbSystemState(appContext))
    private val _isBusy = MutableStateFlow(false)
    private val _logFilter = MutableStateFlow(LogCategory.ALL)

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshSystemState()
        }
    }

    private val cellularCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trackedCellular = network
            refreshNetworkState()
        }

        override fun onLost(network: Network) {
            if (trackedCellular == network) trackedCellular = null
            refreshNetworkState()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            trackedCellular = network
            refreshNetworkState()
        }
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trackedWifi = network
            refreshNetworkState()
        }

        override fun onLost(network: Network) {
            if (trackedWifi == network) trackedWifi = null
            refreshNetworkState()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            trackedWifi = network
            refreshNetworkState()
        }
    }

    private val liveStatusFlow = combine(
        _network,
        _adbState,
        prefs.config,
        prefs.isServiceRunning,
        _isBusy,
    ) { network, adb, config, running, busy ->
        LiveBundle(network, adb, config, running, busy)
    }

    private val outcomeLogsFlow = combine(
        prefs.lastOutcome,
        prefs.lastOutcomeMessage,
        prefs.lastOutcomeTimeMs,
        prefs.logs,
        _logFilter,
    ) { outcome, msg, time, logs, filter ->
        OutcomeLogsBundle(outcome, msg, time, logs, filter)
    }

    val uiState: StateFlow<MainUiState> = combine(liveStatusFlow, outcomeLogsFlow) { live, logData ->
        val filteredLogs = if (logData.filter == LogCategory.ALL) {
            logData.logs
        } else {
            logData.logs.filter { it.category == logData.filter }
        }
        MainUiState(
            network = live.network,
            adbState = live.adb,
            config = live.config,
            isServiceRunning = live.running,
            isBusy = live.busy,
            lastOutcome = logData.outcome,
            lastOutcomeMessage = logData.msg,
            lastOutcomeTimeMs = logData.time,
            logs = filteredLogs,
            selectedLogFilter = logData.filter,
            grantCommand = SystemAdbController.grantPermissionCommand(appContext),
            tcpCommand = SystemAdbController.tcpIpCommand(live.config.tcpPort),
            connectCommand = SystemAdbController.connectCommand(
                live.network.ipv4Address,
                live.config.tcpPort
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            grantCommand = SystemAdbController.grantPermissionCommand(appContext),
            tcpCommand = SystemAdbController.tcpIpCommand(5555),
            connectCommand = SystemAdbController.connectCommand(null, 5555),
        )
    )

    init {
        registerLiveObservers()
        refreshAll()
        if (prefs.config.value.autoEnableOnData && !prefs.isServiceRunning.value) {
            MonitorService.start(appContext)
        }
    }

    private fun registerLiveObservers() {
        if (callbacksRegistered || connectivityManager == null) return
        val cellReq = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val wifiReq = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(cellReq, cellularCallback)
            connectivityManager.registerNetworkCallback(wifiReq, wifiCallback)
            appContext.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(SystemAdbController.SETTING_ADB_WIFI_ENABLED),
                false,
                settingsObserver
            )
            appContext.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
                false,
                settingsObserver
            )
            callbacksRegistered = true
        }
    }

    override fun onCleared() {
        if (callbacksRegistered && connectivityManager != null) {
            runCatching { connectivityManager.unregisterNetworkCallback(cellularCallback) }
            runCatching { connectivityManager.unregisterNetworkCallback(wifiCallback) }
            runCatching { appContext.contentResolver.unregisterContentObserver(settingsObserver) }
            callbacksRegistered = false
        }
        super.onCleared()
    }

    fun refreshAll() {
        refreshNetworkState()
        refreshSystemState()
    }

    private fun refreshNetworkState() {
        _network.value = SystemAdbController.readNetworkSnapshot(
            context = appContext,
            trackedCellularNetwork = trackedCellular,
            trackedWifiNetwork = trackedWifi,
        )
    }

    private fun refreshSystemState() {
        _adbState.value = SystemAdbController.readAdbSystemState(appContext)
    }

    fun setAutoEnableOnData(enabled: Boolean) {
        prefs.updateConfig { it.copy(autoEnableOnData = enabled) }
        if (enabled) {
            val started = MonitorService.start(appContext)
            prefs.appendLog(
                if (started) LogCategory.SYSTEM else LogCategory.ERROR,
                "Auto-Trigger ON",
                if (started) "Mobile Data kholne par Wireless Debugging auto-enable active hai."
                else "Background service start karne mein masla hua."
            )
        } else {
            MonitorService.stop(appContext)
            prefs.appendLog(
                LogCategory.SYSTEM,
                "Auto-Trigger OFF",
                "Background monitoring band kar di gayi."
            )
        }
    }

    fun setAutoDisableOnDataOff(enabled: Boolean) {
        prefs.updateConfig { it.copy(autoDisableOnDataOff = enabled) }
    }

    fun setRequireNoWifiOnly(enabled: Boolean) {
        prefs.updateConfig { it.copy(requireNoWifiOnly = enabled) }
    }

    fun setStartOnBoot(enabled: Boolean) {
        prefs.updateConfig { it.copy(startOnBoot = enabled) }
    }

    fun setEnsureUsbAdbFirst(enabled: Boolean) {
        prefs.updateConfig { it.copy(ensureUsbAdbFirst = enabled) }
    }

    fun setUseRootTcpFallback(enabled: Boolean) {
        prefs.updateConfig { it.copy(useRootTcpFallback = enabled) }
        prefs.appendLog(
            LogCategory.SYSTEM,
            if (enabled) "Root TCP/IP Fallback ON" else "Root TCP/IP Fallback OFF",
            if (enabled) "Native Wi-Fi check block hone par su TCP/IP mode try hoga."
            else "Sirf standard WRITE_SECURE_SETTINGS mode use hoga."
        )
    }

    fun updateTcpPort(portText: String) {
        val parsed = portText.filter { it.isDigit() }.toIntOrNull() ?: return
        if (parsed in 1024..65535) {
            prefs.updateConfig { it.copy(tcpPort = parsed) }
        }
    }

    fun triggerEnableNow() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            refreshAll()
            val config = prefs.config.value
            val snapshot = _network.value
            val result = SystemAdbController.enableWirelessDebugging(
                context = appContext,
                ensureUsbAdbFirst = config.ensureUsbAdbFirst,
                useRootTcpFallback = config.useRootTcpFallback,
                tcpPort = config.tcpPort,
                wifiConnectedNow = snapshot.isWifiActive,
            )
            prefs.recordOutcome(result.outcome, result.detail)
            val category = when (result.outcome) {
                TriggerOutcome.ENABLED_OK, TriggerOutcome.ROOT_ENABLED_OK -> LogCategory.TRIGGER
                else -> LogCategory.ERROR
            }
            prefs.appendLog(category, "${result.title} (Manual Test)", result.detail)
            refreshAll()
            _isBusy.value = false
        }
    }

    fun triggerDisableNow() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = SystemAdbController.disableWirelessDebugging(
                context = appContext,
                useRootTcpFallback = prefs.config.value.useRootTcpFallback,
            )
            prefs.recordOutcome(result.outcome, result.detail)
            prefs.appendLog(
                if (result.outcome == TriggerOutcome.DISABLED_OK) LogCategory.TRIGGER else LogCategory.ERROR,
                "${result.title} (Manual)",
                result.detail
            )
            refreshAll()
            _isBusy.value = false
        }
    }

    fun setLogFilter(category: LogCategory) {
        _logFilter.value = category
    }

    fun clearLogs() {
        prefs.clearLogs()
    }

    fun openDeveloperOptions() {
        SystemAdbController.openDeveloperOptions(appContext)
    }

    fun openBatteryOptimizationSettings() {
        SystemAdbController.openBatteryOptimizationSettings(appContext)
    }

    fun openNotificationSettings() {
        SystemAdbController.openAppNotificationSettings(appContext)
    }

    private data class LiveBundle(
        val network: NetworkSnapshot,
        val adb: AdbSystemState,
        val config: AutomationConfig,
        val running: Boolean,
        val busy: Boolean,
    )

    private data class OutcomeLogsBundle(
        val outcome: TriggerOutcome,
        val msg: String?,
        val time: Long,
        val logs: List<ActivityLogEntry>,
        val filter: LogCategory,
    )
}
