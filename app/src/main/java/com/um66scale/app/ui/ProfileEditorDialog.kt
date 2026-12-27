package com.um66scale.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.um66scale.app.data.UserProfileEntity
import com.um66scale.app.domain.BiologicalSex
import com.um66scale.app.domain.FormatUtils
import com.um66scale.app.ui.theme.ProfileAvatarColors
import com.um66scale.app.ui.theme.um66TextFieldColors
import java.time.LocalDate

@Composable
fun ProfileEditorDialog(
    initialProfile: UserProfileEntity?,
    onSave: (name: String, sex: String, birthDateIso: String, heightCm: Double, colorHex: Long, healthConnectEnabled: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialProfile?.name ?: "") }
    var sex by remember { mutableStateOf(initialProfile?.biologicalSex() ?: BiologicalSex.MALE) }
    var birthDigits by remember {
        mutableStateOf(
            initialProfile?.let { FormatUtils.formatDateDigits(it.toProfileInput().birthDate) } ?: ""
        )
    }
    var heightInput by remember {
        mutableStateOf(
            initialProfile?.heightCm?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            } ?: ""
        )
    }
    var colorHex by remember {
        mutableLongStateOf(initialProfile?.avatarColorHex ?: ProfileAvatarColors.first())
    }
    var hcEnabled by remember {
        mutableStateOf(initialProfile?.healthConnectEnabled ?: false)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProfile == null) "Novo perfil" else "Editar perfil") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Nome") },
                    placeholder = { Text("Ex: Tamires") },
                    singleLine = true,
                    colors = um66TextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BiologicalSex.entries.forEach { option ->
                        FilterChip(
                            selected = sex == option,
                            onClick = { sex = option },
                            label = { Text(option.labelPtBr) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = birthDigits,
                    onValueChange = { input ->
                        birthDigits = input.filter { it.isDigit() }.take(8)
                        errorMsg = null
                    },
                    label = { Text("Nascimento (dd/mm/aaaa)") },
                    placeholder = { Text("Ex: 05/08/1990") },
                    singleLine = true,
                    visualTransformation = DateSlashVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = um66TextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = heightInput,
                    onValueChange = { heightInput = it.replace(",", "."); errorMsg = null },
                    label = { Text("Altura (cm)") },
                    placeholder = { Text("Ex: 165") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = um66TextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Cor do avatar", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileAvatarColors.forEach { c ->
                        val selected = colorHex == c
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = c },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Health Connect", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Exportar novas pesagens",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = hcEnabled, onCheckedChange = { hcEnabled = it })
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                val birthDate = FormatUtils.parseBrDigitsDate(birthDigits)
                val height = heightInput.toDoubleOrNull()
                when {
                    trimmed.isEmpty() -> errorMsg = "Informe o nome."
                    birthDate == null || birthDate.isAfter(LocalDate.now()) || birthDate.year < 1910 ->
                        errorMsg = "Data inválida (dd/mm/aaaa)."
                    height == null || height !in 80.0..250.0 ->
                        errorMsg = "Altura entre 80 e 250 cm."
                    else -> {
                        onSave(trimmed, sex.name, birthDate.toString(), height, colorHex, hcEnabled)
                        onDismiss()
                    }
                }
            }) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
