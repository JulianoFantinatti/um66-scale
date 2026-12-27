package com.um66scale.app.data

import com.um66scale.app.ble.ParsedScalePacket
import com.um66scale.app.domain.BodyCompositionCalculator
import com.um66scale.app.domain.DisplayUnit
import com.um66scale.app.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

data class ImportResult(
    val profilesAdded: Int,
    val measurementsAdded: Int,
    val measurementsSkipped: Int
)

class ScaleRepository(
    private val db: AppDatabase,
    private val preferences: ScalePreferences,
    private val healthConnectExporter: HealthConnectExporter
) {
    private val profileDao = db.profileDao()
    private val measurementDao = db.measurementDao()

    val profilesFlow: Flow<List<UserProfileEntity>> = profileDao.observeAll()
    val allMeasurementsFlow: Flow<List<MeasurementEntity>> = measurementDao.observeAll()
    val preferencesFlow: Flow<AppPrefs> = preferences.preferencesFlow

    fun observeMeasurementsForProfile(profileId: Long): Flow<List<MeasurementEntity>> {
        return measurementDao.observeByProfile(profileId)
    }

    suspend fun getProfileById(id: Long): UserProfileEntity? = profileDao.getById(id)

    suspend fun createProfile(
        name: String,
        sex: String,
        birthDateIso: String,
        heightCm: Double,
        avatarColorHex: Long,
        healthConnectEnabled: Boolean = false
    ): Long {
        val id = profileDao.insert(
            UserProfileEntity(
                name = name.trim(),
                sex = sex,
                birthDateIso = birthDateIso,
                heightCm = heightCm,
                avatarColorHex = avatarColorHex,
                healthConnectEnabled = healthConnectEnabled
            )
        )
        preferences.setActiveProfileId(id)
        return id
    }

    suspend fun updateProfile(profile: UserProfileEntity) {
        profileDao.update(profile)
    }

    suspend fun deleteProfile(profile: UserProfileEntity) {
        profileDao.delete(profile)
    }

    suspend fun setActiveProfile(profileId: Long) {
        preferences.setActiveProfileId(profileId)
    }

    suspend fun setPairedScaleMac(mac: String) {
        preferences.setPairedScaleMac(mac)
    }

    suspend fun setDisplayUnit(unit: DisplayUnit) {
        preferences.setDisplayUnit(unit)
    }

    suspend fun setMismatchThresholdKg(thresholdKg: Double) {
        preferences.setMismatchThresholdKg(thresholdKg)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    suspend fun savePacketMeasurement(
        packet: ParsedScalePacket,
        profile: UserProfileEntity
    ): MeasurementEntity {
        val localDate = Instant.ofEpochMilli(packet.receivedAtMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val computed = BodyCompositionCalculator.calculate(
            weightKg = packet.weightKg,
            profile = profile.toProfileInput(),
            realImpedanceOhms = packet.realImpedanceOhms,
            measurementDate = localDate
        )
        val entity = MeasurementEntity(
            profileId = profile.id,
            timestampEpochMs = packet.receivedAtMs,
            weightKg = computed.weightKg,
            bmi = computed.bmi,
            bodyFatPct = computed.bodyFatPct,
            muscleMassKg = computed.muscleMassKg,
            musclePct = computed.musclePct,
            waterPct = computed.waterPct,
            boneMassKg = computed.boneMassKg,
            visceralFat = computed.visceralFatLevel,
            proteinPct = computed.proteinPct,
            leanBodyMassKg = computed.leanBodyMassKg,
            impedanceOhms = computed.impedanceOhms,
            compositionSource = computed.compositionSource.name,
            tagsCsv = "",
            notes = "",
            rawHex = packet.rawHex,
            scaleMac = packet.macAddress,
            healthConnectSynced = false
        )
        val id = measurementDao.insert(entity)
        val saved = entity.copy(id = id)

        if (profile.healthConnectEnabled) {
            val exportRes = healthConnectExporter.exportMeasurement(saved)
            if (exportRes.isSuccess) {
                measurementDao.markHealthConnectSynced(id, true)
                return saved.copy(healthConnectSynced = true)
            }
        }
        return saved
    }

    suspend fun updateTagsAndNotes(measurementId: Long, tagsCsv: String, notes: String) {
        measurementDao.updateTagsAndNotes(measurementId, tagsCsv, notes)
    }

    suspend fun moveMeasurementToProfile(
        measurement: MeasurementEntity,
        targetProfile: UserProfileEntity
    ): MeasurementEntity {
        val localDate = Instant.ofEpochMilli(measurement.timestampEpochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val recomputed = BodyCompositionCalculator.calculate(
            weightKg = measurement.weightKg,
            profile = targetProfile.toProfileInput(),
            realImpedanceOhms = measurement.impedanceOhms,
            measurementDate = localDate
        )
        val updated = measurement.copy(
            profileId = targetProfile.id,
            bmi = recomputed.bmi,
            bodyFatPct = recomputed.bodyFatPct,
            muscleMassKg = recomputed.muscleMassKg,
            musclePct = recomputed.musclePct,
            waterPct = recomputed.waterPct,
            boneMassKg = recomputed.boneMassKg,
            visceralFat = recomputed.visceralFatLevel,
            proteinPct = recomputed.proteinPct,
            leanBodyMassKg = recomputed.leanBodyMassKg,
            compositionSource = recomputed.compositionSource.name,
            healthConnectSynced = false
        )
        measurementDao.update(updated)
        return updated
    }

    suspend fun restoreMeasurement(measurement: MeasurementEntity) {
        measurementDao.insert(measurement)
    }

    suspend fun deleteMeasurement(id: Long) {
        measurementDao.deleteById(id)
    }

    suspend fun exportMeasurementToHealthConnect(measurement: MeasurementEntity): Result<Unit> {
        val result = healthConnectExporter.exportMeasurement(measurement)
        if (result.isSuccess) {
            measurementDao.markHealthConnectSynced(measurement.id, true)
        }
        return result
    }

    suspend fun syncPendingHealthConnect(profileId: Long): Pair<Int, Int> {
        val pending = measurementDao.getUnsyncedForProfile(profileId)
        var syncedCount = 0
        var failedCount = 0
        for (m in pending) {
            if (exportMeasurementToHealthConnect(m).isSuccess) {
                syncedCount++
            } else {
                failedCount++
            }
        }
        return syncedCount to failedCount
    }

    suspend fun generateCsvBackup(): String {
        val profiles = profileDao.getAll().associateBy { it.id }
        val measurements = measurementDao.getAll()
        return BackupSerializer.exportCsv(profiles, measurements)
    }

    suspend fun generateJsonBackup(): String {
        val profiles = profileDao.getAll()
        val measurements = measurementDao.getAll()
        return BackupSerializer.exportJson(profiles, measurements)
    }

    suspend fun importJsonBackup(rawJson: String): Result<ImportResult> {
        return try {
            val bundle = BackupSerializer.parseJson(rawJson)
            val existingProfiles = profileDao.getAll().toMutableList()
            val idMap = mutableMapOf<Long, Long>()
            var profilesAdded = 0
            var measurementsAdded = 0
            var measurementsSkipped = 0

            for (dto in bundle.profiles) {
                val match = existingProfiles.firstOrNull {
                    it.name.equals(dto.name, ignoreCase = true) && it.birthDateIso == dto.birthDateIso
                }
                if (match != null) {
                    idMap[dto.id] = match.id
                } else {
                    val insertedId = profileDao.insert(
                        UserProfileEntity(
                            name = dto.name,
                            sex = dto.sex,
                            birthDateIso = dto.birthDateIso,
                            heightCm = dto.heightCm,
                            avatarColorHex = dto.avatarColorHex,
                            healthConnectEnabled = dto.healthConnectEnabled,
                            createdAtEpochMs = dto.createdAtEpochMs.takeIf { it > 0L }
                                ?: System.currentTimeMillis()
                        )
                    )
                    idMap[dto.id] = insertedId
                    existingProfiles.add(
                        UserProfileEntity(
                            id = insertedId,
                            name = dto.name,
                            sex = dto.sex,
                            birthDateIso = dto.birthDateIso,
                            heightCm = dto.heightCm,
                            avatarColorHex = dto.avatarColorHex,
                            healthConnectEnabled = dto.healthConnectEnabled
                        )
                    )
                    profilesAdded++
                }
            }

            for (dto in bundle.measurements) {
                val targetProfileId = idMap[dto.profileId] ?: continue
                val duplicate = measurementDao.findDuplicate(
                    profileId = targetProfileId,
                    timestampEpochMs = dto.timestampEpochMs,
                    weightKg = dto.weightKg
                )
                if (duplicate != null) {
                    measurementsSkipped++
                } else {
                    measurementDao.insert(
                        MeasurementEntity(
                            profileId = targetProfileId,
                            timestampEpochMs = dto.timestampEpochMs,
                            weightKg = dto.weightKg,
                            bmi = dto.bmi,
                            bodyFatPct = dto.bodyFatPct,
                            muscleMassKg = dto.muscleMassKg,
                            musclePct = dto.musclePct,
                            waterPct = dto.waterPct,
                            boneMassKg = dto.boneMassKg,
                            visceralFat = dto.visceralFat,
                            proteinPct = dto.proteinPct,
                            leanBodyMassKg = dto.leanBodyMassKg,
                            impedanceOhms = dto.impedanceOhms,
                            compositionSource = dto.compositionSource,
                            tagsCsv = dto.tagsCsv,
                            notes = dto.notes,
                            rawHex = dto.rawHex,
                            scaleMac = dto.scaleMac,
                            healthConnectSynced = dto.healthConnectSynced
                        )
                    )
                    measurementsAdded++
                }
            }

            Result.success(ImportResult(profilesAdded, measurementsAdded, measurementsSkipped))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
