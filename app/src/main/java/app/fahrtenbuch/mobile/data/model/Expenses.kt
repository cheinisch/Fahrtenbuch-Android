package app.fahrtenbuch.mobile.data.model

/** Kostenarten wie im Server-Schema (`ExpenseCategory`). */
enum class ExpenseCategory(val apiValue: String) {
    FUEL("fuel"),
    CHARGING("charging"),
    INSURANCE("insurance"),
    TAX("tax"),
    MAINTENANCE("maintenance"),
    REPAIR("repair"),
    TIRES("tires"),
    LEASING("leasing"),
    FINANCING("financing"),
    PARKING("parking"),
    TOLL("toll"),
    CLEANING("cleaning"),
    INSPECTION("inspection"),
    OTHER("other");

    /** Tank- und Ladevorgänge haben Menge, Sorte und Volltank-/Akkufelder. */
    val isEnergy: Boolean get() = this == FUEL || this == CHARGING

    companion object {
        fun from(value: String?): ExpenseCategory = entries.firstOrNull { it.apiValue == value } ?: OTHER
    }
}

/** GET /config/expenses – nur bei `enabled` darf der Menüpunkt „Kosten“ erscheinen. */
data class ExpensesConfig(
    val available: Boolean = false,
    val adminEnabled: Boolean = false,
    val enabled: Boolean = false
)

/** Kosteneintrag (GET /expenses). Beträge in der angegebenen Währung, Mengen in l/kWh/kg. */
data class Expense(
    val id: Uuid,
    val vehicleId: Uuid,
    val vehicleName: String? = null,
    val category: String,
    /** Kalendertag, ISO (yyyy-MM-dd) */
    val date: String,
    val amount: Double,
    val currency: String = "EUR",
    val odometerKm: Double? = null,
    val quantity: Double? = null,
    val quantityUnit: String? = null,
    val pricePerUnit: Double? = null,
    val fuelType: String? = null,
    val fullTank: Boolean = false,
    val batteryStartPercent: Double? = null,
    val batteryEndPercent: Double? = null,
    val periodStart: String? = null,
    val periodEnd: String? = null,
    val vendor: String? = null,
    val notes: String? = null
) {
    val categoryType: ExpenseCategory get() = ExpenseCategory.from(category)
}

/**
 * Eingaben des Erfassen-Dialogs. Beim Bearbeiten (PATCH) werden alle Felder gesendet; leere
 * optionale Felder gehen als null raus und leeren damit den Wert auf dem Server.
 */
data class ExpenseDraft(
    val vehicleId: Uuid,
    val category: ExpenseCategory,
    val date: String,
    val amount: Double,
    val odometerKm: Double? = null,
    val quantity: Double? = null,
    /** l, kwh oder kg – nur bei Tanken/Laden */
    val quantityUnit: String? = null,
    /** petrol, diesel, lpg, cng, electric … – nur bei Tanken/Laden */
    val fuelType: String? = null,
    val fullTank: Boolean = false,
    val batteryStartPercent: Double? = null,
    val batteryEndPercent: Double? = null,
    val periodStart: String? = null,
    val periodEnd: String? = null,
    val vendor: String? = null,
    val notes: String? = null
)
