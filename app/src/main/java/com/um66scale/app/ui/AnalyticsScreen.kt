package com.um66scale.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.um66scale.app.data.MeasurementEntity
import com.um66scale.app.domain.AnalyticsCalculator
import com.um66scale.app.domain.FormatUtils
import com.um66scale.app.domain.PeriodSummary
import com.um66scale.app.domain.TimeRange
import com.um66scale.app.ui.theme.EmeraldOk
import com.um66scale.app.ui.theme.RoseAlert

@Composable
fun AnalyticsScreen(uiState: AppUiState) {
    val activeProfile = uiState.activeProfile ?: return
    val allForProfile = uiState.activeMeasurements
    val displayUnit = uiState.prefs.displayUnit

    var selectedRange by remember { mutableStateOf(TimeRange.MONTH) }
    var primaryMetric by remember { mutableStateOf(ChartMetric.WEIGHT) }
    var secondaryMetric by remember { mutableStateOf<ChartMetric?>(ChartMetric.BODY_FAT) }

    val nowMs = System.currentTimeMillis()
    val cutoffMs = nowMs - selectedRange.days * 86_400_000L
    val filteredMeasurements = remember(allForProfile, selectedRange) {
        allForProfile.filter { it.timestampEpochMs >= cutoffMs }
    }

    val snapshots = remember(allForProfile) { allForProfile.map { it.toSnapshot() } }
    val weeklySummary = remember(snapshots) {
        AnalyticsCalculator.computePeriodSummary(
            AnalyticsCalculator.filterByDays(snapshots, 7, nowMs)
        )
    }
    val monthlySummary = remember(snapshots) {
        AnalyticsCalculator.computePeriodSummary(
            AnalyticsCalculator.filterByDays(snapshots, 30, nowMs)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Evolução",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Perfil: ${activeProfile.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Períodos
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.labelPtBr) }
                    )
                }
            }
        }

        // Gráfico comparativo de 2 métricas
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Gráfico comparativo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Métrica principal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChartMetric.entries.forEach { metric ->
                            FilterChip(
                                selected = primaryMetric == metric,
                                onClick = {
                                    primaryMetric = metric
                                    if (secondaryMetric == metric) secondaryMetric = null
                                },
                                label = { Text(metric.labelPtBr) }
                            )
                        }
                    }

                    Text(
                        text = "Sobrepor 2ª métrica",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = secondaryMetric == null,
                            onClick = { secondaryMetric = null },
                            label = { Text("Nenhuma") }
                        )
                        ChartMetric.entries
                            .filter { it != primaryMetric }
                            .forEach { metric ->
                                FilterChip(
                                    selected = secondaryMetric == metric,
                                    onClick = { secondaryMetric = metric },
                                    label = { Text(metric.labelPtBr) }
                                )
                            }
                    }

                    MetricComparisonChart(
                        measurements = filteredMeasurements,
                        primaryMetric = primaryMetric,
                        secondaryMetric = secondaryMetric,
                        displayUnit = displayUnit
                    )
                }
            }
        }

        // Resumos semanal e mensal
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryCard(
                    title = "Últimos 7 dias",
                    summary = weeklySummary,
                    displayUnit = displayUnit,
                    modifier = Modifier.weight(1f)
                )
                SummaryCard(
                    title = "Últimos 30 dias",
                    summary = monthlySummary,
                    displayUnit = displayUnit,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Comparativo Antes vs. Depois
        item {
            BeforeAfterCard(
                measurements = allForProfile,
                displayUnit = displayUnit
            )
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    summary: PeriodSummary?,
    displayUnit: com.um66scale.app.domain.DisplayUnit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (summary == null) {
                Text(
                    "Sem pesagens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Média: ${FormatUtils.formatWeight(summary.avgWeightKg, displayUnit)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Variação: ${FormatUtils.formatSignedWeight(summary.deltaWeightKg, displayUnit)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        summary.deltaWeightKg < -0.01 -> EmeraldOk
                        summary.deltaWeightKg > 0.01 -> RoseAlert
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = "Mín ${FormatUtils.formatDecimal(FormatUtils.kgToDisplay(summary.minWeightKg, displayUnit), 2)} • Máx ${FormatUtils.formatDecimal(FormatUtils.kgToDisplay(summary.maxWeightKg, displayUnit), 2)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${summary.count} pesagem(ns) • IMC ${FormatUtils.formatDecimal(summary.avgBmi)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BeforeAfterCard(
    measurements: List<MeasurementEntity>,
    displayUnit: com.um66scale.app.domain.DisplayUnit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Comparativo Antes vs. Depois",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (measurements.size < 2) {
                Text(
                    text = "Registre pelo menos 2 pesagens neste perfil para comparar datas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            val chronological = remember(measurements) { measurements.sortedBy { it.timestampEpochMs } }
            var beforeId by remember(chronological) { mutableStateOf(chronological.first().id) }
            var afterId by remember(chronological) { mutableStateOf(chronological.last().id) }
            var beforeMenu by remember { mutableStateOf(false) }
            var afterMenu by remember { mutableStateOf(false) }

            val before = chronological.firstOrNull { it.id == beforeId } ?: chronological.first()
            val after = chronological.firstOrNull { it.id == afterId } ?: chronological.last()
            val comparison = AnalyticsCalculator.compareMeasurements(before.toSnapshot(), after.toSnapshot())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Antes", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(
                        onClick = { beforeMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(FormatUtils.formatShortDate(before.timestampEpochMs), maxLines = 1)
                    }
                    DropdownMenu(expanded = beforeMenu, onDismissRequest = { beforeMenu = false }) {
                        chronological.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text("${FormatUtils.formatDateTime(item.timestampEpochMs)} (${FormatUtils.formatWeight(item.weightKg, displayUnit)})")
                                },
                                onClick = {
                                    beforeId = item.id
                                    beforeMenu = false
                                }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Depois", style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(
                        onClick = { afterMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(FormatUtils.formatShortDate(after.timestampEpochMs), maxLines = 1)
                    }
                    DropdownMenu(expanded = afterMenu, onDismissRequest = { afterMenu = false }) {
                        chronological.reversed().forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text("${FormatUtils.formatDateTime(item.timestampEpochMs)} (${FormatUtils.formatWeight(item.weightKg, displayUnit)})")
                                },
                                onClick = {
                                    afterId = item.id
                                    afterMenu = false
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            DeltaRow(
                label = "Peso",
                before = FormatUtils.formatWeight(before.weightKg, displayUnit),
                after = FormatUtils.formatWeight(after.weightKg, displayUnit),
                delta = FormatUtils.formatSignedWeight(comparison.weightDeltaKg, displayUnit),
                deltaValue = comparison.weightDeltaKg
            )
            DeltaRow(
                label = "IMC",
                before = FormatUtils.formatDecimal(before.bmi),
                after = FormatUtils.formatDecimal(after.bmi),
                delta = FormatUtils.formatSigned(comparison.bmiDelta, 1),
                deltaValue = comparison.bmiDelta
            )
            DeltaRow(
                label = "Gordura (%)",
                before = "${FormatUtils.formatDecimal(before.bodyFatPct)}%",
                after = "${FormatUtils.formatDecimal(after.bodyFatPct)}%",
                delta = FormatUtils.formatSigned(comparison.bodyFatDeltaPct, 1, "%"),
                deltaValue = comparison.bodyFatDeltaPct
            )
            DeltaRow(
                label = "Músculo",
                before = FormatUtils.formatWeight(before.muscleMassKg, displayUnit),
                after = FormatUtils.formatWeight(after.muscleMassKg, displayUnit),
                delta = FormatUtils.formatSignedWeight(comparison.muscleDeltaKg, displayUnit),
                deltaValue = -comparison.muscleDeltaKg // Ganho muscular é positivo
            )
            DeltaRow(
                label = "Água (%)",
                before = "${FormatUtils.formatDecimal(before.waterPct)}%",
                after = "${FormatUtils.formatDecimal(after.waterPct)}%",
                delta = FormatUtils.formatSigned(comparison.waterDeltaPct, 1, "%"),
                deltaValue = -comparison.waterDeltaPct
            )
            DeltaRow(
                label = "Massa óssea",
                before = "${FormatUtils.formatDecimal(before.boneMassKg, 2)} kg",
                after = "${FormatUtils.formatDecimal(after.boneMassKg, 2)} kg",
                delta = FormatUtils.formatSigned(comparison.boneDeltaKg, 2, " kg"),
                deltaValue = -comparison.boneDeltaKg
            )
            DeltaRow(
                label = "Gordura visceral",
                before = FormatUtils.formatDecimal(before.visceralFat),
                after = FormatUtils.formatDecimal(after.visceralFat),
                delta = FormatUtils.formatSigned(comparison.visceralFatDelta, 1),
                deltaValue = comparison.visceralFatDelta
            )
            DeltaRow(
                label = "Proteína (%)",
                before = "${FormatUtils.formatDecimal(before.proteinPct)}%",
                after = "${FormatUtils.formatDecimal(after.proteinPct)}%",
                delta = FormatUtils.formatSigned(comparison.proteinDeltaPct, 1, "%"),
                deltaValue = -comparison.proteinDeltaPct
            )
        }
    }
}

@Composable
private fun DeltaRow(
    label: String,
    before: String,
    after: String,
    delta: String,
    deltaValue: Double
) {
    val deltaColor = when {
        deltaValue < -0.01 -> EmeraldOk
        deltaValue > 0.01 -> RoseAlert
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.2f))
        Text(before, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(after, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(delta, style = MaterialTheme.typography.labelSmall, color = deltaColor, fontWeight = FontWeight.SemiBold)
    }
}
