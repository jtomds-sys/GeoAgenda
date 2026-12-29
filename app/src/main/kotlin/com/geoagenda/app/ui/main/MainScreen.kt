package com.geoagenda.app.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geoagenda.app.data.StoreReminder
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeoAgendaScreen(
    viewModel: GeoAgendaViewModel = viewModel()
) {
    val context = LocalContext.current
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val currentLocation by viewModel.currentLocation.collectAsStateWithLifecycle()
    val isSearchingProduct by viewModel.isSearchingProduct.collectAsStateWithLifecycle()
    val productSearchResults by viewModel.productSearchResults.collectAsStateWithLifecycle()
    val productSearchError by viewModel.productSearchError.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var showProductSearch by remember { mutableStateOf(false) }
    var showBackgroundRationale by remember { mutableStateOf(false) }

    var hasFineLocation by remember {
        mutableStateOf(viewModel.hasLocationPermission())
    }
    var hasBgLocation by remember {
        mutableStateOf(viewModel.hasBackgroundLocationPermission())
    }
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasBgLocation = granted
        viewModel.syncGeofences()
    }

    val foregroundPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasFineLocation = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasNotifPermission = result[Manifest.permission.POST_NOTIFICATIONS] == true
        }
        viewModel.refreshCurrentLocation()
        viewModel.syncGeofences()
        if (hasFineLocation && !hasBgLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            showBackgroundRationale = true
        }
    }

    if (showBackgroundRationale) {
        AlertDialog(
            onDismissRequest = { showBackgroundRationale = false },
            title = { Text("Permitir localização o tempo todo") },
            text = {
                Text(
                    "Para que o aplicativo avise quando você chegar perto de uma loja no centro mesmo com a tela desligada ou o app fechado, selecione \"Permitir o tempo todo\" na próxima tela."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBackgroundRationale = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        }
                    }
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundRationale = false }) {
                    Text("Agora não")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("GeoAgenda", fontWeight = FontWeight.Bold)
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    IconButton(onClick = {
                        viewModel.refreshCurrentLocation()
                        showProductSearch = true
                    }) {
                        Icon(Icons.Default.Search, contentDescription = "Buscar lojas por produto")
                    }
                    IconButton(onClick = {
                        viewModel.refreshCurrentLocation()
                        viewModel.syncGeofences()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sincronizar GPS")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddSheet = true }) {
                Icon(Icons.Default.Add, contentDescription = "Nova loja")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedButton(
                    onClick = {
                        viewModel.refreshCurrentLocation()
                        showProductSearch = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Buscar lojas próximas por produto (ex: parafusadeira)")
                }
            }

            if (!hasFineLocation || !hasBgLocation || !hasNotifPermission) {
                item {
                    PermissionBanner(
                        hasFineLocation = hasFineLocation,
                        hasBgLocation = hasBgLocation,
                        hasNotifPermission = hasNotifPermission,
                        onRequestForeground = {
                            val perms = buildList {
                                add(Manifest.permission.ACCESS_FINE_LOCATION)
                                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }.toTypedArray()
                            foregroundPermissionsLauncher.launch(perms)
                        },
                        onRequestBackground = {
                            showBackgroundRationale = true
                        }
                    )
                }
            }

            if (reminders.isEmpty()) {
                item {
                    EmptyAgendaCard(onAddClick = { showAddSheet = true })
                }
            } else {
                val pending = reminders.filter { !it.isCompleted }
                val completed = reminders.filter { it.isCompleted }

                if (pending.isNotEmpty()) {
                    item {
                        Text(
                            text = "Lojas na agenda (${pending.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(pending, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            currentLocation = currentLocation,
                            onToggleActive = { viewModel.toggleActive(reminder.id) },
                            onToggleCompleted = { viewModel.toggleCompleted(reminder.id) },
                            onTestNotification = { viewModel.testNotification(reminder) },
                            onDelete = { viewModel.deleteReminder(reminder.id) }
                        )
                    }
                }

                if (completed.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Concluídos (${completed.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(completed, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            currentLocation = currentLocation,
                            onToggleActive = { viewModel.toggleActive(reminder.id) },
                            onToggleCompleted = { viewModel.toggleCompleted(reminder.id) },
                            onTestNotification = { viewModel.testNotification(reminder) },
                            onDelete = { viewModel.deleteReminder(reminder.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val defaultLat = currentLocation?.first ?: -23.550520 // Centro de São Paulo como ponto inicial padrão
        val defaultLng = currentLocation?.second ?: -46.633308

        AddReminderSheet(
            initialLat = defaultLat,
            initialLng = defaultLng,
            onDismiss = { showAddSheet = false },
            onSearchAddress = { query, cb -> viewModel.searchAddress(query, cb) },
            onUseCurrentLocation = { cb -> viewModel.refreshCurrentLocation(cb) },
            onSave = { store, task, addr, lat, lng, radius ->
                viewModel.addReminder(store, task, addr, lat, lng, radius)
                showAddSheet = false
            }
        )
    }

    if (showProductSearch) {
        val defaultLat = currentLocation?.first ?: -23.550520
        val defaultLng = currentLocation?.second ?: -46.633308

        ProductSearchDialog(
            isSearching = isSearchingProduct,
            results = productSearchResults,
            errorMessage = productSearchError,
            hasLocation = currentLocation != null,
            onDismiss = {
                viewModel.clearProductSearch()
                showProductSearch = false
            },
            onSearch = { query ->
                viewModel.searchStoresForProduct(query, defaultLat, defaultLng)
            },
            onApproveAndSave = { product, selectedStores, radiusMeters ->
                viewModel.addRemindersBatch(product, selectedStores, radiusMeters)
                viewModel.clearProductSearch()
                showProductSearch = false
            }
        )
    }
}

@Composable
private fun PermissionBanner(
    hasFineLocation: Boolean,
    hasBgLocation: Boolean,
    hasNotifPermission: Boolean,
    onRequestForeground: () -> Unit,
    onRequestBackground: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Permissões necessárias para o alerta automático",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    !hasFineLocation || !hasNotifPermission ->
                        "Ative o GPS e as notificações para receber avisos quando chegar perto de uma loja."
                    !hasBgLocation ->
                        "Ative a localização em segundo plano (\"O tempo todo\") para ser avisado mesmo com o app fechado."
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall
            )
            if (!hasFineLocation || !hasNotifPermission) {
                Button(onClick = onRequestForeground) {
                    Text("Permitir GPS e Notificações")
                }
            } else if (!hasBgLocation) {
                Button(onClick = onRequestBackground) {
                    Text("Permitir GPS em segundo plano")
                }
            }
        }
    }
}

@Composable
private fun EmptyAgendaCard(onAddClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Sua agenda por localização está vazia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Cadastre as lojas que você precisa visitar no centro. Quando você entrar no raio de 500 m pelo GPS, o celular vai te notificar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Adicionar primeira loja")
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: StoreReminder,
    currentLocation: Pair<Double, Double>?,
    onToggleActive: () -> Unit,
    onToggleCompleted: () -> Unit,
    onTestNotification: () -> Unit,
    onDelete: () -> Unit
) {
    val distanceText = remember(currentLocation, reminder.latitude, reminder.longitude) {
        currentLocation?.let { (curLat, curLng) ->
            val results = FloatArray(1)
            Location.distanceBetween(curLat, curLng, reminder.latitude, reminder.longitude, results)
            val meters = results[0]
            if (meters >= 1000f) {
                String.format(Locale("pt", "BR"), "%.1f km de você", meters / 1000f)
            } else {
                "${meters.toInt()} m de você"
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (reminder.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleCompleted) {
                    Icon(
                        imageVector = if (reminder.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Marcar como concluído",
                        tint = if (reminder.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Store,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = reminder.storeName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else null
                        )
                    }
                    Text(
                        text = reminder.taskDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else null
                    )
                    if (reminder.address.isNotBlank()) {
                        Text(
                            text = reminder.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!reminder.isCompleted) {
                    Switch(
                        checked = reminder.isActive,
                        onCheckedChange = { onToggleActive() }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Raio ${reminder.radiusMeters.toInt()}m") }
                    )
                    if (distanceText != null) {
                        AssistChip(
                            onClick = {},
                            label = { Text(distanceText) }
                        )
                    }
                }

                Row {
                    OutlinedButton(
                        onClick = onTestNotification,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Testar", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Excluir loja",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
