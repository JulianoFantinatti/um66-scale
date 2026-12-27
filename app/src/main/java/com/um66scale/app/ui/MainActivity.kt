package com.um66scale.app.ui

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.um66scale.app.UM66ScaleApplication
import com.um66scale.app.ble.BleScaleScanner
import com.um66scale.app.domain.ThemeMode
import com.um66scale.app.ui.theme.UM66ScaleTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class AppTab(val label: String, val icon: ImageVector) {
    WEIGH("Pesar", Icons.Default.MonitorWeight),
    ANALYTICS("Evolução", Icons.AutoMirrored.Filled.ShowChart),
    HISTORY("Histórico", Icons.Default.History),
    SETTINGS("Ajustes", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as UM66ScaleApplication
        MainViewModel.Factory(
            repository = app.repository,
            bleScanner = app.bleScanner,
            healthConnectExporter = app.healthConnectExporter
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val resolvedDark = when (uiState.prefs.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> systemDark
            }
            UM66ScaleTheme(darkTheme = resolvedDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    UM66ScaleAppRoot(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDarkTheme = resolvedDark
                    )
                }
            }
        }
    }
}

@Composable
private fun UM66ScaleAppRoot(
    viewModel: MainViewModel,
    uiState: AppUiState,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val openDetail by viewModel.openDetailMeasurement.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(AppTab.WEIGH) }

    // Permissões BLE
    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            viewModel.restartScanAfterPermissions()
        } else {
            viewModel.emitMessage("Permissão Bluetooth negada. Ative nos ajustes do sistema.")
        }
    }

    // Ativar Bluetooth
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.restartScanAfterPermissions()
    }

    // Permissões Google Health Connect
    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.refreshHealthConnectStatus()
    }

    // Exportar CSV (SAF)
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val csv = viewModel.buildCsvBackup()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.emitMessage("Planilha CSV exportada com sucesso!")
                } catch (t: Throwable) {
                    viewModel.emitMessage("Erro ao salvar CSV: ${t.message}")
                }
            }
        }
    }

    // Exportar JSON (SAF)
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.buildJsonBackup()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.emitMessage("Backup JSON exportado com sucesso!")
                } catch (t: Throwable) {
                    viewModel.emitMessage("Erro ao salvar JSON: ${t.message}")
                }
            }
        }
    }

    // Importar JSON (SAF)
    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: ""
                    if (raw.isNotBlank()) {
                        viewModel.importJsonBackup(raw)
                    } else {
                        viewModel.emitMessage("Arquivo vazio.")
                    }
                } catch (t: Throwable) {
                    viewModel.emitMessage("Erro ao ler backup JSON: ${t.message}")
                }
            }
        }
    }

    // Ciclo de vida BLE (scan em primeiro plano)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForeground()
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppBackground()
        }
    }

    // Mensagens e Undo Snackbar
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            if (msg.undoMeasurement != null) {
                val res = snackbarHostState.showSnackbar(
                    message = msg.text,
                    actionLabel = "Desfazer",
                    duration = SnackbarDuration.Short
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.undoDelete(msg.undoMeasurement)
                }
            } else {
                snackbarHostState.showSnackbar(
                    message = msg.text,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (uiState.profiles.isEmpty()) {
        OnboardingScreen(
            pairedMac = uiState.prefs.pairedScaleMac,
            isDarkTheme = isDarkTheme,
            onToggleTheme = { viewModel.toggleLightDark(isDarkTheme) },
            onCreateFirstProfile = { name, sex, birthIso, heightCm, colorHex ->
                viewModel.createProfile(name, sex, birthIso, heightCm, colorHex, false)
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.WEIGH -> WeighScreen(
                    uiState = uiState,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { viewModel.toggleLightDark(isDarkTheme) },
                    onSelectProfile = viewModel::selectActiveProfile,
                    onRequestBlePermissions = {
                        blePermissionLauncher.launch(BleScaleScanner.requiredPermissions())
                    },
                    onEnableBluetooth = {
                        enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    },
                    onTogglePauseScan = viewModel::toggleScanPaused,
                    onOpenMeasurementDetail = viewModel::openMeasurementDetail,
                    onResolveMismatchSave = viewModel::resolveMismatchSaveTo,
                    onResolveMismatchDiscard = viewModel::resolveMismatchDiscard
                )
                AppTab.ANALYTICS -> AnalyticsScreen(uiState = uiState)
                AppTab.HISTORY -> HistoryScreen(
                    uiState = uiState,
                    onSelectMeasurement = viewModel::openMeasurementDetail
                )
                AppTab.SETTINGS -> SettingsScreen(
                    uiState = uiState,
                    onCreateProfile = viewModel::createProfile,
                    onUpdateProfile = viewModel::updateProfile,
                    onDeleteProfile = viewModel::deleteProfile,
                    onRequestHealthConnectPermissions = {
                        hcPermissionLauncher.launch(viewModel.healthConnectExporter.writePermissions)
                    },
                    onSyncPendingHealthConnect = viewModel::syncPendingHealthConnect,
                    onStartDiscoveryScan = viewModel::startDiscoveryScan,
                    onSelectScaleMac = viewModel::setPairedScaleMac,
                    onClearInspectorLog = viewModel::clearInspectorLog,
                    onExportCsv = {
                        exportCsvLauncher.launch("um66-historico-${LocalDate.now()}.csv")
                    },
                    onExportJson = {
                        exportJsonLauncher.launch("um66-backup-${LocalDate.now()}.json")
                    },
                    onImportJson = {
                        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onSetDisplayUnit = viewModel::setDisplayUnit,
                    onSetMismatchThreshold = viewModel::setMismatchThresholdKg,
                    onSetThemeMode = viewModel::setThemeMode
                )
            }
        }
    }

    openDetail?.let { measurement ->
        MeasurementDetailSheet(
            measurement = measurement,
            profiles = uiState.profiles,
            displayUnit = uiState.prefs.displayUnit,
            onSaveTagsNotes = { tagsCsv, notes ->
                viewModel.updateTagsAndNotes(measurement.id, tagsCsv, notes)
            },
            onMoveToProfile = { targetProfile ->
                viewModel.moveMeasurementToProfile(measurement, targetProfile)
            },
            onSendToHealthConnect = {
                viewModel.exportMeasurementToHealthConnect(measurement)
            },
            onDelete = {
                viewModel.deleteMeasurement(measurement)
            },
            onDismiss = viewModel::closeMeasurementDetail
        )
    }
}
