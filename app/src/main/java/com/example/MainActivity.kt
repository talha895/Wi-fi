package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.ui.MainViewModel
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.DataAdbTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DataAdbTheme {
                DataAdbApp()
            }
        }
    }
}

@Composable
private fun DataAdbApp(
    viewModel: MainViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CONTROL) }

    // Refresh permissions and ADB settings whenever user returns from Settings / Dev Options
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back button returns from secondary tabs to Control tab
    BackHandler(enabled = currentTab != AppTab.CONTROL) {
        currentTab = AppTab.CONTROL
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch {
            snackbarHostState.showSnackbar("$label copy ho gaya!")
        }
    }

    fun shareText(text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Command Share Karein"))
        }
    }

    val navItems = listOf(
        Triple(AppTab.CONTROL, R.string.nav_control, Pair(Icons.Rounded.WifiTethering, Icons.Outlined.WifiTethering)),
        Triple(AppTab.SETUP, R.string.nav_setup, Pair(Icons.Rounded.Tune, Icons.Outlined.Tune)),
        Triple(AppTab.LOGS, R.string.nav_logs, Pair(Icons.Rounded.History, Icons.Outlined.History)),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        navItems.forEach { (tab, labelRes, icons) ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = stringResource(labelRes),
                                    )
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        navItems.forEach { (tab, labelRes, icons) ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = stringResource(labelRes),
                                    )
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                        when (tab) {
                            AppTab.CONTROL -> ControlScreen(
                                state = state,
                                onToggleAutoEnable = viewModel::setAutoEnableOnData,
                                onToggleAutoDisable = viewModel::setAutoDisableOnDataOff,
                                onToggleNoWifiOnly = viewModel::setRequireNoWifiOnly,
                                onToggleStartOnBoot = viewModel::setStartOnBoot,
                                onToggleEnsureUsbAdb = viewModel::setEnsureUsbAdbFirst,
                                onToggleRootTcp = viewModel::setUseRootTcpFallback,
                                onUpdateTcpPort = viewModel::updateTcpPort,
                                onTriggerEnableNow = viewModel::triggerEnableNow,
                                onTriggerDisableNow = viewModel::triggerDisableNow,
                                onRefresh = viewModel::refreshAll,
                                onOpenSetup = { currentTab = AppTab.SETUP },
                                onOpenDeveloperOptions = viewModel::openDeveloperOptions,
                            )
                            AppTab.SETUP -> SetupScreen(
                                state = state,
                                onCopyCommand = ::copyToClipboard,
                                onShareCommand = ::shareText,
                                onOpenDeveloperOptions = viewModel::openDeveloperOptions,
                                onOpenBatterySettings = viewModel::openBatteryOptimizationSettings,
                                onOpenNotificationSettings = viewModel::openNotificationSettings,
                                onRefresh = viewModel::refreshAll,
                            )
                            AppTab.LOGS -> LogsScreen(
                                state = state,
                                onSelectFilter = viewModel::setLogFilter,
                                onClearLogs = viewModel::clearLogs,
                            )
                        }
                    }
                }
            }
        }
    }
}
