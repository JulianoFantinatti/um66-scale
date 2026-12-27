package com.um66scale.app.domain

import java.time.LocalDate

enum class BiologicalSex(val labelPtBr: String) {
    MALE("Masculino"),
    FEMALE("Feminino")
}

enum class CompositionSource(val labelPtBr: String) {
    ESTIMATED_ANTHROPOMETRIC("Estimado por perfil"),
    BIA_MEASURED("Medido via BIA")
}

enum class BmiCategory(val labelPtBr: String) {
    UNDERWEIGHT("Abaixo do peso"),
    NORMAL("Peso normal"),
    OVERWEIGHT("Sobrepeso"),
    OBESE_I("Obesidade I"),
    OBESE_II("Obesidade II"),
    OBESE_III("Obesidade III")
}

enum class DisplayUnit(val label: String) {
    KG("kg"),
    LB("lb")
}

enum class ThemeMode(val labelPtBr: String) {
    SYSTEM("Automático"),
    LIGHT("Claro"),
    DARK("Escuro")
}

data class ProfileInput(
    val sex: BiologicalSex,
    val birthDate: LocalDate,
    val heightCm: Double
)

data class ComputedMetrics(
    val weightKg: Double,
    val bmi: Double,
    val bmiCategory: BmiCategory,
    val idealWeightMinKg: Double,
    val idealWeightMaxKg: Double,
    val idealWeightTargetKg: Double,
    val bodyFatPct: Double,
    val leanBodyMassKg: Double,
    val muscleMassKg: Double,
    val musclePct: Double,
    val waterPct: Double,
    val waterMassKg: Double,
    val boneMassKg: Double,
    val visceralFatLevel: Double,
    val proteinPct: Double,
    val impedanceOhms: Double?,
    val compositionSource: CompositionSource
)
