package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppPreferences
import com.example.data.LogCategory
import com.example.data.TriggerOutcome
import com.example.system.SystemAdbController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var prefs: AppPreferences
    private lateinit var connectivityManager: ConnectivityManager

    private var cellularNetwork: Network? = null
    private var wifiNetwork: Network? = null
    private var isCallbacksRegistered = false
    private var triggerJob: Job? = null

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            updateNotification(buildStatusLine())
        }
    }

    private val cellularCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            cellularNetwork = network
            handleNetworkTransition(reason = "Mobile Data connect hua")
        }

        override fun onLost(network: Network) {
            if (cellularNetwork == network) {
                cellularNetwork = null
            }
            handleNetworkTransition(reason = "Mobile Data disconnect hua")
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            cellularNetwork = network
            updateNotification(buildStatusLine())
        }
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            wifiNetwork = network
            prefs.appendLog(
                LogCategory.NETWORK,
                "Wi-Fi connected",
                "Wi-Fi network active detected."
            )
            updateNotification(buildStatusLine())
        }

        override fun onLost(network: Network) {
            if (wifiNetwork == network) {
                wifiNetwork = null
            }
            handleNetworkTransition(reason = "Wi-Fi band hua")
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences.getInstance(this)
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                prefs.appendLog(
                    LogCategory.SYSTEM,
                    "Monitor Service band",
                    "User ne background monitoring rok di."
                )
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_NOW -> {
                ensureForeground()
                registerMonitorsIfNeeded()
                triggerEnable(source = "Notification Quick Action")
                return START_STICKY
            }
        }

        ensureForeground()
        registerMonitorsIfNeeded()
        prefs.setServiceRunning(true)
        prefs.appendLog(
            LogCategory.SYSTEM,
            "Monitor Service active",
            "Mobile Data transitions ki monitoring shuru ho gayi."
        )
        updateNotification(buildStatusLine())
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterMonitors()
        prefs.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureForeground() {
        val notification = buildNotification(buildStatusLine())
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun registerMonitorsIfNeeded() {
        if (isCallbacksRegistered) return
        val cellRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val wifiRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            connectivityManager.registerNetworkCallback(cellRequest, cellularCallback)
            connectivityManager.registerNetworkCallback(wifiRequest, wifiCallback)
            contentResolver.registerContentObserver(
                Settings.Global.getUriFor(SystemAdbController.SETTING_ADB_WIFI_ENABLED),
                false,
                settingsObserver
            )
            isCallbacksRegistered = true
        }.onFailure { err ->
            prefs.appendLog(
                LogCategory.ERROR,
                "Monitor registration error",
                err.message ?: err.javaClass.simpleName
            )
        }
    }

    private fun unregisterMonitors() {
        if (!isCallbacksRegistered) return
        runCatching { connectivityManager.unregisterNetworkCallback(cellularCallback) }
        runCatching { connectivityManager.unregisterNetworkCallback(wifiCallback) }
        runCatching { contentResolver.unregisterContentObserver(settingsObserver) }
        isCallbacksRegistered = false
    }

    private fun handleNetworkTransition(reason: String) {
        val snapshot = SystemAdbController.readNetworkSnapshot(
            context = this,
            trackedCellularNetwork = cellularNetwork,
            trackedWifiNetwork = wifiNetwork,
        )
        val config = prefs.config.value
        val previousMobile = prefs.lastKnownMobileDataState.value
        val currentMobile = snapshot.isMobileDataActive
        prefs.setLastKnownMobileDataState(currentMobile)

        prefs.appendLog(
            LogCategory.NETWORK,
            reason,
            "Network: ${snapshot.activeTransportLabel}${snapshot.ipv4Address?.let { " • $it" } ?: ""}"
        )

        if (!config.autoEnableOnData) {
            updateNotification(buildStatusLine())
            return
        }

        val shouldEnable = when {
            config.requireNoWifiOnly -> snapshot.isMobileWithoutWifi && (!previousMobile || !SystemAdbController.isWirelessDebuggingEnabled(this))
            else -> currentMobile && !previousMobile
        }

        if (shouldEnable) {
            triggerEnable(source = reason)
        } else if (!currentMobile && previousMobile && config.autoDisableOnDataOff) {
            triggerDisable(source = "Mobile Data band hua")
        } else {
            updateNotification(buildStatusLine())
        }
    }

    private fun triggerEnable(source: String) {
        triggerJob?.cancel()
        triggerJob = serviceScope.launch {
            val config = prefs.config.value
            val snapshot = SystemAdbController.readNetworkSnapshot(
                context = this@MonitorService,
                trackedCellularNetwork = cellularNetwork,
                trackedWifiNetwork = wifiNetwork,
            )
            val result = SystemAdbController.enableWirelessDebugging(
                context = this@MonitorService,
                ensureUsbAdbFirst = config.ensureUsbAdbFirst,
                useRootTcpFallback = config.useRootTcpFallback,
                tcpPort = config.tcpPort,
                wifiConnectedNow = snapshot.isWifiActive,
            )
            prefs.recordOutcome(result.outcome, result.detail)
            val category = when (result.outcome) {
                TriggerOutcome.ENABLED_OK, TriggerOutcome.ROOT_ENABLED_OK -> LogCategory.TRIGGER
                TriggerOutcome.MISSING_PERMISSION,
                TriggerOutcome.ROOT_FAILED,
                TriggerOutcome.ERROR,
                TriggerOutcome.ENABLED_REVERTED_NO_WIFI,
                TriggerOutcome.ENABLED_REVERTED_OS -> LogCategory.ERROR
                else -> LogCategory.SYSTEM
            }
            prefs.appendLog(category, "${result.title} ($source)", result.detail)
            updateNotification(result.title)
        }
    }

    private fun triggerDisable(source: String) {
        triggerJob?.cancel()
        triggerJob = serviceScope.launch {
            val config = prefs.config.value
            val result = SystemAdbController.disableWirelessDebugging(
                context = this@MonitorService,
                useRootTcpFallback = config.useRootTcpFallback,
            )
            prefs.recordOutcome(result.outcome, result.detail)
            prefs.appendLog(LogCategory.TRIGGER, "${result.title} ($source)", result.detail)
            updateNotification(result.title)
        }
    }

    private fun buildStatusLine(): String {
        val snapshot = SystemAdbController.readNetworkSnapshot(
            context = this,
            trackedCellularNetwork = cellularNetwork,
            trackedWifiNetwork = wifiNetwork,
        )
        val wirelessOn = SystemAdbController.isWirelessDebuggingEnabled(this)
        val dbgLabel = if (wirelessOn) "Wireless Debug ON" else "Wireless Debug OFF"
        return "$dbgLabel • ${snapshot.activeTransportLabel}"
    }

    private fun buildNotification(statusText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, MonitorService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val triggerIntent = Intent(this, MonitorService::class.java).apply { action = ACTION_TRIGGER_NOW }
        val triggerPending = PendingIntent.getService(
            this,
            2,
            triggerIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_adb)
            .setContentTitle(getString(R.string.notification_title_active))
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.notification_action_trigger), triggerPending)
            .addAction(0, getString(R.string.notification_action_stop), stopPending)
            .build()
    }

    private fun updateNotification(statusText: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "data_adb_monitor_channel"
        private const val NOTIFICATION_ID = 4107
        const val ACTION_START = "com.example.action.START_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_MONITOR"
        const val ACTION_TRIGGER_NOW = "com.example.action.TRIGGER_NOW"

        fun start(context: Context): Boolean {
            return runCatching {
                val intent = Intent(context, MonitorService::class.java).apply {
                    action = ACTION_START
                }
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, MonitorService::class.java))
            }
        }
    }
}
