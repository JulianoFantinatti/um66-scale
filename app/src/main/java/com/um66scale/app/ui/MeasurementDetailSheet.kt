package com.um66scale.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.um66scale.app.data.MeasurementEntity
import com.um66scale.app.data.UserProfileEntity
import com.um66scale.app.domain.BodyCompositionCalculator
import com.um66scale.app.domain.DisplayUnit
import com.um66scale.app.domain.FormatUtils
import com.um66scale.app.ui.theme.EmeraldOk
import com.um66scale.app.ui.theme.bmiCategoryColor
import com.um66scale.app.ui.theme.um66TextFieldColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MeasurementDetailSheet(
    measurement: MeasurementEntity,
    profiles: List<UserProfileEntity>,
    displayUnit: DisplayUnit,
    onSaveTagsNotes: (tagsCsv: String, notes: String) -> Unit,
    onMoveToProfile: (UserProfileEntity) -> Unit,
    onSendToHealthConnect: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTags by remember(measurement.id, measurement.tagsCsv) {
        mutableStateOf(FormatUtils.parseTagsCsv(measurement.tagsCsv).toSet())
    }
    var customTag by remember { mutableStateOf("") }
    var notes by remember(measurement.id, measurement.notes) { mutableStateOf(measurement.notes) }
    var moveMenuExpanded by remember { mutableStateOf(false) }

    val bmiCategory = BodyCompositionCalculator.classifyBmi(measurement.bmi)
    val allTags = (FormatUtils.presetTags + selectedTags).distinct()
    val currentProfile = profiles.firstOrNull { it.id == measurement.profileId }
    val otherProfiles = profiles.filter { it.id != measurement.profileId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = FormatUtils.formatWeight(measurement.weightKg, displayUnit),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = FormatUtils.formatDateTime(measurement.timestampEpochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = bmiCategoryColor(bmiCategory).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "IMC ${FormatUtils.formatDecimal(measurement.bmi)} • ${bmiCategory.labelPtBr}",
                        color = bmiCategoryColor(bmiCategory),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = measurement.sourceEnum().labelPtBr +
                        (measurement.impedanceOhms?.let { " (${FormatUtils.formatDecimal(it)} Ω)" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            // Resumo de composição corporal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniStat("Gordura", "${FormatUtils.formatDecimal(measurement.bodyFatPct)}%")
                MetricMiniStat("Músculo", "${FormatUtils.formatDecimal(measurement.muscleMassKg, 2)} kg")
                MetricMiniStat("Água", "${FormatUtils.formatDecimal(measurement.waterPct)}%")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniStat("Óssea", "${FormatUtils.formatDecimal(measurement.boneMassKg, 2)} kg")
                MetricMiniStat("Visceral", FormatUtils.formatDecimal(measurement.visceralFat))
                MetricMiniStat("Proteína", "${FormatUtils.formatDecimal(measurement.proteinPct)}%")
            }

            HorizontalDivider()

            Text("Tags", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                allTags.forEach { tag ->
                    val isSelected = selectedTags.contains(tag)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                        },
                        label = { Text(tag) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customTag,
                    onValueChange = { customTag = it },
                    label = { Text("Nova tag") },
                    singleLine = true,
                    colors = um66TextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val t = customTag.trim()
                        if (t.isNotEmpty()) {
                            selectedTags = selectedTags + t
                            customTag = ""
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Adicionar tag")
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Anotações da pesagem") },
                minLines = 2,
                maxLines = 4,
                colors = um66TextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSaveTagsNotes(FormatUtils.joinTagsCsv(selectedTags), notes.trim())
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Salvar tags e anotação")
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (otherProfiles.isNotEmpty()) {
                    Column {
                        OutlinedButton(onClick = { moveMenuExpanded = true }) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mover perfil")
                        }
                        DropdownMenu(
                            expanded = moveMenuExpanded,
                            onDismissRequest = { moveMenuExpanded = false }
                        ) {
                            otherProfiles.forEach { target ->
                                DropdownMenuItem(
                                    text = { Text("Mover para ${target.name}") },
                                    onClick = {
                                        moveMenuExpanded = false
                                        onMoveToProfile(target)
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onSendToHealthConnect,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (measurement.healthConnectSynced) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.HealthAndSafety
                        },
                        contentDescription = null,
                        tint = if (measurement.healthConnectSynced) EmeraldOk else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (measurement.healthConnectSynced) "Reenviar HC" else "Enviar p/ HC",
                        maxLines = 1
                    )
                }
            }

            if (measurement.rawHex.isNotBlank()) {
                Text(
                    text = "Perfil: ${currentProfile?.name ?: "-"} • MAC: ${measurement.scaleMac}\nRAW: ${measurement.rawHex}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Default.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Excluir medição")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MetricMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
