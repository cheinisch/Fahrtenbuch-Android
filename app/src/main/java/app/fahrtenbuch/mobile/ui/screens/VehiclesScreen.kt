package app.fahrtenbuch.mobile.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import app.fahrtenbuch.mobile.ui.common.LocalWindowLayout
import app.fahrtenbuch.mobile.R
import app.fahrtenbuch.mobile.sync.OdometerReminderScheduler
import app.fahrtenbuch.mobile.ui.screens.vehicles.OdometerReminderDialog
import app.fahrtenbuch.mobile.ui.screens.vehicles.VehicleEditDialog
import app.fahrtenbuch.mobile.ui.screens.vehicles.VehicleRemoveDialog
import app.fahrtenbuch.mobile.ui.screens.vehicles.vehicleContractSummary
import app.fahrtenbuch.mobile.ui.screens.vehicles.fuelTypeLabel
import app.fahrtenbuch.mobile.data.model.FuelType
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.fahrtenbuch.mobile.data.model.Vehicle
import app.fahrtenbuch.mobile.ui.screens.vehicles.ManufacturerField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import app.fahrtenbuch.mobile.ui.AppViewModel

data class PairedBluetoothDevice(val name: String, val address: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VehiclesScreen(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var bluetoothVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var reminderVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var editVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var removeVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var pairedDevices by remember { mutableStateOf<List<PairedBluetoothDevice>>(emptyList()) }
    var bluetoothError by remember { mutableStateOf<String?>(null) }
    var showVehicleWizard by rememberSaveable { mutableStateOf(false) }
    var autoWizardShown by rememberSaveable { mutableStateOf(false) }

    fun readBluetoothDevices() {
        runCatching { pairedBluetoothDevices(context) }
            .onSuccess {
                pairedDevices = it
                bluetoothError = null
            }
            .onFailure {
                bluetoothError = it.message ?: context.getString(R.string.vehicles_bt_read_failed)
            }
    }

    val bluetoothPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) readBluetoothDevices()
        else bluetoothError = context.getString(R.string.vehicles_bt_permission_denied)
    }

    LaunchedEffect(Unit) {
        viewModel.loadVehicles()
        viewModel.loadManufacturers()
    }

    LaunchedEffect(state.loading, state.vehiclesLoadedFromServer, state.vehicles.size) {
        if (!state.loading && state.vehiclesLoadedFromServer && state.vehicles.isEmpty() && !autoWizardShown) {
            autoWizardShown = true
            showVehicleWizard = true
        }
    }

    val windowLayout = LocalWindowLayout.current
    // Tablet: Fahrzeuge als Raster (hochkant 2, quer 3 Spalten)
    val columns = when {
        windowLayout.twoPane -> 3
        windowLayout.wide -> 2
        else -> 1
    }
    val openBluetoothDialog: (Vehicle) -> Unit = { vehicle ->
        bluetoothVehicle = vehicle
        bluetoothError = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            readBluetoothDevices()
        }
    }

    val vehicleCard: @Composable (Vehicle, Modifier) -> Unit = { vehicle, cardModifier ->
            val inactive = vehicle.isDeregistered
            Card(cardModifier) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = if (inactive) MaterialTheme.colorScheme.onSurfaceVariant else LocalContentColor.current
                        )
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    vehicle.name,
                                    modifier = Modifier.weight(1f, fill = false),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (inactive) MaterialTheme.colorScheme.onSurfaceVariant else LocalContentColor.current
                                )
                                if (vehicle.isDefault) {
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                            Text(
                                                stringResource(R.string.vehicles_default),
                                                maxLines = 1,
                                                softWrap = false,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                if (inactive) {
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                                        Text(
                                            stringResource(R.string.vehicles_inactive),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text(vehicle.licensePlate ?: stringResource(R.string.vehicles_no_plate), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        // Freigegebene Fahrzeuge gehören jemand anderem und werden hier nicht verändert.
                        if (vehicle.isOwner) {
                            var menuOpen by remember { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menuOpen = true }, enabled = !state.loading) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = stringResource(R.string.vehicles_more_actions, vehicle.name)
                                    )
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    if (!vehicle.isDefault && !inactive) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.vehicles_make_default)) },
                                            leadingIcon = { Icon(Icons.Outlined.StarBorder, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                viewModel.setDefaultVehicle(vehicle.id)
                                            }
                                        )
                                    }
                                    // Erinnerung kommt vom Server, daher nur im Server-Modus
                                    if (state.appMode == app.fahrtenbuch.mobile.data.api.AppMode.SERVER && !inactive) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.vehicles_odometer_reminder)) },
                                            leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                reminderVehicle = vehicle
                                            }
                                        )
                                    }
                                    if (inactive) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.vehicles_reactivate)) },
                                            leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                viewModel.setVehicleRegistered(vehicle.id, registered = true)
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.vehicles_remove),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            removeVehicle = vehicle
                                        }
                                    )
                                }
                            }
                        }
                    }
                    FuelType.from(vehicle.fuelType)?.let { type ->
                        Text(
                            stringResource(
                                R.string.vehicles_fuel_value,
                                FuelType.from(vehicle.secondaryFuelType)
                                    ?.takeIf { type == FuelType.PLUGIN_HYBRID }
                                    ?.let { "${stringResource(fuelTypeLabel(type))} (${stringResource(fuelTypeLabel(it))})" }
                                    ?: stringResource(fuelTypeLabel(type))
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    vehicleContractSummary(vehicle)?.let { summary ->
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (vehicle.isOwner && !inactive) {
                        Text(
                            vehicle.bluetoothMac?.let { stringResource(R.string.vehicles_bt_assigned, it) } ?: stringResource(R.string.vehicles_bt_none),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!vehicle.isOwner) {
                        // Geteilte Fahrzeuge: nur Bluetooth und Freigabe entfernen, alles andere gehört dem Besitzer.
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openBluetoothDialog(vehicle) }, enabled = !state.loading) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (vehicle.bluetoothMac == null) R.string.vehicles_bt_assign else R.string.vehicles_bt_change))
                            }
                            TextButton(onClick = { removeVehicle = vehicle }, enabled = !state.loading) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.vehicles_remove), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (vehicle.isOwner) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (inactive) {
                                OutlinedButton(
                                    onClick = { viewModel.setVehicleRegistered(vehicle.id, registered = true) },
                                    enabled = !state.loading
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.vehicles_reactivate))
                                }
                            } else {
                                OutlinedButton(onClick = { openBluetoothDialog(vehicle) }, enabled = !state.loading) {
                                    Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(if (vehicle.bluetoothMac == null) R.string.vehicles_bt_assign else R.string.vehicles_bt_change))
                                }
                            }
                            TextButton(onClick = { editVehicle = vehicle }, enabled = !state.loading) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.vehicles_edit))
                            }
                        }
                    }
                }
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(if (windowLayout.wide) 32.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.vehicles), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.vehicles_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = { showVehicleWizard = true }, enabled = !state.loading) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.vehicles_add))
                    }
                    IconButton(onClick = viewModel::loadVehicles, enabled = !state.loading) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.vehicles_reload))
                    }
                }
            }
        }

        state.error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }

        if (state.loading && state.vehicles.isEmpty()) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }

        if (!state.loading && state.vehicles.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (state.vehiclesLoadedFromServer)
                                stringResource(R.string.vehicles_empty_server)
                            else
                                stringResource(R.string.vehicles_empty_local)
                        )
                        Button(onClick = { showVehicleWizard = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.setup_first_vehicle))
                        }
                    }
                }
            }
        }

        // Abgemeldete Fahrzeuge stehen gesammelt am Ende, damit die Liste nicht zerfasert.
        val (activeVehicles, inactiveVehicles) = state.vehicles.partition { !it.isDeregistered }
        vehicleRows(activeVehicles, columns, vehicleCard)

        if (inactiveVehicles.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.vehicles_inactive),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            vehicleRows(inactiveVehicles, columns, vehicleCard)
        }
    }

    if (showVehicleWizard) {
        VehicleSetupWizard(
            loading = state.loading,
            error = state.error,
            onDismiss = { if (!state.loading) showVehicleWizard = false },
            manufacturers = state.manufacturers,
            onCreate = { name, licensePlate, manufacturer ->
                viewModel.createVehicle(name, licensePlate, manufacturer) { created ->
                    showVehicleWizard = false
                    openBluetoothDialog(created)
                }
            }
        )
    }

    reminderVehicle?.let { vehicle ->
        OdometerReminderDialog(
            vehicleName = vehicle.name,
            load = { viewModel.odometerReminderSettings(vehicle.id) },
            save = { viewModel.saveOdometerReminderSettings(vehicle.id, it) },
            onSaved = {
                // Sicherstellen, dass die Abfrage läuft, auch wenn sie bisher nie geplant war
                OdometerReminderScheduler.sync(context)
                reminderVehicle = null
            },
            onDismiss = { reminderVehicle = null }
        )
    }

    bluetoothVehicle?.let { vehicle ->
        BluetoothAssignmentDialog(
            vehicle = vehicle,
            devices = pairedDevices,
            error = bluetoothError,
            loading = state.loading,
            onDismiss = { if (!state.loading) bluetoothVehicle = null },
            onRefresh = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                ) bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
                else readBluetoothDevices()
            },
            onSave = { mac ->
                viewModel.setVehicleBluetooth(vehicle.id, mac) { bluetoothVehicle = null }
            }
        )
    }

    editVehicle?.let { vehicle ->
        VehicleEditDialog(
            vehicle = vehicle,
            manufacturers = state.manufacturers,
            loading = state.loading,
            onDismiss = { editVehicle = null },
            onSave = { details ->
                viewModel.updateVehicle(vehicle.id, details) { editVehicle = null }
            }
        )
    }

    removeVehicle?.let { vehicle ->
        VehicleRemoveDialog(
            vehicleName = vehicle.name,
            loading = state.loading,
            // Geteilte Fahrzeuge können nur entfernt (Freigabe gelöscht), nicht abgemeldet werden.
            alreadyInactive = vehicle.isDeregistered || !vehicle.isOwner,
            onDismiss = { removeVehicle = null },
            onConfirm = { deactivateOnly ->
                if (deactivateOnly) {
                    viewModel.setVehicleRegistered(vehicle.id, registered = false) { removeVehicle = null }
                } else {
                    viewModel.deleteVehicle(vehicle.id) { removeVehicle = null }
                }
            }
        )
    }
}

