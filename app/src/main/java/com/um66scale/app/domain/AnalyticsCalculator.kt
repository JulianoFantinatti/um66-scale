package com.um66scale.app.domain

import kotlin.math.roundToLong

enum class TimeRange(val days: Int, val labelPtBr: String) {
    WEEK(7, "7d"),
    MONTH(30, "30d"),
    QUARTER(90, "90d"),
    YEAR(365, "1 ano")
}

data class MeasurementSnapshot(
    val id: Long,
    val timestampEpochMs: Long,
    val weightKg: Double,
    val bmi: Double,
    val bodyFatPct: Double,
    val muscleMassKg: Double,
    val waterPct: Double,
    val boneMassKg: Double,
    val visceralFatLevel: Double,
    val proteinPct: Double
)

data class PeriodSummary(
    val count: Int,
    val avgWeightKg: Double,
    val minWeightKg: Double,
    val maxWeightKg: Double,
    val deltaWeightKg: Double,
    val avgBmi: Double,
    val avgBodyFatPct: Double
)

data class BeforeAfterComparison(
    val beforeTimestampMs: Long,
    val afterTimestampMs: Long,
    val weightDeltaKg: Double,
    val bmiDelta: Double,
    val bodyFatDeltaPct: Double,
    val muscleDeltaKg: Double,
    val waterDeltaPct: Double,
    val boneDeltaKg: Double,
    val visceralFatDelta: Double,
    val proteinDeltaPct: Double
)

object AnalyticsCalculator {

    fun filterByDays(
        measurements: List<MeasurementSnapshot>,
        days: Int,
        nowEpochMs: Long
    ): List<MeasurementSnapshot> {
        val cutoff = nowEpochMs - days * 86_400_000L
        return measurements
            .filter { it.timestampEpochMs >= cutoff && it.timestampEpochMs <= nowEpochMs }
            .sortedBy { it.timestampEpochMs }
    }

    fun computePeriodSummary(measurements: List<MeasurementSnapshot>): PeriodSummary? {
        if (measurements.isEmpty()) return null
        val sorted = measurements.sortedBy { it.timestampEpochMs }
        val avgWeight = sorted.map { it.weightKg }.average()
        val minWeight = sorted.minOf { it.weightKg }
        val maxWeight = sorted.maxOf { it.weightKg }
        val deltaWeight = sorted.last().weightKg - sorted.first().weightKg
        val avgBmi = sorted.map { it.bmi }.average()
        val avgFat = sorted.map { it.bodyFatPct }.average()

        return PeriodSummary(
            count = sorted.size,
            avgWeightKg = round2(avgWeight),
            minWeightKg = round2(minWeight),
            maxWeightKg = round2(maxWeight),
            deltaWeightKg = round2(deltaWeight),
            avgBmi = round1(avgBmi),
            avgBodyFatPct = round1(avgFat)
        )
    }

    fun compareMeasurements(
        before: MeasurementSnapshot,
        after: MeasurementSnapshot
    ): BeforeAfterComparison {
        return BeforeAfterComparison(
            beforeTimestampMs = before.timestampEpochMs,
            afterTimestampMs = after.timestampEpochMs,
            weightDeltaKg = round2(after.weightKg - before.weightKg),
            bmiDelta = round1(after.bmi - before.bmi),
            bodyFatDeltaPct = round1(after.bodyFatPct - before.bodyFatPct),
            muscleDeltaKg = round2(after.muscleMassKg - before.muscleMassKg),
            waterDeltaPct = round1(after.waterPct - before.waterPct),
            boneDeltaKg = round2(after.boneMassKg - before.boneMassKg),
            visceralFatDelta = round1(after.visceralFatLevel - before.visceralFatLevel),
            proteinDeltaPct = round1(after.proteinPct - before.proteinPct)
        )
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToLong() / 10.0
    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
