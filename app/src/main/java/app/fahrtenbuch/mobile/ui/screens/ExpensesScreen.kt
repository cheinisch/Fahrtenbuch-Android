package app.fahrtenbuch.mobile.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.fahrtenbuch.mobile.R
import app.fahrtenbuch.mobile.data.model.Expense
import app.fahrtenbuch.mobile.ui.AppViewModel
import app.fahrtenbuch.mobile.ui.common.LocalUserPreferences
import app.fahrtenbuch.mobile.ui.common.LocalWindowLayout
import app.fahrtenbuch.mobile.ui.common.formatCalendarDate
import app.fahrtenbuch.mobile.ui.screens.expenses.ExpenseDeleteDialog
import app.fahrtenbuch.mobile.ui.screens.expenses.ExpenseEditDialog
import app.fahrtenbuch.mobile.ui.screens.expenses.expenseCategoryLabel
import app.fahrtenbuch.mobile.ui.screens.expenses.unitLabel
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Currency
import java.util.Locale

private fun money(value: Double, currency: String): String {
    val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
    runCatching { format.currency = Currency.getInstance(currency) }
    return format.format(value)
}

private fun number(value: Double): String =
    NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }.format(value)

/** Kostenübersicht: neueste Einträge zuerst, Tippen bearbeitet, Plus legt einen neuen an. */
@Composable
fun ExpensesScreen(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsState()
    val prefs = LocalUserPreferences.current
    val windowLayout = LocalWindowLayout.current
    var editing by remember { mutableStateOf<Expense?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Expense?>(null) }
    val vehicles = state.vehicles.filterNot { it.isDeregistered }

    LaunchedEffect(Unit) { viewModel.loadExpenses() }

    if (creating || editing != null) {
        ExpenseEditDialog(
            expense = editing,
            vehicles = vehicles,
            initialVehicleId = state.selectedVehicleId,
            loading = state.expensesLoading,
            error = state.expensesError,
            onDismiss = {
                creating = false
                editing = null
                viewModel.clearExpensesError()
            },
            onSave = { draft ->
                viewModel.saveExpense(editing?.id, draft) {
                    creating = false
                    editing = null
                }
            }
        )
    }
    deleting?.let { expense ->
        ExpenseDeleteDialog(
            onDismiss = { deleting = null },
            onConfirm = {
                viewModel.deleteExpense(expense.id)
                deleting = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(if (windowLayout.wide) 32.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.expenses_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.expenses_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = { creating = true }, enabled = vehicles.isNotEmpty()) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.expenses_add))
                    }
                    IconButton(onClick = viewModel::loadExpenses, enabled = !state.expensesLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.expenses_reload))
                    }
                }
            }
        }

        // Fehler des Dialogs zeigt der Dialog selbst; hier nur Fehler beim Laden/Löschen
        if (!creating && editing == null) {
            state.expensesError?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error) }
            }
        }

        if (state.expensesLoading && state.expenses.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }

        if (!state.expensesLoading && state.expenses.isEmpty() && state.expensesError == null) {
            item {
                Column(Modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(if (vehicles.isEmpty()) R.string.expenses_no_vehicle else R.string.expenses_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (vehicles.isNotEmpty()) {
                        Text(stringResource(R.string.expenses_empty_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        items(state.expenses, key = { it.id }) { expense ->
            val date = runCatching { LocalDate.parse(expense.date) }.getOrNull()
            val details = buildList {
                if (expense.categoryType.isEnergy && expense.quantity != null) {
                    add("${number(expense.quantity)} ${unitLabel(expense.quantityUnit ?: "l")}")
                }
                if (expense.batteryStartPercent != null || expense.batteryEndPercent != null) {
                    add(
                        stringResource(
                            R.string.expenses_battery_range,
                            expense.batteryStartPercent?.let { number(it) } ?: "–",
                            expense.batteryEndPercent?.let { number(it) } ?: "–"
                        )
                    )
                }
                expense.vendor?.takeIf { it.isNotBlank() }?.let(::add)
            }
            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).clickable { editing = expense },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(expenseCategoryLabel(expense.categoryType)), fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(date?.let { formatCalendarDate(it, prefs) }, expense.vehicleName).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (details.isNotEmpty()) {
                            Text(
                                details.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(money(expense.amount, expense.currency), fontWeight = FontWeight.Bold)
                    IconButton(onClick = { deleting = expense }) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.expenses_delete))
                    }
                }
            }
        }
    }
}
