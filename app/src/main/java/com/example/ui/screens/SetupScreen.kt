package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import com.example.ui.components.CommandCopyCard
import com.example.ui.components.SectionHeader

@Composable
fun SetupScreen(
    state: MainUiState,
    onCopyCommand: (String, String) -> Unit,
    onShareCommand: (String) -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onRefresh() },
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Setup & Permissions",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "One-time permission grant aur bagair Wi-Fi guide",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Important honest note about stock Android Wi-Fi check
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Important Android note",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Bagair Wi-Fi Ki Haqeeqat (Zaroori Note)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = "DataADB mobile data kholte hi Android ki official wireless debugging command (adb_wifi_enabled = 1) bhej deta hai. Stock Android 11+ mein OS khud Wi-Fi check karta hai aur Wi-Fi OFF hone par switch wapas OFF kar sakta hai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "3 working tareeqay:\n1. Custom ROM / patched OEM jo mobile data par adb_wifi_enabled allow kare.\n2. Rooted phone: Control tab mein Root TCP/IP Fallback ON karein (port 5555, bagair Wi-Fi).\n3. Ek dafa USB se adb tcpip 5555 chalayein ya Hotspot use karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // Interactive Checklist
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Permission Checklist",
                        subtitle = "Har item ka live device status",
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column {
                            ChecklistRow(
                                icon = Icons.Rounded.Security,
                                title = "WRITE_SECURE_SETTINGS",
                                subtitle = if (state.adbState.hasWriteSecureSettings) {
                                    "Granted • App system setting toggle kar sakti hai"
                                } else {
                                    "Neeche diye gaye ADB command se ek dafa grant karein"
                                },
                                done = state.adbState.hasWriteSecureSettings,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            ChecklistRow(
                                icon = Icons.Rounded.DeveloperMode,
                                title = "Developer Options",
                                subtitle = if (state.adbState.isDevOptionsEnabled) {
                                    "Enabled hai"
                                } else {
                                    "Settings → About Phone → Build Number 7x tap karein"
                                },
                                done = state.adbState.isDevOptionsEnabled,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            ChecklistRow(
                                icon = Icons.Rounded.Usb,
                                title = "USB Debugging (ADB)",
                                subtitle = if (state.adbState.isUsbDebugEnabled) {
                                    "Enabled hai"
                                } else {
                                    "Developer Options mein ON karein"
                                },
                                done = state.adbState.isUsbDebugEnabled,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            ChecklistRow(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "Notifications Permission",
                                subtitle = if (state.adbState.isNotificationsGranted) {
                                    "Granted • Live monitor status notification active"
                                } else {
                                    "Background monitor notification dikhane ke liye allow karein"
                                },
                                done = state.adbState.isNotificationsGranted,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            ChecklistRow(
                                icon = Icons.Rounded.AdminPanelSettings,
                                title = "Root Status (Optional)",
                                subtitle = if (state.adbState.isRootBinaryPresent) {
                                    "su binary mila • Control tab mein Root TCP/IP use kar sakte hain"
                                } else {
                                    "Not Rooted • Neeche free official root guides dekhein"
                                },
                                done = state.adbState.isRootBinaryPresent,
                            )
                        }
                    }
                }
            }

            // Quick Action Shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onOpenDeveloperOptions,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_dev_options_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeveloperMode,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Dev Options")
                    }
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_battery_settings_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatterySaver,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Battery")
                    }
                }
            }

            if (!state.adbState.isNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    OutlinedButton(
                        onClick = {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("request_notifications_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Notifications Allow Karein")
                    }
                }
            } else if (!state.adbState.isNotificationsGranted) {
                item {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_notification_settings_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Notification Settings Kholein")
                    }
                }
            }

            // Copyable ADB Commands
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "ADB Commands",
                        subtitle = "PC Terminal ya Shizuku/Termux se copy karke run karein",
                    )
                    CommandCopyCard(
                        label = "1. One-Time Permission Grant",
                        command = state.grantCommand,
                        onCopy = { onCopyCommand("Permission Command", state.grantCommand) },
                        onShare = { onShareCommand(state.grantCommand) },
                        copyTestTag = "copy_grant_command_button",
                    )
                    CommandCopyCard(
                        label = "2. USB Se TCP/IP Port Enable",
                        command = state.tcpCommand,
                        onCopy = { onCopyCommand("TCP/IP Command", state.tcpCommand) },
                        onShare = { onShareCommand(state.tcpCommand) },
                        copyTestTag = "copy_tcp_command_button",
                    )
                    CommandCopyCard(
                        label = "3. Connect Command (Live IP)",
                        command = state.connectCommand,
                        onCopy = { onCopyCommand("Connect Command", state.connectCommand) },
                        onShare = { onShareCommand(state.connectCommand) },
                        copyTestTag = "copy_connect_command_button",
                    )
                }
            }

            // Official Free Open-Source Root Guides
            item {
                val context = LocalContext.current
                fun openRepo(url: String) {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Free Open-Source Root Guides",
                        subtitle = "App khud phone root nahi kar sakti — official PC tools use karein",
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.42f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Root warning",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Data Wipe Warning (Magisk / KernelSU)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Text(
                                text = "1. Sabse pehle apne phone ka full backup lein (Bootloader unlock hone par saara data erase ho jata hai).\n" +
                                    "2. Developer Options mein OEM Unlocking & USB Debugging ON karein.\n" +
                                    "3. PC se fastboot ke zariye bootloader unlock karein.\n" +
                                    "4. Official firmware se boot.img / init_boot.img nikal kar Magisk app mein patch karein.\n" +
                                    "5. Patched image ko fastboot flash se phone par flash karein, phir DataADB ka Root TCP/IP Fallback (port 5555) ON karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = "Tip: Bina root ke Shizuku chalane ke liye kisi dusre phone ka Hotspot (bina data ke) connect karke ek dafa Wireless Debugging ON karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { openRepo("https://github.com/topjohnwu/Magisk") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_magisk_repo_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("Magisk")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open Magisk GitHub",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                OutlinedButton(
                                    onClick = { openRepo("https://github.com/tiann/KernelSU") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_kernelsu_repo_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("KernelSU")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open KernelSU GitHub",
                                        modifier = Modifier.size(16.dp),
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

@Composable
private fun ChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    done: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (done) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceContainer
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (done) "Completed" else "Pending",
            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(22.dp),
        )
    }
}
