package com.um66scale.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.um66scale.app.ble.BleScaleScanner
import com.um66scale.app.ble.DiscoveredScale
import com.um66scale.app.ble.ParsedScalePacket
import com.um66scale.app.ble.ProfileWeightRef
import com.um66scale.app.ble.ScaleSessionTracker
import com.um66scale.app.ble.ScannerStatus
import com.um66scale.app.ble.SessionEvent
import com.um66scale.app.data.AppPrefs
import com.um66scale.app.data.HealthConnectAvailability
import com.um66scale.app.data.HealthConnectExporter
import com.um66scale.app.data.MeasurementEntity
import com.um66scale.app.data.ScaleRepository
import com.um66scale.app.data.UserProfileEntity
import com.um66scale.app.domain.DisplayUnit
import com.um66scale.app.domain.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LiveScaleUiState {
    data object Waiting : LiveScaleUiState
    data class Measuring(val packet: ParsedScalePacket) : LiveScaleUiState
    data class AutoSaved(val measurement: MeasurementEntity, val rssi: Int) : LiveScaleUiState
}

data class PendingMismatch(
    val packet: ParsedScalePacket,
    val activeProfile: UserProfileEntity,
    val deltaKg: Double,
    val suggestedProfile: UserProfileEntity?
)

data class UiMessage(
    val text: String,
    val undoMeasurement: MeasurementEntity? = null
)

data class AppUiState(
    val isLoading: Boolean = true,
    val profiles: List<UserProfileEntity> = emptyList(),
    val activeProfile: UserProfileEntity? = null,
    val allMeasurements: List<MeasurementEntity> = emptyList(),
    val activeMeasurements: List<MeasurementEntity> = emptyList(),
    val prefs: AppPrefs = AppPrefs(),
    val scannerStatus: ScannerStatus = ScannerStatus.Idle,
    val discoveredScales: List<DiscoveredScale> = emptyList(),
    val inspectorLog: List<ParsedScalePacket> = emptyList(),
    val liveScaleState: LiveScaleUiState = LiveScaleUiState.Waiting,
    val pendingMismatch: PendingMismatch? = null,
    val hcAvailability: HealthConnectAvailability = HealthConnectAvailability.NOT_SUPPORTED,
    val hcHasPermissions: Boolean = false,
    val isScanPausedByUser: Boolean = false
)

