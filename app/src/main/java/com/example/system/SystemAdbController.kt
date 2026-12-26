package com.example.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.AdbSystemState
import com.example.data.NetworkSnapshot
import com.example.data.TriggerOutcome
import com.example.data.TriggerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.util.concurrent.TimeUnit

object SystemAdbController {

    const val SETTING_ADB_WIFI_ENABLED = "adb_wifi_enabled"

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isWirelessDebuggingEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, SETTING_ADB_WIFI_ENABLED, 0) == 1
        }.getOrDefault(false)
    }

    fun isUsbDebuggingEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
    }

    fun isDeveloperOptionsEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            ) == 1
        }.getOrDefault(false)
    }

    fun isMobileDataSettingEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, "mobile_data", 0) == 1
        }.getOrDefault(false)
    }

    fun isRootBinaryPresent(): Boolean {
        val paths = arrayOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/sd/xbin/su",
            "/data/local/su",
            "/data/local/bin/su",
            "/data/local/xbin/su",
        )
        return paths.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
    }

    fun readAdbSystemState(context: Context): AdbSystemState {
        return AdbSystemState(
            hasWriteSecureSettings = hasWriteSecureSettings(context),
            isWirelessDebugEnabled = isWirelessDebuggingEnabled(context),
            isUsbDebugEnabled = isUsbDebuggingEnabled(context),
            isDevOptionsEnabled = isDeveloperOptionsEnabled(context),
            isNotificationsGranted = hasNotificationPermission(context),
            isRootBinaryPresent = isRootBinaryPresent(),
        )
    }

    fun readNetworkSnapshot(
        context: Context,
        trackedCellularNetwork: Network? = null,
        trackedWifiNetwork: Network? = null,
    ): NetworkSnapshot {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkSnapshot()

        val activeNetwork = cm.activeNetwork
        val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        val activeHasCellular = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val activeHasWifi = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val activeHasInternet = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val activeValidated = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

        val trackedCellCaps = trackedCellularNetwork?.let { cm.getNetworkCapabilities(it) }
        val trackedCellConnected =
            trackedCellCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true &&
                trackedCellCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

        val trackedWifiCaps = trackedWifiNetwork?.let { cm.getNetworkCapabilities(it) }
        val trackedWifiConnected =
            trackedWifiCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true &&
                trackedWifiCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

        val isMobileActive = (activeHasCellular && activeHasInternet) || trackedCellConnected
        val isWifiActive = (activeHasWifi && activeHasInternet) || trackedWifiConnected

        val label = when {
            isMobileActive && isWifiActive -> "Mobile Data + Wi-Fi"
            isMobileActive -> "Mobile Data"
            isWifiActive -> "Wi-Fi"
            activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "Offline"
        }

        val targetNetwork = when {
            activeHasCellular && !activeHasWifi -> activeNetwork
            isMobileActive && !isWifiActive && trackedCellularNetwork != null -> trackedCellularNetwork
            else -> activeNetwork ?: trackedCellularNetwork ?: trackedWifiNetwork
        }

        val linkProps = targetNetwork?.let { cm.getLinkProperties(it) }
        val ipv4 = linkProps?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.firstOrNull { !it.isLoopbackAddress }
            ?.hostAddress

        return NetworkSnapshot(
            isMobileDataActive = isMobileActive,
            isWifiActive = isWifiActive,
            isInternetValidated = activeValidated ||
                trackedCellCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true ||
                trackedWifiCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            activeTransportLabel = label,
            ipv4Address = ipv4,
            interfaceName = linkProps?.interfaceName,
        )
    }

    suspend fun enableWirelessDebugging(
        context: Context,
        ensureUsbAdbFirst: Boolean,
        useRootTcpFallback: Boolean,
        tcpPort: Int,
        wifiConnectedNow: Boolean,
    ): TriggerResult = withContext(Dispatchers.IO) {
        val safePort = if (tcpPort in 1024..65535) tcpPort else 5555

        if (!hasWriteSecureSettings(context)) {
            if (useRootTcpFallback) {
                val rootResult = runRootTcpEnable(safePort)
                if (rootResult.first) {
                    return@withContext TriggerResult(
                        outcome = TriggerOutcome.ROOT_ENABLED_OK,
                        title = "Root TCP/IP Mode ON",
                        detail = "Port $safePort par adbd restart ho gaya (Wi-Fi ki zaroorat nahi).",
                        wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
                    )
                }
                return@withContext TriggerResult(
                    outcome = TriggerOutcome.ROOT_FAILED,
                    title = "Permission & Root dono missing",
                    detail = "WRITE_SECURE_SETTINGS grant karein. Root response: ${rootResult.second}",
                    wirelessDebugNowOn = false,
                )
            }
            return@withContext TriggerResult(
                outcome = TriggerOutcome.MISSING_PERMISSION,
                title = "Permission zaroori hai",
                detail = "Ek dafa PC ya Shizuku se WRITE_SECURE_SETTINGS grant karein (Setup tab dekhein).",
                wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
            )
        }

        val writeError = runCatching {
            if (ensureUsbAdbFirst && !isUsbDebuggingEnabled(context)) {
                Settings.Global.putInt(context.contentResolver, Settings.Global.ADB_ENABLED, 1)
            }
            Settings.Global.putInt(context.contentResolver, SETTING_ADB_WIFI_ENABLED, 1)
        }.exceptionOrNull()

        if (writeError is SecurityException) {
            return@withContext TriggerResult(
                outcome = TriggerOutcome.MISSING_PERMISSION,
                title = "System permission denied",
                detail = "WRITE_SECURE_SETTINGS dobara grant karein: ${writeError.message ?: "SecurityException"}",
                wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
            )
        } else if (writeError != null) {
            return@withContext TriggerResult(
                outcome = TriggerOutcome.ERROR,
                title = "Setting write error",
                detail = writeError.message ?: writeError.javaClass.simpleName,
                wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
            )
        }

        // Verify after brief settle time whether Android OS kept adb_wifi_enabled active
        delay(650L)
        val nowEnabled = isWirelessDebuggingEnabled(context)

        if (nowEnabled) {
            return@withContext TriggerResult(
                outcome = TriggerOutcome.ENABLED_OK,
                title = "Wireless Debugging ON ho gaya",
                detail = if (wifiConnectedNow) {
                    "System setting adb_wifi_enabled=1 active hai (Wi-Fi connected)."
                } else {
                    "Bagair Wi-Fi ke adb_wifi_enabled=1 active ho gaya!"
                },
                wirelessDebugNowOn = true,
            )
        }

        // Stock Android reverted adb_wifi_enabled back to 0
        if (useRootTcpFallback) {
            val rootResult = runRootTcpEnable(safePort)
            if (rootResult.first) {
                return@withContext TriggerResult(
                    outcome = TriggerOutcome.ROOT_ENABLED_OK,
                    title = "Root TCP/IP Fallback ON",
                    detail = "Native Wi-Fi check block hua, is liye Root se port $safePort ON kar diya.",
                    wirelessDebugNowOn = false,
                )
            } else {
                return@withContext TriggerResult(
                    outcome = TriggerOutcome.ROOT_FAILED,
                    title = "OS block & Root fallback fail",
                    detail = "Android ne Wi-Fi ke bagair block kiya aur Root access fail hua: ${rootResult.second}",
                    wirelessDebugNowOn = false,
                )
            }
        }

        val outcome = if (!wifiConnectedNow) {
            TriggerOutcome.ENABLED_REVERTED_NO_WIFI
        } else {
            TriggerOutcome.ENABLED_REVERTED_OS
        }

        val detail = if (!wifiConnectedNow) {
            "Command bhej di gayi (adb_wifi_enabled=1), lekin stock Android 11+ Wi-Fi na hone par isey wapas OFF kar deta hai. Setup tab mein Root TCP/IP ya Hotspot trick dekhein."
        } else {
            "Setting likhi gayi lekin Android OS ne wapas OFF kar di. Developer Options check karein."
        }

        TriggerResult(
            outcome = outcome,
            title = if (!wifiConnectedNow) "Android ne Wi-Fi ke bagair block kiya" else "OS ne revert kar diya",
            detail = detail,
            wirelessDebugNowOn = false,
        )
    }

    suspend fun disableWirelessDebugging(
        context: Context,
        useRootTcpFallback: Boolean,
    ): TriggerResult = withContext(Dispatchers.IO) {
        if (!hasWriteSecureSettings(context) && !useRootTcpFallback) {
            return@withContext TriggerResult(
                outcome = TriggerOutcome.MISSING_PERMISSION,
                title = "Permission zaroori hai",
                detail = "OFF karne ke liye WRITE_SECURE_SETTINGS grant karein.",
                wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
            )
        }

        if (hasWriteSecureSettings(context)) {
            runCatching {
                Settings.Global.putInt(context.contentResolver, SETTING_ADB_WIFI_ENABLED, 0)
            }.onFailure { err ->
                return@withContext TriggerResult(
                    outcome = TriggerOutcome.ERROR,
                    title = "OFF karne mein error",
                    detail = err.message ?: err.javaClass.simpleName,
                    wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
                )
            }
        }

        if (useRootTcpFallback) {
            runRootCommand("setprop service.adb.tcp.port -1 && stop adbd && start adbd")
        }

        delay(300L)
        TriggerResult(
            outcome = TriggerOutcome.DISABLED_OK,
            title = "Wireless Debugging OFF ho gaya",
            detail = "adb_wifi_enabled=0 set kar diya gaya hai.",
            wirelessDebugNowOn = isWirelessDebuggingEnabled(context),
        )
    }

    private fun runRootTcpEnable(port: Int): Pair<Boolean, String> {
        val safePort = if (port in 1024..65535) port else 5555
        val cmd = "settings put global adb_enabled 1 && setprop service.adb.tcp.port $safePort && stop adbd && start adbd"
        return runRootCommand(cmd)
    }

    private fun runRootCommand(command: String): Pair<Boolean, String> {
        return runCatching {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(6, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching false to "Timeout"
            }
            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            if (process.exitValue() == 0) {
                true to (if (output.isBlank()) "OK" else output)
            } else {
                false to (if (output.isBlank()) "Exit code ${process.exitValue()}" else output.take(120))
            }
        }.getOrElse { err ->
            false to (err.message ?: "su binary nahi mila")
        }
    }

    fun grantPermissionCommand(context: Context): String {
        return "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
    }

    fun tcpIpCommand(port: Int): String {
        val safePort = if (port in 1024..65535) port else 5555
        return "adb tcpip $safePort"
    }

    fun connectCommand(ipv4: String?, port: Int): String {
        val safePort = if (port in 1024..65535) port else 5555
        val host = ipv4 ?: "<PHONE_IP>"
        return "adb connect $host:$safePort"
    }

    fun openDeveloperOptions(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
