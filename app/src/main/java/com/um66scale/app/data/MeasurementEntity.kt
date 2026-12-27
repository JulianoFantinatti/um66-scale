package com.um66scale.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.um66scale.app.domain.CompositionSource
import com.um66scale.app.domain.MeasurementSnapshot

@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["profileId", "timestampEpochMs"])
    ]
)
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val profileId: Long,
    val timestampEpochMs: Long,
    val weightKg: Double,
    val bmi: Double,
    val bodyFatPct: Double,
    val muscleMassKg: Double,
    val musclePct: Double,
    val waterPct: Double,
    val boneMassKg: Double,
    val visceralFat: Double,
    val proteinPct: Double,
    val leanBodyMassKg: Double,
    val impedanceOhms: Double?,
    val compositionSource: String, // CompositionSource.name
    val tagsCsv: String = "",
    val notes: String = "",
    val rawHex: String = "",
    val scaleMac: String = "",
    val healthConnectSynced: Boolean = false
) {
    fun sourceEnum(): CompositionSource {
        return try {
            CompositionSource.valueOf(compositionSource)
        } catch (_: Exception) {
            CompositionSource.ESTIMATED_ANTHROPOMETRIC
        }
    }

    fun toSnapshot(): MeasurementSnapshot {
        return MeasurementSnapshot(
            id = id,
            timestampEpochMs = timestampEpochMs,
            weightKg = weightKg,
            bmi = bmi,
            bodyFatPct = bodyFatPct,
            muscleMassKg = muscleMassKg,
            waterPct = waterPct,
            boneMassKg = boneMassKg,
            visceralFatLevel = visceralFat,
            proteinPct = proteinPct
        )
    }
}
