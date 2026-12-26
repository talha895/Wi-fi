package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.TriggerOutcome
import com.example.ui.MainUiState
import com.example.ui.components.PulseSignalOrb
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleRow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetryTile
import com.example.ui.components.formatTimestamp

@Composable
fun ControlScreen(
    state: MainUiState,
    onToggleAutoEnable: (Boolean) -> Unit,
    onToggleAutoDisable: (Boolean) -> Unit,
    onToggleNoWifiOnly: (Boolean) -> Unit,
    onToggleStartOnBoot: (Boolean) -> Unit,
    onToggleEnsureUsbAdb: (Boolean) -> Unit,
    onToggleRootTcp: (Boolean) -> Unit,
    onUpdateTcpPort: (String) -> Unit,
    onTriggerEnableNow: () -> Unit,
    onTriggerDisableNow: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = when {
        state.adbState.isWirelessDebugEnabled -> MaterialTheme.colorScheme.primary
        state.config.autoEnableOnData && state.isServiceRunning -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val heroTitle = when {
        state.adbState.isWirelessDebugEnabled -> "Wireless Debug ON"
        state.config.autoEnableOnData && state.isServiceRunning -> "Auto-Monitor Active"
        state.config.autoEnableOnData -> "Monitor Ready"
        else -> "Auto-Trigger Paused"
    }

    val heroSubtitle = when {
        state.adbState.isWirelessDebugEnabled && !state.network.isWifiActive ->
            "Bagair Wi-Fi ke active hai!"
        state.adbState.isWirelessDebugEnabled ->
            "ADB Wireless debugging abhi ON hai."
        state.network.isMobileWithoutWifi && state.config.autoEnableOnData ->
            "Mobile Data active (Wi-Fi OFF) • Ready to trigger"
        state.config.autoEnableOnData ->
            "Internet / Mobile Data kholne ka intezar kar raha hai..."
        else ->
            "Automatic switching band hai. Start karne ke liye switch ON karein."
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "DataADB",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Mobile Data → Wireless Debug",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPillBadge(
                            label = if (state.adbState.hasWriteSecureSettings) "READY" else "SETUP",
                            accentColor = if (state.adbState.hasWriteSecureSettings) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                        )
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("refresh_status_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh status",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Hero status card with animated pulse orb & grid texture
            item {
                val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                val gradientTop = accentColor.copy(alpha = 0.14f)
                val surfaceBase = MaterialTheme.colorScheme.surfaceContainerLow

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = surfaceBase,
                    border = BorderStroke(
                        1.dp,
                        if (state.adbState.isWirelessDebugEnabled || state.isServiceRunning) {
                            accentColor.copy(alpha = 0.36f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                    tonalElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(gradientTop, Color.Transparent)
                                )
                            )
                            .drawBehind {
                                val step = 28.dp.toPx()
                                var x = step
                                while (x < size.width) {
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height * 0.72f),
                                        strokeWidth = 0.7.dp.toPx(),
                                    )
                                    x += step
                                }
                                var y = step
                                while (y < size.height * 0.72f) {
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 0.7.dp.toPx(),
                                    )
                                    y += step
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PulseSignalOrb(
                                isMonitoring = state.config.autoEnableOnData && state.isServiceRunning,
                                isDebugActive = state.adbState.isWirelessDebugEnabled,
                                accentColor = accentColor,
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPillBadge(
                                    label = if (state.isServiceRunning) "SERVICE LIVE" else "IDLE",
                                    accentColor = if (state.isServiceRunning) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = heroTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = heroSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Start on Mobile Data",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Internet khulne par khud Wireless Debug ON kare",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = state.config.autoEnableOnData,
                                onCheckedChange = onToggleAutoEnable,
                                modifier = Modifier.testTag("master_auto_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                        }
                    }
                }
            }

            // Missing permission prompt banner
            item {
                AnimatedVisibility(
                    visible = !state.adbState.hasWriteSecureSettings && !state.config.useRootTcpFallback,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Permission required",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "One-Time Setup Baaqi Hai",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Text(
                                text = "System setting change karne ke liye WRITE_SECURE_SETTINGS permission PC ya Shizuku se ek dafa grant karein — ya Root TCP/IP fallback ON karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onOpenSetup,
                                    modifier = Modifier.testTag("open_setup_from_banner_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary,
                                    ),
                                ) {
                                    Text("Setup Command Dekhein")
                                }
                                TextButton(onClick = onOpenDeveloperOptions) {
                                    Text(
                                        "Dev Options",
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Last trigger real feedback banner
            item {
                AnimatedVisibility(
                    visible = state.lastOutcome != TriggerOutcome.NONE && !state.lastOutcomeMessage.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    val isGood = state.lastOutcome == TriggerOutcome.ENABLED_OK ||
                        state.lastOutcome == TriggerOutcome.ROOT_ENABLED_OK ||
                        state.lastOutcome == TriggerOutcome.DISABLED_OK
                    val bannerColor = if (isGood) {
                        MaterialTheme.colorScheme.primary
                    } else if (state.lastOutcome == TriggerOutcome.ENABLED_REVERTED_NO_WIFI) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                    val bannerBg = if (isGood) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else if (state.lastOutcome == TriggerOutcome.ENABLED_REVERTED_NO_WIFI) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bannerBg,
                        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (isGood) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = "Last trigger result",
                                tint = bannerColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = when (state.lastOutcome) {
                                            TriggerOutcome.ENABLED_OK -> "Last Trigger: ON"
                                            TriggerOutcome.ROOT_ENABLED_OK -> "Last Trigger: Root TCP ON"
                                            TriggerOutcome.DISABLED_OK -> "Last Trigger: OFF"
                                            TriggerOutcome.ENABLED_REVERTED_NO_WIFI -> "OS Block (No Wi-Fi)"
                                            TriggerOutcome.ENABLED_REVERTED_OS -> "OS Ne Revert Kiya"
                                            TriggerOutcome.MISSING_PERMISSION -> "Permission Missing"
                                            TriggerOutcome.ROOT_FAILED -> "Root Fallback Failed"
                                            TriggerOutcome.ERROR -> "Trigger Error"
                                            TriggerOutcome.NONE -> ""
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = bannerColor,
                                    )
                                    Text(
                                        text = formatTimestamp(state.lastOutcomeTimeMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = state.lastOutcomeMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Live manual actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onTriggerEnableNow,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("manual_enable_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abhi ON Karein")
                    }
                    OutlinedButton(
                        onClick = onTriggerDisableNow,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(0.75f)
                            .height(52.dp)
                            .testTag("manual_disable_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("OFF")
                    }
                }
            }

            // 2x2 Telemetry Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Live Telemetry")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TelemetryTile(
                            icon = Icons.Rounded.SignalCellularAlt,
                            label = "Mobile Data",
                            value = if (state.network.isMobileDataActive) "Connected" else "Off",
                            subValue = if (state.network.isMobileDataActive && state.network.isInternetValidated) {
                                "INTERNET OK"
                            } else if (state.network.isMobileDataActive) {
                                "ACTIVE"
                            } else {
                                "WAITING"
                            },
                            accentColor = MaterialTheme.colorScheme.secondary,
                            isActive = state.network.isMobileDataActive,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryTile(
                            icon = if (state.network.isWifiActive) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            label = "Wi-Fi",
                            value = if (state.network.isWifiActive) "Connected" else "Off",
                            subValue = if (state.network.isWifiActive) "CONNECTED" else "NO WI-FI",
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            isActive = state.network.isWifiActive,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TelemetryTile(
                            icon = Icons.Rounded.Usb,
                            label = "USB Debug (ADB)",
                            value = if (state.adbState.isUsbDebugEnabled) "Enabled" else "Off",
                            subValue = if (state.adbState.isDevOptionsEnabled) "DEV ON" else "DEV OFF",
                            accentColor = MaterialTheme.colorScheme.primary,
                            isActive = state.adbState.isUsbDebugEnabled,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryTile(
                            icon = Icons.Rounded.Lan,
                            label = "Local IPv4",
                            value = state.network.ipv4Address ?: "Unavailable",
                            subValue = state.network.interfaceName?.uppercase() ?: "OFFLINE",
                            accentColor = MaterialTheme.colorScheme.secondary,
                            isActive = state.network.ipv4Address != null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Automation Rules Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Automation Rules",
                        subtitle = "Mobile Data trigger behavior customize karein",
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column {
                            SettingToggleRow(
                                icon = Icons.Rounded.SignalWifiOff,
                                title = "Sirf Bagair Wi-Fi Trigger",
                                subtitle = "Jab Wi-Fi OFF ho aur Mobile Data ON ho tab hi fire kare",
                                checked = state.config.requireNoWifiOnly,
                                onCheckedChange = onToggleNoWifiOnly,
                                testTag = "toggle_no_wifi_only",
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            SettingToggleRow(
                                icon = Icons.Rounded.NetworkCheck,
                                title = "Data Band Hone Par OFF",
                                subtitle = "Mobile Data disconnect hote hi Wireless Debug band kare",
                                checked = state.config.autoDisableOnDataOff,
                                onCheckedChange = onToggleAutoDisable,
                                testTag = "toggle_auto_disable",
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            SettingToggleRow(
                                icon = Icons.Rounded.Build,
                                title = "Pehle USB ADB Enable Karein",
                                subtitle = "adb_wifi_enabled se pehle adb_enabled=1 set kare",
                                checked = state.config.ensureUsbAdbFirst,
                                onCheckedChange = onToggleEnsureUsbAdb,
                                testTag = "toggle_ensure_usb_adb",
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            SettingToggleRow(
                                icon = Icons.Rounded.RestartAlt,
                                title = "Boot Par Auto-Start",
                                subtitle = "Phone restart hone ke baad monitoring khud start ho",
                                checked = state.config.startOnBoot,
                                onCheckedChange = onToggleStartOnBoot,
                                testTag = "toggle_start_on_boot",
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            SettingToggleRow(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = "Root TCP/IP Fallback",
                                subtitle = "Stock Android block kare to su se port ${state.config.tcpPort} try kare",
                                checked = state.config.useRootTcpFallback,
                                onCheckedChange = onToggleRootTcp,
                                testTag = "toggle_root_tcp",
                                accentColor = MaterialTheme.colorScheme.tertiary,
                            )

                            AnimatedVisibility(visible = state.config.useRootTcpFallback) {
                                var portDraft by rememberSaveable(state.config.tcpPort) {
                                    mutableStateOf(state.config.tcpPort.toString())
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedTextField(
                                        value = portDraft,
                                        onValueChange = { input ->
                                            val digits = input.filter { it.isDigit() }.take(5)
                                            portDraft = digits
                                            onUpdateTcpPort(digits)
                                        },
                                        label = { Text("TCP/IP Port (1024-65535)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tcp_port_input"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
