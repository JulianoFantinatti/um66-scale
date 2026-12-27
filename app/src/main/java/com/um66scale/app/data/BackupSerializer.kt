package com.um66scale.app.data

import com.um66scale.app.domain.BodyCompositionCalculator
import com.um66scale.app.domain.CompositionSource
import com.um66scale.app.domain.FormatUtils
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class BackupProfileDto(
    val id: Long,
    val name: String,
    val sex: String,
    val birthDateIso: String,
    val heightCm: Double,
    val avatarColorHex: Long,
    val healthConnectEnabled: Boolean = false,
    val createdAtEpochMs: Long = 0L
)

@Serializable
data class BackupMeasurementDto(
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
    val impedanceOhms: Double? = null,
    val compositionSource: String = CompositionSource.ESTIMATED_ANTHROPOMETRIC.name,
    val tagsCsv: String = "",
    val notes: String = "",
    val rawHex: String = "",
    val scaleMac: String = "",
    val healthConnectSynced: Boolean = false
)

@Serializable
data class BackupBundle(
    val version: Int = 1,
    val exportedAtEpochMs: Long,
    val profiles: List<BackupProfileDto>,
    val measurements: List<BackupMeasurementDto>
)

/**
 * Serializador puro (sem dependência Android) para exportação CSV (UTF-8 com BOM,
 * escape RFC-4180) e backup/restauração JSON completo.
 */
object BackupSerializer {

    private val ptBr = Locale.forLanguageTag("pt-BR")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    const val CSV_HEADER =
        "Data/Hora,Perfil,Peso (kg),IMC,Classificação IMC,Gordura (%),Músculo (kg),Água (%),Massa Óssea (kg),Gordura Visceral,Proteína (%),Origem Composição,Tags,Notas"

    fun exportCsv(
        profilesById: Map<Long, UserProfileEntity>,
        measurements: List<MeasurementEntity>
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // BOM UTF-8 para abertura correta no Excel / Google Sheets
        sb.appendLine(CSV_HEADER)

        measurements.sortedByDescending { it.timestampEpochMs }.forEach { m ->
            val profileName = profilesById[m.profileId]?.name ?: "Perfil #${m.profileId}"
            val bmiCategory = BodyCompositionCalculator.classifyBmi(m.bmi).labelPtBr
            val sourceLabel = m.sourceEnum().labelPtBr
            val fields = listOf(
                FormatUtils.formatDateTime(m.timestampEpochMs),
                profileName,
                String.format(ptBr, "%.2f", m.weightKg),
                String.format(ptBr, "%.1f", m.bmi),
                bmiCategory,
                String.format(ptBr, "%.1f", m.bodyFatPct),
                String.format(ptBr, "%.2f", m.muscleMassKg),
                String.format(ptBr, "%.1f", m.waterPct),
                String.format(ptBr, "%.2f", m.boneMassKg),
                String.format(ptBr, "%.1f", m.visceralFat),
                String.format(ptBr, "%.1f", m.proteinPct),
                sourceLabel,
                m.tagsCsv,
                m.notes
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }

        return sb.toString()
    }

    fun exportJson(
        profiles: List<UserProfileEntity>,
        measurements: List<MeasurementEntity>,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val bundle = BackupBundle(
            version = 1,
            exportedAtEpochMs = exportedAtEpochMs,
            profiles = profiles.map { p ->
                BackupProfileDto(
                    id = p.id,
                    name = p.name,
                    sex = p.sex,
                    birthDateIso = p.birthDateIso,
                    heightCm = p.heightCm,
                    avatarColorHex = p.avatarColorHex,
                    healthConnectEnabled = p.healthConnectEnabled,
                    createdAtEpochMs = p.createdAtEpochMs
                )
            },
            measurements = measurements.map { m ->
                BackupMeasurementDto(
                    id = m.id,
                    profileId = m.profileId,
                    timestampEpochMs = m.timestampEpochMs,
                    weightKg = m.weightKg,
                    bmi = m.bmi,
                    bodyFatPct = m.bodyFatPct,
                    muscleMassKg = m.muscleMassKg,
                    musclePct = m.musclePct,
                    waterPct = m.waterPct,
                    boneMassKg = m.boneMassKg,
                    visceralFat = m.visceralFat,
                    proteinPct = m.proteinPct,
                    leanBodyMassKg = m.leanBodyMassKg,
                    impedanceOhms = m.impedanceOhms,
                    compositionSource = m.compositionSource,
                    tagsCsv = m.tagsCsv,
                    notes = m.notes,
                    rawHex = m.rawHex,
                    scaleMac = m.scaleMac,
                    healthConnectSynced = m.healthConnectSynced
                )
            }
        )
        return json.encodeToString(bundle)
    }

    fun parseJson(rawJson: String): BackupBundle {
        return json.decodeFromString(rawJson.trimStart('\uFEFF'))
    }

    fun escapeCsv(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
