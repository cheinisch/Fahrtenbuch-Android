package app.fahrtenbuch.mobile.ui.screens.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.fahrtenbuch.mobile.R
import app.fahrtenbuch.mobile.data.model.Expense
import app.fahrtenbuch.mobile.data.model.ExpenseCategory
import app.fahrtenbuch.mobile.data.model.ExpenseDraft
import app.fahrtenbuch.mobile.data.model.Vehicle
import app.fahrtenbuch.mobile.ui.common.LocalUserPreferences
import app.fahrtenbuch.mobile.ui.common.distanceUnitLabel
import app.fahrtenbuch.mobile.ui.common.formatCalendarDate
import app.fahrtenbuch.mobile.ui.common.today
import app.fahrtenbuch.mobile.ui.common.wholeDistanceInPreferredUnit
import app.fahrtenbuch.mobile.ui.common.wholeDistanceToKm
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private fun String.toNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()

private fun Double.plain(): String =
    if (this % 1.0 == 0.0) toLong().toString() else toString()

/**
 * Seite zum Erfassen oder Bearbeiten von Kosten (statt Dialog). Bei Tanken/Laden kommen Menge, Sorte und – nur beim Laden –
 * der Akkustand vor und nach dem Laden dazu. Welche Kategorien und Sorten wählbar sind, hängt
 * von der Kraftstoffart des Fahrzeugs ab (Plug-in-Hybrid: Strom plus Verbrenner-Kraftstoff).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditScreen(
    expense: Expense?,
    vehicles: List<Vehicle>,
    initialVehicleId: String?,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (ExpenseDraft) -> Unit
) {
    val prefs = LocalUserPreferences.current
    val key = expense?.id ?: "new"
    var vehicleId by remember(key) {
        mutableStateOf(expense?.vehicleId ?: initialVehicleId ?: vehicles.firstOrNull()?.id)
    }
    val vehicle = vehicles.firstOrNull { it.id == vehicleId }
    val categories = selectableCategories(vehicle)

    var category by remember(key) {
        mutableStateOf(expense?.categoryType ?: selectableCategories(vehicle).first())
    }
    var date by remember(key) {
        mutableStateOf(runCatching { LocalDate.parse(expense?.date) }.getOrNull() ?: today(prefs))
    }
    var amount by remember(key) { mutableStateOf(expense?.amount?.let { "%.2f".format(java.util.Locale.US, it) }.orEmpty()) }
    var odometer by remember(key) {
        mutableStateOf(expense?.odometerKm?.let { wholeDistanceInPreferredUnit(it, prefs).toString() }.orEmpty())
    }
    var quantity by remember(key) { mutableStateOf(expense?.quantity?.plain().orEmpty()) }
    var grade by remember(key) { mutableStateOf(expense?.fuelType) }
    var fullTank by remember(key) { mutableStateOf(expense?.fullTank ?: false) }
    var batteryStart by remember(key) { mutableStateOf(expense?.batteryStartPercent?.plain().orEmpty()) }
    var batteryEnd by remember(key) { mutableStateOf(expense?.batteryEndPercent?.plain().orEmpty()) }
    var vendor by remember(key) { mutableStateOf(expense?.vendor.orEmpty()) }
    var notes by remember(key) { mutableStateOf(expense?.notes.orEmpty()) }
    var periodStart by remember(key) { mutableStateOf(runCatching { LocalDate.parse(expense?.periodStart) }.getOrNull()) }
    var periodEnd by remember(key) { mutableStateOf(runCatching { LocalDate.parse(expense?.periodEnd) }.getOrNull()) }
    // Welches Datum gerade gewählt wird: 0 = Datum der Zahlung, 1 = Zeitraum von, 2 = Zeitraum bis
    var pickTarget by remember { mutableStateOf<Int?>(null) }

    // Fahrzeugwechsel: Kategorie und Sorte auf das neue Fahrzeug abstimmen
    val grades = selectableFuelGrades(vehicle)
    val effectiveCategory = category.takeIf { it in categories } ?: categories.first()
    val effectiveGrade = if (effectiveCategory == ExpenseCategory.FUEL) {
        grade?.takeIf { it in grades } ?: grades.singleOrNull()
    } else null
    val unit = expenseQuantityUnit(effectiveCategory, effectiveGrade)
    val fields = expenseFields(effectiveCategory)
    val periodOk = !fields.period || periodStart == null || periodEnd == null || !periodEnd!!.isBefore(periodStart)

    val amountValue = amount.toNumber()
    val startValue = batteryStart.toNumber()
    val endValue = batteryEnd.toNumber()
    val batteryOk = batteryRangeValid(startValue, endValue)
    val canSave = !loading && vehicle != null && amountValue != null && amountValue >= 0 &&
        (effectiveCategory != ExpenseCategory.CHARGING || batteryOk) && periodOk

    val save: () -> Unit = {
                    val isCharging = effectiveCategory == ExpenseCategory.CHARGING
                    onSave(
                        ExpenseDraft(
                            vehicleId = vehicle!!.id,
                            category = effectiveCategory,
                            date = date.toString(),
                            amount = amountValue!!,
                            odometerKm = odometer.toNumber()?.takeIf { fields.odometer }?.let { wholeDistanceToKm(it, prefs) },
                            quantity = quantity.toNumber()?.takeIf { effectiveCategory.isEnergy && it > 0 },
                            quantityUnit = unit.takeIf { effectiveCategory.isEnergy },
                            fuelType = when {
                                isCharging -> "electric"
                                effectiveCategory == ExpenseCategory.FUEL -> effectiveGrade
                                else -> null
                            },
                            fullTank = effectiveCategory.isEnergy && fullTank,
                            batteryStartPercent = startValue.takeIf { isCharging },
                            batteryEndPercent = endValue.takeIf { isCharging },
                            periodStart = periodStart?.toString().takeIf { fields.period },
                            periodEnd = periodEnd?.toString().takeIf { fields.period },
                            vendor = vendor.trim().ifBlank { null }.takeIf { fields.vendorLabel != null },
                            notes = notes.trim().ifBlank { null }
                        )
                    )
    }

    // Komplette Seite statt Dialog: Kopfzeile mit Zurück und Speichern, darunter das scrollbare Formular
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, enabled = !loading) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(
                stringResource(if (expense == null) R.string.expenses_add_title else R.string.expenses_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = save, enabled = canSave) { Text(stringResource(R.string.save)) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
                if (vehicles.size > 1) {
                    Text(stringResource(R.string.expenses_vehicle), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        vehicles.forEach { v ->
                            FilterChip(
                                selected = v.id == vehicleId,
                                onClick = { vehicleId = v.id },
                                enabled = !loading,
                                label = { Text(v.name) }
                            )
                        }
                    }
                }

                ExpenseDropdown(
                    label = stringResource(R.string.expenses_category),
                    selected = stringResource(expenseCategoryLabel(effectiveCategory)),
                    options = categories.map { it to stringResource(expenseCategoryLabel(it)) },
                    enabled = !loading,
                    onSelect = { category = it }
                )

                OutlinedButton(onClick = { pickTarget = 0 }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text("${stringResource(R.string.expenses_date)}: ${formatCalendarDate(date, prefs)}")
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.expenses_amount)) },
                    singleLine = true,
                    enabled = !loading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (effectiveCategory.isEnergy) {
                    if (effectiveCategory == ExpenseCategory.FUEL && grades.size > 1) {
                        ExpenseDropdown(
                            label = stringResource(R.string.expenses_fuel_grade),
                            selected = effectiveGrade?.let { stringResource(expenseFuelGradeLabel(it)) }.orEmpty(),
                            options = grades.map { it to stringResource(expenseFuelGradeLabel(it)) },
                            enabled = !loading,
                            onSelect = { grade = it }
                        )
                    }
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text(stringResource(R.string.expenses_quantity, unitLabel(unit))) },
                        singleLine = true,
                        enabled = !loading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = fullTank, onCheckedChange = { fullTank = it }, enabled = !loading)
                        Text(stringResource(if (effectiveCategory == ExpenseCategory.CHARGING) R.string.expenses_full_charge else R.string.expenses_full_tank))
                    }
                }

                // Akkustand nur beim Laden (Elektro und Plug-in-Hybrid)
                if (effectiveCategory == ExpenseCategory.CHARGING) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = batteryStart,
                            onValueChange = { batteryStart = it },
                            label = { Text(stringResource(R.string.expenses_battery_start)) },
                            singleLine = true,
                            enabled = !loading,
                            isError = !batteryOk,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = batteryEnd,
                            onValueChange = { batteryEnd = it },
                            label = { Text(stringResource(R.string.expenses_battery_end)) },
                            singleLine = true,
                            enabled = !loading,
                            isError = !batteryOk,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        stringResource(if (batteryOk) R.string.expenses_battery_hint else R.string.expenses_battery_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (batteryOk) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                }

                if (fields.period) {
                    PeriodRow(
                        label = stringResource(R.string.expenses_period_start),
                        value = periodStart?.let { formatCalendarDate(it, prefs) },
                        enabled = !loading,
                        onPick = { pickTarget = 1 },
                        onClear = { periodStart = null },
                        modifier = Modifier.fillMaxWidth()
                    )
                    PeriodRow(
                        label = stringResource(R.string.expenses_period_end),
                        value = periodEnd?.let { formatCalendarDate(it, prefs) },
                        enabled = !loading,
                        onPick = { pickTarget = 2 },
                        onClear = { periodEnd = null },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!periodOk) {
                        Text(
                            stringResource(R.string.expenses_period_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (fields.odometer) {
                    OutlinedTextField(
                        value = odometer,
                        onValueChange = { odometer = it },
                        label = { Text(stringResource(R.string.expenses_odometer, distanceUnitLabel(prefs))) },
                        singleLine = true,
                        enabled = !loading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                fields.vendorLabel?.let { vendorLabel ->
                    OutlinedTextField(
                        value = vendor,
                        onValueChange = { vendor = it },
                        label = { Text(stringResource(vendorLabel)) },
                        singleLine = true,
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.expenses_notes)) },
                    enabled = !loading,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }

    pickTarget?.let { target ->
        val current = when (target) {
            1 -> periodStart
            2 -> periodEnd
            else -> date
        } ?: date
        // Der DatePicker arbeitet mit UTC-Mitternacht in Millisekunden.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickTarget = null },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            val picked = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            when (target) {
                                1 -> periodStart = picked
                                2 -> periodEnd = picked
                                else -> date = picked
                            }
                        }
                        pickTarget = null
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { pickTarget = null }) { Text(stringResource(R.string.cancel)) } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** Optionales Datum (Leistungszeitraum): Tippen wählt, „Leeren“ entfernt den Wert. */
@Composable
private fun PeriodRow(
    label: String,
    value: String?,
    enabled: Boolean,
    onPick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onPick, enabled = enabled, modifier = Modifier.weight(1f)) {
            Text("$label: ${value ?: stringResource(R.string.expenses_not_set)}")
        }
        if (value != null) {
            TextButton(onClick = onClear, enabled = enabled) { Text(stringResource(R.string.expenses_clear)) }
        }
    }
}

internal fun unitLabel(unit: String): String = when (unit) {
    "kwh" -> "kWh"
    "kg" -> "kg"
    else -> "l"
}
