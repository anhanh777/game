package com.j2me.multibox.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.j2me.multibox.data.db.GameEntity
import com.j2me.multibox.ui.accounts.AccountVaultScreen
import com.j2me.multibox.ui.dashboard.BoxUiItem
import com.j2me.multibox.ui.dashboard.DashboardScreen
import com.j2me.multibox.ui.dashboard.DashboardViewModel
import com.j2me.multibox.ui.macro.MacroEditorScreen
import com.j2me.multibox.ui.theme.MinimalDarkTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_LAUNCH_BOX_SHORTCUT = "com.j2me.multibox.ACTION_LAUNCH_BOX_SHORTCUT"
        const val EXTRA_SHORTCUT_BOX_ID = "extra_shortcut_box_id"
    }

    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        handleShortcutIntent(intent)

        // Seamless Minimal Dark system bars
        window.statusBarColor = AndroidColor.parseColor("#13161F")
        window.navigationBarColor = AndroidColor.parseColor("#0F1117")
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            MinimalDarkTheme {
                var selectedAccountBox by remember { mutableStateOf<BoxUiItem?>(null) }
                var selectedMacroGame by remember { mutableStateOf<GameEntity?>(null) }

                val jarPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    uri?.let { viewModel.importJar(it, "") }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {}

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                when {
                    selectedAccountBox != null -> {
                        val target = selectedAccountBox!!
                        AccountVaultScreen(
                            boxName = target.box.name,
                            initialNote = target.box.note,
                            onSave = { user, pass, note ->
                                viewModel.saveAccount(target.box.boxId, user, pass, note)
                            },
                            onBack = { selectedAccountBox = null }
                        )
                    }
                    selectedMacroGame != null -> {
                        val game = selectedMacroGame!!
                        MacroEditorScreen(
                            gameTitle = game.title,
                            initialJson = game.loginMacroJson,
                            onSave = { steps -> viewModel.saveGameMacro(game.gameId, steps) },
                            onBack = { selectedMacroGame = null }
                        )
                    }
                    else -> {
                        DashboardScreen(
                            viewModel = viewModel,
                            onPickJarFile = {
                                jarPickerLauncher.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*"))
                            },
                            onOpenAccountVault = { item -> selectedAccountBox = item },
                            onOpenMacroEditor = { game -> selectedMacroGame = game },
                            onRequestIgnoreBatteryOptimization = { requestIgnoreBatteryOptimizations() },
                            onExitApp = {
                                finishAffinity()
                                android.os.Process.killProcess(android.os.Process.myPid())
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action != ACTION_LAUNCH_BOX_SHORTCUT) return
        val boxId = intent.getStringExtra(EXTRA_SHORTCUT_BOX_ID) ?: return
        intent.action = null
        viewModel.launchBoxById(boxId)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBatteryOptimizationState()
        viewModel.refreshAutoStopTimer()
        viewModel.requestStatusSync()
    }

    private fun requestIgnoreBatteryOptimizations() {
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }
}
