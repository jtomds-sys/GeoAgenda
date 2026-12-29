package com.geoagenda.app.geofence

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.geoagenda.app.data.StoreReminder
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

class GeofenceManager(private val context: Context) {

    private val geofencingClient = LocationServices.getGeofencingClient(context.applicationContext)

    private val geofencePendingIntent: PendingIntent by lazy {
        val intent = Intent(context.applicationContext, GeofenceBroadcastReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(context.applicationContext, 0, intent, flags)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine
    }

    fun hasBackgroundLocationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun syncGeofences(
        reminders: List<StoreReminder>,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!hasLocationPermission()) {
            onResult(false, "Permissão de localização precisa não concedida.")
            return
        }

        val active = reminders.filter { it.isActive && !it.isCompleted }.take(MAX_GEOFENCES)

        geofencingClient.removeGeofences(geofencePendingIntent).addOnCompleteListener {
            if (active.isEmpty()) {
                onResult(true, "Nenhuma cerca ativa no momento.")
                return@addOnCompleteListener
            }

            val geofences = active.map { reminder ->
                Geofence.Builder()
                    .setRequestId(reminder.id)
                    .setCircularRegion(
                        reminder.latitude,
                        reminder.longitude,
                        reminder.radiusMeters.coerceAtLeast(50f)
                    )
                    .setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                    .build()
            }

            val request = GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofences(geofences)
                .build()

            try {
                geofencingClient.addGeofences(request, geofencePendingIntent)
                    .addOnSuccessListener {
                        Log.d(TAG, "Geofences registradas: ${geofences.size}")
                        onResult(true, "${geofences.size} loja(s) monitorada(s) pelo GPS.")
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Erro ao registrar geofences", e)
                        onResult(false, "Erro ao registrar GPS: ${e.localizedMessage ?: "verifique se o GPS está ligado"}")
                    }
            } catch (sec: SecurityException) {
                Log.e(TAG, "Sem permissão para geofences", sec)
                onResult(false, "Permissão de localização necessária.")
            }
        }
    }

    companion object {
        private const val TAG = "GeofenceManager"
        private const val MAX_GEOFENCES = 100
    }
}
