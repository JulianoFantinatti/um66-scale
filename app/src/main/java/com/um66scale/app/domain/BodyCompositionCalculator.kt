package com.um66scale.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/**
 * Motor puro de cálculos corporais:
 * - Quando a balança envia impedância fisiológica real (150–1200 Ω), usa modelo BIA.
 * - Quando não envia (como na UM66 capturada com sentinela 0x1770 = 6000), usa
 *   fórmulas antropométricas validadas (Deurenberg + Watson) marcadas como ESTIMATED_ANTHROPOMETRIC.
 */
object BodyCompositionCalculator {

    private const val MIN_BMI_NORMAL = 18.5
    private const val MAX_BMI_NORMAL = 24.9
    private const val TARGET_BMI = 22.0

    fun calculate(
        weightKg: Double,
        profile: ProfileInput,
        realImpedanceOhms: Double? = null,
        measurementDate: LocalDate = LocalDate.now()
    ): ComputedMetrics {
        val safeWeightKg = weightKg.coerceIn(2.0, 250.0)
        val ageYears = ChronoUnit.YEARS.between(profile.birthDate, measurementDate)
            .toInt()
            .coerceIn(5, 110)
        val heightCm = profile.heightCm.coerceIn(80.0, 250.0)
        val heightM = heightCm / 100.0
        val isMale = profile.sex == BiologicalSex.MALE

        val bmi = safeWeightKg / (heightM * heightM)
        val bmiCategory = classifyBmi(bmi)

        val idealMin = MIN_BMI_NORMAL * heightM * heightM
        val idealMax = MAX_BMI_NORMAL * heightM * heightM
        val idealTarget = TARGET_BMI * heightM * heightM

        val validImpedance = realImpedanceOhms?.takeIf { it in 150.0..1200.0 }
        val source: CompositionSource
        val bodyFatPct: Double
        val leanBodyMassKg: Double

        if (validImpedance != null) {
            source = CompositionSource.BIA_MEASURED
            // Regressão BIA estilo openScale / Xiaomi com ajuste por sexo e idade.
            val sexOffset = if (isMale) 0.0 else -9.25
            val rawLbm = (heightCm * 9.058 / 100.0) * heightM +
                safeWeightKg * 0.32 +
                12.226 -
                validImpedance * 0.0068 -
                ageYears * 0.0542 +
                sexOffset
            val rawFatPct = ((safeWeightKg - rawLbm) / safeWeightKg) * 100.0
            bodyFatPct = rawFatPct.coerceIn(4.0, 60.0)
            leanBodyMassKg = safeWeightKg * (1.0 - bodyFatPct / 100.0)
        } else {
            source = CompositionSource.ESTIMATED_ANTHROPOMETRIC
            // Fórmula de Deurenberg para percentual de gordura corporal estimado.
            val sexBit = if (isMale) 1.0 else 0.0
            bodyFatPct = (1.20 * bmi + 0.23 * ageYears - 10.8 * sexBit - 5.4).coerceIn(4.0, 60.0)
            leanBodyMassKg = safeWeightKg * (1.0 - bodyFatPct / 100.0)
        }

        val boneMassKg = (leanBodyMassKg * if (isMale) 0.045 else 0.042).coerceIn(1.4, 4.5)

        // Fórmula de Watson para Água Corporal Total (TBW em kg/litros).
        val watsonTbw = if (isMale) {
            2.447 - 0.09156 * ageYears + 0.1074 * heightCm + 0.3362 * safeWeightKg
        } else {
            -2.097 + 0.1069 * heightCm + 0.2466 * safeWeightKg
        }
        val waterPct = ((watsonTbw / safeWeightKg) * 100.0).coerceIn(35.0, 75.0)
        val waterMassKg = safeWeightKg * (waterPct / 100.0)

        val muscleFactor = (if (isMale) 0.78 else 0.74) - ((ageYears - 30).coerceAtLeast(0) * 0.001)
        val muscleUpperBound = leanBodyMassKg.coerceAtLeast(1.0)
        val muscleLowerBound = if (muscleUpperBound < 10.0) muscleUpperBound * 0.5 else 10.0
        val muscleMassKg = ((leanBodyMassKg - boneMassKg).coerceAtLeast(0.0) * muscleFactor)
            .coerceIn(muscleLowerBound, muscleUpperBound)
        val musclePct = ((muscleMassKg / safeWeightKg) * 100.0).coerceIn(15.0, 70.0)

        val visceralFatLevel = if (isMale) {
            (bmi * 0.45 + ageYears * 0.08 + bodyFatPct * 0.12 - 7.5).coerceIn(1.0, 30.0)
        } else {
            (bmi * 0.40 + ageYears * 0.07 + bodyFatPct * 0.10 - 8.0).coerceIn(1.0, 30.0)
        }

        val bonePct = (boneMassKg / safeWeightKg) * 100.0
        val proteinPct = (100.0 - bodyFatPct - waterPct - bonePct).coerceIn(8.0, 28.0)

        return ComputedMetrics(
            weightKg = round2(safeWeightKg),
            bmi = round1(bmi),
            bmiCategory = bmiCategory,
            idealWeightMinKg = round1(idealMin),
            idealWeightMaxKg = round1(idealMax),
            idealWeightTargetKg = round1(idealTarget),
            bodyFatPct = round1(bodyFatPct),
            leanBodyMassKg = round2(leanBodyMassKg),
            muscleMassKg = round2(muscleMassKg),
            musclePct = round1(musclePct),
            waterPct = round1(waterPct),
            waterMassKg = round2(waterMassKg),
            boneMassKg = round2(boneMassKg),
            visceralFatLevel = round1(visceralFatLevel),
            proteinPct = round1(proteinPct),
            impedanceOhms = validImpedance?.let { round1(it) },
            compositionSource = source
        )
    }

    fun classifyBmi(bmi: Double): BmiCategory {
        return when {
            bmi < 18.5 -> BmiCategory.UNDERWEIGHT
            bmi < 25.0 -> BmiCategory.NORMAL
            bmi < 30.0 -> BmiCategory.OVERWEIGHT
            bmi < 35.0 -> BmiCategory.OBESE_I
            bmi < 40.0 -> BmiCategory.OBESE_II
            else -> BmiCategory.OBESE_III
        }
    }

    fun idealRangeForHeight(heightCm: Double): Pair<Double, Double> {
        val h = (heightCm.coerceIn(80.0, 250.0)) / 100.0
        return round1(MIN_BMI_NORMAL * h * h) to round1(MAX_BMI_NORMAL * h * h)
    }

    fun round1(value: Double): Double = (value * 10.0).roundToLong() / 10.0
    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
