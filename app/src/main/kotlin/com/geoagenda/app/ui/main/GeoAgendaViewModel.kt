package com.geoagenda.app.ui.main

import android.annotation.SuppressLint
import android.app.Application
import android.location.Geocoder
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.geoagenda.app.data.ReminderRepository
import com.geoagenda.app.data.StoreReminder
import com.geoagenda.app.geofence.GeofenceManager
import com.geoagenda.app.geofence.NotificationHelper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class GeoAgendaViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val repository = ReminderRepository.getInstance(context)
    private val geofenceManager = GeofenceManager(context)
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    val reminders: StateFlow<List<StoreReminder>> = repository.reminders

    private val _statusMessage = MutableStateFlow("Pronto para monitorar suas lojas")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _currentLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val currentLocation: StateFlow<Pair<Double, Double>?> = _currentLocation.asStateFlow()

    private val _isSearchingProduct = MutableStateFlow(false)
    val isSearchingProduct: StateFlow<Boolean> = _isSearchingProduct.asStateFlow()

    private val _productSearchResults = MutableStateFlow<List<com.geoagenda.app.data.NearbyStoreCandidate>>(emptyList())
    val productSearchResults: StateFlow<List<com.geoagenda.app.data.NearbyStoreCandidate>> = _productSearchResults.asStateFlow()

    private val _productSearchError = MutableStateFlow<String?>(null)
    val productSearchError: StateFlow<String?> = _productSearchError.asStateFlow()

    init {
        syncGeofences()
        refreshCurrentLocation()
    }

    fun hasLocationPermission(): Boolean = geofenceManager.hasLocationPermission()

    fun hasBackgroundLocationPermission(): Boolean = geofenceManager.hasBackgroundLocationPermission()

    fun syncGeofences() {
        geofenceManager.syncGeofences(repository.reminders.value) { _, msg ->
            _statusMessage.value = msg
        }
    }

    fun addReminder(
        storeName: String,
        taskDescription: String,
        address: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Float
    ) {
        val reminder = StoreReminder(
            storeName = storeName.trim(),
            taskDescription = taskDescription.trim(),
            address = address.trim(),
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters
        )
        repository.addReminder(reminder)
        syncGeofences()
    }

    fun addRemindersBatch(
        productName: String,
        stores: List<com.geoagenda.app.data.NearbyStoreCandidate>,
        radiusMeters: Float
    ) {
        if (stores.isEmpty()) return
        val taskText = "Comprar ${productName.trim()}"
        stores.forEach { store ->
            repository.addReminder(
                StoreReminder(
                    storeName = store.name,
                    taskDescription = taskText,
                    address = store.address,
                    latitude = store.latitude,
                    longitude = store.longitude,
                    radiusMeters = radiusMeters
                )
            )
        }
        syncGeofences()
        _statusMessage.value = "${stores.size} loja(s) salva(s) para \"$productName\" (raio ${radiusMeters.toInt()}m)"
    }

    fun clearProductSearch() {
        _productSearchResults.value = emptyList()
        _productSearchError.value = null
        _isSearchingProduct.value = false
    }

    fun searchStoresForProduct(productQuery: String, fallbackLat: Double, fallbackLng: Double) {
        if (productQuery.isBlank()) {
            _productSearchError.value = "Digite o que você quer comprar (ex: parafusadeira)."
            return
        }
        viewModelScope.launch {
            _isSearchingProduct.value = true
            _productSearchError.value = null
            _productSearchResults.value = emptyList()

            val coords = _currentLocation.value ?: (fallbackLat to fallbackLng)
            val result = com.geoagenda.app.data.NearbyProductSearchService.searchNearbyStoresForProduct(
                productQuery = productQuery,
                userLat = coords.first,
                userLng = coords.second
            )
            _isSearchingProduct.value = false
            result.onSuccess { list ->
                _productSearchResults.value = list
                if (list.isEmpty()) {
                    _productSearchError.value = "Nenhuma loja encontrada perto de você para \"$productQuery\"."
                }
            }.onFailure {
                _productSearchError.value = "Erro ao buscar lojas. Verifique sua conexão com a internet."
            }
        }
    }

    fun toggleActive(id: String) {
        repository.toggleActive(id)
        syncGeofences()
    }

    fun toggleCompleted(id: String) {
        repository.toggleCompleted(id)
        syncGeofences()
    }

    fun deleteReminder(id: String) {
        repository.deleteReminder(id)
        syncGeofences()
    }

    fun testNotification(reminder: StoreReminder) {
        NotificationHelper.showStoreNotification(context, reminder)
        _statusMessage.value = "Notificação de teste enviada para ${reminder.storeName}"
    }

    @SuppressLint("MissingPermission")
    fun refreshCurrentLocation(onResult: ((Double, Double) -> Unit)? = null) {
        if (!geofenceManager.hasLocationPermission()) return
        val cts = CancellationTokenSource()
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { location ->
                if (location != null) {
                    val pair = location.latitude to location.longitude
                    _currentLocation.value = pair
                    onResult?.invoke(pair.first, pair.second)
                }
            }
    }

    fun searchAddress(query: String, onResult: (Double?, Double?, String?) -> Unit) {
        if (query.isBlank()) {
            onResult(null, null, "Digite um endereço ou nome do local.")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val geocoder = Geocoder(context, Locale("pt", "BR"))
                    @Suppress("DEPRECATION")
                    val list = geocoder.getFromLocationName(query, 1)
                    if (!list.isNullOrEmpty()) {
                        val addr = list[0]
                        val formatted = (0..addr.maxAddressLineIndex)
                            .mapNotNull { addr.getAddressLine(it) }
                            .joinToString(", ")
                            .ifBlank { query }
                        Triple(addr.latitude, addr.longitude, formatted)
                    } else {
                        null
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (result != null) {
                onResult(result.first, result.second, result.third)
            } else {
                onResult(null, null, null)
            }
        }
    }
}
