package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class AppPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<AutomationConfig> = _config.asStateFlow()

    private val _logs = MutableStateFlow(readLogs())
    val logs: StateFlow<List<ActivityLogEntry>> = _logs.asStateFlow()

    private val _lastOutcome = MutableStateFlow(readLastOutcome())
    val lastOutcome: StateFlow<TriggerOutcome> = _lastOutcome.asStateFlow()

    private val _lastOutcomeMessage = MutableStateFlow(
        prefs.getString(KEY_LAST_OUTCOME_MSG, null)
    )
    val lastOutcomeMessage: StateFlow<String?> = _lastOutcomeMessage.asStateFlow()

    private val _lastOutcomeTimeMs = MutableStateFlow(
        prefs.getLong(KEY_LAST_OUTCOME_TIME, 0L)
    )
    val lastOutcomeTimeMs: StateFlow<Long> = _lastOutcomeTimeMs.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _lastKnownMobileDataState = MutableStateFlow(
        prefs.getBoolean(KEY_LAST_MOBILE_STATE, false)
    )
    val lastKnownMobileDataState: StateFlow<Boolean> = _lastKnownMobileDataState.asStateFlow()

    private fun readConfig(): AutomationConfig {
        val rawPort = prefs.getInt(KEY_TCP_PORT, 5555)
        val safePort = if (rawPort in 1024..65535) rawPort else 5555
        return AutomationConfig(
            autoEnableOnData = prefs.getBoolean(KEY_AUTO_ENABLE, true),
            autoDisableOnDataOff = prefs.getBoolean(KEY_AUTO_DISABLE, false),
            requireNoWifiOnly = prefs.getBoolean(KEY_NO_WIFI_ONLY, true),
            startOnBoot = prefs.getBoolean(KEY_START_ON_BOOT, true),
            ensureUsbAdbFirst = prefs.getBoolean(KEY_ENSURE_USB_ADB, true),
            useRootTcpFallback = prefs.getBoolean(KEY_USE_ROOT_TCP, false),
            tcpPort = safePort,
        )
    }

    fun updateConfig(transform: (AutomationConfig) -> AutomationConfig) {
        val updated = transform(_config.value).let {
            val safePort = if (it.tcpPort in 1024..65535) it.tcpPort else 5555
            it.copy(tcpPort = safePort)
        }
        prefs.edit()
            .putBoolean(KEY_AUTO_ENABLE, updated.autoEnableOnData)
            .putBoolean(KEY_AUTO_DISABLE, updated.autoDisableOnDataOff)
            .putBoolean(KEY_NO_WIFI_ONLY, updated.requireNoWifiOnly)
            .putBoolean(KEY_START_ON_BOOT, updated.startOnBoot)
            .putBoolean(KEY_ENSURE_USB_ADB, updated.ensureUsbAdbFirst)
            .putBoolean(KEY_USE_ROOT_TCP, updated.useRootTcpFallback)
            .putInt(KEY_TCP_PORT, updated.tcpPort)
            .apply()
        _config.value = updated
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    fun setLastKnownMobileDataState(active: Boolean) {
        prefs.edit().putBoolean(KEY_LAST_MOBILE_STATE, active).apply()
        _lastKnownMobileDataState.value = active
    }

    fun recordOutcome(outcome: TriggerOutcome, message: String) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putString(KEY_LAST_OUTCOME, outcome.name)
            .putString(KEY_LAST_OUTCOME_MSG, message)
            .putLong(KEY_LAST_OUTCOME_TIME, now)
            .apply()
        _lastOutcome.value = outcome
        _lastOutcomeMessage.value = message
        _lastOutcomeTimeMs.value = now
    }

    fun appendLog(category: LogCategory, title: String, detail: String) {
        val entry = ActivityLogEntry(
            id = System.nanoTime(),
            timestampMs = System.currentTimeMillis(),
            category = category,
            title = title,
            detail = detail,
        )
        val updated = (listOf(entry) + _logs.value).take(MAX_LOG_ENTRIES)
        _logs.value = updated
        persistLogs(updated)
    }

    fun clearLogs() {
        _logs.value = emptyList()
        prefs.edit().remove(KEY_LOGS_JSON).apply()
    }

    private fun readLastOutcome(): TriggerOutcome {
        val raw = prefs.getString(KEY_LAST_OUTCOME, null) ?: return TriggerOutcome.NONE
        return runCatching { TriggerOutcome.valueOf(raw) }.getOrDefault(TriggerOutcome.NONE)
    }

    private fun readLogs(): List<ActivityLogEntry> {
        val json = prefs.getString(KEY_LOGS_JSON, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val categoryName = obj.optString("cat", LogCategory.SYSTEM.name)
                    val category = runCatching { LogCategory.valueOf(categoryName) }
                        .getOrDefault(LogCategory.SYSTEM)
                    add(
                        ActivityLogEntry(
                            id = obj.optLong("id", System.nanoTime() + i),
                            timestampMs = obj.optLong("ts", System.currentTimeMillis()),
                            category = category,
                            title = obj.optString("title", ""),
                            detail = obj.optString("detail", ""),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistLogs(entries: List<ActivityLogEntry>) {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
                .put("id", entry.id)
                .put("ts", entry.timestampMs)
                .put("cat", entry.category.name)
                .put("title", entry.title)
                .put("detail", entry.detail)
            array.put(obj)
        }
        prefs.edit().putString(KEY_LOGS_JSON, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "data_adb_prefs"
        private const val MAX_LOG_ENTRIES = 120

        private const val KEY_AUTO_ENABLE = "auto_enable_on_data"
        private const val KEY_AUTO_DISABLE = "auto_disable_on_data_off"
        private const val KEY_NO_WIFI_ONLY = "require_no_wifi_only"
        private const val KEY_START_ON_BOOT = "start_on_boot"
        private const val KEY_ENSURE_USB_ADB = "ensure_usb_adb_first"
        private const val KEY_USE_ROOT_TCP = "use_root_tcp_fallback"
        private const val KEY_TCP_PORT = "tcp_port"
        private const val KEY_LOGS_JSON = "logs_json"
        private const val KEY_LAST_OUTCOME = "last_outcome"
        private const val KEY_LAST_OUTCOME_MSG = "last_outcome_msg"
        private const val KEY_LAST_OUTCOME_TIME = "last_outcome_time"
        private const val KEY_LAST_MOBILE_STATE = "last_mobile_state"

        @Volatile
        private var instance: AppPreferences? = null

        fun getInstance(context: Context): AppPreferences {
            return instance ?: synchronized(this) {
                instance ?: AppPreferences(context).also { instance = it }
            }
        }
    }
}