class MainViewModel(
    private val repository: ScaleRepository,
    val bleScanner: BleScaleScanner,
    val healthConnectExporter: HealthConnectExporter
) : ViewModel() {

    private val sessionTracker = ScaleSessionTracker()

    private val _liveScaleState = MutableStateFlow<LiveScaleUiState>(LiveScaleUiState.Waiting)
    private val _pendingMismatch = MutableStateFlow<PendingMismatch?>(null)
    private val _inspectorLog = MutableStateFlow<List<ParsedScalePacket>>(emptyList())
    private val _hcAvailability = MutableStateFlow(healthConnectExporter.checkAvailability())
    private val _hcHasPermissions = MutableStateFlow(false)
    private val _isScanPausedByUser = MutableStateFlow(false)
    private val _isInitialized = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 16)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    private val _openDetailMeasurement = MutableStateFlow<MeasurementEntity?>(null)
    val openDetailMeasurement: StateFlow<MeasurementEntity?> = _openDetailMeasurement.asStateFlow()

    private val baseDataFlow = combine(
        repository.profilesFlow,
        repository.allMeasurementsFlow,
        repository.preferencesFlow,
        _isInitialized
    ) { profiles, measurements, prefs, initialized ->
        val activeProfile = profiles.firstOrNull { it.id == prefs.activeProfileId }
            ?: profiles.firstOrNull()
        val activeMeasurements = if (activeProfile != null) {
            measurements.filter { it.profileId == activeProfile.id }
        } else {
            emptyList()
        }
        Triple(
            Pair(profiles, activeProfile),
            Pair(measurements, activeMeasurements),
            Pair(prefs, initialized)
        )
    }

    private val statusFlow = combine(
        bleScanner.status,
        bleScanner.discoveredScales,
        _inspectorLog,
        _liveScaleState,
        _pendingMismatch
    ) { scannerStatus, discovered, inspector, live, mismatch ->
        StatusBundle(scannerStatus, discovered, inspector, live, mismatch)
    }

    private val healthAndScanFlow = combine(
        _hcAvailability,
        _hcHasPermissions,
        _isScanPausedByUser
    ) { avail, hasPerm, paused ->
        Triple(avail, hasPerm, paused)
    }

    val uiState: StateFlow<AppUiState> = combine(
        baseDataFlow,
        statusFlow,
        healthAndScanFlow
    ) { base, status, hc ->
        val (profiles, activeProfile) = base.first
        val (allMeasurements, activeMeasurements) = base.second
        val (prefs, initialized) = base.third
        AppUiState(
            isLoading = !initialized,
            profiles = profiles,
            activeProfile = activeProfile,
            allMeasurements = allMeasurements,
            activeMeasurements = activeMeasurements,
            prefs = prefs,
            scannerStatus = status.scannerStatus,
            discoveredScales = status.discovered,
            inspectorLog = status.inspector,
            liveScaleState = status.live,
            pendingMismatch = status.mismatch,
            hcAvailability = hc.first,
            hcHasPermissions = hc.second,
            isScanPausedByUser = hc.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState()
    )

    init {
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                bleScanner.updateFilterMac(prefs.pairedScaleMac)
            }
        }
        viewModelScope.launch {
            repository.profilesFlow.collect {
                _isInitialized.value = true
            }
        }
        viewModelScope.launch {
            bleScanner.inspectorPackets.collect { packet ->
                _inspectorLog.update { current ->
                    (listOf(packet) + current).take(60)
                }
            }
        }
        viewModelScope.launch {
            bleScanner.packets.collect { packet ->
                handleIncomingScalePacket(packet)
            }
        }
        refreshHealthConnectStatus()
    }

    private suspend fun handleIncomingScalePacket(packet: ParsedScalePacket) {
        val state = uiState.value
        val activeProfile = state.activeProfile ?: return
        if (state.pendingMismatch != null) return

        val refs = state.profiles.map { profile ->
            val lastWeight = state.allMeasurements
                .firstOrNull { it.profileId == profile.id }
                ?.weightKg
            ProfileWeightRef(
                profileId = profile.id,
                name = profile.name,
                lastWeightKg = lastWeight
            )
        }
        val activeRef = refs.firstOrNull { it.profileId == activeProfile.id } ?: return

        when (val event = sessionTracker.onPacket(
            packet = packet,
            activeProfile = activeRef,
            allProfiles = refs,
            mismatchThresholdKg = state.prefs.mismatchThresholdKg
        )) {
            is SessionEvent.Ignored -> Unit
            is SessionEvent.LiveMeasuring -> {
                _liveScaleState.value = LiveScaleUiState.Measuring(event.packet)
            }
            is SessionEvent.AutoSaveReady -> {
                val saved = repository.savePacketMeasurement(event.packet, activeProfile)
                _liveScaleState.value = LiveScaleUiState.AutoSaved(saved, event.packet.rssi)
                val hcNote = when {
                    activeProfile.healthConnectEnabled && saved.healthConnectSynced ->
                        " • Enviado ao Health Connect"
                    activeProfile.healthConnectEnabled && !saved.healthConnectSynced ->
                        " • Pendente no Health Connect"
                    else -> ""
                }
                emitMessage("Pesagem salva em ${activeProfile.name}$hcNote")
            }
            is SessionEvent.ProfileMismatch -> {
                val suggestedEntity = event.suggestedProfile?.let { s ->
                    state.profiles.firstOrNull { it.id == s.profileId }
                }
                _liveScaleState.value = LiveScaleUiState.Measuring(event.packet)
                _pendingMismatch.value = PendingMismatch(
                    packet = event.packet,
                    activeProfile = activeProfile,
                    deltaKg = event.deltaKg,
                    suggestedProfile = suggestedEntity
                )
            }
        }
    }

    fun onAppForeground() {
        refreshHealthConnectStatus()
        if (!_isScanPausedByUser.value) {
            bleScanner.startScanning(uiState.value.prefs.pairedScaleMac)
        }
    }

    fun onAppBackground() {
        bleScanner.stopScanning()
    }

    fun toggleScanPaused() {
        val nextPaused = !_isScanPausedByUser.value
        _isScanPausedByUser.value = nextPaused
        if (nextPaused) {
            bleScanner.stopScanning()
        } else {
            bleScanner.startScanning(uiState.value.prefs.pairedScaleMac)
        }
    }

    fun startDiscoveryScan() {
        bleScanner.clearDiscovered()
        _isScanPausedByUser.value = false
        bleScanner.startScanning(uiState.value.prefs.pairedScaleMac)
    }

    fun restartScanAfterPermissions() {
        _isScanPausedByUser.value = false
        bleScanner.startScanning(uiState.value.prefs.pairedScaleMac)
    }

    fun clearInspectorLog() {
        _inspectorLog.value = emptyList()
    }

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            val availability = healthConnectExporter.checkAvailability()
            _hcAvailability.value = availability
            _hcHasPermissions.value = if (availability == HealthConnectAvailability.AVAILABLE) {
                healthConnectExporter.hasAllWritePermissions()
            } else {
                false
            }
        }
    }

    fun resolveMismatchSaveTo(profile: UserProfileEntity) {
        val mismatch = _pendingMismatch.value ?: return
        _pendingMismatch.value = null
        viewModelScope.launch {
            val saved = repository.savePacketMeasurement(mismatch.packet, profile)
            repository.setActiveProfile(profile.id)
            _liveScaleState.value = LiveScaleUiState.AutoSaved(saved, mismatch.packet.rssi)
            emitMessage("Pesagem salva em ${profile.name}")
        }
    }

    fun resolveMismatchDiscard() {
        _pendingMismatch.value = null
        _liveScaleState.value = LiveScaleUiState.Waiting
        sessionTracker.reset()
        emitMessage("Pesagem descartada")
    }

    fun selectActiveProfile(profileId: Long) {
        viewModelScope.launch {
            repository.setActiveProfile(profileId)
            _liveScaleState.value = LiveScaleUiState.Waiting
            sessionTracker.reset()
        }
    }

    fun createProfile(
        name: String,
        sex: String,
        birthDateIso: String,
        heightCm: Double,
        avatarColorHex: Long,
        healthConnectEnabled: Boolean = false
    ) {
        viewModelScope.launch {
            repository.createProfile(
                name = name,
                sex = sex,
                birthDateIso = birthDateIso,
                heightCm = heightCm,
                avatarColorHex = avatarColorHex,
                healthConnectEnabled = healthConnectEnabled
            )
            emitMessage("Perfil \"$name\" criado")
        }
    }

    fun updateProfile(profile: UserProfileEntity) {
        viewModelScope.launch {
            repository.updateProfile(profile)
            emitMessage("Perfil \"${profile.name}\" atualizado")
        }
    }

    fun deleteProfile(profile: UserProfileEntity) {
        viewModelScope.launch {
            repository.deleteProfile(profile)
            emitMessage("Perfil \"${profile.name}\" removido")
        }
    }

    fun setPairedScaleMac(mac: String) {
        viewModelScope.launch {
            val normalized = mac.trim().uppercase()
            repository.setPairedScaleMac(normalized)
            bleScanner.updateFilterMac(normalized)
            sessionTracker.reset()
            emitMessage("Balança configurada: $normalized")
        }
    }

    fun setDisplayUnit(unit: DisplayUnit) {
        viewModelScope.launch {
            repository.setDisplayUnit(unit)
        }
    }

    fun setMismatchThresholdKg(threshold: Double) {
        viewModelScope.launch {
            repository.setMismatchThresholdKg(threshold)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun toggleLightDark(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    fun openMeasurementDetail(measurement: MeasurementEntity) {
        _openDetailMeasurement.value = measurement
    }

    fun closeMeasurementDetail() {
        _openDetailMeasurement.value = null
    }

    fun updateTagsAndNotes(measurementId: Long, tagsCsv: String, notes: String) {
        viewModelScope.launch {
            repository.updateTagsAndNotes(measurementId, tagsCsv, notes)
            val currentLive = _liveScaleState.value
            if (currentLive is LiveScaleUiState.AutoSaved && currentLive.measurement.id == measurementId) {
                _liveScaleState.value = currentLive.copy(
                    measurement = currentLive.measurement.copy(tagsCsv = tagsCsv, notes = notes)
                )
            }
            _openDetailMeasurement.value = _openDetailMeasurement.value?.let {
                if (it.id == measurementId) it.copy(tagsCsv = tagsCsv, notes = notes) else it
            }
            emitMessage("Tags e observações salvas")
        }
    }

    fun moveMeasurementToProfile(measurement: MeasurementEntity, targetProfile: UserProfileEntity) {
        viewModelScope.launch {
            val updated = repository.moveMeasurementToProfile(measurement, targetProfile)
            _openDetailMeasurement.value = updated
            emitMessage("Medição movida para ${targetProfile.name}")
        }
    }

    fun deleteMeasurement(measurement: MeasurementEntity) {
        viewModelScope.launch {
            repository.deleteMeasurement(measurement.id)
            if (_openDetailMeasurement.value?.id == measurement.id) {
                _openDetailMeasurement.value = null
            }
            _messages.tryEmit(
                UiMessage(
                    text = "Medição excluída",
                    undoMeasurement = measurement
                )
            )
        }
    }

    fun undoDelete(measurement: MeasurementEntity) {
        viewModelScope.launch {
            repository.restoreMeasurement(measurement)
            emitMessage("Medição restaurada")
        }
    }

    fun exportMeasurementToHealthConnect(measurement: MeasurementEntity) {
        viewModelScope.launch {
            val result = repository.exportMeasurementToHealthConnect(measurement)
            if (result.isSuccess) {
                _openDetailMeasurement.value = _openDetailMeasurement.value?.let {
                    if (it.id == measurement.id) it.copy(healthConnectSynced = true) else it
                }
                emitMessage("Enviado para o Google Health Connect")
            } else {
                emitMessage(result.exceptionOrNull()?.message ?: "Erro ao enviar ao Health Connect")
            }
            refreshHealthConnectStatus()
        }
    }

    fun syncPendingHealthConnect(profile: UserProfileEntity) {
        viewModelScope.launch {
            val (synced, failed) = repository.syncPendingHealthConnect(profile.id)
            when {
                synced == 0 && failed == 0 -> emitMessage("Nenhuma pesagem pendente para ${profile.name}")
                failed == 0 -> emitMessage("$synced pesagem(ns) enviada(s) ao Health Connect")
                else -> emitMessage("$synced enviada(s), $failed falha(s) — verifique permissões")
            }
            refreshHealthConnectStatus()
        }
    }

    suspend fun buildCsvBackup(): String = repository.generateCsvBackup()

    suspend fun buildJsonBackup(): String = repository.generateJsonBackup()

    fun importJsonBackup(rawJson: String) {
        viewModelScope.launch {
            val res = repository.importJsonBackup(rawJson)
            if (res.isSuccess) {
                val info = res.getOrThrow()
                emitMessage(
                    "Importado: ${info.profilesAdded} perfil(is), ${info.measurementsAdded} medição(ões) (${info.measurementsSkipped} duplicada(s) ignorada(s))"
                )
            } else {
                emitMessage("Erro ao importar JSON: ${res.exceptionOrNull()?.message ?: "formato inválido"}")
            }
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(UiMessage(text = text))
    }

    private data class StatusBundle(
        val scannerStatus: ScannerStatus,
        val discovered: List<DiscoveredScale>,
        val inspector: List<ParsedScalePacket>,
        val live: LiveScaleUiState,
        val mismatch: PendingMismatch?
    )

    class Factory(
        private val repository: ScaleRepository,
        private val bleScanner: BleScaleScanner,
        private val healthConnectExporter: HealthConnectExporter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, bleScanner, healthConnectExporter) as T
        }
    }
}
