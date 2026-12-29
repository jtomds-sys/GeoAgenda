package com.geoagenda.app.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddReminderSheet(
    initialLat: Double,
    initialLng: Double,
    onDismiss: () -> Unit,
    onSearchAddress: (String, (Double?, Double?, String?) -> Unit) -> Unit,
    onUseCurrentLocation: ((Double, Double) -> Unit) -> Unit,
    onSave: (storeName: String, task: String, address: String, lat: Double, lng: Double, radius: Float) -> Unit
) {
    var storeName by rememberSaveable { mutableStateOf("") }
    var taskDescription by rememberSaveable { mutableStateOf("") }
    var addressQuery by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableDoubleStateOf(initialLat) }
    var longitude by rememberSaveable { mutableDoubleStateOf(initialLng) }
    var radiusMeters by rememberSaveable { mutableFloatStateOf(500f) }
    var cameraMoveToken by rememberSaveable { mutableIntStateOf(0) }
    var searchHint by rememberSaveable {
        mutableStateOf("Arraste o mapa livremente e toque no ponto da loja")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Novo Lembrete por Local",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Nome da loja ou local *") },
                    placeholder = { Text("Ex: Farmácia Central, Loja de Ferragens") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = taskDescription,
                    onValueChange = { taskDescription = it },
                    label = { Text("O que você precisa fazer lá? *") },
                    placeholder = { Text("Ex: Comprar remédio, pegar encomenda") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = addressQuery,
                        onValueChange = { addressQuery = it },
                        label = { Text("Buscar endereço no centro") },
                        placeholder = { Text("Rua, número, cidade") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            searchHint = "Buscando endereço..."
                            onSearchAddress(addressQuery) { lat, lng, formatted ->
                                if (lat != null && lng != null) {
                                    latitude = lat
                                    longitude = lng
                                    cameraMoveToken++
                                    if (!formatted.isNullOrBlank()) {
                                        addressQuery = formatted
                                    }
                                    searchHint = "Local encontrado! Ajuste tocando no mapa se precisar."
                                } else {
                                    searchHint = "Não encontrado. Tente incluir a cidade ou toque no mapa."
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Buscar endereço")
                    }
                }

                OutlinedButton(
                    onClick = {
                        onUseCurrentLocation { lat, lng ->
                            latitude = lat
                            longitude = lng
                            cameraMoveToken++
                            searchHint = "Centralizado na sua posição atual do GPS."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Usar minha localização atual")
                }

                Text(
                    text = searchHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OsmMapPicker(
                    latitude = latitude,
                    longitude = longitude,
                    radiusMeters = radiusMeters,
                    cameraMoveToken = cameraMoveToken,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    onLocationSelected = { lat, lng ->
                        latitude = lat
                        longitude = lng
                        searchHint = "Ponto marcado no mapa."
                    }
                )

                Column {
                    Text(
                        text = "Raio de alerta: ${radiusMeters.roundToInt()} metros",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Slider(
                        value = radiusMeters,
                        onValueChange = { radiusMeters = (it / 50f).roundToInt() * 50f },
                        valueRange = 50f..1000f,
                        steps = 18
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancelar")
                    }
                    Button(
                        onClick = {
                            onSave(
                                storeName,
                                taskDescription,
                                addressQuery,
                                latitude,
                                longitude,
                                radiusMeters
                            )
                        },
                        enabled = storeName.isNotBlank() && taskDescription.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Salvar")
                    }
                }
            }
        }
    }
}
