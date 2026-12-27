package com.um66scale.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.SparseArray
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface ScannerStatus {
    data object Idle : ScannerStatus
    data object Scanning : ScannerStatus
    data object BluetoothOff : ScannerStatus
    data object MissingPermission : ScannerStatus
    data object Unavailable : ScannerStatus
    data class Error(val message: String) : ScannerStatus
}

data class DiscoveredScale(
    val macAddress: String,
    val lastWeightKg: Double,
    val isStabilized: Boolean,
    val rssi: Int,
    val lastSeq: Int,
    val lastSeenMs: Long,
    val rawHex: String
)

/**
 * Wrapper Android para escaneamento BLE passivo sem filtro fixo de manufacturerId
 * (pois o Company ID 0xXXC0 da UM66 altera o byte alto a cada medição).
 */
class BleScaleScanner(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _status = MutableStateFlow<ScannerStatus>(ScannerStatus.Idle)
    val status: StateFlow<ScannerStatus> = _status.asStateFlow()

    private val _packets = MutableSharedFlow<ParsedScalePacket>(extraBufferCapacity = 64)
    val packets: SharedFlow<ParsedScalePacket> = _packets.asSharedFlow()

    private val _inspectorPackets = MutableSharedFlow<ParsedScalePacket>(extraBufferCapacity = 64)
    val inspectorPackets: SharedFlow<ParsedScalePacket> = _inspectorPackets.asSharedFlow()

    private val _discoveredScales = MutableStateFlow<List<DiscoveredScale>>(emptyList())
    val discoveredScales: StateFlow<List<DiscoveredScale>> = _discoveredScales.asStateFlow()

    @Volatile
    private var filterMac: String? = OkOkBroadcastParser.DEFAULT_UM66_MAC
    private var activeScanner: BluetoothLeScanner? = null
    private var isScanning = false

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handleScanResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach { handleScanResult(it) }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            activeScanner = null
            _status.value = ScannerStatus.Error("Falha no scan BLE (código $errorCode)")
        }
    }

    fun updateFilterMac(mac: String?) {
        filterMac = mac?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    }

    fun hasBlePermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startScanning(macFilter: String? = filterMac) {
        updateFilterMac(macFilter)

        if (!hasBlePermissions()) {
            _status.value = ScannerStatus.MissingPermission
            return
        }

        val adapter = bluetoothAdapter
        if (adapter == null) {
            _status.value = ScannerStatus.Unavailable
            return
        }
        if (!adapter.isEnabled) {
            _status.value = ScannerStatus.BluetoothOff
            return
        }

        if (isScanning) {
            _status.value = ScannerStatus.Scanning
            return
        }

        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _status.value = ScannerStatus.Unavailable
            return
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0L)
            .build()

        try {
            // Lista vazia de filtros: necessário porque o byte alto do Company ID 0xXXC0 varia
            // e a UM66 anuncia sem nome (N/A).
            scanner.startScan(emptyList(), settings, scanCallback)
            activeScanner = scanner
            isScanning = true
            _status.value = ScannerStatus.Scanning
        } catch (se: SecurityException) {
            isScanning = false
            activeScanner = null
            _status.value = ScannerStatus.MissingPermission
        } catch (t: Throwable) {
            isScanning = false
            activeScanner = null
            _status.value = ScannerStatus.Error(t.message ?: "Erro ao iniciar scan BLE")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScanning() {
        if (!isScanning) {
            if (_status.value is ScannerStatus.Scanning) {
                _status.value = ScannerStatus.Idle
            }
            return
        }
        try {
            if (hasBlePermissions()) {
                activeScanner?.stopScan(scanCallback)
            }
        } catch (_: SecurityException) {
            // Ignora se a permissão foi revogada enquanto escaneava.
        } catch (_: Throwable) {
            // Ignora exceção se o adaptador já foi desligado.
        } finally {
            activeScanner = null
            isScanning = false
            _status.value = ScannerStatus.Idle
        }
    }

    private fun handleScanResult(result: ScanResult) {
        val scanRecord = result.scanRecord ?: return
        val manufacturerData: SparseArray<ByteArray> = scanRecord.manufacturerSpecificData ?: return
        if (manufacturerData.size() == 0) return

        val scanDeviceMac = try {
            result.device?.address
        } catch (_: SecurityException) {
            null
        }
        val nowMs = System.currentTimeMillis()

        for (i in 0 until manufacturerData.size()) {
            val companyId = manufacturerData.keyAt(i)
            if ((companyId and 0xFF) != OkOkBroadcastParser.PROTOCOL_MAGIC_BYTE) continue

            val payload = manufacturerData.valueAt(i) ?: continue
            val parsed = OkOkBroadcastParser.parse(
                companyId = companyId,
                payload = payload,
                scanDeviceMac = scanDeviceMac,
                rssi = result.rssi,
                receivedAtMs = nowMs
            ) ?: continue

            updateDiscoveredList(parsed)
            _inspectorPackets.tryEmit(parsed)

            val expectedMac = filterMac
            if (expectedMac == null || parsed.macAddress.equals(expectedMac, ignoreCase = true)) {
                _packets.tryEmit(parsed)
            }
        }
    }

    private fun updateDiscoveredList(packet: ParsedScalePacket) {
        _discoveredScales.update { current ->
            val updated = current.toMutableList()
            val index = updated.indexOfFirst { it.macAddress.equals(packet.macAddress, ignoreCase = true) }
            val entry = DiscoveredScale(
                macAddress = packet.macAddress,
                lastWeightKg = packet.weightKg,
                isStabilized = packet.isStabilized,
                rssi = packet.rssi,
                lastSeq = packet.sequenceNumber,
                lastSeenMs = packet.receivedAtMs,
                rawHex = packet.rawHex
            )
            if (index >= 0) {
                updated[index] = entry
            } else {
                updated.add(entry)
            }
            updated.sortedByDescending { it.rssi }
        }
    }

    fun clearDiscovered() {
        _discoveredScales.value = emptyList()
    }

    companion object {
        fun requiredPermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            }
        }
    }
}
