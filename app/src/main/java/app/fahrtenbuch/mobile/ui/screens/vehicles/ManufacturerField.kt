package app.fahrtenbuch.mobile.ui.screens.vehicles

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.fahrtenbuch.mobile.R

/**
 * Hersteller aus der Liste oder als freier Text („Anderer“). [value] ist der Text,
 * der am Fahrzeug gespeichert wird; leer = nicht angegeben.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManufacturerField(
    value: String,
    manufacturers: List<String>,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(false) }
    // Server und App kennen auch die Schreibweise „Škoda“
    val known = manufacturers.firstOrNull { it.equals(value.trim().replace('Š', 'S').replace('š', 's'), ignoreCase = true) }
    // custom bleibt beim Tippen gesetzt, sonst verschwände das Feld z. B. bei „Mini…“
    val showCustom = custom || (value.isNotBlank() && known == null)
    val selected = when {
        showCustom -> stringResource(R.string.vehicle_manufacturer_other)
        known != null -> known
        else -> stringResource(R.string.vehicle_manufacturer_none)
    }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(stringResource(R.string.vehicle_manufacturer)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vehicle_manufacturer_none)) },
                onClick = { custom = false; onValueChange(""); expanded = false }
            )
            manufacturers.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = { custom = false; onValueChange(name); expanded = false }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vehicle_manufacturer_other)) },
                onClick = {
                    custom = true
                    if (known != null) onValueChange("")
                    expanded = false
                }
            )
        }
    }

    if (showCustom) {
        OutlinedTextField(
            value = value,
            onValueChange = { custom = true; onValueChange(it.take(120)) },
            label = { Text(stringResource(R.string.vehicle_manufacturer_custom)) },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
