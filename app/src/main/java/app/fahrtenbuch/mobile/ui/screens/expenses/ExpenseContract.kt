package app.fahrtenbuch.mobile.ui.screens.expenses

import androidx.annotation.StringRes
import app.fahrtenbuch.mobile.R
import app.fahrtenbuch.mobile.data.model.ExpenseCategory
import app.fahrtenbuch.mobile.data.model.FuelType
import app.fahrtenbuch.mobile.data.model.Vehicle

@StringRes
internal fun expenseCategoryLabel(category: ExpenseCategory): Int = when (category) {
    ExpenseCategory.FUEL -> R.string.expense_category_fuel
    ExpenseCategory.CHARGING -> R.string.expense_category_charging
    ExpenseCategory.INSURANCE -> R.string.expense_category_insurance
    ExpenseCategory.TAX -> R.string.expense_category_tax
    ExpenseCategory.MAINTENANCE -> R.string.expense_category_maintenance
    ExpenseCategory.REPAIR -> R.string.expense_category_repair
    ExpenseCategory.TIRES -> R.string.expense_category_tires
    ExpenseCategory.LEASING -> R.string.expense_category_leasing
    ExpenseCategory.FINANCING -> R.string.expense_category_financing
    ExpenseCategory.PARKING -> R.string.expense_category_parking
    ExpenseCategory.TOLL -> R.string.expense_category_toll
    ExpenseCategory.CLEANING -> R.string.expense_category_cleaning
    ExpenseCategory.INSPECTION -> R.string.expense_category_inspection
    ExpenseCategory.OTHER -> R.string.expense_category_other
}

/** Sorten einer Tankung (Server-Werte von `fuelType` der Kosten). */
internal val expenseFuelGrades = listOf("petrol", "diesel", "lpg", "cng", "hydrogen", "other")

@StringRes
internal fun expenseFuelGradeLabel(grade: String): Int = when (grade) {
    "petrol" -> R.string.expense_fuel_petrol
    "diesel" -> R.string.expense_fuel_diesel
    "lpg" -> R.string.expense_fuel_lpg
    "cng" -> R.string.expense_fuel_cng
    "hydrogen" -> R.string.expense_fuel_hydrogen
    else -> R.string.expense_fuel_other
}

/** Einheit der Menge: kWh beim Laden, kg bei CNG/Wasserstoff, sonst Liter. */
internal fun expenseQuantityUnit(category: ExpenseCategory, grade: String?): String = when {
    category == ExpenseCategory.CHARGING -> "kwh"
    grade == "cng" || grade == "hydrogen" -> "kg"
    else -> "l"
}

/** Kraftstoff, den ein Fahrzeug tankt (beim Plug-in-Hybrid der Verbrenner). Null = unbekannt. */
private fun combustionFuel(vehicle: Vehicle): FuelType? {
    val primary = FuelType.from(vehicle.fuelType)
    return if (primary == FuelType.PLUGIN_HYBRID) FuelType.from(vehicle.secondaryFuelType) else primary
}

/** Kategorien Tanken/Laden je nach Kraftstoffart: Elektro nur Laden, Verbrenner nur Tanken, Hybrid/unbekannt beides. */
internal fun selectableCategories(vehicle: Vehicle?): List<ExpenseCategory> {
    val type = FuelType.from(vehicle?.fuelType)
    val others = ExpenseCategory.entries.filterNot { it.isEnergy }
    val energy = when (type) {
        FuelType.ELECTRIC -> listOf(ExpenseCategory.CHARGING)
        FuelType.PETROL, FuelType.DIESEL, FuelType.GAS -> listOf(ExpenseCategory.FUEL)
        else -> listOf(ExpenseCategory.FUEL, ExpenseCategory.CHARGING)
    }
    return energy + others
}

/** Auswählbare Sorten beim Tanken; genau eine Sorte wird vorausgewählt und nicht abgefragt. */
internal fun selectableFuelGrades(vehicle: Vehicle?): List<String> {
    if (vehicle == null) return expenseFuelGrades
    return when (combustionFuel(vehicle)) {
        FuelType.PETROL -> listOf("petrol")
        FuelType.DIESEL -> listOf("diesel")
        FuelType.GAS -> listOf("lpg", "cng")
        else -> expenseFuelGrades
    }
}

/** Akkustand muss zwischen 0 und 100 liegen; Ende nicht unter dem Start. */
internal fun batteryRangeValid(start: Double?, end: Double?): Boolean =
    (start == null || start in 0.0..100.0) &&
        (end == null || end in 0.0..100.0) &&
        (start == null || end == null || end >= start)
