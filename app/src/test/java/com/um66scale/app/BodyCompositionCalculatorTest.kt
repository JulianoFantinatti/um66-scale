package com.um66scale.app

import com.um66scale.app.domain.BiologicalSex
import com.um66scale.app.domain.BmiCategory
import com.um66scale.app.domain.BodyCompositionCalculator
import com.um66scale.app.domain.CompositionSource
import com.um66scale.app.domain.ProfileInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BodyCompositionCalculatorTest {

    @Test
    fun bmiCategoriesFollowWhoBoundaries() {
        assertEquals(BmiCategory.UNDERWEIGHT, BodyCompositionCalculator.classifyBmi(18.4))
        assertEquals(BmiCategory.NORMAL, BodyCompositionCalculator.classifyBmi(18.5))
        assertEquals(BmiCategory.NORMAL, BodyCompositionCalculator.classifyBmi(24.9))
        assertEquals(BmiCategory.OVERWEIGHT, BodyCompositionCalculator.classifyBmi(25.0))
        assertEquals(BmiCategory.OBESE_I, BodyCompositionCalculator.classifyBmi(30.0))
        assertEquals(BmiCategory.OBESE_II, BodyCompositionCalculator.classifyBmi(35.0))
        assertEquals(BmiCategory.OBESE_III, BodyCompositionCalculator.classifyBmi(40.0))
    }

    @Test
    fun anthropometricEstimationWithoutImpedance_returnsValidBounds() {
        val profile = ProfileInput(
            sex = BiologicalSex.MALE,
            birthDate = LocalDate.of(1990, 6, 15),
            heightCm = 178.0
        )
        val metrics = BodyCompositionCalculator.calculate(
            weightKg = 78.90,
            profile = profile,
            realImpedanceOhms = null,
            measurementDate = LocalDate.of(2026, 12, 27)
        )
        assertEquals(CompositionSource.ESTIMATED_ANTHROPOMETRIC, metrics.compositionSource)
        assertNull(metrics.impedanceOhms)
        assertEquals(24.9, metrics.bmi, 0.1)
        assertTrue(metrics.bodyFatPct in 4.0..60.0)
        assertTrue(metrics.waterPct in 35.0..75.0)
        assertTrue(metrics.muscleMassKg in 10.0..metrics.leanBodyMassKg)
        assertTrue(metrics.boneMassKg in 1.4..4.5)
        assertTrue(metrics.visceralFatLevel in 1.0..30.0)
        assertTrue(metrics.proteinPct in 8.0..28.0)
        assertEquals(58.6, metrics.idealWeightMinKg, 0.2)
        assertEquals(78.9, metrics.idealWeightMaxKg, 0.2)
    }

    @Test
    fun realImpedanceSwitchesToBiaMode() {
        val profile = ProfileInput(
            sex = BiologicalSex.FEMALE,
            birthDate = LocalDate.of(1994, 3, 10),
            heightCm = 165.0
        )
        val metrics = BodyCompositionCalculator.calculate(
            weightKg = 62.0,
            profile = profile,
            realImpedanceOhms = 512.0,
            measurementDate = LocalDate.of(2026, 12, 27)
        )
        assertEquals(CompositionSource.BIA_MEASURED, metrics.compositionSource)
        assertNotNull(metrics.impedanceOhms)
        assertEquals(512.0, metrics.impedanceOhms!!, 0.01)
        assertTrue(metrics.bodyFatPct in 4.0..60.0)
        assertTrue(metrics.leanBodyMassKg > 0.0)
    }
}
