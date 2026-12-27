package com.um66scale.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.um66scale.app.ble.ScannerStatus
import com.um66scale.app.data.MeasurementEntity
import com.um66scale.app.data.UserProfileEntity
import com.um66scale.app.domain.BmiCategory
import com.um66scale.app.domain.BodyCompositionCalculator
import com.um66scale.app.domain.DisplayUnit
import com.um66scale.app.domain.FormatUtils
import com.um66scale.app.ui.theme.AmberWarn
import com.um66scale.app.ui.theme.BlueInfo
import com.um66scale.app.ui.theme.EmeraldOk
import com.um66scale.app.ui.theme.RoseAlert
import com.um66scale.app.ui.theme.bmiCategoryColor

@Composable
fun WeighScreen(
    uiState: AppUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectProfile: (Long) -> Unit,
    onRequestBlePermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onTogglePauseScan: () -> Unit,
    onOpenMeasurementDetail: (MeasurementEntity) -> Unit,
    onResolveMismatchSave: (UserProfileEntity) -> Unit,
    onResolveMismatchDiscard: () -> Unit
) {
    val activeProfile = uiState.activeProfile ?: return
    val latestMeasurement = uiState.activeMeasurements.firstOrNull()
    val displayUnit = uiState.prefs.displayUnit
    var profileMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho com seletor de perfil ativo
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable { profileMenuExpanded = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeProfile.avatarColorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeProfile.name.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text(
                                    text = activeProfile.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${activeProfile.heightCm.toInt()} cm • ${activeProfile.biologicalSex().labelPtBr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Trocar perfil")
                        }
                    }

                    DropdownMenu(
                        expanded = profileMenuExpanded,
                        onDismissRequest = { profileMenuExpanded = false }
                    ) {
                        uiState.profiles.forEach { profile ->
                            DropdownMenuItem(
                                text = { Text(profile.name) },
                                onClick = {
                                    profileMenuExpanded = false
                                    onSelectProfile(profile.id)
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (isDarkTheme) "Mudar para tema claro" else "Mudar para tema escuro"
                        )
                    }
                    IconButton(onClick = onTogglePauseScan) {
                        Icon(
                            imageVector = if (uiState.isScanPausedByUser) {
                                Icons.Default.PlayArrow
                            } else {
                                Icons.Default.Pause
                            },
                            contentDescription = if (uiState.isScanPausedByUser) {
                                "Retomar leitura BLE"
                            } else {
                                "Pausar leitura BLE"
                            }
                        )
                    }
                }
            }
        }

        // Banner de status Bluetooth / permissões
        if (uiState.scannerStatus !is ScannerStatus.Scanning) {
            item {
                BluetoothStatusBanner(
                    status = uiState.scannerStatus,
                    isPaused = uiState.isScanPausedByUser,
                    onRequestPermissions = onRequestBlePermissions,
                    onEnableBluetooth = onEnableBluetooth,
                    onResumeScan = onTogglePauseScan
                )
            }
        }

        // Card central de leitura ao vivo
        item {
            LiveScaleCard(
                pairedMac = uiState.prefs.pairedScaleMac,
                scannerStatus = uiState.scannerStatus,
                liveState = uiState.liveScaleState,
                latestMeasurement = latestMeasurement,
                displayUnit = displayUnit,
                onAddTags = {
                    val target = (uiState.liveScaleState as? LiveScaleUiState.AutoSaved)?.measurement
                        ?: latestMeasurement
                    if (target != null) onOpenMeasurementDetail(target)
                }
            )
        }

        // Grade de métricas da última pesagem
        if (latestMeasurement != null) {
            item {
                val category = BodyCompositionCalculator.classifyBmi(latestMeasurement.bmi)
                val (idealMin, idealMax) = BodyCompositionCalculator.idealRangeForHeight(activeProfile.heightCm)
                val idealTarget = BodyCompositionCalculator.round1(
                    22.0 * (activeProfile.heightCm / 100.0) * (activeProfile.heightCm / 100.0)
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Composição corporal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = latestMeasurement.sourceEnum().labelPtBr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Card IMC + Barra OMS
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMeasurementDetail(latestMeasurement) }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text(
                                        text = "IMC",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = FormatUtils.formatDecimal(latestMeasurement.bmi),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    color = bmiCategoryColor(category).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = category.labelPtBr,
                                        color = bmiCategoryColor(category),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            BmiRangeBar(bmi = latestMeasurement.bmi)
                            Text(
                                text = "Faixa de peso ideal: ${FormatUtils.formatWeight(idealMin, displayUnit)} – ${FormatUtils.formatWeight(idealMax, displayUnit)} (alvo ${FormatUtils.formatWeight(idealTarget, displayUnit)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Grade 2x3 de indicadores
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricGridCard(
                            label = "Gordura corporal",
                            value = "${FormatUtils.formatDecimal(latestMeasurement.bodyFatPct)}%",
                            subtitle = "Massa magra ${FormatUtils.formatWeight(latestMeasurement.leanBodyMassKg, displayUnit)}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricGridCard(
                            label = "Massa muscular",
                            value = FormatUtils.formatWeight(latestMeasurement.muscleMassKg, displayUnit),
                            subtitle = "${FormatUtils.formatDecimal(latestMeasurement.musclePct)}% do peso",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricGridCard(
                            label = "Água corporal",
                            value = "${FormatUtils.formatDecimal(latestMeasurement.waterPct)}%",
                            subtitle = "${FormatUtils.formatDecimal(latestMeasurement.weightKg * latestMeasurement.waterPct / 100.0)} kg estim.",
                            modifier = Modifier.weight(1f)
                        )
                        MetricGridCard(
                            label = "Massa óssea",
                            value = "${FormatUtils.formatDecimal(latestMeasurement.boneMassKg, 2)} kg",
                            subtitle = "Estrutura mineral",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricGridCard(
                            label = "Gordura visceral",
                            value = FormatUtils.formatDecimal(latestMeasurement.visceralFat),
                            subtitle = if (latestMeasurement.visceralFat <= 12.0) "Faixa saudável (1–12)" else "Atenção (> 12)",
                            modifier = Modifier.weight(1f)
                        )
                        MetricGridCard(
                            label = "Proteína corporal",
                            value = "${FormatUtils.formatDecimal(latestMeasurement.proteinPct)}%",
                            subtitle = "Estimativa percentual",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Nenhuma pesagem registrada ainda",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Suba descalço na balança UM66 (${uiState.prefs.pairedScaleMac}). Assim que o peso travar, ele será salvo automaticamente em ${activeProfile.name}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Diálogo automático quando variação > limiar (padrão 4 kg)
    uiState.pendingMismatch?.let { mismatch ->
        ProfileMismatchDialog(
            mismatch = mismatch,
            allProfiles = uiState.profiles,
            displayUnit = displayUnit,
            onSaveToProfile = onResolveMismatchSave,
            onDiscard = onResolveMismatchDiscard
        )
    }
}

@Composable
private fun BluetoothStatusBanner(
    status: ScannerStatus,
    isPaused: Boolean,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onResumeScan: () -> Unit
) {
    val (title, subtitle, buttonText, action) = when {
        isPaused -> Quad(
            "Leitura BLE pausada",
            "Toque para voltar a escutar a balança UM66.",
            "Retomar",
            onResumeScan
        )
        status is ScannerStatus.MissingPermission -> Quad(
            "Permissão Bluetooth necessária",
            "Autorize a busca por dispositivos próximos para ler a UM66.",
            "Conceder",
            onRequestPermissions
        )
        status is ScannerStatus.BluetoothOff -> Quad(
            "Bluetooth desligado",
            "Ligue o Bluetooth do celular para receber os dados da UM66.",
            "Ligar",
            onEnableBluetooth
        )
        status is ScannerStatus.Error -> Quad(
            "Erro no Bluetooth",
            status.message,
            "Tentar",
            onResumeScan
        )
        status is ScannerStatus.Unavailable -> Quad(
            "BLE indisponível",
            "Este dispositivo não possui suporte a Bluetooth Low Energy.",
            "Recarregar",
            onResumeScan
        )
        else -> Quad(
            "Leitura BLE aguardando",
            "Pronto para escutar sua balança UM66.",
            "Iniciar",
            onResumeScan
        )
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AmberWarn.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (status is ScannerStatus.BluetoothOff) {
                    Icons.Default.BluetoothDisabled
                } else {
                    Icons.Default.Warning
                },
                contentDescription = null,
                tint = AmberWarn
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(onClick = action) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun LiveScaleCard(
    pairedMac: String,
    scannerStatus: ScannerStatus,
    liveState: LiveScaleUiState,
    latestMeasurement: MeasurementEntity?,
    displayUnit: DisplayUnit,
    onAddTags: () -> Unit
) {
    val (displayWeightText, statusLabel, badgeColor, rssiText) = when (liveState) {
        is LiveScaleUiState.Measuring -> Quad(
            FormatUtils.formatWeight(liveState.packet.weightKg, displayUnit, withUnit = false),
            "Estabilizando leitura (0x24)...",
            AmberWarn,
            "${liveState.packet.rssi} dBm"
        )
        is LiveScaleUiState.AutoSaved -> Quad(
            FormatUtils.formatWeight(liveState.measurement.weightKg, displayUnit, withUnit = false),
            "Peso salvo automaticamente!",
            EmeraldOk,
            "${liveState.rssi} dBm"
        )
        is LiveScaleUiState.Waiting -> Quad(
            latestMeasurement?.let { FormatUtils.formatWeight(it.weightKg, displayUnit, withUnit = false) } ?: "--,--",
            if (scannerStatus is ScannerStatus.Scanning) "Aguardando balança UM66..." else "Bluetooth parado",
            if (scannerStatus is ScannerStatus.Scanning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            pairedMac
        )
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when (liveState) {
                            is LiveScaleUiState.AutoSaved -> Icons.Default.CheckCircle
                            is LiveScaleUiState.Measuring -> Icons.AutoMirrored.Filled.BluetoothSearching
                            is LiveScaleUiState.Waiting -> Icons.Default.Bluetooth
                        },
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = rssiText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = displayWeightText,
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = displayUnit.label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            if (liveState is LiveScaleUiState.AutoSaved) {
                FilledTonalButton(
                    onClick = onAddTags,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Adicionar tags / nota")
                }
            } else if (latestMeasurement != null) {
                Text(
                    text = "Última medição: ${FormatUtils.formatDateTime(latestMeasurement.timestampEpochMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun BmiRangeBar(bmi: Double) {
    val minBmi = 15.0
    val maxBmi = 42.0
    val fraction = ((bmi - minBmi) / (maxBmi - minBmi)).toFloat().coerceIn(0f, 1f)
    val segments = listOf(
        BlueInfo to ((18.5 - minBmi) / (maxBmi - minBmi)).toFloat(),
        EmeraldOk to ((25.0 - 18.5) / (maxBmi - minBmi)).toFloat(),
        AmberWarn to ((30.0 - 25.0) / (maxBmi - minBmi)).toFloat(),
        Color(0xFFEA580C) to ((35.0 - 30.0) / (maxBmi - minBmi)).toFloat(),
        RoseAlert to ((maxBmi - 35.0) / (maxBmi - minBmi)).toFloat()
    )
    val markerColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val barHeight = 8.dp.toPx()
        val y = (size.height - barHeight) / 2f
        var x = 0f
        segments.forEach { (color, weight) ->
            val segW = size.width * weight
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(segW - 2f, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            x += segW
        }
        val markerX = size.width * fraction
        drawCircle(
            color = Color.White,
            radius = 8.dp.toPx(),
            center = Offset(markerX, size.height / 2f)
        )
        drawCircle(
            color = markerColor,
            radius = 5.5.dp.toPx(),
            center = Offset(markerX, size.height / 2f)
        )
    }
}

@Composable
private fun MetricGridCard(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProfileMismatchDialog(
    mismatch: PendingMismatch,
    allProfiles: List<UserProfileEntity>,
    displayUnit: DisplayUnit,
    onSaveToProfile: (UserProfileEntity) -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDiscard,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarn) },
        title = { Text("Peso muito diferente do perfil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Leitura: ${FormatUtils.formatWeight(mismatch.packet.weightKg, displayUnit)} (${FormatUtils.formatSignedWeight(mismatch.deltaKg, displayUnit)} em relação à última pesagem de ${mismatch.activeProfile.name}).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Escolha em qual perfil deseja salvar:",
                    style = MaterialTheme.typography.labelLarge
                )
                allProfiles.forEach { profile ->
                    val isSuggested = mismatch.suggestedProfile?.id == profile.id
                    if (isSuggested) {
                        Button(
                            onClick = { onSaveToProfile(profile) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Salvar em ${profile.name} (mais próximo)")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSaveToProfile(profile) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (profile.id == mismatch.activeProfile.profileIdSafe()) {
                                    "Salvar em ${profile.name} mesmo assim"
                                } else {
                                    "Salvar em ${profile.name}"
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDiscard) {
                Text("Descartar")
            }
        }
    )
}

private fun UserProfileEntity.profileIdSafe(): Long = this.id

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
