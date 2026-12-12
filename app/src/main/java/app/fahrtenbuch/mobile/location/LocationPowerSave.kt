package app.fahrtenbuch.mobile.location

import android.content.Context
import android.os.PowerManager

/** True, wenn der Energiesparmodus gerade an ist und bei dunklem Bildschirm das GPS abschaltet. */
internal fun isGpsBlockedByPowerSaver(context: Context): Boolean {
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    if (!power.isPowerSaveMode) return false
    return power.locationPowerSaveMode == PowerManager.LOCATION_MODE_GPS_DISABLED_WHEN_SCREEN_OFF ||
        power.locationPowerSaveMode == PowerManager.LOCATION_MODE_ALL_DISABLED_WHEN_SCREEN_OFF
}
