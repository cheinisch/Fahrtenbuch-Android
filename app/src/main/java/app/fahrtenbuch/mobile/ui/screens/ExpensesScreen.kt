package app.fahrtenbuch.mobile.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import app.fahrtenbuch.mobile.ui.screens.expenses.ExpenseDropdown
import app.fahrtenbuch.mobile.data.model.ExpenseCategory
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Box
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
import app.fahrtenbuch.mobile.ui.screens.expenses.ExpenseEditScreen
import app.fahrtenbuch.mobile.ui.screens.expenses.expenseCategoryLabel
import app.fahrtenbuch.mobile.ui.screens.expenses.unitLabel
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Currency
import java.util.Locale

private const val PAGE_SIZE = 25

private fun monthName(month: Int): String =
    java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale.getDefault())

private fun money(value: Double, currency: String): String {
    val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
    runCatching { format.currency = Currency.getInstance(currency) }
    return format.format(value)
}

private fun number(value: Double): String =
    NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }.format(value)

/** Kostenübersicht: neueste Einträge zuerst, Tippen bearbeitet, Plus legt einen neuen an. */
@Composable
fun ExpensesScreen(
    viewModel: AppViewModel,
    onAdd: () -> Unit,
    onEdit: (Expense) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val prefs = LocalUserPreferences.current
    val windowLayout = LocalWindowLayout.current
    var deleting by remember { mutableStateOf<Expense?>(null) }
    val vehicles = state.vehicles.filterNot { it.isDeregistered }

    // Filter und Seite; alles gilt für die geladene Liste, mehr als PAGE_SIZE Einträge werden geblättert
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    var month by rememberSaveable { mutableStateOf<Int?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableStateOf(1) }

    LaunchedEffect(Unit) { viewModel.loadExpenses() }

    val years = state.expenses.mapNotNull { it.date.take(4).toIntOrNull() }.distinct().sortedDescending()
    val query = search.trim().lowercase()
    val filtered = state.expenses.filter { expense ->
        (year == null || expense.date.take(4).toIntOrNull() == year) &&
            (month == null || expense.date.drop(5).take(2).toIntOrNull() == month) &&
            (category == null || expense.category == category) &&
            (query.isEmpty() || "${expense.vendor.orEmpty()} ${expense.notes.orEmpty()}".lowercase().contains(query))
    }
    val pageCount = maxOf(1, (filtered.size + PAGE_SIZE - 1) / PAGE_SIZE)
    val currentPage = page.coerceIn(1, pageCount)
    val pageStart = (currentPage - 1) * PAGE_SIZE
    val pageRows = filtered.drop(pageStart).take(PAGE_SIZE)
    val filtersActive = year != null || month != null || category != null || query.isNotEmpty()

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
                    IconButton(onClick = onAdd, enabled = vehicles.isNotEmpty()) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.expenses_add))
                    }
                    IconButton(onClick = viewModel::loadExpenses, enabled = !state.expensesLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.expenses_reload))
                    }
                }
            }
        }

        state.expensesError?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }

        if (state.expensesLoading && state.expenses.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }

        if (state.expenses.isNotEmpty()) {
            item {
                Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            ExpenseDropdown(
                                label = stringResource(R.string.expenses_filter_year),
                                selected = year?.toString() ?: stringResource(R.string.expenses_filter_all_years),
                                options = listOf<Pair<Int?, String>>(null to stringResource(R.string.expenses_filter_all_years)) +
                                    years.map { it to it.toString() },
                                enabled = true,
                                onSelect = { year = it; page = 1 }
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            ExpenseDropdown(
                                label = stringResource(R.string.expenses_filter_month),
                                selected = month?.let { monthName(it) } ?: stringResource(R.string.expenses_filter_all_months),
                                options = listOf<Pair<Int?, String>>(null to stringResource(R.string.expenses_filter_all_months)) +
                                    (1..12).map { it to monthName(it) },
                                enabled = true,
                                onSelect = { month = it; page = 1 }
                            )
                        }
                    }
                    ExpenseDropdown(
                        label = stringResource(R.string.expenses_filter_category),
                        selected = category?.let { stringResource(expenseCategoryLabel(ExpenseCategory.from(it))) }
                            ?: stringResource(R.string.expenses_filter_all_categories),
                        options = listOf<Pair<String?, String>>(null to stringResource(R.string.expenses_filter_all_categories)) +
                            ExpenseCategory.entries.map { it.apiValue to stringResource(expenseCategoryLabel(it)) },
                        enabled = true,
                        onSelect = { category = it; page = 1 }
                    )
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it; page = 1 },
                        label = { Text(stringResource(R.string.expenses_filter_search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filtersActive) {
                        TextButton(onClick = {
                            year = null; month = null; category = null; search = ""; page = 1
                        }) { Text(stringResource(R.string.expenses_filter_reset)) }
                    }
                }
            }
        }

        if (!state.expensesLoading && state.expenses.isNotEmpty() && filtered.isEmpty()) {
            item { Text(stringResource(R.string.expenses_filter_no_matches), color = MaterialTheme.colorScheme.onSurfaceVariant) }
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

        items(pageRows, key = { it.id }) { expense ->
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
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).clickable { onEdit(expense) },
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

        if (filtered.size > 0) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.expenses_page_summary, pageStart + 1, pageStart + pageRows.size, filtered.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (pageCount > 1) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(onClick = { page = currentPage - 1 }, enabled = currentPage > 1) {
                                Text(stringResource(R.string.expenses_page_previous))
                            }
                            Text(stringResource(R.string.expenses_page_of, currentPage, pageCount), style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = { page = currentPage + 1 }, enabled = currentPage < pageCount) {
                                Text(stringResource(R.string.expenses_page_next))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Seite „Kosten erfassen/bearbeiten“. `expenseId` == null legt einen neuen Eintrag an; nach dem
 * Speichern geht es zurück zur Liste.
 */
@Composable
fun ExpenseEditRoute(
    viewModel: AppViewModel,
    expenseId: String?,
    onClose: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val expense = expenseId?.let { id -> state.expenses.firstOrNull { it.id == id } }
    val vehicles = state.vehicles.filterNot { it.isDeregistered }

    // Beim Öffnen frische Fehlermeldungen der Liste verwerfen
    LaunchedEffect(Unit) { viewModel.clearExpensesError() }

    // Eintrag existiert nicht mehr (z. B. nach Neuladen): zurück zur Liste
    if (expenseId != null && expense == null && !state.expensesLoading) {
        LaunchedEffect(expenseId) { onClose() }
        return
    }

    androidx.activity.compose.BackHandler(enabled = !state.expensesLoading, onBack = onClose)
    ExpenseEditScreen(
        expense = expense,
        vehicles = vehicles,
        initialVehicleId = state.selectedVehicleId,
        loading = state.expensesLoading,
        error = state.expensesError,
        onBack = onClose,
        onSave = { draft -> viewModel.saveExpense(expense?.id, draft) { onClose() } }
    )
}
