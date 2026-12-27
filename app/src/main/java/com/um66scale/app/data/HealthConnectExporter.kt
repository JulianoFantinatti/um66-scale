package com.um66scale.app.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import java.time.Instant
import java.time.ZoneId

enum class HealthConnectAvailability {
    AVAILABLE,
    PROVIDER_UPDATE_REQUIRED,
    NOT_SUPPORTED
}

/**
 * Integração unidirecional (escrita apenas) com Google Health Connect 1.1.0.
 * Usa clientRecordId determinístico por medição para garantir idempotência.
 */
class HealthConnectExporter(private val context: Context) {

    val writePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getWritePermission(BodyFatRecord::class),
        HealthPermission.getWritePermission(LeanBodyMassRecord::class),
        HealthPermission.getWritePermission(BodyWaterMassRecord::class),
        HealthPermission.getWritePermission(BoneMassRecord::class)
    )

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED
            else -> HealthConnectAvailability.NOT_SUPPORTED
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    suspend fun hasAllWritePermissions(): Boolean {
        val client = getClientOrNull() ?: return false
        return try {
            client.permissionController.getGrantedPermissions().containsAll(writePermissions)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun exportMeasurement(measurement: MeasurementEntity): Result<Unit> {
        val client = getClientOrNull()
            ?: return Result.failure(IllegalStateException("Health Connect indisponível neste dispositivo."))

        val granted = try {
            client.permissionController.getGrantedPermissions()
        } catch (t: Throwable) {
            return Result.failure(t)
        }

        if (!granted.containsAll(writePermissions)) {
            return Result.failure(SecurityException("Permissões de escrita do Health Connect não concedidas."))
        }

        val instant = Instant.ofEpochMilli(measurement.timestampEpochMs)
        val zoneOffset = ZoneId.systemDefault().rules.getOffset(instant)
        val device = Device(
            type = Device.TYPE_SCALE,
            manufacturer = "UM66",
            model = "UM66"
        )
        val waterMassKg = (measurement.weightKg * (measurement.waterPct / 100.0)).coerceAtLeast(0.5)

        val records = listOf(
            WeightRecord(
                time = instant,
                zoneOffset = zoneOffset,
                weight = Mass.kilograms(measurement.weightKg),
                metadata = Metadata.autoRecorded(
                    device = device,
                    clientRecordId = "um66_m_${measurement.id}_weight"
                )
            ),
            BodyFatRecord(
                time = instant,
                zoneOffset = zoneOffset,
                percentage = Percentage(measurement.bodyFatPct.coerceIn(0.0, 100.0)),
                metadata = Metadata.autoRecorded(
                    device = device,
                    clientRecordId = "um66_m_${measurement.id}_bodyfat"
                )
            ),
            LeanBodyMassRecord(
                time = instant,
                zoneOffset = zoneOffset,
                mass = Mass.kilograms(measurement.leanBodyMassKg.coerceAtLeast(0.5)),
                metadata = Metadata.autoRecorded(
                    device = device,
                    clientRecordId = "um66_m_${measurement.id}_leanmass"
                )
            ),
            BodyWaterMassRecord(
                time = instant,
                zoneOffset = zoneOffset,
                mass = Mass.kilograms(waterMassKg),
                metadata = Metadata.autoRecorded(
                    device = device,
                    clientRecordId = "um66_m_${measurement.id}_watermass"
                )
            ),
            BoneMassRecord(
                time = instant,
                zoneOffset = zoneOffset,
                mass = Mass.kilograms(measurement.boneMassKg.coerceAtLeast(0.2)),
                metadata = Metadata.autoRecorded(
                    device = device,
                    clientRecordId = "um66_m_${measurement.id}_bonemass"
                )
            )
        )

        return try {
            client.insertRecords(records)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
