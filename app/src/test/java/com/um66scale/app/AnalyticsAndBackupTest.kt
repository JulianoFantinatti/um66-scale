package com.um66scale.app

import com.um66scale.app.data.BackupSerializer
import com.um66scale.app.data.MeasurementEntity
import com.um66scale.app.data.UserProfileEntity
import com.um66scale.app.domain.AnalyticsCalculator
import com.um66scale.app.domain.CompositionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsAndBackupTest {

    private val profile = UserProfileEntity(
        id = 1L,
        name = "João",
        sex = "MALE",
        birthDateIso = "1990-05-10",
        heightCm = 178.0,
        avatarColorHex = 0xFF0D9488L,
        healthConnectEnabled = true,
        createdAtEpochMs = 1_700_000_000_000L
    )

    private val m1 = MeasurementEntity(
        id = 10L,
        profileId = 1L,
        timestampEpochMs = 1_760_000_000_000L,
        weightKg = 80.0,
        bmi = 25.2,
        bodyFatPct = 22.0,
        muscleMassKg = 47.0,
        musclePct = 58.8,
        waterPct = 56.0,
        boneMassKg = 2.8,
        visceralFat = 8.0,
        proteinPct = 17.5,
        leanBodyMassKg = 62.4,
        impedanceOhms = null,
        compositionSource = CompositionSource.ESTIMATED_ANTHROPOMETRIC.name,
        tagsCsv = "Jejum,Manhã",
        notes = "Nota com vírgula, \"aspas\"\ne quebra de linha",
        rawHex = "C0 5E 1E D2 17 70 0A 01 25 78 66 A5 F5 55 08",
        scaleMac = "78:66:A5:F5:55:08"
    )

    private val m2 = m1.copy(
        id = 11L,
        timestampEpochMs = 1_760_000_000_000L + 5 * 86_400_000L,
        weightKg = 78.9,
        bmi = 24.9,
        bodyFatPct = 21.3,
        muscleMassKg = 47.3
    )

    @Test
    fun analyticsSummaryAndComparisonComputeExactDeltas() {
        val summary = AnalyticsCalculator.computePeriodSummary(listOf(m1.toSnapshot(), m2.toSnapshot()))
        assertNotNull(summary)
        summary!!
        assertEquals(2, summary.count)
        assertEquals(79.45, summary.avgWeightKg, 0.01)
        assertEquals(78.9, summary.minWeightKg, 0.01)
        assertEquals(80.0, summary.maxWeightKg, 0.01)
        assertEquals(-1.1, summary.deltaWeightKg, 0.01)

        val comp = AnalyticsCalculator.compareMeasurements(m1.toSnapshot(), m2.toSnapshot())
        assertEquals(-1.1, comp.weightDeltaKg, 0.01)
        assertEquals(-0.3, comp.bmiDelta, 0.01)
        assertEquals(-0.7, comp.bodyFatDeltaPct, 0.01)
        assertEquals(0.3, comp.muscleDeltaKg, 0.01)
    }

    @Test
    fun csvExportHasBomAndEscapesRfc4180Fields() {
        val csv = BackupSerializer.exportCsv(mapOf(1L to profile), listOf(m1))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains(BackupSerializer.CSV_HEADER))
        assertTrue(csv.contains("\"Jejum,Manhã\""))
        assertTrue(csv.contains("\"Nota com vírgula, \"\"aspas\"\"\ne quebra de linha\""))
    }

    @Test
    fun jsonBackupRoundTripPreservesProfilesAndMeasurements() {
        val json = BackupSerializer.exportJson(listOf(profile), listOf(m1, m2), exportedAtEpochMs = 123456L)
        val restored = BackupSerializer.parseJson(json)
        assertEquals(1, restored.version)
        assertEquals(123456L, restored.exportedAtEpochMs)
        assertEquals(1, restored.profiles.size)
        assertEquals(2, restored.measurements.size)
        assertEquals("João", restored.profiles.first().name)
        assertEquals("78:66:A5:F5:55:08", restored.measurements.first().scaleMac)
    }

    @Test
    fun brDateParsingHandlesDigitsAndSlashes() {
        val d1 = com.um66scale.app.domain.FormatUtils.parseBrDigitsDate("05081990")
        assertEquals(java.time.LocalDate.of(1990, 8, 5), d1)
        assertEquals(
            java.time.LocalDate.of(1990, 8, 5),
            com.um66scale.app.domain.FormatUtils.parseBrDate("05/08/1990")
        )
        assertEquals(
            java.time.LocalDate.of(1990, 8, 5),
            com.um66scale.app.domain.FormatUtils.parseBrDate("5/8/1990")
        )
        assertEquals(null, com.um66scale.app.domain.FormatUtils.parseBrDigitsDate("32131990"))
    }
}
