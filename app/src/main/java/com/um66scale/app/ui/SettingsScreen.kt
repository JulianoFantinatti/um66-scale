package com.um66scale.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.um66scale.app.data.HealthConnectAvailability
import com.um66scale.app.data.UserProfileEntity
import com.um66scale.app.domain.DisplayUnit
import com.um66scale.app.domain.FormatUtils
import com.um66scale.app.domain.ThemeMode
import com.um66scale.app.ui.theme.EmeraldOk
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onCreateProfile: (name: String, sex: String, birthDateIso: String, heightCm: Double, colorHex: Long, hcEnabled: Boolean) -> Unit,
    onUpdateProfile: (UserProfileEntity) -> Unit,
    onDeleteProfile: (UserProfileEntity) -> Unit,
    onRequestHealthConnectPermissions: () -> Unit,
    onSyncPendingHealthConnect: (UserProfileEntity) -> Unit,
    onStartDiscoveryScan: () -> Unit,
    onSelectScaleMac: (String) -> Unit,
    onClearInspectorLog: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onSetDisplayUnit: (DisplayUnit) -> Unit,
    onSetMismatchThreshold: (Double) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit
) {
    var editingProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var deletingProfile by remember { mutableStateOf<UserProfileEntity?>(null) }
    var showDiscoveryDialog by remember { mutableStateOf(false) }
    var showInspectorDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Seção Perfis & Health Connect
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Perfis locais (${uiState.profiles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Novo")
                        }
                    }

                    uiState.profiles.forEachIndexed { idx, profile ->
                        if (idx > 0) HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(profile.avatarColorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = profile.name.take(1).uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${profile.biologicalSex().labelPtBr} • ${profile.heightCm.toInt()} cm • ${FormatUtils.formatDate(profile.toProfileInput().birthDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingProfile = profile }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar perfil")
                                }
                                if (uiState.profiles.size > 1) {
                                    IconButton(onClick = { deletingProfile = profile }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Excluir perfil",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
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
                                        Icons.Default.HealthAndSafety,
                                        contentDescription = null,
                                        tint = if (profile.healthConnectEnabled) EmeraldOk else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Exportar para Health Connect",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Switch(
                                    checked = profile.healthConnectEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateProfile(profile.copy(healthConnectEnabled = enabled))
                                        if (enabled && !uiState.hcHasPermissions) {
                                            onRequestHealthConnectPermissions()
                                        }
                                    }
                                )
                            }
                            if (profile.healthConnectEnabled) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!uiState.hcHasPermissions && uiState.hcAvailability == HealthConnectAvailability.AVAILABLE) {
                                        OutlinedButton(onClick = onRequestHealthConnectPermissions) {
                                            Text("Conceder permissão")
                                        }
                                    }
                                    OutlinedButton(onClick = { onSyncPendingHealthConnect(profile) }) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sincronizar pendentes")
                                    }
                                }
                            }
                        }
                    }

                    val hcStatusLabel = when (uiState.hcAvailability) {
                        HealthConnectAvailability.AVAILABLE ->
                            if (uiState.hcHasPermissions) "Health Connect disponível e autorizado."
                            else "Health Connect disponível (permissão pendente)."
                        HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED ->
                            "Health Connect requer atualização/instalação pela Play Store."
                        HealthConnectAvailability.NOT_SUPPORTED ->
                            "Health Connect não suportado neste dispositivo."
                    }
                    Text(
                        text = hcStatusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Seção Balança BLE UM66
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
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
                        text = "Balança UM66 (BLE 0xC0)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "MAC pareado: ${uiState.prefs.pairedScaleMac}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Protocolo: OKOK / Chipsea Broadcast V2 (passivo, sem pareamento GATT).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onStartDiscoveryScan()
                                showDiscoveryDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buscar 0xC0", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onStartDiscoveryScan()
                                showInspectorDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Inspetor BLE", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Seção Backup & Exportação
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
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
                        text = "Backup e exportação",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Seus dados ficam 100% no celular. Exporte planilhas CSV ou backups JSON completos.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup JSON", maxLines = 1)
                        }
                    }
                    Button(
                        onClick = onImportJson,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importar backup JSON")
                    }
                }
            }
        }

        // Seção Preferências
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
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
                        text = "Preferências",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Aparência (Tema)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.prefs.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.labelPtBr) }
                            )
                        }
                    }

                    Text("Unidade de exibição", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DisplayUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = uiState.prefs.displayUnit == unit,
                                onClick = { onSetDisplayUnit(unit) },
                                label = { Text(if (unit == DisplayUnit.KG) "Quilogramas (kg)" else "Libras (lb)") }
                            )
                        }
                    }

                    Text(
                        text = "Limiar do alerta de troca de perfil: ${FormatUtils.formatDecimal(uiState.prefs.mismatchThresholdKg)} kg",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = uiState.prefs.mismatchThresholdKg.toFloat(),
                        onValueChange = { raw ->
                            val rounded = (raw * 2f).roundToInt() / 2.0
                            onSetMismatchThreshold(rounded)
                        },
                        valueRange = 2f..10f,
                        steps = 15
                    )
                    Text(
                        text = "Se a nova pesagem variar mais que este valor em relação à última do perfil ativo, o app pausará o salvamento para você confirmar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        ProfileEditorDialog(
            initialProfile = null,
            onSave = onCreateProfile,
            onDismiss = { showCreateDialog = false }
        )
    }

    editingProfile?.let { current ->
        ProfileEditorDialog(
            initialProfile = current,
            onSave = { name, sex, birthIso, heightCm, colorHex, hcEnabled ->
                onUpdateProfile(
                    current.copy(
                        name = name,
                        sex = sex,
                        birthDateIso = birthIso,
                        heightCm = heightCm,
                        avatarColorHex = colorHex,
                        healthConnectEnabled = hcEnabled
                    )
                )
            },
            onDismiss = { editingProfile = null }
        )
    }

    deletingProfile?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            title = { Text("Excluir perfil?") },
            text = {
                Text("Todas as medições de \"${target.name}\" também serão removidas. Faça um backup JSON antes se quiser guardar o histórico.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProfile(target)
                        deletingProfile = null
                    }
                ) {
                    Text("Excluir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showDiscoveryDialog) {
        BleDiscoveryDialog(
            pairedMac = uiState.prefs.pairedScaleMac,
            discoveredScales = uiState.discoveredScales,
            onStartScan = onStartDiscoveryScan,
            onSelectMac = onSelectScaleMac,
            onDismiss = { showDiscoveryDialog = false }
        )
    }

    if (showInspectorDialog) {
        BleInspectorDialog(
            inspectorLog = uiState.inspectorLog,
            onClear = onClearInspectorLog,
            onDismiss = { showInspectorDialog = false }
        )
    }
}
