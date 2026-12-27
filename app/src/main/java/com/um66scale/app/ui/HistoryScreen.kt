package com.um66scale.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.um66scale.app.domain.BodyCompositionCalculator
import com.um66scale.app.domain.FormatUtils
import com.um66scale.app.ui.theme.EmeraldOk
import com.um66scale.app.ui.theme.RoseAlert
import com.um66scale.app.ui.theme.bmiCategoryColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    uiState: AppUiState,
    onSelectMeasurement: (MeasurementEntity) -> Unit
) {
    val activeProfile = uiState.activeProfile ?: return
    val measurements = uiState.activeMeasurements
    val displayUnit = uiState.prefs.displayUnit

    var selectedTag by remember { mutableStateOf<String?>(null) }

    val availableTags = remember(measurements) {
        val used = measurements.flatMap { FormatUtils.parseTagsCsv(it.tagsCsv) }
        (FormatUtils.presetTags + used).distinct()
    }

    val filtered = remember(measurements, selectedTag) {
        if (selectedTag == null) measurements
        else measurements.filter { FormatUtils.parseTagsCsv(it.tagsCsv).contains(selectedTag) }
    }

    val groupedByMonth = remember(filtered) {
        filtered.groupBy { FormatUtils.formatMonthYear(it.timestampEpochMs) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Histórico",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${activeProfile.name} • ${filtered.size} registro(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Chips de filtro por tag
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTag == null,
                    onClick = { selectedTag = null },
                    label = { Text("Todas") }
                )
                availableTags.forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = if (selectedTag == tag) null else tag },
                        label = { Text(tag) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedTag == null) {
                            "Nenhuma medição registrada ainda neste perfil."
                        } else {
                            "Nenhuma medição encontrada com a tag \"$selectedTag\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            groupedByMonth.forEach { (monthLabel, monthItems) ->
                item(key = "header_$monthLabel") {
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                itemsIndexed(monthItems, key = { _, m -> m.id }) { _, item ->
                    val globalIndex = measurements.indexOfFirst { it.id == item.id }
                    val previous = if (globalIndex >= 0 && globalIndex + 1 < measurements.size) {
                        measurements[globalIndex + 1]
                    } else null
                    val deltaKg = previous?.let { item.weightKg - it.weightKg }
                    val category = BodyCompositionCalculator.classifyBmi(item.bmi)
                    val tags = FormatUtils.parseTagsCsv(item.tagsCsv)

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMeasurement(item) }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = FormatUtils.formatWeight(item.weightKg, displayUnit),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (deltaKg != null) {
                                        Text(
                                            text = FormatUtils.formatSignedWeight(deltaKg, displayUnit),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when {
                                                deltaKg < -0.01 -> EmeraldOk
                                                deltaKg > 0.01 -> RoseAlert
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (item.healthConnectSynced) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Sincronizado com Health Connect",
                                            tint = EmeraldOk,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Surface(
                                        color = bmiCategoryColor(category).copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "IMC ${FormatUtils.formatDecimal(item.bmi)}",
                                            color = bmiCategoryColor(category),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = FormatUtils.formatDateTime(item.timestampEpochMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Gord. ${FormatUtils.formatDecimal(item.bodyFatPct)}% • Músc. ${FormatUtils.formatDecimal(item.muscleMassKg)} kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    tags.forEach { tag ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (item.notes.isNotBlank()) {
                                Text(
                                    text = item.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