/** Eine Spalte auf dem Telefon, auf Tablets ein Raster. */
private fun LazyListScope.vehicleRows(
    vehicles: List<Vehicle>,
    columns: Int,
    card: @Composable (Vehicle, Modifier) -> Unit
) {
    if (columns == 1) {
        items(vehicles, key = { it.id }) { vehicle ->
            card(vehicle, Modifier.fillMaxWidth())
        }
    } else {
        items(vehicles.chunked(columns), key = { row -> row.first().id }) { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { vehicle -> card(vehicle, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BluetoothAssignmentDialog(
    vehicle: Vehicle,
    devices: List<PairedBluetoothDevice>,
    error: String?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSave: (String?) -> Unit
) {
    var selectedMac by remember(vehicle.id, vehicle.bluetoothMac) { mutableStateOf(vehicle.bluetoothMac) }
    var manualMac by remember(vehicle.id, vehicle.bluetoothMac) { mutableStateOf(vehicle.bluetoothMac.orEmpty()) }
    val macRegex = remember { Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$") }
    val normalizedManual = manualMac.trim().uppercase()
    val manualValid = normalizedManual.isBlank() || macRegex.matches(normalizedManual)
    val deviceListState = rememberLazyListState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vehicles_bt_dialog_title, vehicle.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.choose_bluetooth))
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                if (devices.isEmpty()) {
                    Text(stringResource(R.string.no_paired_devices), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        state = deviceListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    ) {
                        items(devices, key = { it.address }) { device ->
                            Row(Modifier.fillMaxWidth()) {
                                RadioButton(
                                    selected = selectedMac.equals(device.address, ignoreCase = true),
                                    onClick = {
                                        selectedMac = device.address
                                        manualMac = device.address
                                    }
                                )
                                Column {
                                    Text(device.name)
                                    Text(device.address, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                TextButton(onClick = onRefresh, enabled = !loading) {
                    Text(stringResource(R.string.reload_paired_devices))
                }

                HorizontalDivider()
                OutlinedTextField(
                    value = manualMac,
                    onValueChange = {
                        manualMac = it
                        selectedMac = it.ifBlank { null }
                    },
                    label = { Text(stringResource(R.string.manual_mac)) },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    isError = !manualValid,
                    supportingText = {
                        if (!manualValid) Text(stringResource(R.string.mac_format))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (vehicle.bluetoothMac != null) {
                    TextButton(onClick = { onSave(null) }, enabled = !loading) {
                        Text(stringResource(R.string.remove_assignment))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(normalizedManual.ifBlank { null }) },
                enabled = !loading && normalizedManual.isNotBlank() && manualValid
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@SuppressLint("MissingPermission")
private fun pairedBluetoothDevices(context: Context): List<PairedBluetoothDevice> {
    val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        ?: error(context.getString(R.string.vehicles_bt_unsupported))
    val adapter: BluetoothAdapter = manager.adapter
        ?: error(context.getString(R.string.vehicles_bt_unsupported))
    if (!adapter.isEnabled) error(context.getString(R.string.vehicles_bt_disabled))

    return adapter.bondedDevices
        .map { device ->
            PairedBluetoothDevice(
                name = device.name?.takeIf { it.isNotBlank() } ?: context.getString(R.string.vehicles_bt_unknown_device),
                address = device.address.uppercase()
            )
        }
        .sortedBy { it.name.lowercase() }
}


@Composable
private fun VehicleSetupWizard(
    loading: Boolean,
    error: String?,
    manufacturers: List<String>,
    onDismiss: () -> Unit,
    onCreate: (String, String?, String?) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var licensePlate by rememberSaveable { mutableStateOf("") }
    var manufacturer by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.setup_vehicle)) },
        text = {
            // Mit dem Herstellerfeld passt der Dialog auf kleinen Displays nicht mehr ohne Scrollen
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.setup_vehicle_description))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.vehicle_name)) },
                    placeholder = { Text(stringResource(R.string.vehicle_example)) },
                    singleLine = true,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = licensePlate,
                    onValueChange = { licensePlate = it.uppercase() },
                    label = { Text(stringResource(R.string.license_plate_optional)) },
                    placeholder = { Text(stringResource(R.string.license_plate_example)) },
                    singleLine = true,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                )
                ManufacturerField(manufacturer, manufacturers, enabled = !loading) { manufacturer = it }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(
                    stringResource(R.string.vehicle_step_one),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim(), licensePlate.trim().ifBlank { null }, manufacturer.trim().ifBlank { null }) },
                enabled = name.isNotBlank() && !loading
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.create_vehicle))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) { Text(stringResource(R.string.cancel)) }
        }
    )
}
